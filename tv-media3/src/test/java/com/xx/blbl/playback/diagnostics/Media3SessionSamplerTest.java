package com.xx.blbl.playback.diagnostics;

import android.os.Looper;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.common.SimpleBasePlayer;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.DecoderCounters;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.analytics.AnalyticsListener;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/**
 * Focused red/green tests for the independent Media3 session sampler.
 *
 * <p>They lock down the properties the playback integration depends on:
 * default-off without any probe or callback, fixed-capacity history, 5–10 s
 * cadence, one probe per bind, release on disable/detach/close, window deltas
 * that distinguish unknown from zero, reload markers, a privacy-safe summary
 * and an off-thread report that is a frozen copy.</p>
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE)
public class Media3SessionSamplerTest {

    @Test
    public void defaultIsOffAndFixedCapacityCoversTwoHours() {
        Media3SessionSampler sampler = new Media3SessionSampler();
        assertFalse(sampler.isEnabled());
        assertFalse(sampler.isAttached());
        assertEquals(0, sampler.getSampleCount());
        assertEquals(2048, sampler.getCapacity());
        assertEquals(5000L, sampler.getIntervalMs());
        assertTrue(sampler.getCapacity() * sampler.getIntervalMs() >= 2L * 60L * 60L * 1000L);
    }

    @Test
    public void disabledAttachCreatesNoProbeAndDisableReleasesIt() {
        FakeClock clock = new FakeClock();
        FakeProbeFactory factory = new FakeProbeFactory();
        Media3SessionSampler sampler = new Media3SessionSampler(factory, clock, 8, 5000L);
        Player player = player(Player.STATE_READY, true, 0L, 4000L, mediaItem());

        sampler.attach(player);
        sampler.attach(player);
        sampler.attach(player);

        // Off by default: no probe, no metric read and no callback registration.
        assertTrue(sampler.isAttached());
        assertFalse(sampler.isEnabled());
        assertEquals(0, factory.created);
        assertEquals(0, sampler.getSampleCount());
        assertEquals(0, clock.pendingCount());

        sampler.setEnabled(true);
        assertEquals(1, factory.created);
        assertEquals(1, sampler.getSampleCount());
        assertEquals(1, clock.pendingCount());

        sampler.setEnabled(false);
        assertEquals(1, factory.last.closed);
        assertEquals(0, clock.pendingCount());
        int postsWhileDisabled = clock.postCount;
        clock.advance(30000L);
        assertEquals(1, sampler.getSampleCount());
        assertEquals(1, factory.created);
        // The disabled sampler must not have scheduled anything after the
        // release, otherwise a callback would still reach the player.
        assertEquals(0, clock.pendingCount());
        assertEquals(postsWhileDisabled, clock.postCount);

        sampler.setEnabled(true);
        assertEquals(2, factory.created);
        assertEquals(2, sampler.getSampleCount());
    }

    @Test
    public void enabledSamplesAtIntervalAndRingKeepsFixedCapacity() {
        FakeClock clock = new FakeClock();
        FakeProbeFactory factory = new FakeProbeFactory();
        Media3SessionSampler sampler = new Media3SessionSampler(factory, clock, 3, 5000L);
        Player player = player(Player.STATE_READY, true, 0L, 4000L, mediaItem());

        sampler.attach(player);
        sampler.setEnabled(true);
        assertEquals(1, sampler.getSampleCount());

        for (int i = 0; i < 3; i++) {
            clock.advance(5000L);
        }

        List<SessionSample> samples = sampler.snapshot();
        assertEquals(3, samples.size());
        assertEquals(5000L, samples.get(0).elapsedMs);
        assertEquals(15000L, samples.get(2).elapsedMs);
        assertEquals(1, factory.created);
        // Exactly one timer slot is armed after each sample.
        assertEquals(1, clock.pendingCount());
    }

    @Test
    public void disablingStopsSchedulingAndKeepsHistory() {
        FakeClock clock = new FakeClock();
        Media3SessionSampler sampler = new Media3SessionSampler(new FakeProbeFactory(), clock, 8, 5000L);
        sampler.attach(player(Player.STATE_READY, true, 0L, 4000L, mediaItem()));

        sampler.setEnabled(true);
        clock.advance(5000L);
        assertEquals(2, sampler.getSampleCount());

        sampler.setEnabled(false);
        assertFalse(sampler.isEnabled());
        assertEquals(0, clock.pendingCount());
        clock.advance(30000L);

        assertEquals(2, sampler.getSampleCount());
        assertEquals(5000L, sampler.snapshot().get(1).elapsedMs);
    }

    @Test
    public void repeatedAttachDetachUsesOneProbePerBindAndReleasesEach() {
        FakeClock clock = new FakeClock();
        FakeProbeFactory factory = new FakeProbeFactory();
        Media3SessionSampler sampler = new Media3SessionSampler(factory, clock, 8, 5000L);
        Player player = player(Player.STATE_READY, true, 0L, 4000L, mediaItem());

        sampler.attach(player);
        sampler.setEnabled(true);
        sampler.attach(player);
        sampler.attach(player);

        assertEquals(1, factory.created);
        assertEquals(1, clock.pendingCount());

        for (int i = 0; i < 4; i++) {
            sampler.detach();
            assertFalse(sampler.isAttached());
            assertEquals(0, clock.pendingCount());
            assertEquals(1, factory.last.closed);
            sampler.attach(player);
            assertTrue(sampler.isAttached());
            assertTrue(sampler.isEnabled());
            assertEquals(1, clock.pendingCount());
        }

        assertEquals(5, factory.created);
        // Re-binding the same player did not reset the retained history.
        assertEquals(5, sampler.getSampleCount());
    }

    @Test
    public void reattachKeepsMonotonicHistoryAndDoesNotStartANewSet() {
        FakeClock clock = new FakeClock();
        FakeProbeFactory factory = new FakeProbeFactory();
        Media3SessionSampler sampler = new Media3SessionSampler(factory, clock, 16, 5000L);
        Player first = player(Player.STATE_READY, true, 1000L, 5000L, mediaItem());
        Player second = player(Player.STATE_BUFFERING, true, 1000L, 5000L, mediaItem());

        sampler.attach(first);
        sampler.setEnabled(true);
        clock.advance(5000L);
        long beforeDetach = sampler.snapshot().get(1).elapsedMs;

        sampler.detach();
        clock.advance(10000L);
        assertEquals(2, sampler.getSampleCount());
        assertEquals(1, factory.last.closed);

        sampler.attach(second);
        assertEquals(2, factory.created);
        assertEquals(3, sampler.getSampleCount());
        assertTrue(sampler.snapshot().get(2).elapsedMs > beforeDetach);
        assertEquals(15000L, sampler.snapshot().get(2).elapsedMs);
        assertEquals(1, clock.pendingCount());
    }

    @Test
    public void closeIsTerminalAndReleasesCallbacks() {
        FakeClock clock = new FakeClock();
        FakeProbeFactory factory = new FakeProbeFactory();
        Media3SessionSampler sampler = new Media3SessionSampler(factory, clock, 8, 5000L);
        sampler.attach(player(Player.STATE_READY, true, 0L, 4000L, mediaItem()));
        sampler.setEnabled(true);
        int samples = sampler.getSampleCount();

        sampler.close();
        assertTrue(sampler.isClosed());
        assertFalse(sampler.isAttached());
        assertEquals(1, factory.last.closed);
        assertEquals(0, clock.pendingCount());

        sampler.close();
        clock.advance(30000L);
        assertEquals(samples, sampler.getSampleCount());

        try {
            sampler.attach(player(Player.STATE_READY, true, 0L, 4000L, mediaItem()));
            fail("attach after close must fail");
        } catch (IllegalStateException expected) {
            // expected
        }
    }

    @Test
    public void windowDeltasDistinguishUnknownZeroAndCounterReset() {
        FakeClock clock = new FakeClock();
        FakeProbeFactory factory = new FakeProbeFactory();
        Media3SessionSampler sampler = new Media3SessionSampler(factory, clock, 8, 5000L);
        factory.dropped = 100L;
        factory.rendered = 1000L;
        factory.underruns = 5L;
        sampler.attach(player(Player.STATE_READY, true, 0L, 4000L, mediaItem()));

        sampler.setEnabled(true);
        FakeProbe probe = factory.last;
        SessionSample first = sampler.snapshot().get(0);
        assertEquals(SessionSample.UNKNOWN, first.droppedFramesInWindow);
        assertEquals(SessionSample.UNKNOWN, first.renderedFramesInWindow);
        assertEquals(SessionSample.UNKNOWN, first.audioUnderrunsInWindow);

        clock.advance(5000L);
        SessionSample same = sampler.snapshot().get(1);
        assertEquals(0L, same.droppedFramesInWindow);
        assertEquals(0L, same.renderedFramesInWindow);
        assertEquals(0L, same.audioUnderrunsInWindow);

        probe.dropped = 107L;
        probe.rendered = 1020L;
        probe.underruns = 6L;
        clock.advance(5000L);
        SessionSample grown = sampler.snapshot().get(2);
        assertEquals(7L, grown.droppedFramesInWindow);
        assertEquals(20L, grown.renderedFramesInWindow);
        assertEquals(1L, grown.audioUnderrunsInWindow);

        // A player/media reload resets cumulative counters. The first window after
        // the reset is unknown, never a negative or fabricated zero.
        probe.generation++;
        probe.dropped = 3L;
        probe.rendered = 5L;
        probe.underruns = 0L;
        clock.advance(5000L);
        SessionSample reset = sampler.snapshot().get(3);
        assertEquals(SessionSample.UNKNOWN, reset.droppedFramesInWindow);
        assertEquals(SessionSample.UNKNOWN, reset.renderedFramesInWindow);
        assertEquals(SessionSample.UNKNOWN, reset.audioUnderrunsInWindow);
        assertEquals(7L, reset.droppedFramesTotal);
        assertEquals(20L, reset.renderedFramesTotal);
        assertEquals(1L, reset.audioUnderrunsTotal);

        probe.dropped = 4L;
        clock.advance(5000L);
        assertEquals(1L, sampler.snapshot().get(4).droppedFramesInWindow);
        assertEquals(8L, sampler.snapshot().get(4).droppedFramesTotal);
    }

    @Test
    public void generationChangeMakesBothVideoWindowsUnknownWithoutResettingAudio() {
        FakeClock clock = new FakeClock();
        FakeProbeFactory factory = new FakeProbeFactory();
        Media3SessionSampler sampler = new Media3SessionSampler(factory, clock, 8, 5000L);
        factory.dropped = 10L;
        factory.rendered = 100L;
        factory.underruns = 1L;
        sampler.attach(player(Player.STATE_READY, true, 0L, 4000L, mediaItem()));

        sampler.setEnabled(true);
        FakeProbe probe = factory.last;
        SessionSample first = sampler.snapshot().get(0);
        assertEquals(SessionSample.UNKNOWN, first.droppedFramesInWindow);
        assertEquals(SessionSample.UNKNOWN, first.renderedFramesInWindow);
        assertEquals(SessionSample.UNKNOWN, first.audioUnderrunsInWindow);

        clock.advance(5000L);
        SessionSample steady = sampler.snapshot().get(1);
        assertEquals(0L, steady.droppedFramesInWindow);
        assertEquals(0L, steady.renderedFramesInWindow);
        assertEquals(0L, steady.audioUnderrunsInWindow);

        // Same player, new decoder generation with values equal to the old
        // generation. Both video windows must be unknown, not zero.
        probe.generation++;
        probe.dropped = 10L;
        probe.rendered = 100L;
        probe.underruns = 2L;
        clock.advance(5000L);
        SessionSample swapped = sampler.snapshot().get(2);
        assertEquals(SessionSample.UNKNOWN, swapped.droppedFramesInWindow);
        assertEquals(SessionSample.UNKNOWN, swapped.renderedFramesInWindow);
        // Audio underruns are a separate counter and keep their delta.
        assertEquals(1L, swapped.audioUnderrunsInWindow);
        assertEquals(1L, swapped.audioUnderrunsTotal);
        assertEquals(0L, swapped.droppedFramesTotal);
        assertEquals(0L, swapped.renderedFramesTotal);

        // The window after the generation change resumes normal deltas.
        probe.dropped = 13L;
        probe.rendered = 140L;
        probe.underruns = 3L;
        clock.advance(5000L);
        SessionSample resumed = sampler.snapshot().get(3);
        assertEquals(3L, resumed.droppedFramesInWindow);
        assertEquals(40L, resumed.renderedFramesInWindow);
        assertEquals(1L, resumed.audioUnderrunsInWindow);
        assertEquals(3L, resumed.droppedFramesTotal);
        assertEquals(40L, resumed.renderedFramesTotal);
        assertEquals(2L, resumed.audioUnderrunsTotal);
    }

    @Test
    public void realProbeReadsOneObjectOnceAndDetectsNewGenerationsWithEqualValues() {
        FakeExoPlayer fake = new FakeExoPlayer();
        DecoderCounters first = counters(5, 100);
        fake.counters = first;
        Media3PlayerProbe probe = new Media3PlayerProbe(fake.player);

        SessionProbe.VideoCounters a = probe.videoCounters();
        assertNotNull(a);
        assertEquals(1, fake.videoCounterCalls);
        assertEquals(5L, a.droppedFrames);
        assertEquals(100L, a.renderedFrames);

        // Reading the same object again is the same generation and still one
        // player read per snapshot.
        SessionProbe.VideoCounters aAgain = probe.videoCounters();
        assertEquals(2, fake.videoCounterCalls);
        assertEquals(a.generation, aAgain.generation);

        // A renderer swap returns a different DecoderCounters object with equal
        // values. It must be a new generation, otherwise the sampler would
        // report a fabricated zero delta.
        fake.counters = counters(5, 100);
        SessionProbe.VideoCounters b = probe.videoCounters();
        assertEquals(3, fake.videoCounterCalls);
        assertNotEquals(a.generation, b.generation);
        assertEquals(5L, b.droppedFrames);
        assertEquals(100L, b.renderedFrames);

        // Increasing values on the new object are baselines for its generation,
        // not a delta from the old object.
        fake.counters = counters(40, 900);
        SessionProbe.VideoCounters c = probe.videoCounters();
        assertNotEquals(b.generation, c.generation);
        assertEquals(40L, c.droppedFrames);
        assertEquals(900L, c.renderedFrames);

        probe.close();
        assertTrue(fake.listeners.isEmpty());

        // The probe must not retain a stale DecoderCounters strongly: the
        // player owns the current object and the probe only compares identity.
        for (Field field : Media3PlayerProbe.class.getDeclaredFields()) {
            assertFalse("strong DecoderCounters field: " + field.getName(),
                    DecoderCounters.class.isAssignableFrom(field.getType()));
        }
    }

    @Test
    public void samplerWithRealProbeTreatsRendererSwapAsUnknownAndResumes() {
        FakeClock clock = new FakeClock();
        FakeExoPlayer fake = new FakeExoPlayer();
        DecoderCounters first = counters(5, 100);
        fake.counters = first;
        Media3SessionSampler sampler = new Media3SessionSampler(new Media3ProbeFactory(), clock, 8, 5000L);
        sampler.attach(fake.player);

        sampler.setEnabled(true);
        assertEquals(1, fake.videoCounterCalls);
        SessionSample baseline = sampler.snapshot().get(0);
        assertEquals(SessionSample.UNKNOWN, baseline.droppedFramesInWindow);
        assertEquals(SessionSample.UNKNOWN, baseline.renderedFramesInWindow);

        first.droppedBufferCount = 7;
        first.renderedOutputBufferCount = 105;
        clock.advance(5000L);
        assertEquals(2, fake.videoCounterCalls);
        SessionSample grown = sampler.snapshot().get(1);
        assertEquals(2L, grown.droppedFramesInWindow);
        assertEquals(5L, grown.renderedFramesInWindow);

        // New object, equal values: unknown, not zero.
        fake.counters = counters(7, 105);
        clock.advance(5000L);
        assertEquals(3, fake.videoCounterCalls);
        SessionSample equalSwap = sampler.snapshot().get(2);
        assertEquals(SessionSample.UNKNOWN, equalSwap.droppedFramesInWindow);
        assertEquals(SessionSample.UNKNOWN, equalSwap.renderedFramesInWindow);
        assertEquals(2L, equalSwap.droppedFramesTotal);
        assertEquals(5L, equalSwap.renderedFramesTotal);

        // New object, larger values: still unknown, not a cross-decoder spike.
        fake.counters = counters(30, 500);
        clock.advance(5000L);
        assertEquals(4, fake.videoCounterCalls);
        SessionSample largerSwap = sampler.snapshot().get(3);
        assertEquals(SessionSample.UNKNOWN, largerSwap.droppedFramesInWindow);
        assertEquals(SessionSample.UNKNOWN, largerSwap.renderedFramesInWindow);
        assertEquals(2L, largerSwap.droppedFramesTotal);
        assertEquals(5L, largerSwap.renderedFramesTotal);

        // Next window on the new generation is a normal delta again.
        fake.counters.droppedBufferCount = 32;
        fake.counters.renderedOutputBufferCount = 510;
        clock.advance(5000L);
        assertEquals(5, fake.videoCounterCalls);
        SessionSample resumed = sampler.snapshot().get(4);
        assertEquals(2L, resumed.droppedFramesInWindow);
        assertEquals(10L, resumed.renderedFramesInWindow);
        assertEquals(4L, resumed.droppedFramesTotal);
        assertEquals(15L, resumed.renderedFramesTotal);

        sampler.close();
    }

    @Test
    public void summaryRendersUnknownDifferentlyFromZero() {
        FakeClock clock = new FakeClock();
        FakeProbeFactory factory = new FakeProbeFactory();
        Media3SessionSampler sampler = new Media3SessionSampler(factory, clock, 8, 5000L);
        // Known zero counters at the first sample; native heap stays unknown.
        factory.dropped = 0L;
        factory.rendered = 0L;
        factory.underruns = 0L;
        sampler.attach(player(Player.STATE_READY, true, 0L, 4000L, mediaItem()));

        sampler.setEnabled(true);
        FakeProbe probe = factory.last;
        String unknown = sampler.exportSummary();
        assertTrue(unknown, unknown.contains("dropWin=?"));
        assertTrue(unknown, unknown.contains("underrunWin=?"));
        assertTrue(unknown, unknown.contains("native=?"));

        clock.advance(5000L);
        String zero = sampler.exportSummary();
        assertTrue(zero, zero.contains("dropWin=0"));
        assertTrue(zero, zero.contains("underrunWin=0"));
        assertTrue(zero, zero.contains("native=?"));
    }

    @Test
    public void summaryOmitsUrlsTokensTitlesAndAccounts() {
        FakeClock clock = new FakeClock();
        Media3SessionSampler sampler = new Media3SessionSampler(new Media3ProbeFactory(), clock, 8, 5000L);
        MediaItem secret = new MediaItem.Builder()
                .setUri("https://secret.invalid/watch?token=SECRET_TOKEN")
                .setMediaId("SECRET_ID")
                .setMediaMetadata(new MediaMetadata.Builder()
                        .setTitle("SECRET_TITLE")
                        .setArtist("SECRET_ACCOUNT")
                        .build())
                .build();
        Player player = player(Player.STATE_READY, true, 1234L, 9000L, secret);

        sampler.attach(player);
        sampler.setEnabled(true);
        String summary = sampler.exportSummary();

        assertFalse(summary, summary.contains("SECRET"));
        assertFalse(summary, summary.toLowerCase().contains("http"));
        assertFalse(summary, summary.toLowerCase().contains("token"));
        assertFalse(summary, summary.toLowerCase().contains("title"));
        assertFalse(summary, summary.toLowerCase().contains("account"));
        assertTrue(summary, summary.contains("pos=1.2s"));
    }

    @Test
    public void reloadMarkersAreRecordedBeforeAndAfterWithoutExtraSamples() {
        FakeClock clock = new FakeClock();
        Media3SessionSampler sampler = new Media3SessionSampler(new FakeProbeFactory(), clock, 8, 5000L);
        sampler.attach(player(Player.STATE_READY, true, 1000L, 5000L, mediaItem()));

        sampler.setEnabled(true);
        int before = sampler.getSampleCount();
        sampler.markReloadStart();
        clock.advance(5000L);
        sampler.markReloadEnd();
        int after = sampler.getSampleCount();

        String summary = sampler.exportSummary();
        int start = summary.indexOf("reload-start@");
        int end = summary.indexOf("reload-end@");
        assertTrue(summary, start >= 0);
        assertTrue(summary, end > start);
        assertEquals(before + 1, after);
        assertEquals(2, sampler.snapshotReloadMarkers().size());
    }

    @Test
    public void intervalOutsideFiveToTenSecondsIsRejected() {
        Media3SessionSampler sampler = new Media3SessionSampler(new FakeProbeFactory(), new FakeClock(), 8, 5000L);
        sampler.setIntervalMs(5000L);
        sampler.setIntervalMs(10000L);
        assertEquals(10000L, sampler.getIntervalMs());

        try {
            sampler.setIntervalMs(4999L);
            fail("interval below five seconds must be rejected");
        } catch (IllegalArgumentException expected) {
            // expected
        }
        try {
            sampler.setIntervalMs(10001L);
            fail("interval above ten seconds must be rejected");
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }

    @Test
    public void realMedia3PlayerProbeReadsPositionAndLeavesMissingCountersUnknown() {
        FakeClock clock = new FakeClock();
        Media3SessionSampler sampler = new Media3SessionSampler(new Media3ProbeFactory(), clock, 8, 5000L);
        Player player = player(Player.STATE_READY, true, 1234L, 5000L, mediaItem());

        sampler.attach(player);
        sampler.setEnabled(true);

        SessionSample sample = sampler.snapshot().get(0);
        assertEquals(Player.STATE_READY, sample.playbackState);
        assertEquals(1234L, sample.positionMs);
        assertEquals(5000L, sample.bufferedPositionMs);
        assertEquals(3766L, sample.bufferedAheadMs);
        // A plain Player has no Media3 decoder counters or analytics stream.
        assertEquals(SessionSample.UNKNOWN, sample.droppedFramesInWindow);
        assertEquals(SessionSample.UNKNOWN, sample.audioUnderrunsInWindow);
    }

    @Test
    public void snapshotReportIsFrozenAfterClearRebindAndClose() throws Exception {
        FakeClock clock = new FakeClock();
        FakeProbeFactory factory = new FakeProbeFactory();
        Media3SessionSampler sampler = new Media3SessionSampler(factory, clock, 8, 5000L);
        Player first = player(Player.STATE_READY, true, 1000L, 5000L, mediaItem());
        Player second = player(Player.STATE_BUFFERING, true, 1000L, 5000L, mediaItem());

        sampler.attach(first);
        sampler.setEnabled(true);
        clock.advance(5000L);
        sampler.markReloadStart();
        sampler.markReloadEnd();

        Callable<String> report = sampler.snapshotReport();
        String frozen = report.call();
        assertTrue(frozen, frozen.contains("#1"));
        assertTrue(frozen, frozen.contains("reload-start@"));

        // The callable must not retain the sampler or the player.
        for (Field field : report.getClass().getDeclaredFields()) {
            assertNotSame(Media3SessionSampler.class, field.getType());
            assertNotSame(Player.class, field.getType());
        }

        clock.advance(5000L);
        sampler.detach();
        sampler.attach(second);
        sampler.markReloadStart();
        sampler.clearHistory();

        assertEquals(frozen, report.call());
        assertTrue(sampler.exportSummary().contains("(no samples)"));

        sampler.close();
        assertEquals(frozen, report.call());
        assertFalse(frozen, frozen.contains("SECRET"));
    }

    private static MediaItem mediaItem() {
        return new MediaItem.Builder().setUri("https://media.invalid/segment.m4s").build();
    }

    @UnstableApi
    private static Player player(
            int playbackState,
            boolean playWhenReady,
            long positionMs,
            long bufferedMs,
            MediaItem item) {
        return new FakeSimplePlayer(playbackState, playWhenReady, positionMs, bufferedMs, item);
    }

    @UnstableApi
    private static final class FakeSimplePlayer extends SimpleBasePlayer {
        private final State state;

        FakeSimplePlayer(
                int playbackState,
                boolean playWhenReady,
                long positionMs,
                long bufferedMs,
                MediaItem item) {
            super(Looper.getMainLooper());
            this.state = new State.Builder()
                    .setPlaybackState(playbackState)
                    .setPlayWhenReady(playWhenReady, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
                    .setCurrentMediaItemIndex(0)
                    .setContentPositionMs(positionMs)
                    .setContentBufferedPositionMs(PositionSupplier.getConstant(bufferedMs))
                    .setPlaylist(Collections.singletonList(
                            new MediaItemData.Builder("uid0")
                                    .setMediaItem(item)
                                    .setDurationUs(3_600_000_000L)
                                    .setIsSeekable(true)
                                    .build()))
                    .build();
        }

        @Override
        protected State getState() {
            return state;
        }
    }

    private static DecoderCounters counters(int dropped, int rendered) {
        DecoderCounters counters = new DecoderCounters();
        counters.droppedBufferCount = dropped;
        counters.renderedOutputBufferCount = rendered;
        return counters;
    }

    /**
     * Real {@link ExoPlayer} implementation backed by a dynamic proxy. It lets
     * focused tests exercise the production probe (which only binds to
     * {@link ExoPlayer}) while returning genuine, distinct
     * {@link DecoderCounters} objects for the same player instance.
     */
    private static final class FakeExoPlayer implements InvocationHandler {
        final List<AnalyticsListener> listeners = new ArrayList<>();
        final ExoPlayer player;
        DecoderCounters counters;
        int videoCounterCalls;

        FakeExoPlayer() {
            player = (ExoPlayer) Proxy.newProxyInstance(
                    ExoPlayer.class.getClassLoader(),
                    new Class<?>[]{ExoPlayer.class},
                    this);
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) {
            String name = method.getName();
            if ("getVideoDecoderCounters".equals(name)) {
                videoCounterCalls++;
                return counters;
            }
            if ("getAudioDecoderCounters".equals(name)) {
                return null;
            }
            if ("addAnalyticsListener".equals(name)) {
                listeners.add((AnalyticsListener) args[0]);
                return null;
            }
            if ("removeAnalyticsListener".equals(name)) {
                listeners.remove(args[0]);
                return null;
            }
            if ("getPlaybackState".equals(name)) {
                return Player.STATE_READY;
            }
            if ("isPlaying".equals(name)) {
                return true;
            }
            if ("getCurrentPosition".equals(name)) {
                return 1000L;
            }
            if ("getBufferedPosition".equals(name)) {
                return 5000L;
            }
            if ("hashCode".equals(name)) {
                return System.identityHashCode(proxy);
            }
            if ("equals".equals(name)) {
                return proxy == args[0];
            }
            if ("toString".equals(name)) {
                return "FakeExoPlayer";
            }
            return defaultValue(method.getReturnType());
        }

        private static Object defaultValue(Class<?> type) {
            if (type == boolean.class) {
                return false;
            }
            if (type == byte.class) {
                return (byte) 0;
            }
            if (type == short.class) {
                return (short) 0;
            }
            if (type == int.class) {
                return 0;
            }
            if (type == long.class) {
                return 0L;
            }
            if (type == float.class) {
                return 0f;
            }
            if (type == double.class) {
                return 0d;
            }
            if (type == char.class) {
                return '\0';
            }
            return null;
        }
    }

    private static final class FakeClock implements SamplerClock {
        private long nowMs = 100000L;
        private Runnable pending;
        int postCount;

        @Override
        public long elapsedRealtimeMs() {
            return nowMs;
        }

        @Override
        public void postDelayed(Runnable runnable, long delayMs) {
            pending = runnable;
            postCount++;
        }

        @Override
        public void removeCallbacks(Runnable runnable) {
            if (pending == runnable) {
                pending = null;
            }
        }

        void advance(long ms) {
            nowMs += ms;
            Runnable runnable = pending;
            if (runnable != null) {
                pending = null;
                runnable.run();
            }
        }

        int pendingCount() {
            return pending == null ? 0 : 1;
        }
    }

    private static final class FakeProbeFactory implements ProbeFactory {
        int created;
        FakeProbe last;
        long dropped = SessionSample.UNKNOWN;
        long rendered = SessionSample.UNKNOWN;
        long underruns = SessionSample.UNKNOWN;
        long nativeHeap = SessionSample.UNKNOWN;

        @Override
        public SessionProbe create(Player player) {
            created++;
            last = new FakeProbe(dropped, rendered, underruns, nativeHeap);
            return last;
        }
    }

    private static final class FakeProbe implements SessionProbe {
        long generation = 1L;
        long dropped;
        long rendered;
        long underruns;
        long nativeHeap;
        int closed;

        FakeProbe(long dropped, long rendered, long underruns, long nativeHeap) {
            this.dropped = dropped;
            this.rendered = rendered;
            this.underruns = underruns;
            this.nativeHeap = nativeHeap;
        }

        @Override
        public int playbackState() {
            return Player.STATE_READY;
        }

        @Override
        public boolean isPlaying() {
            return true;
        }

        @Override
        public long positionMs() {
            return 1000L;
        }

        @Override
        public long bufferedPositionMs() {
            return 5000L;
        }

        @Override
        public SessionProbe.VideoCounters videoCounters() {
            if (dropped == SessionSample.UNKNOWN || rendered == SessionSample.UNKNOWN) {
                return null;
            }
            return new SessionProbe.VideoCounters(generation, dropped, rendered);
        }

        @Override
        public long audioUnderruns() {
            return underruns;
        }

        @Override
        public long javaHeapUsedBytes() {
            return 64L * 1024L * 1024L;
        }

        @Override
        public long javaHeapMaxBytes() {
            return 256L * 1024L * 1024L;
        }

        @Override
        public long nativeHeapBytes() {
            return nativeHeap;
        }

        @Override
        public void close() {
            closed++;
        }
    }
}
