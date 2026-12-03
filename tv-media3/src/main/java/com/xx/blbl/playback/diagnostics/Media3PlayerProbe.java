package com.xx.blbl.playback.diagnostics;

import android.os.Debug;
import androidx.annotation.Nullable;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.DecoderCounters;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.analytics.AnalyticsListener;
import java.lang.ref.WeakReference;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Polls a real Media3 player. The player listener/sampler never reads media
 * metadata, so URLs, tokens, titles and accounts cannot leak into a summary.
 *
 * <p>Decoder counters and audio underruns only exist on {@link ExoPlayer}; a
 * plain {@link Player} reports them as unknown rather than as a fabricated
 * zero.</p>
 *
 * <p>Media3 creates a fresh {@link DecoderCounters} for every renderer
 * enable and hands it to the player through {@code onVideoEnabled}; a renderer
 * swap therefore changes the counters object even though the player instance
 * stays the same. The probe keeps only a {@link WeakReference} to the last
 * object (the player itself owns it while it is current) and reports a
 * monotonic generation token so the sampler never subtracts values that
 * belong to different decoder generations.</p>
 */
@UnstableApi
final class Media3PlayerProbe implements SessionProbe {

    private final Player player;

    @Nullable
    private final ExoPlayer exoPlayer;

    private final AtomicLong audioUnderruns = new AtomicLong();

    private final Object videoCountersLock = new Object();

    private WeakReference<DecoderCounters> lastVideoCounters = new WeakReference<>(null);

    private long videoGeneration;

    private boolean videoCountersKnown;

    private final AnalyticsListener analyticsListener = new AnalyticsListener() {
        @Override
        public void onAudioUnderrun(
                EventTime eventTime,
                int bufferSize,
                long bufferSizeMs,
                long elapsedSinceLastFeedMs) {
            audioUnderruns.incrementAndGet();
        }
    };

    private boolean released;

    Media3PlayerProbe(Player player) {
        this.player = player;
        this.exoPlayer = player instanceof ExoPlayer ? (ExoPlayer) player : null;
        if (exoPlayer != null) {
            exoPlayer.addAnalyticsListener(analyticsListener);
        }
    }

    @Override
    public int playbackState() {
        return player.getPlaybackState();
    }

    @Override
    public boolean isPlaying() {
        return player.isPlaying();
    }

    @Override
    public long positionMs() {
        return player.getCurrentPosition();
    }

    @Override
    public long bufferedPositionMs() {
        return player.getBufferedPosition();
    }

    @Override
    @Nullable
    public VideoCounters videoCounters() {
        ExoPlayer exo = exoPlayer;
        if (exo == null) {
            return null;
        }
        // Read both values from one object in one call. Two separate player
        // calls could observe two different renderer generations.
        DecoderCounters current = exo.getVideoDecoderCounters();
        synchronized (videoCountersLock) {
            if (current == null) {
                if (videoCountersKnown) {
                    videoCountersKnown = false;
                    videoGeneration++;
                }
                lastVideoCounters.clear();
                return null;
            }
            DecoderCounters previous = lastVideoCounters.get();
            if (!videoCountersKnown || current != previous) {
                videoCountersKnown = true;
                videoGeneration++;
                lastVideoCounters = new WeakReference<>(current);
            }
            // Media3's documented cross-thread read convention: read the
            // counter fields only after ensureUpdated().
            current.ensureUpdated();
            return new VideoCounters(
                    videoGeneration,
                    current.droppedBufferCount,
                    current.renderedOutputBufferCount);
        }
    }

    @Override
    public long audioUnderruns() {
        return exoPlayer == null ? SessionSample.UNKNOWN : audioUnderruns.get();
    }

    @Override
    public long javaHeapUsedBytes() {
        Runtime runtime = Runtime.getRuntime();
        long used = runtime.totalMemory() - runtime.freeMemory();
        return used < 0 ? SessionSample.UNKNOWN : used;
    }

    @Override
    public long javaHeapMaxBytes() {
        long max = Runtime.getRuntime().maxMemory();
        return max <= 0 ? SessionSample.UNKNOWN : max;
    }

    @Override
    public long nativeHeapBytes() {
        try {
            return Debug.getNativeHeapAllocatedSize();
        } catch (Throwable ignored) {
            return SessionSample.UNKNOWN;
        }
    }

    @Override
    public void close() {
        if (released) {
            return;
        }
        released = true;
        if (exoPlayer != null) {
            exoPlayer.removeAnalyticsListener(analyticsListener);
        }
        synchronized (videoCountersLock) {
            lastVideoCounters.clear();
        }
    }
}
