package com.xx.blbl.playback;

import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.widget.TextClock;
import androidx.fragment.app.FragmentActivity;
import androidx.media3.common.C;
import androidx.media3.common.FlagSet;
import androidx.media3.common.Format;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.PlaybackParameters;
import androidx.media3.common.Player;
import androidx.media3.common.Timeline;
import androidx.media3.datasource.DataSpec;
import androidx.media3.datasource.HttpDataSource;
import androidx.media3.exoplayer.DecoderCounters;
import androidx.media3.exoplayer.ExoPlayer;
import com.xx.blbl.AppController;
import com.xx.blbl.model.player.DashInfoModel;
import com.xx.blbl.model.player.DashMediaModel;
import com.xx.blbl.model.player.PlayInfoModel;
import com.xx.blbl.model.player.VideoSegmentModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.ui.fragment.PlayerExoListener;
import com.xx.blbl.ui.fragment.VideoPlayerFragment;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.koin.core.context.GlobalContext;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.annotation.LooperMode;
import org.robolectric.shadows.ShadowChoreographer;
import org.robolectric.shadows.ShadowSystemClock;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Integration tests verifying that decoder auto-rebuild, manual reload, and episode switch
 * genuinely call {@link ExoPlayer#stop()} before {@code setMediaSource + prepare} so Media3
 * runs {@code Renderer.reset() -> MediaCodecRenderer.onReset() -> releaseCodec()}, and that
 * {@link DecoderHealthWatchdog} detects MT9655-style frame-rate collapse within ~12-20 seconds.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = AppController.class,
        shadows = {
            DecoderAutoRebuildTest.ShadowNetworkManager.class,
            DecoderAutoRebuildTest.ShadowPbpClient.class
        })
@LooperMode(LooperMode.Mode.PAUSED)
public class DecoderAutoRebuildTest {

    @Implements(value = com.xx.blbl.player.pbp.PbpClient.class, isInAndroidSdk = false)
    public static class ShadowPbpClient {
        @Implementation
        protected static okhttp3.Call fetch(long aid, long cid, String bvid, long durationMs,
                int maxBuckets, com.xx.blbl.player.pbp.PbpClient.Listener listener) {
            return null;
        }
    }

    @Implements(NetworkManager.class)
    public static class ShadowNetworkManager {
        static int wbiReloadCalls;
        static NetResultCallback<BaseResponse<PlayInfoModel>> lastWbiCallback;
        static int ordinaryReloadCalls;
        static NetResultCallback<BaseResponse<PlayInfoModel>> lastOrdinaryCallback;

        static void reset() {
            wbiReloadCalls = 0;
            lastWbiCallback = null;
            ordinaryReloadCalls = 0;
            lastOrdinaryCallback = null;
        }

        @Implementation
        protected void getVideoPlayInfoWbi(Long aid, String bvid, long cid, int qn,
                int fnval, int fourk, NetResultCallback callback) {
            wbiReloadCalls++;
            lastWbiCallback = callback;
        }

        @Implementation
        protected void getVideoPlayInfo(Long aid, String bvid, long cid, int qn,
                int fnval, int fourk, NetResultCallback callback) {
            ordinaryReloadCalls++;
            lastOrdinaryCallback = callback;
        }

        @Implementation
        protected void getVideoPlayPgcInfo(Long aid, String bvid, Long epId, Long cid, int qn,
                int fnval, int fourk, NetResultCallback callback) {}

        @Implementation
        protected void getVideoDetail(Long aid, String bvid, NetResultCallback cb) {}

        @Implementation
        protected void getPlayerInfoWbi(Long aid, String bvid, long cid, NetResultCallback cb) {}

        @Implementation
        protected void getWatchingNumber(Long aid, String bvid, long cid, NetResultCallback cb) {}

        @Implementation
        protected void getVideoCommentWbi(long cid, long aid, int segIdx, NetResultCallback cb) {}

        @Implementation
        protected void getDm(long cid, NetResultCallback cb) {}

        @Implementation
        protected void getSubtitle(String url, NetResultCallback cb) {}

        @Implementation
        protected void getVideoPv(Long aid, String bvid, NetResultCallback cb) {}

        @Implementation
        protected void getVideoEpisodes(Long sid, Long epid, NetResultCallback cb) {}

        @Implementation
        protected void getPlayerInfo(Long aid, String bvid, long cid, NetResultCallback cb) {}

        @Implementation
        protected void getPlayerExtraMetadata(long aid, long cid, NetResultCallback cb) {}

        @Implementation
        protected void getAiConclusionWbi(String bvid, long cid, long upMid, NetResultCallback cb) {}

        @Implementation
        protected void playHeartbeat(VideoModel model, long mid, long playedTime, int playType,
                long startTs, int subType, NetResultCallback cb) {}
    }

    private ActivityController<FragmentActivity> activityController;

    @Before
    public void setUp() {
        ShadowChoreographer.setPaused(true);
        ShadowNetworkManager.reset();
        activityController = Robolectric.buildActivity(FragmentActivity.class).setup();
    }

    @After
    public void tearDown() {
        try {
            if (activityController != null) {
                activityController.pause().stop().destroy();
            }
        } finally {
            GlobalContext.INSTANCE.stopKoin();
            ShadowChoreographer.reset();
        }
    }

