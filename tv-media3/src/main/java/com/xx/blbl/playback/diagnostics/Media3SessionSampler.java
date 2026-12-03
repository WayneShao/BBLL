package com.xx.blbl.playback.diagnostics;

import androidx.media3.common.Player;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;

/**
 * Independent, fixed-capacity playback session sampler for Media3.
 *
 * <p>The sampler is off until {@link #setEnabled(boolean)} is called. While it
 * is off no probe is created and no player callback or metric is registered.
 * The fixed ring keeps a two-hour session at the default five second cadence
 * without unbounded growth. History survives detach and re-attach of a player
 * (for example the same episode reloaded); one bind never allocates a second
 * history. {@link #close()} is terminal and releases every callback registered
 * on the bound player.</p>
 *
 * <p>{@link #exportSummary()} only writes measured numbers and player states. It
 * never reads or prints media identifiers, URIs, titles or accounts. For a long
 * history use {@link #snapshotReport()}: it copies the immutable samples and
 * markers immediately and returns a callable that formats them off the playback
 * thread without retaining the sampler or the player.</p>
 */
public final class Media3SessionSampler implements AutoCloseable {

    public static final long MIN_INTERVAL_MS = 5_000L;
    public static final long MAX_INTERVAL_MS = 10_000L;
    public static final long DEFAULT_INTERVAL_MS = MIN_INTERVAL_MS;
    public static final int DEFAULT_CAPACITY = 2_048;

    private static final int RELOAD_MARKER_CAPACITY = 32;

    private static final long NO_GENERATION = Long.MIN_VALUE;

    private final ProbeFactory probeFactory;
    private final SamplerClock clock;
    private final SessionSample[] samples;
    private final ReloadMarker[] markers;
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            onTick();
        }
    };

    private int sampleStart;
    private int sampleSize;
    private long nextSequence = 1L;

    private int markerStart;
    private int markerSize;

    private long intervalMs;
    private boolean enabled;
    private boolean closed;
    private boolean scheduled;

    private Player attachedPlayer;
    private SessionProbe probe;

    private long sessionBaseMs = SessionSample.UNKNOWN;

    private long lastVideoGeneration = NO_GENERATION;
    private long lastDroppedFrames = SessionSample.UNKNOWN;
    private long lastRenderedFrames = SessionSample.UNKNOWN;
    private long lastAudioUnderruns = SessionSample.UNKNOWN;

    private long droppedFramesTotal = SessionSample.UNKNOWN;
    private long renderedFramesTotal = SessionSample.UNKNOWN;
    private long audioUnderrunsTotal = SessionSample.UNKNOWN;

    public Media3SessionSampler() {
        this(new Media3ProbeFactory(), new AndroidSamplerClock(),
                DEFAULT_CAPACITY, DEFAULT_INTERVAL_MS);
    }

    /**
     * Testing seam: inject the probe factory, clock, capacity and cadence.
     */
    public Media3SessionSampler(
            ProbeFactory probeFactory,
            SamplerClock clock,
            int capacity,
            long intervalMs) {
        if (probeFactory == null) {
            throw new NullPointerException("probeFactory");
        }
        if (clock == null) {
            throw new NullPointerException("clock");
        }
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity must be positive");
        }
        requireValidInterval(intervalMs);
        this.probeFactory = probeFactory;
        this.clock = clock;
        this.samples = new SessionSample[capacity];
        this.markers = new ReloadMarker[RELOAD_MARKER_CAPACITY];
        this.intervalMs = intervalMs;
    }

    /**
     * Binds a player. Re-binding the same player is a no-op. While the sampler
     * is disabled this only stores the reference: no probe, listener or metric
     * is created.
     */
    public synchronized void attach(Player player) {
        if (closed) {
            throw new IllegalStateException("sampler is closed");
        }
        if (player == null) {
            throw new NullPointerException("player");
        }
        if (attachedPlayer == player) {
            if (enabled && probe == null) {
                ensureProbe();
                sampleNow();
                schedule();
            }
            return;
        }
        if (probe != null) {
            releaseProbe();
        }
        attachedPlayer = player;
        if (sessionBaseMs == SessionSample.UNKNOWN) {
            sessionBaseMs = clock.elapsedRealtimeMs();
        }
        if (enabled) {
            ensureProbe();
            sampleNow();
            schedule();
        }
    }

    /** Unbinds the current player and releases its callbacks. */
    public synchronized void detach() {
        if (attachedPlayer == null) {
            return;
        }
        releaseProbe();
        attachedPlayer = null;
    }

    /**
     * Unbinds only if {@code player} is still the bound one, so a stale release
     * callback cannot detach a player that replaced it.
     */
    public synchronized void detach(Player player) {
        if (player != null && attachedPlayer == player) {
            detach();
        }
    }

    public synchronized boolean isAttached() {
        return attachedPlayer != null;
    }

    public synchronized boolean isEnabled() {
        return enabled;
    }

    public synchronized boolean isClosed() {
        return closed;
    }

    public synchronized long getIntervalMs() {
        return intervalMs;
    }

    /**
     * Changes the cadence. Only five to ten seconds is accepted, keeping the
     * fixed-capacity ring able to cover at least two hours.
     */
    public synchronized void setIntervalMs(long intervalMs) {
        requireValidInterval(intervalMs);
        if (closed) {
            return;
        }
        this.intervalMs = intervalMs;
        if (enabled && probe != null) {
            cancelScheduled();
            schedule();
        }
    }

    public synchronized int getCapacity() {
        return samples.length;
    }

    /** Number of samples currently retained (bounded by {@link #getCapacity()}). */
    public synchronized int getSampleCount() {
        return sampleSize;
    }

    public synchronized void setEnabled(boolean value) {
        if (closed || enabled == value) {
            return;
        }
        enabled = value;
        if (enabled) {
            if (attachedPlayer != null) {
                ensureProbe();
                sampleNow();
                schedule();
            }
        } else {
            cancelScheduled();
            // Disabled means no callback and no metric collection. Re-enabling
            // lazily creates a fresh probe.
            releaseProbe();
        }
    }

    /** Marks the beginning of a same-episode reload; never adds a sample. */
    public synchronized void markReloadStart() {
        addMarker(true);
    }

    /** Marks the end of a same-episode reload; never adds a sample. */
    public synchronized void markReloadEnd() {
        addMarker(false);
    }

    /** Drops retained samples and reload markers; live binding is unchanged. */
    public synchronized void clearHistory() {
        sampleStart = 0;
        sampleSize = 0;
        markerStart = 0;
        markerSize = 0;
    }

    /** The most recent immutable sample, without copying the history for the UI. */
    public synchronized SessionSample latest() {
        return sampleSize == 0 ? null : samples[(sampleStart + sampleSize - 1) % samples.length];
    }

    /** Retained samples, oldest first. */
    public synchronized List<SessionSample> snapshot() {
        if (sampleSize == 0) {
            return Collections.emptyList();
        }
        List<SessionSample> copy = new ArrayList<>(sampleSize);
        for (int i = 0; i < sampleSize; i++) {
            copy.add(samples[(sampleStart + i) % samples.length]);
        }
        return Collections.unmodifiableList(copy);
    }

    /** Retained reload markers, oldest first. */
    public synchronized List<ReloadMarker> snapshotReloadMarkers() {
        if (markerSize == 0) {
            return Collections.emptyList();
        }
        List<ReloadMarker> copy = new ArrayList<>(markerSize);
        for (int i = 0; i < markerSize; i++) {
            copy.add(markers[(markerStart + i) % markers.length]);
        }
        return Collections.unmodifiableList(copy);
    }

    /**
     * Captures the current report data and returns a callable that formats it.
     * The callable holds only immutable samples/markers and plain scalars; it
     * does not retain this sampler or the player. Safe to run on a worker
     * thread.
     */
    public synchronized Callable<String> snapshotReport() {
        return captureReport();
    }

    /**
     * Human-readable local summary, formatted on the calling thread. For long
     * histories prefer {@link #snapshotReport()} so formatting runs off the
     * playback thread. Contains only numbers, player state names and reload
     * timestamps; no URI, token, title, account or media id.
     */
    public synchronized String exportSummary() {
        return captureReport().format();
    }

    @Override
    public synchronized void close() {
        if (closed) {
            return;
        }
        closed = true;
        enabled = false;
        cancelScheduled();
        releaseProbe();
        attachedPlayer = null;
        // History and markers stay readable for a final export.
    }

    private synchronized void onTick() {
        scheduled = false;
        if (closed || !enabled || probe == null) {
            return;
        }
        sampleNow();
        schedule();
    }

    private ReportSnapshot captureReport() {
        List<SessionSample> samplesCopy = sampleSize == 0
                ? Collections.<SessionSample>emptyList()
                : new ArrayList<SessionSample>(sampleSize);
        if (sampleSize > 0) {
            for (int i = 0; i < sampleSize; i++) {
                samplesCopy.add(samples[(sampleStart + i) % samples.length]);
            }
        }
        List<ReloadMarker> markersCopy = markerSize == 0
                ? Collections.<ReloadMarker>emptyList()
                : new ArrayList<ReloadMarker>(markerSize);
        if (markerSize > 0) {
            for (int i = 0; i < markerSize; i++) {
                markersCopy.add(markers[(markerStart + i) % markers.length]);
            }
        }
        return new ReportSnapshot(
                Collections.unmodifiableList(samplesCopy),
                Collections.unmodifiableList(markersCopy),
                enabled,
                attachedPlayer != null,
                closed,
                samples.length,
                intervalMs);
    }

    private void ensureProbe() {
        if (probe != null || attachedPlayer == null) {
            return;
        }
        probe = probeFactory.create(attachedPlayer);
        resetWindows();
    }

    private void sampleNow() {
        if (closed || probe == null) {
            return;
        }
        long now = clock.elapsedRealtimeMs();
        long elapsed = sessionBaseMs == SessionSample.UNKNOWN ? 0L : now - sessionBaseMs;
        if (elapsed < 0L) {
            elapsed = 0L;
        }

        long position = probe.positionMs();
        long buffered = probe.bufferedPositionMs();
        long ahead = SessionSample.UNKNOWN;
        if (position != SessionSample.UNKNOWN
                && buffered != SessionSample.UNKNOWN
                && buffered >= position) {
            ahead = buffered - position;
        }

        SessionProbe.VideoCounters videoCounters = probe.videoCounters();
        long droppedWindow;
        long renderedWindow;
        if (videoCounters == null) {
            // No current video decoder. Both values are unknown and no baseline
            // survives, so a later decoder starts with a fresh generation.
            lastVideoGeneration = NO_GENERATION;
            lastDroppedFrames = SessionSample.UNKNOWN;
            lastRenderedFrames = SessionSample.UNKNOWN;
            droppedWindow = SessionSample.UNKNOWN;
            renderedWindow = SessionSample.UNKNOWN;
        } else if (lastVideoGeneration == NO_GENERATION
                || videoCounters.generation != lastVideoGeneration) {
            // A renderer swap creates a new DecoderCounters object. Its values
            // may be equal to or larger than the old object's, so treating them
            // as a delta would fabricate zero or a cross-decoder spike. Baseline
            // both values and report this one window as unknown.
            lastVideoGeneration = videoCounters.generation;
            lastDroppedFrames = videoCounters.droppedFrames;
            lastRenderedFrames = videoCounters.renderedFrames;
            droppedWindow = SessionSample.UNKNOWN;
            renderedWindow = SessionSample.UNKNOWN;
        } else {
            droppedWindow = windowDelta(videoCounters.droppedFrames, lastDroppedFrames);
            renderedWindow = windowDelta(videoCounters.renderedFrames, lastRenderedFrames);
            lastDroppedFrames = videoCounters.droppedFrames;
            lastRenderedFrames = videoCounters.renderedFrames;
        }
        droppedFramesTotal = accumulate(droppedFramesTotal, droppedWindow);
        renderedFramesTotal = accumulate(renderedFramesTotal, renderedWindow);

        long underruns = probe.audioUnderruns();
        long underrunsWindow = windowDelta(underruns, lastAudioUnderruns);
        lastAudioUnderruns = underruns;
        audioUnderrunsTotal = accumulate(audioUnderrunsTotal, underrunsWindow);

        SessionSample sample = new SessionSample(
                nextSequence++,
                elapsed,
                probe.playbackState(),
                probe.isPlaying(),
                position,
                buffered,
                ahead,
                droppedWindow,
                renderedWindow,
                underrunsWindow,
                droppedFramesTotal,
                renderedFramesTotal,
                audioUnderrunsTotal,
                probe.javaHeapUsedBytes(),
                probe.javaHeapMaxBytes(),
                probe.nativeHeapBytes());
        appendSample(sample);
    }

    private void appendSample(SessionSample sample) {
        if (sampleSize < samples.length) {
            samples[(sampleStart + sampleSize) % samples.length] = sample;
            sampleSize++;
        } else {
            samples[sampleStart] = sample;
            sampleStart = (sampleStart + 1) % samples.length;
        }
    }

    private void addMarker(boolean start) {
        if (closed) {
            return;
        }
        long elapsed = sessionBaseMs == SessionSample.UNKNOWN
                ? SessionSample.UNKNOWN
                : clock.elapsedRealtimeMs() - sessionBaseMs;
        if (elapsed < 0L) {
            elapsed = 0L;
        }
        ReloadMarker marker = new ReloadMarker(start, elapsed);
        if (markerSize < markers.length) {
            markers[(markerStart + markerSize) % markers.length] = marker;
            markerSize++;
        } else {
            markers[markerStart] = marker;
            markerStart = (markerStart + 1) % markers.length;
        }
    }

    private void schedule() {
        if (closed || !enabled || probe == null) {
            return;
        }
        // Keep exactly one pending slot even if a caller re-schedules.
        clock.removeCallbacks(tick);
        clock.postDelayed(tick, intervalMs);
        scheduled = true;
    }

    private void cancelScheduled() {
        // Remove unconditionally: a queued callback must never outlive detach or
        // close, even if the bookkeeping flag was already cleared.
        clock.removeCallbacks(tick);
        scheduled = false;
    }

    private void releaseProbe() {
        cancelScheduled();
        SessionProbe released = probe;
        probe = null;
        resetWindows();
        if (released != null) {
            released.close();
        }
    }

    private void resetWindows() {
        lastVideoGeneration = NO_GENERATION;
        lastDroppedFrames = SessionSample.UNKNOWN;
        lastRenderedFrames = SessionSample.UNKNOWN;
        lastAudioUnderruns = SessionSample.UNKNOWN;
    }

    private static long windowDelta(long current, long previous) {
        if (current == SessionSample.UNKNOWN || previous == SessionSample.UNKNOWN) {
            return SessionSample.UNKNOWN;
        }
        // A reload can reset cumulative counters; that window is unknown rather
        // than a negative number or a fabricated zero.
        return current >= previous ? current - previous : SessionSample.UNKNOWN;
    }

    private static long accumulate(long total, long window) {
        if (window == SessionSample.UNKNOWN) {
            return total;
        }
        return total == SessionSample.UNKNOWN ? window : total + window;
    }

    private static void requireValidInterval(long intervalMs) {
        if (intervalMs < MIN_INTERVAL_MS || intervalMs > MAX_INTERVAL_MS) {
            throw new IllegalArgumentException(
                    "interval must be between " + MIN_INTERVAL_MS + " and " + MAX_INTERVAL_MS);
        }
    }

    private static void appendSample(StringBuilder text, SessionSample sample) {
        text.append('#').append(sample.sequence)
                .append(" t=").append(formatSeconds(sample.elapsedMs))
                .append(" state=").append(stateName(sample.playbackState))
                .append(" playing=").append(sample.playing ? "yes" : "no")
                .append(" pos=").append(formatSeconds(sample.positionMs))
                .append(" buf=").append(formatSeconds(sample.bufferedPositionMs))
                .append(" ahead=").append(formatSeconds(sample.bufferedAheadMs))
                .append(" dropWin=").append(formatCount(sample.droppedFramesInWindow))
                .append(" dropTotal=").append(formatCount(sample.droppedFramesTotal))
                .append(" renderWin=").append(formatCount(sample.renderedFramesInWindow))
                .append(" renderTotal=").append(formatCount(sample.renderedFramesTotal))
                .append(" underrunWin=").append(formatCount(sample.audioUnderrunsInWindow))
                .append(" underrunTotal=").append(formatCount(sample.audioUnderrunsTotal))
                .append(" java=").append(formatMemory(sample.javaHeapUsedBytes))
                .append('/').append(formatMemory(sample.javaHeapMaxBytes))
                .append(" native=").append(formatMemory(sample.nativeHeapBytes))
                .append('\n');
    }

    private static String stateName(int state) {
        switch (state) {
            case Player.STATE_IDLE:
                return "idle";
            case Player.STATE_BUFFERING:
                return "buffering";
            case Player.STATE_READY:
                return "ready";
            case Player.STATE_ENDED:
                return "ended";
            default:
                return Integer.toString(state);
        }
    }

    private static String formatSeconds(long ms) {
        if (ms == SessionSample.UNKNOWN) {
            return "?";
        }
        return String.format(Locale.US, "%.1fs", ms / 1000.0);
    }

    private static String formatCount(long value) {
        return value == SessionSample.UNKNOWN ? "?" : Long.toString(value);
    }

    private static String formatMemory(long bytes) {
        if (bytes == SessionSample.UNKNOWN) {
            return "?";
        }
        return String.format(Locale.US, "%.1fMB", bytes / (1024.0 * 1024.0));
    }

    /** One reload boundary, kept in a small fixed ring. */
    public static final class ReloadMarker {
        public final boolean start;
        public final long elapsedMs;

        ReloadMarker(boolean start, long elapsedMs) {
            this.start = start;
            this.elapsedMs = elapsedMs;
        }
    }

    /**
     * Immutable report payload. Deliberately static: a queued report cannot hold
     * a sampler, a player, a probe or an Activity through an outer reference.
     */
    private static final class ReportSnapshot implements Callable<String> {

        private final List<SessionSample> samples;
        private final List<ReloadMarker> markers;
        private final boolean enabled;
        private final boolean attached;
        private final boolean closed;
        private final int capacity;
        private final long intervalMs;

        ReportSnapshot(
                List<SessionSample> samples,
                List<ReloadMarker> markers,
                boolean enabled,
                boolean attached,
                boolean closed,
                int capacity,
                long intervalMs) {
            this.samples = samples;
            this.markers = markers;
            this.enabled = enabled;
            this.attached = attached;
            this.closed = closed;
            this.capacity = capacity;
            this.intervalMs = intervalMs;
        }

        @Override
        public String call() {
            return format();
        }

        String format() {
            StringBuilder text = new StringBuilder(8_192);
            text.append("BBLL playback diagnostics\n");
            text.append("enabled=").append(enabled ? "on" : "off")
                    .append(" attached=").append(attached ? "yes" : "no")
                    .append(" closed=").append(closed ? "yes" : "no")
                    .append(" samples=").append(samples.size()).append('/').append(capacity)
                    .append(" interval=").append(formatSeconds(intervalMs))
                    .append('\n');

            if (samples.isEmpty()) {
                text.append("(no samples)\n");
            } else {
                text.append("samples oldest-first:\n");
                for (int i = 0; i < samples.size(); i++) {
                    appendSample(text, samples.get(i));
                }
            }

            if (!markers.isEmpty()) {
                text.append("reload markers oldest-first:\n");
                for (int i = 0; i < markers.size(); i++) {
                    ReloadMarker marker = markers.get(i);
                    text.append(marker.start ? "reload-start@" : "reload-end@")
                            .append(formatSeconds(marker.elapsedMs))
                            .append('\n');
                }
            }
            return text.toString();
        }
    }
}