    @Test
    public void seamlessDecoderAutoRebuildCallsStopBeforeSetMediaSourceAndResumesSeamlessly() throws Exception {
        PlayerHarness harness = createHarness(Player.STATE_IDLE, true, 0L);
        VideoPlayerFragment fragment = harness.fragment;

        // Initial install from IDLE (cold start) -> no redundant stop()
        VideoModel video = ugcVideo(1001L, 2001L);
        fragment.controller.currentVideo = video;
        fragment.controller.playbackType = 0;
        fragment.controller.installPlayInfo(dashPlayInfo("https://cdn-a.test/v1.m4s"));
        assertFalse("cold start from IDLE should not call stop()", harness.calls.contains("stop"));
        assertTrue("initial play should prepare", harness.calls.contains("prepare"));

        // Player enters steady READY playback at 30fps
        harness.playbackState.set(Player.STATE_READY);
        harness.isPlaying.set(true);
        harness.playWhenReady.set(true);
        harness.positionMs.set(10_000L);
        harness.counters.renderedOutputBufferCount = 300;
        harness.counters.droppedBufferCount = 0;
        harness.counters.skippedOutputBufferCount = 0;

        Method tick = VideoPlayerFragment.class.getDeclaredMethod("handleDecoderHealthTick", ExoPlayer.class);
        tick.setAccessible(true);

        // t=+10s: anchor
        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        tick.invoke(fragment, harness.player);

        // t=+15s (+5s @ 30fps): baseline learned = 30fps
        ShadowSystemClock.advanceBy(5_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(5_000L);
        harness.counters.renderedOutputBufferCount += 150;
        tick.invoke(fragment, harness.player);

        // Advance through healthy playback up to 15s steady interval
        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(10_000L);
        harness.counters.renderedOutputBufferCount += 300;
        tick.invoke(fragment, harness.player);
        assertEquals("healthy playback must not request reload", 0, ShadowNetworkManager.wbiReloadCalls);

        // Sudden MT9655 degradation: 8.5fps rendered + 21.5fps dropped (including skipped)
        long degradeStart = SystemClock.elapsedRealtime();
        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(10_000L);
        harness.counters.renderedOutputBufferCount += 85;
        harness.counters.droppedBufferCount += 190;
        harness.counters.skippedOutputBufferCount += 25;
        tick.invoke(fragment, harness.player);
        assertEquals("first degraded window confirms before rebuilding", 0, ShadowNetworkManager.wbiReloadCalls);

        // +5s confirmation window still at 8.5fps -> triggers seamless decoder rebuild!
        ShadowSystemClock.advanceBy(5_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(5_000L);
        harness.counters.renderedOutputBufferCount += 42;
        harness.counters.droppedBufferCount += 98;
        harness.counters.skippedOutputBufferCount += 10;
        tick.invoke(fragment, harness.player);

        long elapsedToTrigger = SystemClock.elapsedRealtime() - degradeStart;
        assertEquals("second degraded window must trigger WBI reload", 1, ShadowNetworkManager.wbiReloadCalls);
        assertTrue("degradation must trigger within 20s, took " + elapsedToTrigger,
                elapsedToTrigger <= 20_000L);
        assertNotNull(ShadowNetworkManager.lastWbiCallback);

        // Simulate live playhead advancing 500ms while WBI HTTP is in flight
        harness.positionMs.addAndGet(500L);
        long expectedLiveResumePos = harness.positionMs.get();
        harness.calls.clear();
        harness.directStartMs.set(-1L);
        harness.clockVisibleDuringStop.set(false);
        harness.seamlessActiveDuringStop.set(false);

        // Deliver refreshed PlayInfoModel
        ShadowNetworkManager.lastWbiCallback.onResponse(okResponse(dashPlayInfo("https://cdn-b.test/v2.m4s")));
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        int stopIdx = harness.calls.indexOf("stop");
        int setIdx = harness.calls.indexOf("setMediaSource");
        int prepIdx = harness.calls.indexOf("prepare");
        int playIdx = harness.calls.indexOf("play");
        assertTrue("seamless rebuild MUST call player.stop() to invoke MediaCodecRenderer.onReset() -> releaseCodec(), calls=" + harness.calls,
                stopIdx >= 0);
        assertTrue("stop() must run before setMediaSource(), calls=" + harness.calls, stopIdx < setIdx);
        assertTrue("setMediaSource() must run before prepare(), calls=" + harness.calls, setIdx < prepIdx);
        assertTrue("prepare() must run before play(), calls=" + harness.calls, prepIdx < playIdx);
        assertEquals("seamless rebuild must resume at live position", expectedLiveResumePos, harness.directStartMs.get());
        assertTrue("seamless rebuild must arm seamlessRebuildActive BEFORE stop() so shutter stays frozen",
                harness.seamlessActiveDuringStop.get());
        assertFalse("clockView must not flash visible during seamless stop()",
                harness.clockVisibleDuringStop.get());
    }

    @Test
    public void manualReloadCallsStopBeforeSetMediaSourceAndPreservesPausedState() throws Exception {
        PlayerHarness harness = createHarness(Player.STATE_IDLE, true, 0L);
        VideoPlayerFragment fragment = harness.fragment;

        fragment.controller.currentVideo = ugcVideo(1002L, 2002L);
        fragment.controller.playbackType = 0;
        fragment.controller.installPlayInfo(dashPlayInfo("https://cdn-a.test/v1.m4s"));

        // User pauses and manually clicks "按当前清晰度重新加载"
        harness.playbackState.set(Player.STATE_READY);
        harness.isPlaying.set(false);
        harness.playWhenReady.set(false);
        harness.positionMs.set(3_600_000L);
        harness.calls.clear();

        fragment.reloadCurrentPlayback();
        assertEquals(1, ShadowNetworkManager.wbiReloadCalls);
        ShadowNetworkManager.lastWbiCallback.onResponse(okResponse(dashPlayInfo("https://cdn-b.test/v2.m4s")));
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        int stopIdx = harness.calls.indexOf("stop");
        int setIdx = harness.calls.indexOf("setMediaSource");
        int prepIdx = harness.calls.indexOf("prepare");
        assertTrue("manual reload must call stop() to release aged MediaCodec, calls=" + harness.calls, stopIdx >= 0);
        assertTrue("stop() must precede setMediaSource()", stopIdx < setIdx);
        assertTrue("setMediaSource() must precede prepare()", setIdx < prepIdx);
        assertFalse("paused manual reload must stay paused", harness.playWhenReady.get());
        if (fragment.playerView != null) {
            assertFalse("paused manual reload must not force keepScreenOn=true",
                    fragment.playerView.getKeepScreenOn());
        }
    }

    @Test
    public void healthy60FpsAt2xWithSameVsyncSkippedBuffersNeverTriggersRebuild() throws Exception {
        PlayerHarness harness = createHarness(Player.STATE_IDLE, true, 0L);
        VideoPlayerFragment fragment = harness.fragment;
        harness.videoFormat = new Format.Builder()
                .setSampleMimeType("video/avc")
                .setWidth(1920)
                .setHeight(1080)
                .setFrameRate(60.0f)
                .build();
        harness.playbackParameters = new PlaybackParameters(2.0f);

        fragment.controller.currentVideo = ugcVideo(1004L, 2005L);
        fragment.controller.playbackType = 0;
        fragment.controller.installPlayInfo(dashPlayInfo("https://cdn-a.test/60fps.m4s"));

        harness.playbackState.set(Player.STATE_READY);
        harness.isPlaying.set(true);
        harness.playWhenReady.set(true);
        harness.positionMs.set(20_000L);
        harness.counters.renderedOutputBufferCount = 600;
        harness.counters.skippedOutputBufferCount = 600;
        harness.counters.droppedBufferCount = 0;

        Method tick = VideoPlayerFragment.class.getDeclaredMethod("handleDecoderHealthTick", ExoPlayer.class);
        tick.setAccessible(true);

        // Anchor
        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        tick.invoke(fragment, harness.player);

        // 5 consecutive windows of healthy 60fps rendered + 60fps same-VSYNC skipped @ 2x
        for (int i = 0; i < 5; i++) {
            ShadowSystemClock.advanceBy(15_000L, TimeUnit.MILLISECONDS);
            harness.positionMs.addAndGet(30_000L);
            harness.counters.renderedOutputBufferCount += 900;
            harness.counters.skippedOutputBufferCount += 900; // intentional same-VSYNC skip!
            tick.invoke(fragment, harness.player);
        }
        assertEquals("healthy 60fps@2x with same-VSYNC skips must never trigger reload",
                0, ShadowNetworkManager.wbiReloadCalls);
    }

    @Test
    public void durlToDashSeamlessRebuildUsesAbsoluteTitlePosition() throws Exception {
        PlayerHarness harness = createHarness(Player.STATE_IDLE, true, 0L);
        VideoPlayerFragment fragment = harness.fragment;

        fragment.controller.currentVideo = ugcVideo(1005L, 2006L);
        fragment.controller.playbackType = 0;
        fragment.controller.installPlayInfo(dashPlayInfo("https://cdn-a.test/init.m4s"));

        // Simulate multi-window DURL playback: segment 0 = 60s, currently 5s into segment 1 (= 65s absolute!)
        harness.timeline = twoWindowTimeline(60_000L, 60_000L);
        harness.mediaItemIndex.set(1);
        harness.playbackState.set(Player.STATE_READY);
        harness.isPlaying.set(true);
        harness.playWhenReady.set(true);
        harness.positionMs.set(5_000L);
        harness.counters.renderedOutputBufferCount = 300;
        harness.counters.droppedBufferCount = 0;

        Method tick = VideoPlayerFragment.class.getDeclaredMethod("handleDecoderHealthTick", ExoPlayer.class);
        tick.setAccessible(true);

        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        tick.invoke(fragment, harness.player);
        ShadowSystemClock.advanceBy(5_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(5_000L); // window 1 @ 10s (70s abs)
        harness.counters.renderedOutputBufferCount += 150;
        tick.invoke(fragment, harness.player);

        // Degrade for 2 windows -> trigger seamless rebuild while still in DURL window 1
        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(10_000L); // window 1 @ 20s (80s abs)
        harness.counters.renderedOutputBufferCount += 85;
        harness.counters.droppedBufferCount += 215;
        tick.invoke(fragment, harness.player);

        ShadowSystemClock.advanceBy(5_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(5_000L); // window 1 @ 25s (85s abs)
        harness.counters.renderedOutputBufferCount += 42;
        harness.counters.droppedBufferCount += 108;
        tick.invoke(fragment, harness.player);
        assertEquals(1, ShadowNetworkManager.wbiReloadCalls);

        // Live playhead advances 1s to window 1 @ 26s (= 86s absolute) before DASH response lands
        harness.positionMs.addAndGet(1_000L);
        harness.calls.clear();
        harness.directStartMs.set(-1L);

        ShadowNetworkManager.lastWbiCallback.onResponse(okResponse(dashPlayInfo("https://cdn-b.test/dash.m4s")));
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertEquals("DURL->DASH seamless direct start must use absolute title position (60s+26s=86s), not window-relative 26s",
                86_000L, harness.directStartMs.get());
    }

    @Test
    public void seamlessTimeoutRestoresClockAndKeepScreenOnWhenPausedDuringBuffering() throws Exception {
        PlayerHarness harness = createHarness(Player.STATE_IDLE, true, 0L);
        VideoPlayerFragment fragment = harness.fragment;
        assertNotNull("fragment.playerView must be inflated", fragment.playerView);

        fragment.controller.currentVideo = ugcVideo(1006L, 2007L);
        fragment.controller.playbackType = 0;
        fragment.controller.installPlayInfo(dashPlayInfo("https://cdn-a.test/v1.m4s"));

        // Enter seamless rebuild while playing; stop() suppresses clock & keeps screen on transiently
        harness.playbackState.set(Player.STATE_READY);
        harness.isPlaying.set(true);
        harness.playWhenReady.set(true);
        fragment.playerView.setSeamlessRebuildActive(true);
        harness.player.stop();
        assertEquals("clock stays hidden during seamless stop", View.GONE, fragment.clockView.getVisibility());
        assertTrue("keepScreenOn stays true during seamless stop", fragment.playerView.getKeepScreenOn());

        // User pauses while buffering so isPlaying remains false through timeout
        harness.playWhenReady.set(false);
        harness.isPlaying.set(false);
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(2_600L, TimeUnit.MILLISECONDS);

        assertFalse("seamless rebuild flag must expire after 2.5s timeout",
                fragment.playerView.isSeamlessRebuildActive());
        assertEquals("clock must be restored visible once seamless timeout expires while paused",
                View.VISIBLE, fragment.clockView.getVisibility());
        assertFalse("keepScreenOn must be cleared once seamless timeout expires while paused",
                fragment.playerView.getKeepScreenOn());
    }

    @Test
    public void episodeSwitchCallsStopBeforeInstallingNewEpisode() throws Exception {
        PlayerHarness harness = createHarness(Player.STATE_IDLE, true, 0L);
        VideoPlayerFragment fragment = harness.fragment;

        fragment.controller.currentVideo = ugcVideo(1003L, 2003L);
        fragment.controller.playbackType = 0;
        fragment.controller.installPlayInfo(dashPlayInfo("https://cdn-a.test/ep1.m4s"));

        // Episode 1 has been playing in STATE_READY
        harness.playbackState.set(Player.STATE_READY);
        harness.isPlaying.set(true);
        harness.playWhenReady.set(true);
        harness.calls.clear();

        // Switch to Episode 2 (reload == null)
        fragment.controller.currentVideo = ugcVideo(1003L, 2004L);
        fragment.controller.installPlayInfo(dashPlayInfo("https://cdn-a.test/ep2.m4s"));

        int stopIdx = harness.calls.indexOf("stop");
        int setIdx = harness.calls.indexOf("setMediaSource");
        int prepIdx = harness.calls.indexOf("prepare");
        assertTrue("episode switch must call stop() so new episode gets a fresh MediaCodec, calls=" + harness.calls,
                stopIdx >= 0);
        assertTrue("stop() must precede setMediaSource()", stopIdx < setIdx);
        assertTrue("setMediaSource() must precede prepare()", setIdx < prepIdx);
    }

    @Test
    public void durlToDashWithUnresolvedTimelineUsesInstalledSegmentDurations() throws Exception {
        PlayerHarness harness = createHarness(Player.STATE_IDLE, true, 0L);
        VideoPlayerFragment fragment = harness.fragment;

        fragment.controller.currentVideo = ugcVideo(1007L, 2008L);
        fragment.controller.playbackType = 0;
        // Install 2-segment DURL with declared lengths [60s, 60s]
        fragment.controller.installPlayInfo(durlPlayInfo(
                new long[]{60_000L, 60_000L},
                new String[]{"https://cdn-a.test/s0.mp4", "https://cdn-a.test/s1.mp4"}));

        // ExoPlayer's live timeline has window 0 UNRESOLVED (C.TIME_UNSET), while playing in window 1
        harness.timeline = twoWindowTimeline(C.TIME_UNSET, 60_000L);
        harness.mediaItemIndex.set(1);
        harness.playbackState.set(Player.STATE_READY);
        harness.isPlaying.set(true);
        harness.playWhenReady.set(true);
        harness.positionMs.set(5_000L);
        harness.counters.renderedOutputBufferCount = 300;
        harness.counters.droppedBufferCount = 0;

        Method tick = VideoPlayerFragment.class.getDeclaredMethod("handleDecoderHealthTick", ExoPlayer.class);
        tick.setAccessible(true);

        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        tick.invoke(fragment, harness.player);
        ShadowSystemClock.advanceBy(5_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(5_000L);
        harness.counters.renderedOutputBufferCount += 150;
        tick.invoke(fragment, harness.player);

        // Degrade for 2 windows while in window 1
        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(10_000L);
        harness.counters.renderedOutputBufferCount += 85;
        harness.counters.droppedBufferCount += 215;
        tick.invoke(fragment, harness.player);

        ShadowSystemClock.advanceBy(5_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(5_000L);
        harness.counters.renderedOutputBufferCount += 42;
        harness.counters.droppedBufferCount += 108;
        tick.invoke(fragment, harness.player);
        assertEquals(1, ShadowNetworkManager.wbiReloadCalls);

        // Live playhead reaches window 1 @ 26s (= 86s absolute) before DASH response lands
        harness.positionMs.addAndGet(1_000L);
        harness.calls.clear();
        harness.directStartMs.set(-1L);

        ShadowNetworkManager.lastWbiCallback.onResponse(okResponse(dashPlayInfo("https://cdn-b.test/dash.m4s")));
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertEquals("installed DURL segment lengths must resolve 60s+26s=86s even when timeline window 0 is TIME_UNSET",
                86_000L, harness.directStartMs.get());
    }

    @Test
    public void durlToDashWithCompletelyUnknownPrecedingDurationAbortsSwapInsteadOfRewinding() throws Exception {
        PlayerHarness harness = createHarness(Player.STATE_IDLE, true, 0L);
        VideoPlayerFragment fragment = harness.fragment;

        fragment.controller.currentVideo = ugcVideo(1008L, 2009L);
        fragment.controller.playbackType = 0;
        // Pathological DURL with missing declared lengths (0) AND unresolved timeline window 0 (C.TIME_UNSET)
        PlayInfoModel initialDurl = durlPlayInfo(
                new long[]{0L, 60_000L},
                new String[]{"https://cdn-a.test/s0.mp4", "https://cdn-a.test/s1.mp4"});
        fragment.controller.installPlayInfo(initialDurl);

        harness.timeline = twoWindowTimeline(C.TIME_UNSET, 60_000L);
        harness.mediaItemIndex.set(1);
        harness.playbackState.set(Player.STATE_READY);
        harness.isPlaying.set(true);
        harness.playWhenReady.set(true);
        harness.positionMs.set(5_000L);
        harness.counters.renderedOutputBufferCount = 300;

        Method tick = VideoPlayerFragment.class.getDeclaredMethod("handleDecoderHealthTick", ExoPlayer.class);
        tick.setAccessible(true);

        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        tick.invoke(fragment, harness.player);
        ShadowSystemClock.advanceBy(5_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(5_000L);
        harness.counters.renderedOutputBufferCount += 150;
        tick.invoke(fragment, harness.player);

        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(10_000L);
        harness.counters.renderedOutputBufferCount += 85;
        harness.counters.droppedBufferCount += 215;
        tick.invoke(fragment, harness.player);

        ShadowSystemClock.advanceBy(5_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(5_000L);
        harness.counters.renderedOutputBufferCount += 42;
        harness.counters.droppedBufferCount += 108;
        tick.invoke(fragment, harness.player);
        assertEquals(1, ShadowNetworkManager.wbiReloadCalls);

        harness.positionMs.addAndGet(1_000L); // window 1 @ 26s, unknown preceding duration
        harness.calls.clear();
        harness.directStartMs.set(-1L);

        ShadowNetworkManager.lastWbiCallback.onResponse(okResponse(dashPlayInfo("https://cdn-b.test/dash.m4s")));
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertFalse("unsafe DURL->DASH swap with unknown preceding duration must NOT stop player or rewind",
                harness.calls.contains("stop"));
        assertFalse("unsafe swap must NOT replace media source", harness.calls.contains("setMediaSource"));
        assertEquals("controller installedPlayInfo must remain untouched when unsafe swap aborts",
                initialDurl, fragment.controller.installedPlayInfo);
    }

    @Test
    public void seamlessAutoReloadPreservesInFlightUserSeekToZeroOnDashAndSeekOnSegments() throws Exception {
        // Part 1: user seeks to 0ms while DASH reload is in flight -> must start at 0ms, NOT old 120s snapshot
        PlayerHarness harness = createHarness(Player.STATE_IDLE, true, 0L);
        VideoPlayerFragment fragment = harness.fragment;

        fragment.controller.currentVideo = ugcVideo(1009L, 2010L);
        fragment.controller.playbackType = 0;
        fragment.controller.installPlayInfo(dashPlayInfo("https://cdn-a.test/v1.m4s"));

        harness.playbackState.set(Player.STATE_READY);
        harness.isPlaying.set(true);
        harness.playWhenReady.set(true);
        harness.positionMs.set(100_000L);
        harness.counters.renderedOutputBufferCount = 300;

        Method tick = VideoPlayerFragment.class.getDeclaredMethod("handleDecoderHealthTick", ExoPlayer.class);
        tick.setAccessible(true);

        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        tick.invoke(fragment, harness.player);
        ShadowSystemClock.advanceBy(5_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(5_000L);
        harness.counters.renderedOutputBufferCount += 150;
        tick.invoke(fragment, harness.player);

        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(10_000L);
        harness.counters.renderedOutputBufferCount += 85;
        harness.counters.droppedBufferCount += 215;
        tick.invoke(fragment, harness.player);

        ShadowSystemClock.advanceBy(5_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(5_000L); // 120_000ms snapshot captured here
        harness.counters.renderedOutputBufferCount += 42;
        harness.counters.droppedBufferCount += 108;
        tick.invoke(fragment, harness.player);
        assertEquals(1, ShadowNetworkManager.wbiReloadCalls);

        // User seeks to 0ms while reload HTTP is in flight!
        harness.positionMs.set(0L);
        harness.calls.clear();
        harness.directStartMs.set(-1L);
        harness.seekCalls.set(0);

        ShadowNetworkManager.lastWbiCallback.onResponse(okResponse(dashPlayInfo("https://cdn-b.test/v2.m4s")));
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertEquals("in-flight seek to 0ms must be passed as directStartMs=0L", 0L, harness.directStartMs.get());
        assertEquals("direct start at 0ms must skip snapshot seekTo so seek-to-0 is never undone",
                0, harness.seekCalls.get());

        // Part 2: SEGMENTS destination during seamless auto-reload must ALSO honor an in-flight user seek!
        ShadowNetworkManager.reset();
        PlayerHarness h2 = createHarness(Player.STATE_IDLE, true, 0L);
        VideoPlayerFragment f2 = h2.fragment;
        f2.controller.currentVideo = ugcVideo(1010L, 2011L);
        f2.controller.playbackType = 0;
        f2.controller.installPlayInfo(dashPlayInfo("https://cdn-a.test/v1.m4s"));

        h2.playbackState.set(Player.STATE_READY);
        h2.isPlaying.set(true);
        h2.playWhenReady.set(true);
        h2.positionMs.set(100_000L);
        h2.counters.renderedOutputBufferCount = 300;

        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        tick.invoke(f2, h2.player);
        ShadowSystemClock.advanceBy(5_000L, TimeUnit.MILLISECONDS);
        h2.positionMs.addAndGet(5_000L);
        h2.counters.renderedOutputBufferCount += 150;
        tick.invoke(f2, h2.player);

        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        h2.positionMs.addAndGet(10_000L);
        h2.counters.renderedOutputBufferCount += 85;
        h2.counters.droppedBufferCount += 215;
        tick.invoke(f2, h2.player);

        ShadowSystemClock.advanceBy(5_000L, TimeUnit.MILLISECONDS);
        h2.positionMs.addAndGet(5_000L); // 120_000ms snapshot captured
        h2.counters.renderedOutputBufferCount += 42;
        h2.counters.droppedBufferCount += 108;
        tick.invoke(f2, h2.player);
        assertEquals(1, ShadowNetworkManager.wbiReloadCalls);

        // User seeks to 75_000ms while reload is in flight; WBI returns no DASH -> ordinary returns 2-segment DURL [60s, 60s]
        h2.positionMs.set(75_000L);
        h2.calls.clear();
        h2.seekCalls.set(0);
        h2.lastSeekWindow.set(-1);
        h2.lastSeekPositionMs.set(-1L);

        PlayInfoModel durlResponse = durlPlayInfo(
                new long[]{60_000L, 60_000L},
                new String[]{"https://cdn-b.test/s0.mp4", "https://cdn-b.test/s1.mp4"});
        ShadowNetworkManager.lastWbiCallback.onResponse(okResponse(durlResponse));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertNotNull("DURL-only WBI response should fall back to ordinary reload",
                ShadowNetworkManager.lastOrdinaryCallback);
        ShadowNetworkManager.lastOrdinaryCallback.onResponse(okResponse(durlResponse));
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertEquals("SEGMENTS auto-reload must map live seek 75s onto window 1", 1, h2.lastSeekWindow.get());
        assertEquals("SEGMENTS auto-reload must seek to 15s inside window 1 (not old 120s snapshot)",
                15_000L, h2.lastSeekPositionMs.get());
    }

    @Test
    public void coldStartZeroDropLateFramesTriggersSeamlessRebuild() throws Exception {
        PlayerHarness harness = createHarness(Player.STATE_IDLE, true, 0L);
        VideoPlayerFragment fragment = harness.fragment;

        fragment.controller.currentVideo = ugcVideo(1011L, 2012L);
        fragment.controller.playbackType = 0;
        fragment.controller.installPlayInfo(dashPlayInfo("https://cdn-a.test/v1.m4s"));

        // Cold start directly on a degraded decoder: declared 30fps, 8.5fps rendered, 0 dropped, -200ms late!
        harness.playbackState.set(Player.STATE_READY);
        harness.isPlaying.set(true);
        harness.playWhenReady.set(true);
        harness.positionMs.set(10_000L);
        harness.counters.renderedOutputBufferCount = 85;
        harness.counters.droppedBufferCount = 0;
        harness.counters.videoFrameProcessingOffsetCount = 85;
        harness.counters.totalVideoFrameProcessingOffsetUs = 85L * (-200_000L);

        Method tick = VideoPlayerFragment.class.getDeclaredMethod("handleDecoderHealthTick", ExoPlayer.class);
        tick.setAccessible(true);

        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        tick.invoke(fragment, harness.player);

        ShadowSystemClock.advanceBy(5_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(5_000L);
        harness.counters.renderedOutputBufferCount += 42;
        harness.counters.videoFrameProcessingOffsetCount += 42;
        harness.counters.totalVideoFrameProcessingOffsetUs += 42L * (-200_000L);
        tick.invoke(fragment, harness.player);
        assertEquals("first late window confirms", 0, ShadowNetworkManager.wbiReloadCalls);

        ShadowSystemClock.advanceBy(5_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(5_000L);
        harness.counters.renderedOutputBufferCount += 43;
        harness.counters.videoFrameProcessingOffsetCount += 43;
        harness.counters.totalVideoFrameProcessingOffsetUs += 43L * (-200_000L);
        tick.invoke(fragment, harness.player);
        assertEquals("cold-start zero-drop late frames must trigger seamless rebuild on window 2",
                1, ShadowNetworkManager.wbiReloadCalls);
    }

    @Test
    public void unknownPrecedingDurationAbortsDurlToDurlAndErrorRecoverySwaps() throws Exception {
        // Part 1: live seamless rebuild on window 1 with unknown preceding duration must abort
        // even when replacement is a 2-segment DURL (whose segment boundaries may have shifted).
        PlayerHarness harness = createHarness(Player.STATE_IDLE, true, 0L);
        VideoPlayerFragment fragment = harness.fragment;

        fragment.controller.currentVideo = ugcVideo(1012L, 2013L);
        fragment.controller.playbackType = 0;
        PlayInfoModel initialDurl = durlPlayInfo(
                new long[]{0L, 60_000L},
                new String[]{"https://cdn-a.test/s0.mp4", "https://cdn-a.test/s1.mp4"});
        fragment.controller.installPlayInfo(initialDurl);

        harness.timeline = twoWindowTimeline(C.TIME_UNSET, 60_000L);
        harness.mediaItemIndex.set(1);
        harness.playbackState.set(Player.STATE_READY);
        harness.isPlaying.set(true);
        harness.playWhenReady.set(true);
        harness.positionMs.set(5_000L);
        harness.counters.renderedOutputBufferCount = 300;

        Method tick = VideoPlayerFragment.class.getDeclaredMethod("handleDecoderHealthTick", ExoPlayer.class);
        tick.setAccessible(true);

        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        tick.invoke(fragment, harness.player);
        ShadowSystemClock.advanceBy(5_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(5_000L);
        harness.counters.renderedOutputBufferCount += 150;
        tick.invoke(fragment, harness.player);

        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(10_000L);
        harness.counters.renderedOutputBufferCount += 85;
        harness.counters.droppedBufferCount += 215;
        tick.invoke(fragment, harness.player);

        ShadowSystemClock.advanceBy(5_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(5_000L);
        harness.counters.renderedOutputBufferCount += 42;
        harness.counters.droppedBufferCount += 108;
        tick.invoke(fragment, harness.player);
        assertEquals(1, ShadowNetworkManager.wbiReloadCalls);

        harness.positionMs.addAndGet(1_000L); // window 1 @ 26s, unknown preceding duration
        harness.calls.clear();

        PlayInfoModel shiftedDurl = durlPlayInfo(
                new long[]{45_000L, 75_000L},
                new String[]{"https://cdn-b.test/s0.mp4", "https://cdn-b.test/s1.mp4"});
        ShadowNetworkManager.lastWbiCallback.onResponse(okResponse(shiftedDurl));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertNotNull(ShadowNetworkManager.lastOrdinaryCallback);
        ShadowNetworkManager.lastOrdinaryCallback.onResponse(okResponse(shiftedDurl));
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertFalse("unknown preceding duration must abort even DURL->DURL swap",
                harness.calls.contains("stop"));
        assertFalse("unknown preceding duration must not replace source with shifted DURL",
                harness.calls.contains("setMediaSource"));
        assertEquals(initialDurl, fragment.controller.installedPlayInfo);

        // Part 2: VOD error recovery on window 1 with unknown preceding duration must ALSO abort
        // instead of installing DASH at 26s and losing segment 0.
        ShadowNetworkManager.reset();
        PlayerHarness h2 = createHarness(Player.STATE_IDLE, true, 0L);
        VideoPlayerFragment f2 = h2.fragment;
        f2.controller.currentVideo = ugcVideo(1013L, 2014L);
        f2.controller.playbackType = 0;
        PlayInfoModel durl2 = durlPlayInfo(
                new long[]{0L, 60_000L},
                new String[]{"https://cdn-a.test/s0.mp4", "https://cdn-a.test/s1.mp4"});
        f2.controller.installPlayInfo(durl2);

        h2.timeline = twoWindowTimeline(C.TIME_UNSET, 60_000L);
        h2.mediaItemIndex.set(1);
        h2.positionMs.set(26_000L);
        h2.playbackState.set(Player.STATE_IDLE);
        h2.isPlaying.set(false);
        h2.playWhenReady.set(true);

        HttpDataSource.InvalidResponseCodeException http403 =
                new HttpDataSource.InvalidResponseCodeException(
                        403, "Forbidden", null, Collections.emptyMap(),
                        new DataSpec(android.net.Uri.parse("https://cdn-a.test/s1.mp4")), new byte[0]);
        PlaybackException error = new PlaybackException(
                "403", http403, PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS);
        assertTrue(f2.tryRecoverVodPlaybackError(error));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals(1, ShadowNetworkManager.wbiReloadCalls);

        h2.calls.clear();
        ShadowNetworkManager.lastWbiCallback.onResponse(okResponse(dashPlayInfo("https://cdn-b.test/dash.m4s")));
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertFalse("error recovery with unknown preceding duration must not install DASH and rewind to 26s",
                h2.calls.contains("setMediaSource"));
        assertEquals(durl2, f2.controller.installedPlayInfo);
    }

    @Test
    public void autoReloadPreservesInFlightPlaybackSpeedChange() throws Exception {
        PlayerHarness harness = createHarness(Player.STATE_IDLE, true, 0L);
        VideoPlayerFragment fragment = harness.fragment;

        fragment.controller.currentVideo = ugcVideo(1014L, 2015L);
        fragment.controller.playbackType = 0;
        fragment.controller.installPlayInfo(dashPlayInfo("https://cdn-a.test/v1.m4s"));

        harness.playbackState.set(Player.STATE_READY);
        harness.isPlaying.set(true);
        harness.playWhenReady.set(true);
        harness.positionMs.set(100_000L);
        harness.playbackParameters = new PlaybackParameters(1.0f);
        harness.counters.renderedOutputBufferCount = 300;

        Method tick = VideoPlayerFragment.class.getDeclaredMethod("handleDecoderHealthTick", ExoPlayer.class);
        tick.setAccessible(true);

        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        tick.invoke(fragment, harness.player);
        ShadowSystemClock.advanceBy(5_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(5_000L);
        harness.counters.renderedOutputBufferCount += 150;
        tick.invoke(fragment, harness.player);

        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(10_000L);
        harness.counters.renderedOutputBufferCount += 85;
        harness.counters.droppedBufferCount += 215;
        tick.invoke(fragment, harness.player);

        ShadowSystemClock.advanceBy(5_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(5_000L);
        harness.counters.renderedOutputBufferCount += 42;
        harness.counters.droppedBufferCount += 108;
        tick.invoke(fragment, harness.player);
        assertEquals(1, ShadowNetworkManager.wbiReloadCalls);

        // User changes playback speed from 1.0x to 0.5x while reload HTTP request is in flight!
        harness.playbackParameters = new PlaybackParameters(0.5f);
        ShadowNetworkManager.lastWbiCallback.onResponse(okResponse(dashPlayInfo("https://cdn-b.test/v2.m4s")));
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertEquals("in-flight speed change to 0.5x must be preserved across automatic reload",
                0.5f, harness.playbackParameters.speed, 0.001f);
        assertEquals("controller playbackSpeed must stay synced with restored speed",
                0.5f, fragment.controller.playbackSpeed, 0.001f);
        Field settingViewField = com.xx.blbl.ui.view.exoplayer.MyPlayerView.class.getDeclaredField("settingView");
        settingViewField.setAccessible(true);
        Object settingView = settingViewField.get(fragment.playerView);
        if (settingView != null) {
            Field speedField = settingView.getClass().getDeclaredField("currentSpeed");
            speedField.setAccessible(true);
            assertEquals("visible settings speed row must match restored 0.5x playback speed",
                    0.5f, speedField.getFloat(settingView), 0.001f);
        }
    }

    @Test
    public void completeVideoFreezeWithAdvancingPlayheadTriggersSeamlessRebuild() throws Exception {
        PlayerHarness harness = createHarness(Player.STATE_IDLE, true, 0L);
        VideoPlayerFragment fragment = harness.fragment;

        fragment.controller.currentVideo = ugcVideo(1015L, 2016L);
        fragment.controller.playbackType = 0;
        fragment.controller.installPlayInfo(dashPlayInfo("https://cdn-a.test/v1.m4s"));

        harness.playbackState.set(Player.STATE_READY);
        harness.isPlaying.set(true);
        harness.playWhenReady.set(true);
        harness.positionMs.set(10_000L);
        harness.counters.renderedOutputBufferCount = 300;
        harness.counters.videoFrameProcessingOffsetCount = 300;
        harness.counters.totalVideoFrameProcessingOffsetUs = 300L * 10_000L;
        harness.freezeProbe.onPositionReset(0L);

        Method tick = VideoPlayerFragment.class.getDeclaredMethod("handleDecoderHealthTick", ExoPlayer.class);
        tick.setAccessible(true);

        // Learn 30fps healthy baseline (pos=15s)
        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        tick.invoke(fragment, harness.player);
        ShadowSystemClock.advanceBy(5_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(5_000L);
        harness.counters.renderedOutputBufferCount += 150;
        harness.counters.videoFrameProcessingOffsetCount += 150;
        harness.counters.totalVideoFrameProcessingOffsetUs += 150L * 10_000L;
        harness.freezeProbe.onQueueInputBuffer(15_000_000L, false);
        harness.freezeProbe.onProcessedOutputBuffer(15_000_000L);
        harness.freezeProbe.onRenderPosition(15_000_000L);
        tick.invoke(fragment, harness.player);

        // Held VFR slide where Media3 queues next slide 35s ahead (PTS=50s) while pos advances 15s -> 35s:
        // must NEVER trigger rebuild because the queued sample's presentation time has not passed!
        harness.freezeProbe.onQueueInputBuffer(50_000_000L, false);
        for (int i = 0; i < 2; i++) {
            ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
            harness.positionMs.addAndGet(10_000L);
            harness.freezeProbe.onRenderPosition(harness.positionMs.get() * 1000L);
            tick.invoke(fragment, harness.player);
        }
        assertEquals("held VFR slide with future queued sample must never trigger rebuild",
                0, ShadowNetworkManager.wbiReloadCalls);

        // Next healthy 15s probe (t=50s): codec renders slide at 50s AND fills its input queue with
        // 50.033s..50.066s in the SAME window, then permanently freezes (no new inputs, no outputs)!
        ShadowSystemClock.advanceBy(15_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(15_000L);
        harness.counters.renderedOutputBufferCount += 1;
        harness.counters.videoFrameProcessingOffsetCount += 1;
        harness.counters.totalVideoFrameProcessingOffsetUs += 10_000L;
        harness.freezeProbe.onProcessedOutputBuffer(50_000_000L);
        harness.freezeProbe.onQueueInputBuffer(50_033_000L, false);
        harness.freezeProbe.onQueueInputBuffer(50_066_000L, false);
        harness.freezeProbe.onRenderPosition(harness.positionMs.get() * 1000L);
        tick.invoke(fragment, harness.player);
        assertEquals("last rendered window does not yet trigger rebuild", 0, ShadowNetworkManager.wbiReloadCalls);

        // Subsequent frozen windows: 0 new inputs, 0 outputs, but 50.033s is now overdue!
        ShadowSystemClock.advanceBy(15_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(15_000L);
        harness.freezeProbe.onRenderPosition(harness.positionMs.get() * 1000L);
        tick.invoke(fragment, harness.player);
        assertEquals("first frozen window with overdue queued PTS enters confirmation",
                0, ShadowNetworkManager.wbiReloadCalls);

        ShadowSystemClock.advanceBy(5_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(5_000L);
        harness.freezeProbe.onRenderPosition(harness.positionMs.get() * 1000L);
        tick.invoke(fragment, harness.player);
        assertEquals("full-queue freeze with overdue PTS across 2 windows must trigger seamless rebuild",
                1, ShadowNetworkManager.wbiReloadCalls);
    }

    @Test
    public void singleSegmentDurlWithMissingLengthRecoversAtCapturedPosition() throws Exception {
        PlayerHarness harness = createHarness(Player.STATE_IDLE, true, 0L);
        VideoPlayerFragment fragment = harness.fragment;

        fragment.controller.currentVideo = ugcVideo(1018L, 2019L);
        fragment.controller.playbackType = 0;
        PlayInfoModel initialSingleDurl = durlPlayInfo(
                new long[]{0L},
                new String[]{"https://cdn-a.test/only.mp4"});
        fragment.controller.installPlayInfo(initialSingleDurl);

        harness.positionMs.set(90_000L);
        harness.mediaItemIndex.set(0);
        harness.playbackState.set(Player.STATE_IDLE);
        harness.isPlaying.set(false);
        harness.playWhenReady.set(true);

        HttpDataSource.InvalidResponseCodeException http403 =
                new HttpDataSource.InvalidResponseCodeException(
                        403, "Forbidden", null, Collections.emptyMap(),
                        new DataSpec(android.net.Uri.parse("https://cdn-a.test/only.mp4")), new byte[0]);
        PlaybackException error = new PlaybackException(
                "403", http403, PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS);
        assertTrue(fragment.tryRecoverVodPlaybackError(error));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals(1, ShadowNetworkManager.wbiReloadCalls);

        PlayInfoModel refreshedSingleDurl = durlPlayInfo(
                new long[]{0L},
                new String[]{"https://cdn-b.test/only.mp4"});
        harness.calls.clear();
        harness.lastSeekWindow.set(-1);
        harness.lastSeekPositionMs.set(-1L);
        ShadowNetworkManager.lastWbiCallback.onResponse(okResponse(refreshedSingleDurl));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertNotNull("single-segment DURL WBI answer falls back to ordinary reload",
                ShadowNetworkManager.lastOrdinaryCallback);
        ShadowNetworkManager.lastOrdinaryCallback.onResponse(okResponse(refreshedSingleDurl));
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertTrue("playable single-segment DURL with missing length (0) must install on recovery",
                harness.calls.contains("setMediaSource"));
        assertEquals("single-segment recovery resumes on window 0", 0, harness.lastSeekWindow.get());
        assertEquals("single-segment recovery resumes at captured 90s position",
                90_000L, harness.lastSeekPositionMs.get());
    }

    @Test
    public void resolvedZeroDurationWindowTreatedAsUnknownAndAbortsAutoSwap() throws Exception {
        PlayerHarness harness = createHarness(Player.STATE_IDLE, true, 0L);
        VideoPlayerFragment fragment = harness.fragment;

        fragment.controller.currentVideo = ugcVideo(1016L, 2017L);
        fragment.controller.playbackType = 0;
        PlayInfoModel initialDurl = durlPlayInfo(
                new long[]{0L, 60_000L},
                new String[]{"https://cdn-a.test/s0.mp4", "https://cdn-a.test/s1.mp4"});
        fragment.controller.installPlayInfo(initialDurl);

        // Media3 reports a RESOLVED 0ms duration for window 0 (NOT TIME_UNSET!)
        harness.timeline = twoWindowTimeline(0L, 60_000L);
        harness.mediaItemIndex.set(1);
        harness.positionMs.set(26_000L);
        harness.playbackState.set(Player.STATE_IDLE);
        harness.isPlaying.set(false);
        harness.playWhenReady.set(true);

        HttpDataSource.InvalidResponseCodeException http403 =
                new HttpDataSource.InvalidResponseCodeException(
                        403, "Forbidden", null, Collections.emptyMap(),
                        new DataSpec(android.net.Uri.parse("https://cdn-a.test/s1.mp4")), new byte[0]);
        PlaybackException error = new PlaybackException(
                "403", http403, PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS);
        assertTrue(fragment.tryRecoverVodPlaybackError(error));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals(1, ShadowNetworkManager.wbiReloadCalls);

        harness.calls.clear();
        ShadowNetworkManager.lastWbiCallback.onResponse(okResponse(dashPlayInfo("https://cdn-b.test/dash.m4s")));
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertFalse("resolved 0ms preceding window must be treated as unknown and abort DASH swap",
                harness.calls.contains("setMediaSource"));
        assertEquals(initialDurl, fragment.controller.installedPlayInfo);
    }

    @Test
    public void errorRecoveryHonorsExplicitInFlightSeekToZero() throws Exception {
        PlayerHarness harness = createHarness(Player.STATE_IDLE, true, 0L);
        VideoPlayerFragment fragment = harness.fragment;

        fragment.controller.currentVideo = ugcVideo(1017L, 2018L);
        fragment.controller.playbackType = 0;
        fragment.controller.installPlayInfo(dashPlayInfo("https://cdn-a.test/v1.m4s"));

        // Playback fails at 90_000ms -> error recovery captures 90_000ms snapshot
        harness.positionMs.set(90_000L);
        harness.playbackState.set(Player.STATE_IDLE);
        harness.isPlaying.set(false);
        harness.playWhenReady.set(true);

        HttpDataSource.InvalidResponseCodeException http403 =
                new HttpDataSource.InvalidResponseCodeException(
                        403, "Forbidden", null, Collections.emptyMap(),
                        new DataSpec(android.net.Uri.parse("https://cdn-a.test/v1.m4s")), new byte[0]);
        PlaybackException error = new PlaybackException(
                "403", http403, PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS);
        assertTrue(fragment.tryRecoverVodPlaybackError(error));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals(1, ShadowNetworkManager.wbiReloadCalls);

        // User explicitly seeks to 0ms while recovery HTTP request is in flight!
        harness.player.seekTo(0L);
        fragment.onPlayerSeekDiscontinuity();
        harness.calls.clear();
        harness.directStartMs.set(-1L);
        harness.seekCalls.set(0);

        ShadowNetworkManager.lastWbiCallback.onResponse(okResponse(dashPlayInfo("https://cdn-b.test/v2.m4s")));
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertEquals("explicit in-flight seek to 0ms must override old 90s error-recovery snapshot",
                0L, harness.directStartMs.get());
        assertEquals("direct start at 0ms must skip snapshot seekTo", 0, harness.seekCalls.get());
    }

    @Test
    public void shorterDurlOrDashReplacementEndsBeforeResumePointAbortsSwap() throws Exception {
        PlayerHarness harness = createHarness(Player.STATE_IDLE, true, 0L);
        VideoPlayerFragment fragment = harness.fragment;

        fragment.controller.currentVideo = ugcVideo(1018L, 2019L);
        fragment.controller.playbackType = 0;
        PlayInfoModel initialDash = dashPlayInfo("https://cdn-a.test/v1.m4s");
        fragment.controller.installPlayInfo(initialDash);

        harness.playbackState.set(Player.STATE_READY);
        harness.isPlaying.set(true);
        harness.playWhenReady.set(true);
        harness.positionMs.set(90_000L);
        harness.counters.renderedOutputBufferCount = 300;

        Method tick = VideoPlayerFragment.class.getDeclaredMethod("handleDecoderHealthTick", ExoPlayer.class);
        tick.setAccessible(true);

        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        tick.invoke(fragment, harness.player);
        ShadowSystemClock.advanceBy(5_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(5_000L);
        harness.counters.renderedOutputBufferCount += 150;
        tick.invoke(fragment, harness.player);

        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(10_000L);
        harness.counters.renderedOutputBufferCount += 85;
        harness.counters.droppedBufferCount += 215;
        tick.invoke(fragment, harness.player);

        ShadowSystemClock.advanceBy(5_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(5_000L);
        harness.counters.renderedOutputBufferCount += 42;
        harness.counters.droppedBufferCount += 108;
        tick.invoke(fragment, harness.player);
        assertEquals(1, ShadowNetworkManager.wbiReloadCalls);

        // Return a valid DURL containing two 20s segments (total 40s < 110s resume point!)
        // WBI falls back to ordinary for DURL-only answers -> deliver through lastOrdinaryCallback!
        harness.calls.clear();
        PlayInfoModel shortDurl = durlPlayInfo(
                new long[]{20_000L, 20_000L},
                new String[]{"https://cdn-b.test/s0.mp4", "https://cdn-b.test/s1.mp4"});
        ShadowNetworkManager.lastWbiCallback.onResponse(okResponse(shortDurl));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals("WBI DURL-only response must trigger ordinary fallback",
                1, ShadowNetworkManager.ordinaryReloadCalls);
        assertNotNull("session must still be pending until ordinary callback delivers",
                fragment.controller.reloadSlot.current());
        ShadowNetworkManager.lastOrdinaryCallback.onResponse(okResponse(shortDurl));
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertNull("shorter DURL replacement must settle (fail) the reload session",
                fragment.controller.reloadSlot.current());
        assertFalse("shorter DURL replacement ending before resume point must NOT stop player",
                harness.calls.contains("stop"));
        assertFalse("shorter DURL replacement ending before resume point must NOT swap source",
                harness.calls.contains("setMediaSource"));
        assertEquals("current DASH source must stay intact",
                initialDash, fragment.controller.installedPlayInfo);

        // P1 regression: single-segment DURL with segment length=0 AND timelength=40000 (deserialized via Gson)
        // must preserve timelength and abort swap at 110s resume point instead of seeking past EOF!
        harness.calls.clear();
        fragment.reloadCurrentPlayback();
        assertEquals(2, ShadowNetworkManager.wbiReloadCalls);
        PlayInfoModel singleZeroShortTimelength = new com.google.gson.Gson().fromJson(
                "{\"quality\":64,\"timelength\":40000,\"accept_quality\":[64],\"accept_description\":[\"720P\"],"
                        + "\"durl\":[{\"length\":0,\"url\":\"https://cdn-b.test/preview40s.mp4\"}]}",
                PlayInfoModel.class);
        assertEquals(40_000L, singleZeroShortTimelength.getTimelength());
        ShadowNetworkManager.lastWbiCallback.onResponse(okResponse(singleZeroShortTimelength));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals(2, ShadowNetworkManager.ordinaryReloadCalls);
        ShadowNetworkManager.lastOrdinaryCallback.onResponse(okResponse(singleZeroShortTimelength));
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertNull("40s timelength + length=0 single-segment DURL must settle (fail) the reload session",
                fragment.controller.reloadSlot.current());
        assertFalse("40s timelength single-segment DURL at 110s resume point must NOT stop player",
                harness.calls.contains("stop"));
        assertFalse("40s timelength single-segment DURL at 110s resume point must NOT swap source",
                harness.calls.contains("setMediaSource"));
        assertEquals("current DASH source must stay intact after timelength=40000 rejection",
                initialDash, fragment.controller.installedPlayInfo);

        // Also test a shorter DASH response (duration=40s < 110s resume point) on manual reload!
        harness.calls.clear();
        fragment.reloadCurrentPlayback();
        assertEquals(3, ShadowNetworkManager.wbiReloadCalls);
        PlayInfoModel shortDash = dashPlayInfo("https://cdn-c.test/preview.m4s");
        shortDash.getDash().setDuration(40L);
        ShadowNetworkManager.lastWbiCallback.onResponse(okResponse(shortDash));
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertNull("truncated 40s DASH preview must settle (fail) the reload session",
                fragment.controller.reloadSlot.current());
        assertFalse("truncated 40s DASH preview at 110s resume point must NOT stop player",
                harness.calls.contains("stop"));
        assertFalse("truncated 40s DASH preview at 110s resume point must NOT swap source",
                harness.calls.contains("setMediaSource"));
        assertEquals("current DASH source must stay intact after truncated DASH rejection",
                initialDash, fragment.controller.installedPlayInfo);
    }

    @Test
    public void manualReloadFromWindow1WithUnknownPrecedingDurationToSingleSegmentLengthZeroDurlAborts() throws Exception {
        PlayerHarness harness = createHarness(Player.STATE_IDLE, true, 0L);
        VideoPlayerFragment fragment = harness.fragment;

        fragment.controller.currentVideo = ugcVideo(1019L, 2020L);
        fragment.controller.playbackType = 0;
        PlayInfoModel initialDurl = durlPlayInfo(
                new long[]{0L, 60_000L},
                new String[]{"https://cdn-a.test/s0.mp4", "https://cdn-a.test/s1.mp4"});
        fragment.controller.installPlayInfo(initialDurl);

        harness.timeline = twoWindowTimeline(C.TIME_UNSET, 60_000L);
        harness.mediaItemIndex.set(1);
        harness.positionMs.set(26_000L);
        harness.playbackState.set(Player.STATE_READY);
        harness.isPlaying.set(true);
        harness.playWhenReady.set(true);

        fragment.reloadCurrentPlayback();
        assertEquals(1, ShadowNetworkManager.wbiReloadCalls);

        // Return a single-segment DURL with length == 0 via WBI -> ordinary fallback:
        // manual reload MUST reject rather than clamping window 1 -> 0 and rewinding!
        harness.calls.clear();
        PlayInfoModel singleZeroDurl = durlPlayInfo(
                new long[]{0L},
                new String[]{"https://cdn-b.test/single.mp4"});
        ShadowNetworkManager.lastWbiCallback.onResponse(okResponse(singleZeroDurl));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals("WBI DURL-only must fall back to ordinary",
                1, ShadowNetworkManager.ordinaryReloadCalls);
        assertNotNull(fragment.controller.reloadSlot.current());
        ShadowNetworkManager.lastOrdinaryCallback.onResponse(okResponse(singleZeroDurl));
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertNull("1-segment length-0 DURL reload across unknown boundary must settle (fail)",
                fragment.controller.reloadSlot.current());
        assertFalse("manual reload across unknown boundary into 1-segment DURL must NOT stop player",
                harness.calls.contains("stop"));
        assertFalse("manual reload across unknown boundary into 1-segment DURL must NOT swap source",
                harness.calls.contains("setMediaSource"));
        assertEquals(initialDurl, fragment.controller.installedPlayInfo);

        // P2 regression: equal window count (2 segments split 20s + 100s instead of 60s + 60s)
        // must ALSO be rejected when window 0 duration is unresolved, preventing an 86s -> 46s rewind!
        harness.calls.clear();
        fragment.reloadCurrentPlayback();
        assertEquals(2, ShadowNetworkManager.wbiReloadCalls);
        PlayInfoModel resplitTwoSegmentDurl = durlPlayInfo(
                new long[]{20_000L, 100_000L},
                new String[]{"https://cdn-c.test/p0.mp4", "https://cdn-c.test/p1.mp4"});
        ShadowNetworkManager.lastWbiCallback.onResponse(okResponse(resplitTwoSegmentDurl));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals(2, ShadowNetworkManager.ordinaryReloadCalls);
        ShadowNetworkManager.lastOrdinaryCallback.onResponse(okResponse(resplitTwoSegmentDurl));
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertNull("equal-count 20s+100s DURL across unknown boundary must settle (fail)",
                fragment.controller.reloadSlot.current());
        assertFalse("equal-count 20s+100s DURL must NOT stop player or rewind 86s -> 46s",
                harness.calls.contains("stop"));
        assertFalse("equal-count 20s+100s DURL must NOT swap source",
                harness.calls.contains("setMediaSource"));
        assertEquals(initialDurl, fragment.controller.installedPlayInfo);
    }

    @Test
    public void explicitSeekToZeroAfterFatalIdleDuringDecoderAutoReloadIsPreserved() throws Exception {
        PlayerHarness harness = createHarness(Player.STATE_IDLE, true, 0L);
        VideoPlayerFragment fragment = harness.fragment;

        fragment.controller.currentVideo = ugcVideo(1020L, 2021L);
        fragment.controller.playbackType = 0;
        fragment.controller.installPlayInfo(dashPlayInfo("https://cdn-a.test/v1.m4s"));

        harness.playbackState.set(Player.STATE_READY);
        harness.isPlaying.set(true);
        harness.playWhenReady.set(true);
        harness.positionMs.set(90_000L);
        harness.counters.renderedOutputBufferCount = 300;

        Method tick = VideoPlayerFragment.class.getDeclaredMethod("handleDecoderHealthTick", ExoPlayer.class);
        tick.setAccessible(true);

        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        tick.invoke(fragment, harness.player);
        ShadowSystemClock.advanceBy(5_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(5_000L);
        harness.counters.renderedOutputBufferCount += 150;
        tick.invoke(fragment, harness.player);

        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(10_000L);
        harness.counters.renderedOutputBufferCount += 85;
        harness.counters.droppedBufferCount += 215;
        tick.invoke(fragment, harness.player);

        ShadowSystemClock.advanceBy(5_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(5_000L);
        harness.counters.renderedOutputBufferCount += 42;
        harness.counters.droppedBufferCount += 108;
        tick.invoke(fragment, harness.player);
        assertEquals(1, ShadowNetworkManager.wbiReloadCalls);

        // Fatal decoding error idles the player while decoder auto-reload is still in flight,
        // then user explicitly seeks to 0ms before the pending response arrives!
        harness.playbackState.set(Player.STATE_IDLE);
        harness.isPlaying.set(false);
        harness.player.seekTo(0L);
        fragment.onPlayerSeekDiscontinuity();
        harness.calls.clear();
        harness.directStartMs.set(-1L);
        harness.seekCalls.set(0);

        ShadowNetworkManager.lastWbiCallback.onResponse(okResponse(dashPlayInfo("https://cdn-b.test/v2.m4s")));
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertEquals("explicit seek to 0ms after IDLE during decoder reload must be preserved",
                0L, harness.directStartMs.get());
        assertEquals("direct start at 0ms must skip snapshot seekTo", 0, harness.seekCalls.get());
    }

    @Test
    public void pendingManualReloadIsNotCancelledByDecoderWatchdog() throws Exception {
        PlayerHarness harness = createHarness(Player.STATE_IDLE, true, 0L);
        VideoPlayerFragment fragment = harness.fragment;

        fragment.controller.currentVideo = ugcVideo(1021L, 2022L);
        fragment.controller.playbackType = 0;
        fragment.controller.installPlayInfo(dashPlayInfo("https://cdn-a.test/v1.m4s"));

        harness.playbackState.set(Player.STATE_READY);
        harness.isPlaying.set(true);
        harness.playWhenReady.set(true);
        harness.positionMs.set(30_000L);
        harness.counters.renderedOutputBufferCount = 300;

        Method tick = VideoPlayerFragment.class.getDeclaredMethod("handleDecoderHealthTick", ExoPlayer.class);
        tick.setAccessible(true);

        // Learn 30fps baseline
        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        tick.invoke(fragment, harness.player);
        ShadowSystemClock.advanceBy(5_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(5_000L);
        harness.counters.renderedOutputBufferCount += 150;
        tick.invoke(fragment, harness.player);

        // User starts manual reload; hold response for 35s while decoder continues dropping frames!
        fragment.reloadCurrentPlayback();
        assertEquals(1, ShadowNetworkManager.wbiReloadCalls);
        com.xx.blbl.playback.reload.PlaybackReloadSession manualSession =
                fragment.controller.reloadSlot.current();
        assertNotNull(manualSession);

        for (int i = 0; i < 4; i++) {
            ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
            harness.positionMs.addAndGet(10_000L);
            harness.counters.renderedOutputBufferCount += 85;
            harness.counters.droppedBufferCount += 215;
            tick.invoke(fragment, harness.player);
        }

        assertEquals("decoder watchdog must NOT start a competing auto-reload while manual reload is pending",
                1, ShadowNetworkManager.wbiReloadCalls);
        org.junit.Assert.assertSame("manual reload session must remain current and uncancelled",
                manualSession, fragment.controller.reloadSlot.current());

        // Deliver the slow manual reload response -> MUST install cleanly!
        PlayInfoModel refreshed = dashPlayInfo("https://cdn-b.test/manual.m4s");
        ShadowNetworkManager.lastWbiCallback.onResponse(okResponse(refreshed));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals("slow manual reload response must install after watchdog stayed suppressed",
                refreshed, fragment.controller.installedPlayInfo);
    }

    @Test
    public void ordinaryQualitySwitchAfterMenuSpeedChangeKeepsActivePlayerSpeedInRow() throws Exception {
        PlayerHarness harness = createHarness(Player.STATE_IDLE, true, 0L);
        VideoPlayerFragment fragment = harness.fragment;

        fragment.controller.currentVideo = ugcVideo(1022L, 2023L);
        fragment.controller.playbackType = 0;
        fragment.controller.installPlayInfo(dashPlayInfo("https://cdn-a.test/v1.m4s"));

        // 1. Recover at 0.5x so controller.playbackSpeed becomes 0.5x
        harness.playbackState.set(Player.STATE_READY);
        harness.isPlaying.set(true);
        harness.playWhenReady.set(true);
        harness.positionMs.set(50_000L);
        harness.playbackParameters = new PlaybackParameters(0.5f);
        fragment.reloadCurrentPlayback();
        ShadowNetworkManager.lastWbiCallback.onResponse(okResponse(dashPlayInfo("https://cdn-b.test/v2.m4s")));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals(0.5f, fragment.controller.playbackSpeed, 0.001f);

        // 2. User selects 1.0x in settings menu (updates player speed directly; controller retains 0.5f!)
        harness.player.setPlaybackParameters(new PlaybackParameters(1.0f));
        assertEquals(0.5f, fragment.controller.playbackSpeed, 0.001f);

        // 3. Ordinary quality switch installs a new PlayInfoModel (reload == null) in the same fragment
        fragment.controller.installPlayInfo(dashPlayInfo("https://cdn-c.test/1080p.m4s"));
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertEquals("ordinary source install must sync controller speed from active player speed (1.0x)",
                1.0f, fragment.controller.playbackSpeed, 0.001f);
        Field settingViewField = com.xx.blbl.ui.view.exoplayer.MyPlayerView.class.getDeclaredField("settingView");
        settingViewField.setAccessible(true);
        Object settingView = settingViewField.get(fragment.playerView);
        if (settingView != null) {
            Field speedField = settingView.getClass().getDeclaredField("currentSpeed");
            speedField.setAccessible(true);
            assertEquals("speed row must NOT revert to stale 0.5x while player runs at 1.0x",
                    1.0f, speedField.getFloat(settingView), 0.001f);
        }
    }

    @Test
    public void audioMenuEarlyReturnDuringManualReloadDoesNotStrandDecoderWatchdog() throws Exception {
        PlayerHarness harness = createHarness(Player.STATE_IDLE, true, 0L);
        VideoPlayerFragment fragment = harness.fragment;

        fragment.controller.currentVideo = ugcVideo(1023L, 2024L);
        fragment.controller.playbackType = 0;

        // DURL playback with selectable DASH audio present, but NO playable DASH video track.
        PlayInfoModel durlWithDashAudio = durlPlayInfo(
                new long[]{180_000L},
                new String[]{"https://cdn-a.test/durl.mp4"});
        DashInfoModel audioOnlyDash = new DashInfoModel();
        audioOnlyDash.setVideo(new ArrayList<>());
        DashMediaModel audioTrack = new DashMediaModel();
        audioTrack.setId(30280);
        audioTrack.setBase_url("https://cdn-a.test/audio.m4s");
        ArrayList<DashMediaModel> audios = new ArrayList<>();
        audios.add(audioTrack);
        audioOnlyDash.setAudio(audios);
        durlWithDashAudio.setDash(audioOnlyDash);

        fragment.controller.installPlayInfo(durlWithDashAudio);
        assertFalse("selectable audio track must be populated",
                fragment.controller.availableAudioQualities.isEmpty());

        harness.playbackState.set(Player.STATE_READY);
        harness.isPlaying.set(true);
        harness.playWhenReady.set(true);
        harness.positionMs.set(30_000L);
        harness.counters.renderedOutputBufferCount = 300;

        Method tick = VideoPlayerFragment.class.getDeclaredMethod("handleDecoderHealthTick", ExoPlayer.class);
        tick.setAccessible(true);

        // Learn 30fps baseline
        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        tick.invoke(fragment, harness.player);
        ShadowSystemClock.advanceBy(5_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(5_000L);
        harness.counters.renderedOutputBufferCount += 150;
        tick.invoke(fragment, harness.player);

        // Start a manual reload, then click an audio track whose DASH video URL is empty.
        fragment.reloadCurrentPlayback();
        assertEquals(1, ShadowNetworkManager.wbiReloadCalls);
        assertNotNull(fragment.controller.reloadSlot.current());

        VideoPlayerFragment.switchAudioTrack(fragment, 0);
        assertNotNull("no-op audio click must NOT cancel the pending manual reload",
                fragment.controller.reloadSlot.current());

        // Settle the manual reload (failure), then confirm decoder watchdog is NOT stranded!
        ShadowNetworkManager.lastWbiCallback.onFailure(new java.io.IOException("timeout"));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertNull(fragment.controller.reloadSlot.current());

        // Re-anchor + feed two degraded windows -> watchdog must trigger a rebuild!
        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(10_000L);
        harness.counters.renderedOutputBufferCount += 300;
        tick.invoke(fragment, harness.player);

        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(10_000L);
        harness.counters.renderedOutputBufferCount += 85;
        harness.counters.droppedBufferCount += 215;
        tick.invoke(fragment, harness.player);

        ShadowSystemClock.advanceBy(5_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(5_000L);
        harness.counters.renderedOutputBufferCount += 42;
        harness.counters.droppedBufferCount += 108;
        tick.invoke(fragment, harness.player);

        assertEquals("decoder watchdog must remain active after no-op audio menu click and settled reload",
                2, ShadowNetworkManager.wbiReloadCalls);
    }

    @Test
    public void playerRecreationOnResumeAppliesRetainedSpeedToNewExoPlayer() throws Exception {
        PlayerHarness harness = createHarness(Player.STATE_IDLE, true, 0L);
        VideoPlayerFragment fragment = harness.fragment;

        fragment.controller.currentVideo = ugcVideo(1024L, 2025L);
        fragment.controller.playbackType = 0;
        PlayInfoModel initialDash = dashPlayInfo("https://cdn-a.test/v1.m4s");
        fragment.controller.installPlayInfo(initialDash);

        // Recover at 0.5x so controller retains 0.5x
        harness.playbackState.set(Player.STATE_READY);
        harness.isPlaying.set(true);
        harness.playWhenReady.set(true);
        harness.positionMs.set(40_000L);
        harness.playbackParameters = new PlaybackParameters(0.5f);
        fragment.reloadCurrentPlayback();
        ShadowNetworkManager.lastWbiCallback.onResponse(okResponse(dashPlayInfo("https://cdn-b.test/v2.m4s")));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals(0.5f, fragment.controller.playbackSpeed, 0.001f);

        // Simulate background release (this.player = null) followed by resume calling applyPlayInfo(installedPlayInfo).
        // A brand-new ExoPlayer starts at 1.0x; applyPlayInfo must apply the retained 0.5x to it!
        Field playerField = VideoPlayerFragment.class.getDeclaredField("player");
        playerField.setAccessible(true);
        playerField.set(fragment, null);

        PlayInfoModel retained = fragment.controller.installedPlayInfo;
        assertNotNull(retained);
        fragment.applyPlayInfo(retained);
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        ExoPlayer recreated = (ExoPlayer) playerField.get(fragment);
        assertNotNull("applyPlayInfo must create a new ExoPlayer when player was released", recreated);
        try {
            assertEquals("recreated ExoPlayer must actually run at retained 0.5x speed, not default 1.0x",
                    0.5f, recreated.getPlaybackParameters().speed, 0.001f);
            assertEquals(0.5f, fragment.controller.playbackSpeed, 0.001f);
            Field settingViewField = com.xx.blbl.ui.view.exoplayer.MyPlayerView.class.getDeclaredField("settingView");
            settingViewField.setAccessible(true);
            Object settingView = settingViewField.get(fragment.playerView);
            if (settingView != null) {
                Field speedField = settingView.getClass().getDeclaredField("currentSpeed");
                speedField.setAccessible(true);
                assertEquals(0.5f, speedField.getFloat(settingView), 0.001f);
            }
        } finally {
            recreated.release();
            playerField.set(fragment, null);
        }
    }

    @Test
    public void roundedDashSecondsReconciledWithTimelengthRejectsReloadPastMsEnd() throws Exception {
        // Unit check of PlaybackReloadSources.knownTotalDurationMs reconciliation:
        PlayInfoModel roundedUp = dashPlayInfo("https://cdn-b.test/v_40200.m4s");
        roundedUp.setTimelength(40_200L);
        roundedUp.getDash().setDuration(41L);
        assertEquals("timelength=40200 must win over rounded-up dash.duration=41",
                40_200L, com.xx.blbl.playback.reload.PlaybackReloadSources.knownTotalDurationMs(roundedUp));

        PlayInfoModel shortPreviewDash = dashPlayInfo("https://cdn-b.test/v_preview.m4s");
        shortPreviewDash.setTimelength(120_000L);
        shortPreviewDash.getDash().setDuration(30L);
        assertEquals("shorter dash.duration=30 must win over full-video timelength=120000",
                30_000L, com.xx.blbl.playback.reload.PlaybackReloadSources.knownTotalDurationMs(shortPreviewDash));

        // End-to-end reload at 40500ms against timelength=40200 + dash.duration=41 must be rejected!
        PlayerHarness harness = createHarness(Player.STATE_IDLE, true, 0L);
        VideoPlayerFragment fragment = harness.fragment;

        fragment.controller.currentVideo = ugcVideo(1025L, 2026L);
        fragment.controller.playbackType = 0;
        PlayInfoModel initialDash = dashPlayInfo("https://cdn-a.test/v1.m4s");
        fragment.controller.installPlayInfo(initialDash);

        harness.playbackState.set(Player.STATE_READY);
        harness.isPlaying.set(true);
        harness.playWhenReady.set(true);
        harness.positionMs.set(40_500L);
        harness.calls.clear();

        fragment.reloadCurrentPlayback();
        assertNotNull(ShadowNetworkManager.lastWbiCallback);
        ShadowNetworkManager.lastWbiCallback.onResponse(okResponse(roundedUp));
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertNull("reload past exact ms timelength (40500 >= 40200) must fail and settle reloadSlot",
                fragment.controller.reloadSlot.current());
        assertFalse("rejected reload must NOT stop player", harness.calls.contains("stop"));
        assertFalse("rejected reload must NOT swap media source", harness.calls.contains("setMediaSource"));
        assertEquals("current DASH source must remain intact", initialDash, fragment.controller.installedPlayInfo);

        // Round-9 P2 #1 counterexample: manual reload starts at 40500ms while STATE_READY,
        // original playback reaches STATE_ENDED while response is slow, then timelength=40200 /
        // dash.duration=41 arrives -> must STILL be rejected because snapshot was NOT captured at EOF!
        harness.playbackState.set(Player.STATE_READY);
        harness.isPlaying.set(true);
        harness.positionMs.set(40_500L);
        harness.calls.clear();

        fragment.reloadCurrentPlayback();
        assertNotNull(ShadowNetworkManager.lastWbiCallback);
        harness.playbackState.set(Player.STATE_ENDED);
        harness.isPlaying.set(false);

        ShadowNetworkManager.lastWbiCallback.onResponse(okResponse(roundedUp));
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertNull("slow manual reload finishing after request start must still reject timelength=40200",
                fragment.controller.reloadSlot.current());
        assertFalse("slow manual reload past EOF must NOT stop player", harness.calls.contains("stop"));
        assertFalse("slow manual reload past EOF must NOT swap source", harness.calls.contains("setMediaSource"));
        assertEquals("current DASH source must remain intact after slow manual reload rejection",
                initialDash, fragment.controller.installedPlayInfo);
    }

    @Test
    public void autoReloadArrivingDuringActiveTempSpeedHoldReleasesHoldAndIndicatorAndRestoresBaseSpeed()
            throws Exception {
        PlayerHarness harness = createHarness(Player.STATE_IDLE, true, 0L);
        VideoPlayerFragment fragment = harness.fragment;

        fragment.controller.currentVideo = ugcVideo(1029L, 2030L);
        fragment.controller.playbackType = 0;
        fragment.controller.installPlayInfo(dashPlayInfo("https://cdn-a.test/v1.m4s"));

        harness.playbackState.set(Player.STATE_READY);
        harness.isPlaying.set(true);
        harness.playWhenReady.set(true);
        harness.positionMs.set(30_000L);
        harness.playbackParameters = new PlaybackParameters(0.5f);
        fragment.playerView.setPlayer(harness.player);

        // Trigger decoder auto-reload while playing at 0.5x
        Method tick = VideoPlayerFragment.class.getDeclaredMethod("handleDecoderHealthTick", ExoPlayer.class);
        tick.setAccessible(true);
        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(5_000L);
        harness.counters.renderedOutputBufferCount = 150;
        tick.invoke(fragment, harness.player);

        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(5_000L);
        harness.counters.renderedOutputBufferCount += 40;
        harness.counters.droppedBufferCount += 110;
        tick.invoke(fragment, harness.player);

        ShadowSystemClock.advanceBy(5_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(2_500L);
        harness.counters.renderedOutputBufferCount += 20;
        harness.counters.droppedBufferCount += 55;
        tick.invoke(fragment, harness.player);

        assertEquals(1, ShadowNetworkManager.wbiReloadCalls);
        assertNotNull(ShadowNetworkManager.lastWbiCallback);

        // Hide controls and hold physical DPAD_CENTER (deviceId=1) AFTER the auto-reload request
        // started until 2x engages; keep holding when the response arrives.
        fragment.playerView.hideController();
        assertFalse("controls must be hidden before hold-to-2x starts",
                fragment.playerView.isControllerFullyVisible());
        android.view.KeyEvent down0 = new android.view.KeyEvent(
                0L, 0L, android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_DPAD_CENTER, 0, 0, 1, 0);
        android.view.KeyEvent down1 = new android.view.KeyEvent(
                0L, 450L, android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_DPAD_CENTER, 1, 0, 1, 0);
        assertTrue(fragment.playerView.dispatchKeyEvent(down0));
        assertTrue(fragment.playerView.dispatchKeyEvent(down1));
        assertTrue("2x temp speed hold must be active before response arrives",
                fragment.playerView.isTempSpeedActive());
        assertEquals(2.0f, harness.playbackParameters.speed, 0.001f);

        Field pillField = com.xx.blbl.ui.view.exoplayer.MyPlayerView.class.getDeclaredField("tempSpeedPill");
        pillField.setAccessible(true);
        View tempSpeedPill = (View) pillField.get(fragment.playerView);
        if (tempSpeedPill != null) {
            assertEquals("temp speed pill must be visible while hold is active",
                    View.VISIBLE, tempSpeedPill.getVisibility());
        }

        // Response arrives while hold is active -> swap must apply 0.5x base speed AND release hold + clear pill!
        ShadowNetworkManager.lastWbiCallback.onResponse(okResponse(dashPlayInfo("https://cdn-b.test/v2.m4s")));
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertEquals("swapped stream must run at 0.5x base speed",
                0.5f, harness.playbackParameters.speed, 0.001f);
        assertEquals("controller must keep 0.5x base speed",
                0.5f, fragment.controller.playbackSpeed, 0.001f);
        assertFalse("temp speed hold must be explicitly released at swap so state matches actual speed",
                fragment.playerView.isTempSpeedActive());
        if (tempSpeedPill != null) {
            assertEquals("temp speed pill indicator must be hidden when hold is released at swap",
                    View.GONE, tempSpeedPill.getVisibility());
        }
        assertTrue("playback must remain playWhenReady=true right after swap", harness.playWhenReady.get());

        // Round-10 P2 counterexample: user keeps holding DPAD_CENTER without an intervening key-up;
        // repeats while buffering and after becoming ready must be consumed and MUST NOT pause playback!
        android.view.KeyEvent repeatBuffering = new android.view.KeyEvent(
                0L, 600L, android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_DPAD_CENTER, 2, 0, 1, 0);
        assertTrue("held repeat while buffering must be consumed",
                fragment.playerView.dispatchKeyEvent(repeatBuffering));
        assertTrue("held repeat while buffering must NOT pause playback", harness.playWhenReady.get());
        assertFalse("held repeat must NOT re-engage temp speed", fragment.playerView.isTempSpeedActive());

        harness.playbackState.set(Player.STATE_READY);
        harness.isPlaying.set(true);
        android.view.KeyEvent repeatReady = new android.view.KeyEvent(
                0L, 750L, android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_DPAD_CENTER, 3, 0, 1, 0);
        assertTrue("held repeat after ready must be consumed",
                fragment.playerView.dispatchKeyEvent(repeatReady));
        assertTrue("held repeat after ready must NOT pause playback", harness.playWhenReady.get());
        assertFalse("held repeat after ready must NOT re-engage temp speed", fragment.playerView.isTempSpeedActive());

        // Release the physical held press (ACTION_UP) -> consumed without toggling play/pause
        android.view.KeyEvent heldUp = new android.view.KeyEvent(
                0L, 900L, android.view.KeyEvent.ACTION_UP, android.view.KeyEvent.KEYCODE_DPAD_CENTER, 0, 0, 1, 0);
        assertTrue("ACTION_UP ending interrupted hold must be consumed",
                fragment.playerView.dispatchKeyEvent(heldUp));
        assertTrue("ACTION_UP ending interrupted hold must keep playWhenReady=true", harness.playWhenReady.get());

        // Next fresh physical OK press works normally and toggles pause!
        android.view.KeyEvent freshDown = new android.view.KeyEvent(
                1000L, 1000L, android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_DPAD_CENTER, 0, 0, 1, 0);
        android.view.KeyEvent freshUp = new android.view.KeyEvent(
                1000L, 1080L, android.view.KeyEvent.ACTION_UP, android.view.KeyEvent.KEYCODE_DPAD_CENTER, 0, 0, 1, 0);
        assertTrue(fragment.playerView.dispatchKeyEvent(freshDown));
        assertTrue(fragment.playerView.dispatchKeyEvent(freshUp));
        assertFalse("next fresh OK short press must pause playback normally", harness.playWhenReady.get());
    }

    @Test
    public void autoReloadInstallsExactValidatedPositionWithoutSecondRacyRead() throws Exception {
        PlayerHarness harness = createHarness(Player.STATE_IDLE, true, 0L);
        VideoPlayerFragment fragment = harness.fragment;

        fragment.controller.currentVideo = ugcVideo(1026L, 2027L);
        fragment.controller.playbackType = 0;
        fragment.controller.installPlayInfo(dashPlayInfo("https://cdn-a.test/v1.m4s"));

        harness.playbackState.set(Player.STATE_READY);
        harness.isPlaying.set(true);
        harness.playWhenReady.set(true);
        harness.positionMs.set(35_000L);

        // Trigger decoder auto-rebuild
        Method tick = VideoPlayerFragment.class.getDeclaredMethod("handleDecoderHealthTick", ExoPlayer.class);
        tick.setAccessible(true);
        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        harness.counters.renderedOutputBufferCount = 300;
        tick.invoke(fragment, harness.player);

        ShadowSystemClock.advanceBy(10_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(10_000L);
        harness.counters.renderedOutputBufferCount += 85;
        harness.counters.droppedBufferCount += 215;
        tick.invoke(fragment, harness.player);

        ShadowSystemClock.advanceBy(5_000L, TimeUnit.MILLISECONDS);
        harness.positionMs.addAndGet(5_000L);
        harness.counters.renderedOutputBufferCount += 42;
        harness.counters.droppedBufferCount += 108;
        tick.invoke(fragment, harness.player);

        assertEquals(1, ShadowNetworkManager.wbiReloadCalls);
        assertNotNull(ShadowNetworkManager.lastWbiCallback);

        // Simulate playhead returning 39_999ms at the guard read and advancing past 40_000ms (40_001ms)
        // on any subsequent read: installation MUST use the exact validated 39_999ms!
        AtomicInteger posReads = new AtomicInteger(0);
        harness.contentPositionOverride = () -> posReads.getAndIncrement() == 0 ? 39_999L : 40_001L;
        harness.calls.clear();
        harness.directStartMs.set(-1L);

        PlayInfoModel exact40sDash = dashPlayInfo("https://cdn-b.test/v_40s.m4s");
        exact40sDash.setTimelength(40_000L);
        exact40sDash.getDash().setDuration(40L);

        ShadowNetworkManager.lastWbiCallback.onResponse(okResponse(exact40sDash));
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertEquals("installer must reuse the exact validated position (39_999ms), never an unchecked 40_001ms",
                39_999L, harness.directStartMs.get());
        assertTrue("getContentPosition must be read at least once during reload validation",
                posReads.get() >= 1);
    }

    @Test
    public void stopAndStartWithActiveTempSpeedHoldRestoresBaseSpeedNotBoost() throws Exception {
        PlayerHarness harness = createHarness(Player.STATE_IDLE, true, 0L);
        VideoPlayerFragment fragment = harness.fragment;

        fragment.controller.currentVideo = ugcVideo(1027L, 2028L);
        fragment.controller.playbackType = 0;
        fragment.controller.installPlayInfo(dashPlayInfo("https://cdn-a.test/v1.m4s"));

        harness.playbackState.set(Player.STATE_READY);
        harness.isPlaying.set(true);
        harness.playWhenReady.set(true);
        harness.positionMs.set(40_000L);
        harness.playbackParameters = new PlaybackParameters(0.5f);
        fragment.playerView.setPlayer(harness.player);

        // Engage 2x temporary speed hold over 0.5x base speed
        Method engageTempSpeed = com.xx.blbl.ui.view.exoplayer.MyPlayerView.class
                .getDeclaredMethod("engageTempSpeed");
        engageTempSpeed.setAccessible(true);
        engageTempSpeed.invoke(fragment.playerView);
        assertTrue("temp speed hold must be active", fragment.playerView.isTempSpeedActive());
        assertEquals("player runs at 2.0x while temp speed hold is active",
                2.0f, harness.playbackParameters.speed, 0.001f);

        // Real API 24+ lifecycle stop -> releases temp speed BEFORE saving controller.playbackSpeed and releasing player
        fragment.onStop();
        assertFalse("onStop must release temp speed hold", fragment.playerView.isTempSpeedActive());
        assertEquals("controller must save underlying 0.5x base speed, NOT temporary 2.0x boost",
                0.5f, fragment.controller.playbackSpeed, 0.001f);

        Field playerField = VideoPlayerFragment.class.getDeclaredField("player");
        playerField.setAccessible(true);
        assertNull("onStop on API 24+ must release and null player", playerField.get(fragment));

        // Real API 24+ lifecycle start -> recreates ExoPlayer and restores 0.5x base speed
        fragment.onStart();
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        ExoPlayer recreated = (ExoPlayer) playerField.get(fragment);
        assertNotNull("onStart must recreate ExoPlayer from installedPlayInfo", recreated);
        try {
            assertEquals("recreated ExoPlayer must restore 0.5x base speed, NOT 2.0x temp boost",
                    0.5f, recreated.getPlaybackParameters().speed, 0.001f);
            assertEquals(0.5f, fragment.controller.playbackSpeed, 0.001f);
        } finally {
            recreated.release();
            playerField.set(fragment, null);
        }
    }

    @Test
    @Config(sdk = 23)
    public void api23PauseAndResumeWithActiveTempSpeedHoldRestoresBaseSpeedNotBoost() throws Exception {
        PlayerHarness harness = createHarness(Player.STATE_IDLE, true, 0L);
        VideoPlayerFragment fragment = harness.fragment;

        fragment.controller.currentVideo = ugcVideo(1028L, 2029L);
        fragment.controller.playbackType = 0;
        fragment.controller.installPlayInfo(dashPlayInfo("https://cdn-a.test/v1.m4s"));

        harness.playbackState.set(Player.STATE_READY);
        harness.isPlaying.set(true);
        harness.playWhenReady.set(true);
        harness.positionMs.set(40_000L);
        harness.playbackParameters = new PlaybackParameters(0.5f);
        fragment.playerView.setPlayer(harness.player);

        // Engage 2x temporary speed hold over 0.5x base speed
        Method engageTempSpeed = com.xx.blbl.ui.view.exoplayer.MyPlayerView.class
                .getDeclaredMethod("engageTempSpeed");
        engageTempSpeed.setAccessible(true);
        engageTempSpeed.invoke(fragment.playerView);
        assertTrue("temp speed hold must be active", fragment.playerView.isTempSpeedActive());
        assertEquals(2.0f, harness.playbackParameters.speed, 0.001f);

        // Real API 23 lifecycle pause -> must release temp speed BEFORE saving controller.playbackSpeed
        fragment.onPause();
        assertFalse("API 23 onPause must release temp speed hold", fragment.playerView.isTempSpeedActive());
        assertEquals("API 23 onPause must save 0.5x base speed, NOT temporary 2.0x boost",
                0.5f, fragment.controller.playbackSpeed, 0.001f);

        Field playerField = VideoPlayerFragment.class.getDeclaredField("player");
        playerField.setAccessible(true);
        assertNull("onPause on API 23 must release and null player", playerField.get(fragment));

        // Real API 23 lifecycle resume -> recreates ExoPlayer and restores 0.5x base speed
        fragment.onResume();
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        ExoPlayer recreated = (ExoPlayer) playerField.get(fragment);
        assertNotNull("API 23 onResume must recreate ExoPlayer from installedPlayInfo", recreated);
        try {
            assertEquals("recreated ExoPlayer on API 23 must restore 0.5x base speed, NOT 2.0x temp boost",
                    0.5f, recreated.getPlaybackParameters().speed, 0.001f);
            assertEquals(0.5f, fragment.controller.playbackSpeed, 0.001f);
        } finally {
            recreated.release();
            playerField.set(fragment, null);
        }
    }

    private static final class PlayerHarness {
        final VideoPlayerFragment fragment;
        final ExoPlayer player;
        final List<String> calls = new ArrayList<>();
        final AtomicInteger playbackState;
        final AtomicBoolean playWhenReady;
        final AtomicBoolean isPlaying = new AtomicBoolean(false);
        final AtomicLong positionMs;
        final AtomicInteger mediaItemIndex = new AtomicInteger(0);
        final AtomicLong directStartMs = new AtomicLong(-1L);
        final AtomicInteger seekCalls = new AtomicInteger(0);
        final AtomicInteger lastSeekWindow = new AtomicInteger(-1);
        final AtomicLong lastSeekPositionMs = new AtomicLong(-1L);
        final AtomicBoolean seamlessActiveDuringStop = new AtomicBoolean(false);
        final AtomicBoolean clockVisibleDuringStop = new AtomicBoolean(false);
        final DecoderCounters counters = new DecoderCounters();
        final com.xx.blbl.playback.media3.VideoFreezeProbe freezeProbe =
                new com.xx.blbl.playback.media3.VideoFreezeProbe();
        Timeline timeline = Timeline.EMPTY;
        PlaybackParameters playbackParameters = PlaybackParameters.DEFAULT;
        java.util.function.LongSupplier contentPositionOverride = null;
        Format videoFormat = new Format.Builder()
                .setSampleMimeType("video/avc")
                .setWidth(1920)
                .setHeight(1080)
                .setFrameRate(30.0f)
                .build();

        PlayerHarness(VideoPlayerFragment fragment, ExoPlayer player,
                AtomicInteger playbackState, AtomicBoolean playWhenReady, AtomicLong positionMs) {
            this.fragment = fragment;
            this.player = player;
            this.playbackState = playbackState;
            this.playWhenReady = playWhenReady;
            this.positionMs = positionMs;
        }
    }

    private PlayerHarness createHarness(int initialState, boolean initialPlayWhenReady, long initialPosMs)
            throws Exception {
        VideoPlayerFragment fragment = new VideoPlayerFragment();
        FragmentActivity activity = activityController.get();
        activity.getSupportFragmentManager().beginTransaction()
                .add(android.R.id.content, fragment, "player")
                .commitNow();

        TextClock clockView = new TextClock(activity);
        clockView.setVisibility(View.GONE);
        fragment.clockView = clockView;

        AtomicInteger playbackState = new AtomicInteger(initialState);
        AtomicBoolean playWhenReady = new AtomicBoolean(initialPlayWhenReady);
        AtomicLong positionMs = new AtomicLong(initialPosMs);

        PlayerHarness[] holder = new PlayerHarness[1];
        PlayerExoListener exoListener = new PlayerExoListener(fragment);

        InvocationHandler handler = (proxy, method, args) -> {
            String name = method.getName();
            PlayerHarness h = holder[0];
            switch (name) {
                case "stop":
                    h.calls.add("stop");
                    h.seamlessActiveDuringStop.set(
                            fragment.playerView != null && fragment.playerView.isSeamlessRebuildActive());
                    h.playbackState.set(Player.STATE_IDLE);
                    boolean wasPlaying = h.isPlaying.getAndSet(false);
                    exoListener.onPlaybackStateChanged(Player.STATE_IDLE);
                    if (wasPlaying) {
                        exoListener.onEvents((Player) proxy,
                                new Player.Events(new FlagSet.Builder().add(Player.EVENT_IS_PLAYING_CHANGED).build()));
                    }
                    h.clockVisibleDuringStop.set(clockView.getVisibility() == View.VISIBLE);
                    return null;
                case "setMediaSource":
                    h.calls.add("setMediaSource");
                    if (args != null && args.length >= 2 && args[1] instanceof Long) {
                        h.directStartMs.set((Long) args[1]);
                    }
                    return null;
                case "prepare":
                    h.calls.add("prepare");
                    h.playbackState.set(Player.STATE_BUFFERING);
                    return null;
                case "play":
                    h.calls.add("play");
                    h.playWhenReady.set(true);
                    return null;
                case "pause":
                    h.calls.add("pause");
                    h.playWhenReady.set(false);
                    h.isPlaying.set(false);
                    return null;
                case "setPlayWhenReady":
                    h.playWhenReady.set((Boolean) args[0]);
                    if (!(Boolean) args[0]) {
                        h.isPlaying.set(false);
                    }
                    return null;
                case "getApplicationLooper":
                    return Looper.getMainLooper();
                case "getCurrentTracks":
                    return androidx.media3.common.Tracks.EMPTY;
                case "getVideoSize":
                    return androidx.media3.common.VideoSize.UNKNOWN;
                case "getCurrentCues":
                    return androidx.media3.common.text.CueGroup.EMPTY_TIME_ZERO;
                case "getMediaMetadata":
                    return androidx.media3.common.MediaMetadata.EMPTY;
                case "getAvailableCommands":
                    return Player.Commands.EMPTY;
                case "getPlayWhenReady":
                    return h.playWhenReady.get();
                case "getPlaybackState":
                    return h.playbackState.get();
                case "isPlaying":
                    return h.isPlaying.get();
                case "getContentPosition":
                    return h.contentPositionOverride != null
                            ? h.contentPositionOverride.getAsLong()
                            : h.positionMs.get();
                case "getCurrentPosition":
                    return h.positionMs.get();
                case "getBufferedPosition":
                    return h.positionMs.get() + 15_000L;
                case "getDuration":
                    return 7_200_000L;
                case "getCurrentMediaItemIndex":
                    return h.mediaItemIndex.get();
                case "getMediaItemCount":
                    return h.timeline.getWindowCount();
                case "getCurrentTimeline":
                    return h.timeline;
                case "getPlaybackParameters":
                    return h.playbackParameters;
                case "getVideoDecoderCounters":
                    return h.counters;
                case "getVideoFormat":
                    return h.videoFormat;
                case "seekTo":
                    h.seekCalls.incrementAndGet();
                    if (args != null && args.length == 2 && args[0] instanceof Integer && args[1] instanceof Long) {
                        h.lastSeekWindow.set((Integer) args[0]);
                        h.lastSeekPositionMs.set((Long) args[1]);
                        h.mediaItemIndex.set((Integer) args[0]);
                        h.positionMs.set((Long) args[1]);
                    } else if (args != null && args.length == 1 && args[0] instanceof Long) {
                        h.lastSeekPositionMs.set((Long) args[0]);
                        h.positionMs.set((Long) args[0]);
                    }
                    return null;
                case "setPlaybackParameters":
                    if (args != null && args.length >= 1 && args[0] instanceof PlaybackParameters) {
                        h.playbackParameters = (PlaybackParameters) args[0];
                    }
                    return null;
                case "addListener":
                case "removeListener":
                case "addAnalyticsListener":
                case "removeAnalyticsListener":
                case "release":
                    return null;
                default:
                    Class<?> rt = method.getReturnType();
                    if (rt == boolean.class) return false;
                    if (rt == int.class) return 0;
                    if (rt == long.class) return 0L;
                    if (rt == float.class) return 0f;
                    return null;
            }
        };

        ExoPlayer fakePlayer = (ExoPlayer) Proxy.newProxyInstance(
                ExoPlayer.class.getClassLoader(),
                new Class<?>[]{ExoPlayer.class},
                handler);
        PlayerHarness harness = new PlayerHarness(fragment, fakePlayer, playbackState, playWhenReady, positionMs);
        holder[0] = harness;
        com.xx.blbl.playback.media3.BbllMediaSources.registerFreezeProbeForTesting(fakePlayer, harness.freezeProbe);

        Field playerField = VideoPlayerFragment.class.getDeclaredField("player");
        playerField.setAccessible(true);
        playerField.set(fragment, fakePlayer);
        return harness;
    }

    private static VideoModel ugcVideo(long aid, long cid) {
        VideoModel v = new VideoModel();
        v.setAid(aid);
        v.setCid(cid);
        v.setBvid("BV1test" + cid);
        v.setTitle("Long Play Test " + cid);
        return v;
    }

    private static PlayInfoModel dashPlayInfo(String videoUrl) {
        DashMediaModel video = new DashMediaModel();
        video.setId(80);
        video.setCodecid(7);
        video.setCodecs("avc1.640032");
        video.setWidth(1920);
        video.setHeight(1080);
        video.setBandwidth(4_000_000);
        video.setBase_url(videoUrl);
        video.setBackup_url(new ArrayList<>(Collections.singletonList(videoUrl + "?backup=1")));

        DashMediaModel audio = new DashMediaModel();
        audio.setId(30280);
        audio.setBase_url("https://cdn-a.test/audio.m4s");
        audio.setBackup_url(new ArrayList<>(Collections.singletonList("https://cdn-b.test/audio.m4s")));

        DashInfoModel dash = new DashInfoModel();
        dash.setDuration(7200);
        dash.setVideo(new ArrayList<>(Collections.singletonList(video)));
        dash.setAudio(new ArrayList<>(Collections.singletonList(audio)));

        PlayInfoModel info = new PlayInfoModel();
        info.setQuality(80);
        info.setAccept_quality(new ArrayList<>(Collections.singletonList(80)));
        info.setDash(dash);
        return info;
    }

    private static PlayInfoModel durlPlayInfo(long[] lengthsMs, String[] urls) {
        ArrayList<VideoSegmentModel> segments = new ArrayList<>();
        for (int i = 0; i < urls.length; i++) {
            VideoSegmentModel seg = new VideoSegmentModel();
            seg.setOrder(i + 1);
            seg.setLength(lengthsMs[i]);
            seg.setUrl(urls[i]);
            segments.add(seg);
        }
        PlayInfoModel info = new PlayInfoModel();
        info.setQuality(80);
        info.setAccept_quality(new ArrayList<>(Collections.singletonList(80)));
        info.setDurl(segments);
        return info;
    }

    private static Timeline twoWindowTimeline(long d0Ms, long d1Ms) {
        final long[] durationsUs = new long[]{
                d0Ms == C.TIME_UNSET ? C.TIME_UNSET : d0Ms * 1000L,
                d1Ms == C.TIME_UNSET ? C.TIME_UNSET : d1Ms * 1000L
        };
        return new Timeline() {
            @Override public int getWindowCount() { return 2; }
            @Override public Window getWindow(int windowIndex, Window window, long defaultPositionProjectionUs) {
                window.set(windowIndex, androidx.media3.common.MediaItem.EMPTY, null,
                        0L, 0L, 0L, true, false, null, 0L, durationsUs[windowIndex], windowIndex, windowIndex, 0L);
                return window;
            }
            @Override public int getPeriodCount() { return 2; }
            @Override public Period getPeriod(int periodIndex, Period period, boolean setIds) {
                return period.set(periodIndex, periodIndex, periodIndex, durationsUs[periodIndex], 0L);
            }
            @Override public int getIndexOfPeriod(Object uid) { return uid instanceof Integer ? (Integer) uid : -1; }
            @Override public Object getUidOfPeriod(int periodIndex) { return periodIndex; }
        };
    }

    private static BaseResponse<PlayInfoModel> okResponse(PlayInfoModel data) {
        BaseResponse<PlayInfoModel> r = new BaseResponse<>();
        r.setCode(0);
        r.setData(data);
        return r;
    }
}
