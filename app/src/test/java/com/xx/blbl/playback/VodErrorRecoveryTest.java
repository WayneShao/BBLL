package com.xx.blbl.playback;

import android.net.Uri;
import android.os.Looper;
import androidx.fragment.app.FragmentActivity;
import androidx.media3.common.FlagSet;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.PlaybackParameters;
import androidx.media3.common.Player;
import androidx.media3.common.Timeline;
import androidx.media3.datasource.DataSpec;
import androidx.media3.datasource.HttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import com.xx.blbl.AppController;
import com.xx.blbl.model.player.DashInfoModel;
import com.xx.blbl.model.player.DashMediaModel;
import com.xx.blbl.model.player.PlayInfoModel;
import com.xx.blbl.model.player.VideoCodecEnum;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.model.video.quality.AudioQuality;
import com.xx.blbl.network.ApiService;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.network.response.Base2Response;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.ui.fragment.PlayerExoListener;
import com.xx.blbl.ui.fragment.VideoPlayerFragment;
import com.xx.blbl.ui.view.InAppToast;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import okhttp3.Dispatcher;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.ResponseBody;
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
import org.robolectric.annotation.RealObject;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowChoreographer;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Unit and integration coverage for long-VOD playback self-healing:
 * <ul>
 *   <li>{@link VodErrorRecoveryPolicy} classification, URL deadline parsing, rolling window
 *       and consecutive-without-progress cap,</li>
 *   <li>{@link StallWatchdog} sustained playhead-only 10-minute budget replenishment,</li>
 *   <li>End-to-end 2h HTTP 403 recovery, transient reload retry, episode-switch isolation,
 *       async sleep/pause preservation, API 24+ pause deferral, and null-error suppression.</li>
 * </ul>
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = AppController.class,
        shadows = {
            VodErrorRecoveryTest.ShadowNetworkManager.class,
            VodErrorRecoveryTest.ShadowPbpClient.class
        })
@LooperMode(LooperMode.Mode.PAUSED)
public class VodErrorRecoveryTest {

    @Implements(value = com.xx.blbl.player.pbp.PbpClient.class, isInAndroidSdk = false)
    public static class ShadowPbpClient {
        @Implementation
        protected static okhttp3.Call fetch(long aid, long cid, String bvid, long durationMs,
                int maxBuckets, com.xx.blbl.player.pbp.PbpClient.Listener listener) {
            return null;
        }
    }

    private static final long SECOND = 1_000L;
    private static final long MINUTE = 60 * SECOND;
    private static final long HOUR = 60 * MINUTE;

    @Implements(value = NetworkManager.class, isInAndroidSdk = false)
    public static class ShadowNetworkManager {
        @RealObject
        private NetworkManager realNetworkManager;

        static boolean passthroughToReal;
        static int wbiCalls;
        static int ordinaryCalls;
        static int pgcCalls;
        static long lastCid = -1L;
        static NetResultCallback lastWbiCallback;
        static NetResultCallback lastPgcCallback;

        static void reset() {
            passthroughToReal = false;
            wbiCalls = 0;
            ordinaryCalls = 0;
            pgcCalls = 0;
            lastCid = -1L;
            lastWbiCallback = null;
            lastPgcCallback = null;
        }

        @Implementation
        protected void getVideoPlayInfoWbi(Long aid, String bvid, long cid, int qn,
                int fnval, int fourk, NetResultCallback callback) {
            wbiCalls++;
            lastCid = cid;
            lastWbiCallback = callback;
            if (passthroughToReal) {
                Shadow.directlyOn(realNetworkManager, NetworkManager.class)
                        .getVideoPlayInfoWbi(aid, bvid, cid, qn, fnval, fourk, callback);
            }
        }

        @Implementation
        protected void getVideoPlayInfo(Long aid, String bvid, long cid, int qn,
                int fnval, int fourk, NetResultCallback callback) {
            ordinaryCalls++;
            if (passthroughToReal) {
                Shadow.directlyOn(realNetworkManager, NetworkManager.class)
                        .getVideoPlayInfo(aid, bvid, cid, qn, fnval, fourk, callback);
            }
        }

        @Implementation
        protected void getVideoPlayPgcInfo(Long aid, String bvid, Long epId, Long cid, int qn,
                int fnval, int fourk, NetResultCallback callback) {
            pgcCalls++;
            lastPgcCallback = callback;
            if (passthroughToReal) {
                Shadow.directlyOn(realNetworkManager, NetworkManager.class)
                        .getVideoPlayPgcInfo(aid, bvid, epId, cid, qn, fnval, fourk, callback);
            }
        }

        @Implementation
        protected void getVideoCommentWbi(long cid, long aid, int segIdx, NetResultCallback callback) {
            // Offline unit test no-op.
        }

        @Implementation
        protected void getVideoDetail(Long aid, String bvid, NetResultCallback callback) {}

        @Implementation
        protected void getPlayerInfoWbi(Long aid, String bvid, long cid, NetResultCallback callback) {}

        @Implementation
        protected void getWatchingNumber(Long aid, String bvid, long cid, NetResultCallback callback) {}

        @Implementation
        protected void getPlayerInfo(Long aid, String bvid, long cid, NetResultCallback callback) {}

        @Implementation
        protected void getPlayerExtraMetadata(long aid, long cid, NetResultCallback callback) {}

        @Implementation
        protected void getAiConclusionWbi(String bvid, long cid, long upMid, NetResultCallback callback) {}

        @Implementation
        protected void getDm(long cid, NetResultCallback callback) {}

        @Implementation
        protected void getSubtitle(String url, NetResultCallback callback) {}

        @Implementation
        protected void getVideoPv(Long aid, String bvid, NetResultCallback callback) {}

        @Implementation
        protected void getVideoEpisodes(Long sid, Long epid, NetResultCallback callback) {}

        @Implementation
        protected void playHeartbeat(VideoModel model, long mid, long playedTime, int playType,
                long startTs, int subType, NetResultCallback callback) {}
    }

    @Before
    public void setUp() {
        ShadowChoreographer.setPaused(true);
        ShadowNetworkManager.reset();
    }

    @After
    public void tearDown() {
        GlobalContext.INSTANCE.stopKoin();
        ShadowNetworkManager.reset();
        ShadowChoreographer.reset();
    }

    // --------------------------------------------------------- VodErrorRecoveryPolicy

    @Test
    public void expiredHttp403SkipsMirrorSwitchAndRefreshesImmediately() {
        VodErrorRecoveryPolicy policy = new VodErrorRecoveryPolicy();
        policy.onNewTitleInstalled(0L, false, 3);

        VodErrorRecoveryPolicy.ErrorKind kind = VodErrorRecoveryPolicy.classifyError(
                VodErrorRecoveryPolicy.ERROR_CODE_IO_BAD_HTTP_STATUS, 403, false);
        assertEquals(VodErrorRecoveryPolicy.ErrorKind.HTTP_EXPIRED, kind);

        VodErrorRecoveryPolicy.Decision decision = policy.onError(2 * HOUR, kind);
        assertTrue(decision.isActionable());
        assertEquals(VodErrorRecoveryPolicy.Action.REFRESH_PLAY_URL, decision.action);
        assertEquals(0L, decision.delayMs);
        assertEquals(1, decision.attemptInWindow);
        assertTrue(policy.isInFlight());

        assertFalse(policy.onError(2 * HOUR + 100L, kind).isActionable());
    }

    @Test
    public void transientNetworkErrorSwitchesMirrorFirstThenRefreshesUrl() {
        VodErrorRecoveryPolicy policy = new VodErrorRecoveryPolicy();
        policy.onNewTitleInstalled(0L, false, 2);

        VodErrorRecoveryPolicy.ErrorKind netKind = VodErrorRecoveryPolicy.classifyError(
                VodErrorRecoveryPolicy.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT, -1, false);
        assertEquals(VodErrorRecoveryPolicy.ErrorKind.RECOVERABLE_NETWORK, netKind);

        VodErrorRecoveryPolicy.Decision first = policy.onError(10 * MINUTE, netKind);
        assertEquals(VodErrorRecoveryPolicy.Action.SWITCH_MIRROR, first.action);
        assertEquals(0L, first.delayMs);

        policy.onSourceInstalled(10 * MINUTE + 200L, 0);

        VodErrorRecoveryPolicy.Decision second = policy.onError(10 * MINUTE + 500L, netKind);
        assertEquals(VodErrorRecoveryPolicy.Action.REFRESH_PLAY_URL, second.action);
        assertEquals(1_500L, second.delayMs);
        assertEquals(2, second.attemptInWindow);
    }

    @Test
    public void slowPeriodicFailuresWithoutPlayheadProgressStopAtThreeAttempts() {
        VodErrorRecoveryPolicy policy = new VodErrorRecoveryPolicy();
        policy.onNewTitleInstalled(0L, false, 2);

        // Errors spaced 110 seconds apart stay below 3 attempts in a 5-minute window once the
        // first ages out, yet must stop because the playhead never progressed.
        long t = 0L;
        for (int i = 1; i <= 3; i++) {
            t += 110 * SECOND;
            VodErrorRecoveryPolicy.Decision d = policy.onError(t, VodErrorRecoveryPolicy.ErrorKind.HTTP_EXPIRED);
            assertTrue("Attempt " + i + " should be allowed", d.isActionable());
            policy.onSourceInstalled(t + 500L, 1);
            // Stationary playhead must not reset the counter.
            policy.onPlaybackProgressObserved(10_000L);
            policy.onPlaybackProgressObserved(10_000L);
        }

        // 4th slow failure (330s after 1st -> only 2 in rolling window) MUST still be blocked.
        t += 110 * SECOND;
        assertFalse("Slow failures without playhead progress must not loop forever",
                policy.onError(t, VodErrorRecoveryPolicy.ErrorKind.HTTP_EXPIRED).isActionable());
        assertEquals(3, policy.getConsecutiveWithoutProgress());
    }

    @Test
    public void verifiedPlayheadProgressAllowsMultiHourRefreshesAcrossTenHours() {
        VodErrorRecoveryPolicy policy = new VodErrorRecoveryPolicy();
        policy.onNewTitleInstalled(0L, false, 2);

        for (int hour = 2; hour <= 10; hour += 2) {
            long t = hour * HOUR;
            VodErrorRecoveryPolicy.Decision refresh = policy.onError(t, VodErrorRecoveryPolicy.ErrorKind.HTTP_EXPIRED);
            assertTrue("Hour " + hour + " should recover", refresh.isActionable());
            assertEquals(VodErrorRecoveryPolicy.Action.REFRESH_PLAY_URL, refresh.action);
            assertEquals(0L, refresh.delayMs);
            assertEquals(1, refresh.attemptInWindow);
            policy.onSourceInstalled(t + 500L, 1);

            // Real playhead advancement > 1s confirms recovery.
            long pos = hour * HOUR;
            policy.onPlaybackProgressObserved(pos);
            policy.onPlaybackProgressObserved(pos + 2_000L);
            assertEquals(0, policy.getConsecutiveWithoutProgress());
        }
    }

    @Test
    public void nonRecoverableLiveAndManualReloadAreExcluded() {
        VodErrorRecoveryPolicy policy = new VodErrorRecoveryPolicy();
        policy.onNewTitleInstalled(0L, false, 2);

        assertEquals(VodErrorRecoveryPolicy.ErrorKind.NON_RECOVERABLE,
                VodErrorRecoveryPolicy.classifyError(PlaybackException.ERROR_CODE_DECODER_INIT_FAILED, -1, false));
        assertEquals(VodErrorRecoveryPolicy.ErrorKind.NON_RECOVERABLE,
                VodErrorRecoveryPolicy.classifyError(PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED, -1, false));
        assertEquals(VodErrorRecoveryPolicy.ErrorKind.NON_RECOVERABLE,
                VodErrorRecoveryPolicy.classifyError(PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED, -1, false));
        assertEquals(VodErrorRecoveryPolicy.ErrorKind.NON_RECOVERABLE,
                VodErrorRecoveryPolicy.classifyError(VodErrorRecoveryPolicy.ERROR_CODE_IO_BAD_HTTP_STATUS, 400, false));

        assertFalse(policy.onError(1_000L, VodErrorRecoveryPolicy.ErrorKind.NON_RECOVERABLE).isActionable());

        policy.onManualReloadStarted();
        assertFalse(policy.onError(2_000L, VodErrorRecoveryPolicy.ErrorKind.HTTP_EXPIRED).isActionable());
        policy.onManualReloadFinished();
        assertTrue(policy.onError(3_000L, VodErrorRecoveryPolicy.ErrorKind.HTTP_EXPIRED).isActionable());

        policy.onNewTitleInstalled(4_000L, true, 2);
        assertFalse(policy.onError(5_000L, VodErrorRecoveryPolicy.ErrorKind.HTTP_EXPIRED).isActionable());
    }

    @Test
    public void deadlineUrlParsingHandlesEdgeCases() {
        String url = "https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/a.m4s?e=1&xdeadline=999&deadline=1796452227&sign=abc#frag";
        assertEquals(1796452227L, VodErrorRecoveryPolicy.extractUrlDeadlineSec(url));
        assertFalse(VodErrorRecoveryPolicy.isUrlDeadlineExpired(url, 1796452100L, 30L));
        assertTrue(VodErrorRecoveryPolicy.isUrlDeadlineExpired(url, 1796452197L, 30L));
        assertTrue(VodErrorRecoveryPolicy.isUrlDeadlineExpired(url, 1796452300L, 30L));

        assertEquals(-1L, VodErrorRecoveryPolicy.extractUrlDeadlineSec("https://cdn.example/a.m4s?xdeadline=100"));
        assertEquals(-1L, VodErrorRecoveryPolicy.extractUrlDeadlineSec("https://cdn.example/a.m4s?deadline=bad"));
        assertEquals(-1L, VodErrorRecoveryPolicy.extractUrlDeadlineSec(null));

        assertEquals(VodErrorRecoveryPolicy.ErrorKind.HTTP_EXPIRED,
                VodErrorRecoveryPolicy.classifyError(
                        VodErrorRecoveryPolicy.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT, -1, true));
    }

    // --------------------------------------------------------- StallWatchdog sustained playhead replenishment

    @Test
    public void stallWatchdogRequiresSustainedPlayheadProgressNotFreezePlusBufferGrowth() {
        StallWatchdog watchdog = new StallWatchdog();
        watchdog.onNewTitleInstalled(0L, false, 2);
        watchdog.onPlaybackState(false, true, false, 0L, 0L, 0L);
        watchdog.onPlaybackState(false, true, false, 1_000L, 4_000L, 1 * SECOND);

        // Exhaust mirror switch + URL refresh during an early stall.
        watchdog.onPlaybackState(true, true, false, 1_000L, 4_000L, 2 * SECOND);
        assertEquals(StallWatchdog.Action.SWITCH_MIRROR, watchdog.evaluate(17 * SECOND).action);
        watchdog.onAutoRebuildInstalled(18 * SECOND, 0);

        watchdog.onPlaybackState(true, true, false, 1_000L, 4_000L, 19 * SECOND);
        assertEquals(StallWatchdog.Action.REFRESH_PLAY_URL, watchdog.evaluate(34 * SECOND).action);
        watchdog.onAutoRebuildInstalled(35 * SECOND, 1);
        assertEquals(1, watchdog.getMirrorSwitchesUsed());
        assertEquals(1, watchdog.getUrlRefreshesUsed());

        // Advance once -> 10-minute frozen playhead -> buffer-only advance MUST NOT replenish!
        long t = 40 * SECOND;
        watchdog.onPlaybackState(false, true, false, 2_000L, 5_000L, t);
        watchdog.onPlaybackState(false, true, false, 3_000L, 6_000L, t + 1 * SECOND);
        // Frozen for 10+ minutes, then buffer grows while playhead stays stuck at 3_000ms.
        watchdog.onPlaybackState(false, true, false, 3_000L, 6_000L, t + 5 * MINUTE);
        watchdog.onPlaybackState(false, true, false, 3_000L, 20_000L, t + 11 * MINUTE);
        assertEquals("Buffer-only growth after freeze must not replenish", 1, watchdog.getUrlRefreshesUsed());
        assertEquals(1, watchdog.getMirrorSwitchesUsed());

        // Even a single playhead advance after the 10-minute freeze restarts the streak cleanly.
        watchdog.onPlaybackState(false, true, false, 4_000L, 22_000L, t + 11 * MINUTE + 1 * SECOND);
        assertEquals(1, watchdog.getUrlRefreshesUsed());

        // Now feed continuous 2-second playhead ticks across 10 full minutes -> replenishes!
        long start = t + 12 * MINUTE;
        long pos = 10_000L;
        for (long elapsed = 0L; elapsed <= StallWatchdog.HEALTHY_BUDGET_RESET_MS + 4_000L; elapsed += 2_000L) {
            watchdog.onPlaybackState(false, true, false, pos + elapsed, pos + elapsed + 10_000L, start + elapsed);
        }
        assertEquals(0, watchdog.getMirrorSwitchesUsed());
        assertEquals(0, watchdog.getUrlRefreshesUsed());
    }

    // --------------------------------------------------------- Fragment + Controller + Listener Integration

    @Test
    public void fragmentAutoRecoversOn2HourHttp403AndResumesAtExactPosition() throws Exception {
        Harness h = createInstalledHarness(42L, 99L, 7_306_000L);

        PlaybackException error = http403Exception();
        assertTrue("403 must be accepted for automatic VOD recovery",
                h.fragment.tryRecoverVodPlaybackError(error));
        assertEquals(1, ShadowNetworkManager.wbiCalls);
        assertNotNull(ShadowNetworkManager.lastWbiCallback);

        deliverFreshDash(ShadowNetworkManager.lastWbiCallback,
                "https://upos-fresh.bilivideo.com/v.m4s?deadline=9999999999",
                "https://upos-fresh.bilivideo.com/a.m4s?deadline=9999999999");

        assertNull(h.fragment.controller.reloadSlot.current());
        assertEquals(2, h.setMediaSourceCalls.get()); // 1 initial install + 1 recovery install
        assertEquals(7_306_000L, h.installedStartPosMs.get());
        assertTrue(h.playWhenReady.get());
    }

    @Test
    public void transientReloadFailureRetriesWithinBudgetAndRecoversOnSecondAttempt() throws Exception {
        Harness h = createInstalledHarness(42L, 99L, 7_306_000L);

        assertTrue(h.fragment.tryRecoverVodPlaybackError(http403Exception()));
        assertEquals(1, ShadowNetworkManager.wbiCalls);

        // Attempt 1 network failure -> schedules attempt 2 after 1.5s backoff (still in flight).
        ShadowNetworkManager.lastWbiCallback.onFailure(new IOException("temporary blip"));
        assertNull(h.fragment.controller.reloadSlot.current());
        assertEquals(1, ShadowNetworkManager.wbiCalls);

        Shadows.shadowOf(Looper.getMainLooper()).idleFor(1_500L, TimeUnit.MILLISECONDS);
        assertEquals("Should automatically retry WBI reload on attempt 2", 2, ShadowNetworkManager.wbiCalls);

        // Attempt 2 succeeds -> playback recovers seamlessly.
        deliverFreshDash(ShadowNetworkManager.lastWbiCallback,
                "https://upos-fresh2.bilivideo.com/v.m4s?deadline=9999999999",
                "https://upos-fresh2.bilivideo.com/a.m4s?deadline=9999999999");
        assertEquals(2, h.setMediaSourceCalls.get());
        assertEquals(7_306_000L, h.installedStartPosMs.get());

        // Now verify full exhaustion clears inFlight and does not wedge flags.
        Harness h2 = createInstalledHarness(43L, 100L, 500_000L);
        assertTrue(h2.fragment.tryRecoverVodPlaybackError(http403Exception()));
        ShadowNetworkManager.lastWbiCallback.onFailure(new IOException("offline 1"));
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(1_500L, TimeUnit.MILLISECONDS);
        assertEquals(2, ShadowNetworkManager.wbiCalls);
        ShadowNetworkManager.lastWbiCallback.onFailure(new IOException("offline 2"));
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(4_000L, TimeUnit.MILLISECONDS);
        assertEquals(3, ShadowNetworkManager.wbiCalls);
        ShadowNetworkManager.lastWbiCallback.onFailure(new IOException("offline 3"));
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(10_000L, TimeUnit.MILLISECONDS);
        assertEquals("Must stop after 3 bounded attempts", 3, ShadowNetworkManager.wbiCalls);

        Field policyField = VideoPlayerFragment.class.getDeclaredField("vodErrorRecovery");
        policyField.setAccessible(true);
        VodErrorRecoveryPolicy policy = (VodErrorRecoveryPolicy) policyField.get(h2.fragment);
        assertFalse("vodErrorRecovery must release inFlight after exhaustion", policy.isInFlight());
    }

    @Test
    public void partSwitchCancelsPendingDelayedRecoveryAndRejectsStaleEpisodeError() throws Exception {
        Harness h = createInstalledHarness(42L, 101L, 7_200_000L);

        // Attempt 1 fails -> attempt 2 is queued with 1.5s delay for part A (cid=101).
        assertTrue(h.fragment.tryRecoverVodPlaybackError(http403Exception()));
        assertEquals(1, ShadowNetworkManager.wbiCalls);
        ShadowNetworkManager.lastWbiCallback.onFailure(new IOException("blip"));

        // User selects part B (cid=202) before the 1.5s retry fires.
        h.fragment.controller.currentVideo.setCid(202L);
        h.fragment.controller.requestPlayInfo();
        assertEquals("requestPlayInfo issues normal WBI fetch for cid=202", 2, ShadowNetworkManager.wbiCalls);
        assertEquals(202L, ShadowNetworkManager.lastCid);

        // Advance past the 1.5s backoff: the old part A retry MUST NOT fire or pair cid=202 with 2h position!
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(5_000L, TimeUnit.MILLISECONDS);
        assertEquals("Stale part A delayed retry must be cancelled", 2, ShadowNetworkManager.wbiCalls);

        // A late error from part A while cid=202 is selected MUST be rejected.
        assertFalse("Error while installed cid=101 mismatches currentVideo cid=202 must be rejected",
                h.fragment.tryRecoverVodPlaybackError(http403Exception()));

        Field policyField = VideoPlayerFragment.class.getDeclaredField("vodErrorRecovery");
        policyField.setAccessible(true);
        assertFalse(((VodErrorRecoveryPolicy) policyField.get(h.fragment)).isInFlight());
    }

    @Test
    public void autoRecoveryHonorsSleepAndManualPauseDuringInFlightHttp() throws Exception {
        Harness h = createInstalledHarness(42L, 99L, 7_306_000L);
        assertTrue(h.playWhenReady.get());

        assertTrue(h.fragment.tryRecoverVodPlaybackError(http403Exception()));
        assertEquals(1, ShadowNetworkManager.wbiCalls);

        // User pauses (or sleep timer fires) while the HTTP reload is in flight.
        h.playWhenReady.set(false);
        Field sleepField = VideoPlayerFragment.class.getDeclaredField("sleepPaused");
        sleepField.setAccessible(true);
        sleepField.setBoolean(h.fragment, true);

        deliverFreshDash(ShadowNetworkManager.lastWbiCallback,
                "https://upos-fresh.bilivideo.com/v.m4s?deadline=9999999999",
                "https://upos-fresh.bilivideo.com/a.m4s?deadline=9999999999");

        assertFalse("Auto-recovery must not restart playback paused during HTTP",
                h.playWhenReady.get());
    }

    @Test
    public void briefApi24PauseDefersPendingRetryUntilOnResume() throws Exception {
        Harness h = createInstalledHarness(42L, 99L, 7_306_000L);

        assertTrue(h.fragment.tryRecoverVodPlaybackError(http403Exception()));
        ShadowNetworkManager.lastWbiCallback.onFailure(new IOException("blip"));

        // Activity briefly pauses (without stopping) while the 1.5s retry timer is armed.
        h.activityController.pause();
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(2_000L, TimeUnit.MILLISECONDS);
        assertEquals("Retry must defer while paused instead of running or dropping",
                1, ShadowNetworkManager.wbiCalls);

        // Returning to resumed executes the deferred retry immediately.
        h.activityController.resume();
        assertEquals("Deferred retry must run upon onResume()", 2, ShadowNetworkManager.wbiCalls);
    }

    @Test
    public void playerExoListenerIgnoresNullClearedErrorEvent() throws Exception {
        Harness h = createInstalledHarness(42L, 99L, 7_306_000L);
        h.playerErrorRef.set(null);

        Field toastField = InAppToast.class.getDeclaredField("currentToast");
        toastField.setAccessible(true);
        toastField.set(null, null);

        PlayerExoListener listener = new PlayerExoListener(h.fragment);
        Player.Events clearedErrorEvents = new Player.Events(
                new FlagSet.Builder().add(Player.EVENT_PLAYER_ERROR).build());
        listener.onEvents(h.fakePlayer, clearedErrorEvents);
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertEquals("Null cleared error must not trigger recovery", 0, ShadowNetworkManager.wbiCalls);
        assertNull("Null cleared error must not display a 'null' toast", toastField.get(null));
    }

    @Test
    public void sameCidQualitySwitchSuppressesOldTierErrorAndRejectsLateReloadBothOrders() throws Exception {
        // Order A: user requests a same-CID quality switch (720p -> 1080p); while 1080p is pending,
        // old 720p fails with 403 -> recovery MUST be rejected so no 720p reload is launched.
        Harness h1 = createInstalledHarness(42L, 99L, 1_800_000L);
        h1.fragment.controller.requestPlayInfo();
        assertEquals(1, ShadowNetworkManager.wbiCalls);
        NetResultCallback pending1080pCallback = ShadowNetworkManager.lastWbiCallback;

        assertFalse("Old-tier error during pending same-CID quality switch must be suppressed",
                h1.fragment.tryRecoverVodPlaybackError(http403Exception()));
        assertEquals("No recovery WBI call may leave while normal selection is pending",
                1, ShadowNetworkManager.wbiCalls);

        // 1080p arrives and installs cleanly.
        deliverFreshDash(pending1080pCallback,
                "https://upos-1080p.bilivideo.com/v.m4s?deadline=9999999999",
                "https://upos-1080p.bilivideo.com/a.m4s?deadline=9999999999");
        assertEquals(2, h1.setMediaSourceCalls.get());

        // Order B: 720p error recovery HTTP is already in flight -> user requests 1080p on same CID ->
        // 1080p installs first -> late 720p reload response arrives afterward and MUST be ignored.
        Harness h2 = createInstalledHarness(42L, 99L, 1_800_000L);
        assertTrue(h2.fragment.tryRecoverVodPlaybackError(http403Exception()));
        assertEquals(1, ShadowNetworkManager.wbiCalls);
        NetResultCallback late720pReloadCallback = ShadowNetworkManager.lastWbiCallback;

        h2.fragment.controller.requestPlayInfo();
        assertEquals(2, ShadowNetworkManager.wbiCalls);
        NetResultCallback selected1080pCallback = ShadowNetworkManager.lastWbiCallback;

        // 1080p installs first.
        deliverFreshDash(selected1080pCallback,
                "https://upos-1080p.bilivideo.com/v.m4s?deadline=9999999999",
                "https://upos-1080p.bilivideo.com/a.m4s?deadline=9999999999");
        assertEquals(2, h2.setMediaSourceCalls.get());

        // Late 720p reload arrives after 1080p installed -> MUST NOT overwrite 1080p.
        deliverFreshDash(late720pReloadCallback,
                "https://upos-stale-720p.bilivideo.com/v.m4s?deadline=9999999999",
                "https://upos-stale-720p.bilivideo.com/a.m4s?deadline=9999999999");
        assertEquals("Late 720p reload response must not replace installed 1080p",
                2, h2.setMediaSourceCalls.get());
    }

    @Test
    public void firstFatalErrorDeliveredDuringBriefPauseDefersAndRecoversOnResume() throws Exception {
        Harness h = createInstalledHarness(42L, 99L, 7_306_000L);

        // Pause FIRST (API 24+ brief pause without stop), THEN deliver the first 403 error.
        h.activityController.pause();
        assertTrue("First recoverable error during brief pause must be accepted and deferred",
                h.fragment.tryRecoverVodPlaybackError(http403Exception()));
        assertEquals("Deferred recovery must not issue network reload while paused",
                0, ShadowNetworkManager.wbiCalls);

        // Returning to resumed executes the deferred recovery immediately.
        h.activityController.resume();
        assertEquals("Deferred first-error recovery must run upon onResume()",
                1, ShadowNetworkManager.wbiCalls);
        deliverFreshDash(ShadowNetworkManager.lastWbiCallback,
                "https://upos-fresh.bilivideo.com/v.m4s?deadline=9999999999",
                "https://upos-fresh.bilivideo.com/a.m4s?deadline=9999999999");
        assertEquals(2, h.setMediaSourceCalls.get());
        assertEquals(7_306_000L, h.installedStartPosMs.get());
    }

    @Test
    public void explicitUserPlayClearsSleepPausedAndReenablesRecovery() throws Exception {
        Harness h = createInstalledHarness(42L, 99L, 7_306_000L);
        Field sleepField = VideoPlayerFragment.class.getDeclaredField("sleepPaused");
        sleepField.setAccessible(true);
        sleepField.setBoolean(h.fragment, true);

        assertFalse("Error while sleep-paused must not auto-recover",
                h.fragment.tryRecoverVodPlaybackError(http403Exception()));
        assertEquals(0, ShadowNetworkManager.wbiCalls);

        // Explicit user Play clears sleepPaused latch and restores recovery eligibility.
        h.fragment.onUserExplicitPlay();
        assertFalse(sleepField.getBoolean(h.fragment));
        assertTrue("Error after explicit user Play must recover normally",
                h.fragment.tryRecoverVodPlaybackError(http403Exception()));
        assertEquals(1, ShadowNetworkManager.wbiCalls);
    }

    @Test
    public void terminalPgcFailureDoesNotRetryAndCancelledWbiDoesNotIssueOrdinaryFallback() throws Exception {
        // 1. PGC entitlement / non-zero API rejection is terminal -> zero retries.
        Harness pgc = createInstalledHarness(42L, 99L, 7_306_000L);
        pgc.fragment.controller.currentVideo.setEpid(500L);
        // Reinstall so installedSourceEpid == 500L.
        pgc.fragment.controller.installPlayInfo(dashPlayInfo(
                "https://upos-pgc.bilivideo.com/v.m4s?deadline=100",
                "https://upos-pgc.bilivideo.com/a.m4s?deadline=100"));
        ShadowNetworkManager.reset();

        assertTrue(pgc.fragment.tryRecoverVodPlaybackError(http403Exception()));
        assertEquals(1, ShadowNetworkManager.pgcCalls);
        Base2Response<PlayInfoModel> denied = new Base2Response<>();
        denied.setCode(-10403);
        denied.setMessage("VIP required");
        ShadowNetworkManager.lastPgcCallback.onResponse(denied);

        Shadows.shadowOf(Looper.getMainLooper()).idleFor(10_000L, TimeUnit.MILLISECONDS);
        assertEquals("Terminal PGC API error must not be retried", 1, ShadowNetworkManager.pgcCalls);
        Field policyField = VideoPlayerFragment.class.getDeclaredField("vodErrorRecovery");
        policyField.setAccessible(true);
        assertFalse(((VodErrorRecoveryPolicy) policyField.get(pgc.fragment)).isInFlight());

        // 2. Cancelled WBI reload receiving empty DASH must NOT issue reloadOrdinary fallback.
        Harness ugc = createInstalledHarness(42L, 101L, 3_600_000L);
        assertTrue(ugc.fragment.tryRecoverVodPlaybackError(http403Exception()));
        NetResultCallback cancelledWbiCb = ShadowNetworkManager.lastWbiCallback;

        // Episode switch cancels the reload slot.
        ugc.fragment.controller.currentVideo.setCid(202L);
        ugc.fragment.controller.requestPlayInfo();
        ShadowNetworkManager.ordinaryCalls = 0;

        BaseResponse<PlayInfoModel> noDash = new BaseResponse<>();
        noDash.setCode(0);
        noDash.setData(new PlayInfoModel());
        cancelledWbiCb.onResponse(noDash);
        assertEquals("Cancelled WBI reload must not issue an ordinary fallback request",
                0, ShadowNetworkManager.ordinaryCalls);
    }

    @Test
    public void failedEpisodeSwitchBlocksManualCodecAndAudioTrackRelabeling() {
        // Install PGC episode A with multiple codecs and audio tracks.
        Harness h = createInstalledHarness(100L, 1001L, 1_800_000L);
        h.fragment.controller.currentVideo.setEpid(501L);
        PlayInfoModel episodeA = multiTrackDashPlayInfo(
                "https://upos-epA.bilivideo.com/avc.m4s?deadline=100",
                "https://upos-epA.bilivideo.com/hevc.m4s?deadline=100",
                "https://upos-epA.bilivideo.com/a192.m4s?deadline=100",
                "https://upos-epA.bilivideo.com/a132.m4s?deadline=100");
        h.fragment.controller.installPlayInfo(episodeA);
        assertTrue(h.fragment.controller.availableVideoCodecs.size() >= 2);
        assertTrue(h.fragment.controller.availableAudioQualities.size() >= 2);
        VideoCodecEnum initialCodec = h.fragment.controller.preferredVideoCodec;
        AudioQuality initialAudio = h.fragment.controller.selectedAudioQuality;
        int installedCountAfterA = h.setMediaSourceCalls.get();
        ShadowNetworkManager.reset();

        // Select PGC episode B (mutating currentVideo to B) and fail B's request,
        // which settles ordinaryStage while leaving A's DASH tracks/menus intact.
        VideoModel episodeB = new VideoModel();
        episodeB.setAid(200L);
        episodeB.setCid(2002L);
        episodeB.setEpid(502L);
        episodeB.setBvid("BV1epB");
        h.fragment.controller.currentVideo = episodeB;
        h.fragment.controller.requestPlayInfo();
        assertEquals(1, ShadowNetworkManager.pgcCalls);
        Base2Response<PlayInfoModel> failedB = new Base2Response<>();
        failedB.setCode(-10403);
        failedB.setMessage("Episode B unavailable");
        ShadowNetworkManager.lastPgcCallback.onResponse(failedB);
        assertFalse("Episode B failure settles pending normal selection",
                h.fragment.controller.hasPendingNormalSelection());
        ShadowNetworkManager.reset();

        // Choosing a codec or audio track from A's stale menus must NOT install A's tracks
        // or relabel A's installed identity as B.
        VideoPlayerFragment.switchVideoCodec(h.fragment, 1);
        VideoPlayerFragment.switchAudioTrack(h.fragment, 1);

        assertEquals("Manual codec/audio change after failed episode B must not install A's tracks",
                installedCountAfterA, h.setMediaSourceCalls.get());
        assertEquals("preferredVideoCodec must remain unchanged",
                initialCodec, h.fragment.controller.preferredVideoCodec);
        assertEquals("selectedAudioQuality must remain unchanged",
                initialAudio, h.fragment.controller.selectedAudioQuality);

        // A subsequent 403 on A must still be rejected rather than reloading B at A's position.
        assertFalse("Episode A error must not trigger recovery for failed episode B",
                h.fragment.tryRecoverVodPlaybackError(http403Exception()));
        assertEquals(0, ShadowNetworkManager.pgcCalls);
        assertEquals(0, ShadowNetworkManager.wbiCalls);
    }

    @Test
    public void retrofitHttp503DuringPgcAndOrdinaryReloadRetriesAndResumesAtCapturedPosition() throws Exception {
        // 1. PGC reload through real Retrofit + NetworkManager: HTTP 503 -> backoff retry -> HTTP 200.
        Harness pgc = createInstalledHarness(42L, 99L, 7_200_000L);
        pgc.fragment.controller.currentVideo.setEpid(500L);
        pgc.fragment.controller.installPlayInfo(dashPlayInfo(
                "https://upos-pgc-old.bilivideo.com/v.m4s?deadline=100",
                "https://upos-pgc-old.bilivideo.com/a.m4s?deadline=100"));
        int pgcBaseInstalls = pgc.setMediaSourceCalls.get();

        Deque<StubHttpResponse> pgcQueue = new ArrayDeque<>();
        pgcQueue.add(new StubHttpResponse(503, "text/html", "<html>503 Service Unavailable</html>"));
        pgcQueue.add(new StubHttpResponse(200, "application/json",
                "{\"code\":0,\"message\":\"success\",\"result\":{\"quality\":80,"
                        + "\"accept_quality\":[80],\"dash\":{\"video\":[{\"id\":80,\"codecid\":7,"
                        + "\"base_url\":\"https://upos-pgc-fresh.bilivideo.com/v.m4s?deadline=9999999999\"}],"
                        + "\"audio\":[{\"id\":30280,"
                        + "\"base_url\":\"https://upos-pgc-fresh.bilivideo.com/a.m4s?deadline=9999999999\"}]}}}"));
        ApiService pgcApi = stubRetrofitApi(pgcQueue);
        NetworkManager pgcNet = pgc.fragment.controller.network();
        Object savedPgcService = swapNetService(pgcNet, pgcApi);
        try {
            ShadowNetworkManager.reset();
            ShadowNetworkManager.passthroughToReal = true;

            assertTrue(pgc.fragment.tryRecoverVodPlaybackError(http403Exception()));
            assertEquals("First PGC reload attempt hit HTTP 503", 1, ShadowNetworkManager.pgcCalls);
            assertEquals("HTTP 503 must not install any source", pgcBaseInstalls, pgc.setMediaSourceCalls.get());

            Shadows.shadowOf(Looper.getMainLooper()).idleFor(1_500L, TimeUnit.MILLISECONDS);
            assertEquals("Transient HTTP 503 must schedule and run retry #2", 2, ShadowNetworkManager.pgcCalls);
            assertEquals("Retry #2 HTTP 200 must install refreshed source",
                    pgcBaseInstalls + 1, pgc.setMediaSourceCalls.get());
            assertEquals("Playback must resume at exact captured 2h position",
                    7_200_000L, pgc.installedStartPosMs.get());
            assertTrue("Recovered playback must call play()", pgc.playCalls.get() > 0);
        } finally {
            swapNetService(pgcNet, savedPgcService);
            ShadowNetworkManager.passthroughToReal = false;
        }

        // 2. Ordinary reload through real Retrofit + NetworkManager: WBI no-DASH -> ordinary HTTP 503 -> retry -> HTTP 200.
        Harness ugc = createInstalledHarness(77L, 888L, 5_400_000L);
        int ugcBaseInstalls = ugc.setMediaSourceCalls.get();
        Deque<StubHttpResponse> ugcQueue = new ArrayDeque<>();
        // Attempt 1: WBI returns code=0 without DASH -> falls back to ordinary -> ordinary returns HTTP 503.
        ugcQueue.add(new StubHttpResponse(200, "application/json", "{\"code\":0,\"data\":{}}"));
        ugcQueue.add(new StubHttpResponse(503, "text/plain", "Service Unavailable"));
        // Attempt 2: WBI returns code=0 without DASH -> ordinary returns HTTP 200 with fresh DASH.
        ugcQueue.add(new StubHttpResponse(200, "application/json", "{\"code\":0,\"data\":{}}"));
        ugcQueue.add(new StubHttpResponse(200, "application/json",
                "{\"code\":0,\"data\":{\"quality\":80,\"accept_quality\":[80],"
                        + "\"dash\":{\"video\":[{\"id\":80,\"codecid\":7,"
                        + "\"base_url\":\"https://upos-ord-fresh.bilivideo.com/v.m4s?deadline=9999999999\"}],"
                        + "\"audio\":[{\"id\":30280,"
                        + "\"base_url\":\"https://upos-ord-fresh.bilivideo.com/a.m4s?deadline=9999999999\"}]}}}"));
        ApiService ugcApi = stubRetrofitApi(ugcQueue);
        NetworkManager ugcNet = ugc.fragment.controller.network();
        Object savedUgcService = swapNetService(ugcNet, ugcApi);
        setWbiKeys(ugcNet, "7cd084941338484aae1ad9425b84077c", "4932caff0ff746eab6f01bf08b70ac45");
        try {
            ShadowNetworkManager.reset();
            ShadowNetworkManager.passthroughToReal = true;

            assertTrue(ugc.fragment.tryRecoverVodPlaybackError(http403Exception()));
            assertEquals(1, ShadowNetworkManager.wbiCalls);
            assertEquals("First ordinary fallback hit HTTP 503", 1, ShadowNetworkManager.ordinaryCalls);
            assertEquals(ugcBaseInstalls, ugc.setMediaSourceCalls.get());

            Shadows.shadowOf(Looper.getMainLooper()).idleFor(1_500L, TimeUnit.MILLISECONDS);
            assertEquals(2, ShadowNetworkManager.wbiCalls);
            assertEquals("Ordinary HTTP 503 must retry within budget", 2, ShadowNetworkManager.ordinaryCalls);
            assertEquals(ugcBaseInstalls + 1, ugc.setMediaSourceCalls.get());
            assertEquals(5_400_000L, ugc.installedStartPosMs.get());
        } finally {
            swapNetService(ugcNet, savedUgcService);
            ShadowNetworkManager.passthroughToReal = false;
        }

        // 3. Real Retrofit HTTP 403 on PGC reload stays terminal (zero retries).
        Harness denied = createInstalledHarness(42L, 199L, 3_600_000L);
        denied.fragment.controller.currentVideo.setEpid(600L);
        denied.fragment.controller.installPlayInfo(dashPlayInfo(
                "https://upos-pgc-old.bilivideo.com/v.m4s?deadline=100",
                "https://upos-pgc-old.bilivideo.com/a.m4s?deadline=100"));
        Deque<StubHttpResponse> deniedQueue = new ArrayDeque<>();
        deniedQueue.add(new StubHttpResponse(403, "application/json", "{\"code\":-403,\"message\":\"Forbidden\"}"));
        ApiService deniedApi = stubRetrofitApi(deniedQueue);
        NetworkManager deniedNet = denied.fragment.controller.network();
        Object savedDeniedService = swapNetService(deniedNet, deniedApi);
        try {
            ShadowNetworkManager.reset();
            ShadowNetworkManager.passthroughToReal = true;

            assertTrue(denied.fragment.tryRecoverVodPlaybackError(http403Exception()));
            assertEquals(1, ShadowNetworkManager.pgcCalls);
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(10_000L, TimeUnit.MILLISECONDS);
            assertEquals("HTTP 403 play-info rejection must stay terminal with zero retries",
                    1, ShadowNetworkManager.pgcCalls);
        } finally {
            swapNetService(deniedNet, savedDeniedService);
            ShadowNetworkManager.passthroughToReal = false;
        }
    }

    @Test
    public void wbiHttp503FallsBackToOrdinaryPlayInfoOnInitialPlayAndReload() throws Exception {
        // 1. Initial playback: WBI HTTP 503 through real Retrofit + NetworkManager must
        // fall back to ordinary play-info HTTP 200 and install playback.
        Harness initial = createInstalledHarness(501L, 5001L, 0L);
        int baseInstalls = initial.setMediaSourceCalls.get();
        Deque<StubHttpResponse> initQueue = new ArrayDeque<>();
        initQueue.add(new StubHttpResponse(503, "text/plain", "WBI Service Unavailable"));
        initQueue.add(new StubHttpResponse(200, "application/json",
                "{\"code\":0,\"data\":{\"quality\":80,\"accept_quality\":[80],"
                        + "\"dash\":{\"video\":[{\"id\":80,\"codecid\":7,"
                        + "\"base_url\":\"https://upos-init-ord.bilivideo.com/v.m4s?deadline=9999999999\"}],"
                        + "\"audio\":[{\"id\":30280,"
                        + "\"base_url\":\"https://upos-init-ord.bilivideo.com/a.m4s?deadline=9999999999\"}]}}}"));
        ApiService initApi = stubRetrofitApi(initQueue);
        NetworkManager initNet = initial.fragment.controller.network();
        Object savedInitService = swapNetService(initNet, initApi);
        setWbiKeys(initNet, "7cd084941338484aae1ad9425b84077c", "4932caff0ff746eab6f01bf08b70ac45");
        try {
            ShadowNetworkManager.reset();
            ShadowNetworkManager.passthroughToReal = true;

            initial.fragment.controller.requestWbiPlayInfo();
            assertEquals("Initial playback calls WBI first", 1, ShadowNetworkManager.wbiCalls);
            assertEquals("WBI HTTP 503 must fall back to ordinary endpoint", 1, ShadowNetworkManager.ordinaryCalls);
            assertEquals("Ordinary HTTP 200 fallback must install playback",
                    baseInstalls + 1, initial.setMediaSourceCalls.get());
            assertFalse("Ordinary request stage must settle after fallback install",
                    initial.fragment.controller.hasPendingNormalSelection());
        } finally {
            swapNetService(initNet, savedInitService);
            ShadowNetworkManager.passthroughToReal = false;
        }

        // 2. Reload recovery: WBI HTTP 503 through real Retrofit + NetworkManager must
        // also fall back immediately to ordinary HTTP 200 and resume at captured position.
        Harness reload = createInstalledHarness(502L, 5002L, 6_600_000L);
        int reloadBaseInstalls = reload.setMediaSourceCalls.get();
        Deque<StubHttpResponse> reloadQueue = new ArrayDeque<>();
        reloadQueue.add(new StubHttpResponse(503, "text/plain", "WBI Reload 503"));
        reloadQueue.add(new StubHttpResponse(200, "application/json",
                "{\"code\":0,\"data\":{\"quality\":80,\"accept_quality\":[80],"
                        + "\"dash\":{\"video\":[{\"id\":80,\"codecid\":7,"
                        + "\"base_url\":\"https://upos-reload-ord.bilivideo.com/v.m4s?deadline=9999999999\"}],"
                        + "\"audio\":[{\"id\":30280,"
                        + "\"base_url\":\"https://upos-reload-ord.bilivideo.com/a.m4s?deadline=9999999999\"}]}}}"));
        ApiService reloadApi = stubRetrofitApi(reloadQueue);
        NetworkManager reloadNet = reload.fragment.controller.network();
        Object savedReloadService = swapNetService(reloadNet, reloadApi);
        setWbiKeys(reloadNet, "7cd084941338484aae1ad9425b84077c", "4932caff0ff746eab6f01bf08b70ac45");
        try {
            ShadowNetworkManager.reset();
            ShadowNetworkManager.passthroughToReal = true;

            assertTrue(reload.fragment.tryRecoverVodPlaybackError(http403Exception()));
            assertEquals("Reload calls WBI first", 1, ShadowNetworkManager.wbiCalls);
            assertEquals("WBI reload HTTP 503 must fall back to ordinary endpoint",
                    1, ShadowNetworkManager.ordinaryCalls);
            assertEquals("Ordinary reload HTTP 200 must reinstall stream immediately",
                    reloadBaseInstalls + 1, reload.setMediaSourceCalls.get());
            assertEquals("Reload fallback must resume at captured position",
                    6_600_000L, reload.installedStartPosMs.get());
        } finally {
            swapNetService(reloadNet, savedReloadService);
            ShadowNetworkManager.passthroughToReal = false;
        }

        // 3. Stale WBI HTTP 503 on initial play must NOT trigger an ordinary fallback.
        ShadowNetworkManager.reset();
        ShadowNetworkManager.passthroughToReal = false;
        initial.fragment.controller.requestWbiPlayInfo();
        com.xx.blbl.network.NetResultCallback<BaseResponse<PlayInfoModel>> staleWbiCb =
                ShadowNetworkManager.lastWbiCallback;
        // Supersede with a newer part request.
        initial.fragment.controller.currentVideo.setCid(5099L);
        initial.fragment.controller.requestWbiPlayInfo();
        assertEquals(0, ShadowNetworkManager.ordinaryCalls);
        staleWbiCb.onFailure(new retrofit2.HttpException(
                retrofit2.Response.error(503,
                        okhttp3.ResponseBody.create(okhttp3.MediaType.parse("text/plain"), "stale"))));
        assertEquals("Superseded WBI HTTP 503 must not trigger ordinary fallback",
                0, ShadowNetworkManager.ordinaryCalls);
    }

    // --------------------------------------------------------- helpers

    private static final class StubHttpResponse {
        final int code;
        final String contentType;
        final String body;

        StubHttpResponse(int code, String contentType, String body) {
            this.code = code;
            this.contentType = contentType;
            this.body = body;
        }
    }

    private static ApiService stubRetrofitApi(Deque<StubHttpResponse> queue) {
        AbstractExecutorService directExecutor = new AbstractExecutorService() {
            private volatile boolean shutdown;
            @Override public void shutdown() { shutdown = true; }
            @Override public List<Runnable> shutdownNow() { shutdown = true; return Collections.emptyList(); }
            @Override public boolean isShutdown() { return shutdown; }
            @Override public boolean isTerminated() { return shutdown; }
            @Override public boolean awaitTermination(long timeout, TimeUnit unit) { return true; }
            @Override public void execute(Runnable command) { command.run(); }
        };
        OkHttpClient client = new OkHttpClient.Builder()
                .dispatcher(new Dispatcher(directExecutor))
                .addInterceptor(chain -> {
                    String path = chain.request().url().encodedPath();
                    if (!path.contains("playurl")) {
                        return new okhttp3.Response.Builder()
                                .request(chain.request())
                                .protocol(Protocol.HTTP_1_1)
                                .code(200)
                                .message("OK")
                                .body(ResponseBody.create(MediaType.parse("application/json"), "{\"code\":0}"))
                                .build();
                    }
                    StubHttpResponse next = queue.poll();
                    if (next == null) {
                        throw new AssertionError("Unexpected HTTP request: " + chain.request().url());
                    }
                    return new okhttp3.Response.Builder()
                            .request(chain.request())
                            .protocol(Protocol.HTTP_1_1)
                            .code(next.code)
                            .message("HTTP " + next.code)
                            .body(ResponseBody.create(MediaType.parse(next.contentType), next.body))
                            .build();
                })
                .build();
        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl("https://api.bilibili.com/")
                .client(client)
                .callbackExecutor(Runnable::run)
                .addConverterFactory(GsonConverterFactory.create())
                .build();
        return retrofit.create(ApiService.class);
    }

    private static Object swapNetService(NetworkManager net, Object replacement) throws Exception {
        Field f = NetworkManager.class.getDeclaredField("netService");
        f.setAccessible(true);
        Object previous = f.get(net);
        f.set(net, replacement);
        return previous;
    }

    private static void setWbiKeys(NetworkManager net, String imgKey, String subKey) throws Exception {
        Field img = NetworkManager.class.getDeclaredField("wbiImageKey");
        img.setAccessible(true);
        img.set(net, imgKey);
        Field sub = NetworkManager.class.getDeclaredField("wbiSubKey");
        sub.setAccessible(true);
        sub.set(net, subKey);
    }

    private static PlayInfoModel multiTrackDashPlayInfo(
            String avcUrl, String hevcUrl, String audio192Url, String audio132Url) {
        DashMediaModel avc = new DashMediaModel();
        avc.setId(80);
        avc.setCodecid(VideoCodecEnum.AVC.getCode());
        avc.setCodecs("avc1.640032");
        avc.setBase_url(avcUrl);
        avc.setBackup_url(new ArrayList<>());

        DashMediaModel hevc = new DashMediaModel();
        hevc.setId(80);
        hevc.setCodecid(VideoCodecEnum.HEVC.getCode());
        hevc.setCodecs("hev1.1.6.L120.90");
        hevc.setBase_url(hevcUrl);
        hevc.setBackup_url(new ArrayList<>());

        DashMediaModel a192 = new DashMediaModel();
        a192.setId(30280);
        a192.setBase_url(audio192Url);
        a192.setBackup_url(new ArrayList<>());

        DashMediaModel a132 = new DashMediaModel();
        a132.setId(30232);
        a132.setBase_url(audio132Url);
        a132.setBackup_url(new ArrayList<>());

        DashInfoModel dash = new DashInfoModel();
        dash.setVideo(new ArrayList<>(Arrays.asList(avc, hevc)));
        dash.setAudio(new ArrayList<>(Arrays.asList(a192, a132)));

        PlayInfoModel info = new PlayInfoModel();
        info.setQuality(80);
        info.setAccept_quality(new ArrayList<>(Collections.singletonList(80)));
        info.setDash(dash);
        return info;
    }

    private static final class Harness {
        final ActivityController<FragmentActivity> activityController;
        final VideoPlayerFragment fragment;
        ExoPlayer fakePlayer;
        final AtomicLong currentPosMs = new AtomicLong();
        final AtomicLong installedStartPosMs = new AtomicLong(-1L);
        final AtomicInteger setMediaSourceCalls = new AtomicInteger();
        final AtomicInteger playCalls = new AtomicInteger();
        final AtomicBoolean playWhenReady = new AtomicBoolean(true);
        final AtomicReference<PlaybackException> playerErrorRef = new AtomicReference<>(null);

        Harness(ActivityController<FragmentActivity> activityController,
                VideoPlayerFragment fragment) {
            this.activityController = activityController;
            this.fragment = fragment;
        }
    }

    private static Harness createInstalledHarness(long aid, long cid, long positionMs) {
        ShadowNetworkManager.reset();
        ActivityController<FragmentActivity> controller = Robolectric.buildActivity(FragmentActivity.class).setup();
        VideoPlayerFragment fragment = new VideoPlayerFragment();
        controller.get().getSupportFragmentManager().beginTransaction().add(fragment, "player").commitNow();

        VideoModel video = new VideoModel();
        video.setAid(aid);
        video.setCid(cid);
        video.setBvid("BV1longvideo");
        fragment.controller.currentVideo = video;
        fragment.controller.playbackType = 0;

        Harness h = new Harness(controller, fragment);
        h.currentPosMs.set(positionMs);
        h.fakePlayer = fakeExoPlayer(h);
        fragment.player = h.fakePlayer;

        // Install an initial DASH source through the real applyPlayInfo path so
        // installedSourceAid/Cid/Epid and vodErrorRecovery are populated identically to runtime.
        PlayInfoModel initial = dashPlayInfo(
                "https://upos-init.bilivideo.com/v.m4s?deadline=100",
                "https://upos-init.bilivideo.com/a.m4s?deadline=100");
        fragment.controller.installPlayInfo(initial);
        ShadowNetworkManager.reset();
        return h;
    }

    private static PlaybackException http403Exception() {
        DataSpec spec = new DataSpec(Uri.parse("https://upos.bilivideo.com/v.m4s?deadline=100"));
        HttpDataSource.InvalidResponseCodeException http403 =
                new HttpDataSource.InvalidResponseCodeException(
                        403, "Forbidden", null, Collections.emptyMap(), spec, new byte[0]);
        return new PlaybackException("Source error", http403, PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS);
    }

    private static void deliverFreshDash(NetResultCallback cb, String videoUrl, String audioUrl) {
        BaseResponse<PlayInfoModel> resp = new BaseResponse<>();
        resp.setCode(0);
        resp.setData(dashPlayInfo(videoUrl, audioUrl));
        cb.onResponse(resp);
    }

    private static PlayInfoModel dashPlayInfo(String videoUrl, String audioUrl) {
        DashMediaModel v = new DashMediaModel();
        v.setId(80);
        v.setCodecid(VideoCodecEnum.AVC.getCode());
        v.setBase_url(videoUrl);
        v.setBackup_url(new ArrayList<>());

        DashMediaModel a = new DashMediaModel();
        a.setId(30280);
        a.setBase_url(audioUrl);
        a.setBackup_url(new ArrayList<>());

        DashInfoModel dash = new DashInfoModel();
        dash.setVideo(new ArrayList<>(Collections.singletonList(v)));
        dash.setAudio(new ArrayList<>(Collections.singletonList(a)));

        PlayInfoModel info = new PlayInfoModel();
        info.setQuality(80);
        info.setAccept_quality(new ArrayList<>(Arrays.asList(80)));
        info.setDash(dash);
        return info;
    }

    private static ExoPlayer fakeExoPlayer(Harness h) {
        return (ExoPlayer) Proxy.newProxyInstance(
                ExoPlayer.class.getClassLoader(),
                new Class<?>[]{ExoPlayer.class},
                new InvocationHandler() {
                    private PlaybackParameters params = new PlaybackParameters(1.0f);

                    @Override
                    public Object invoke(Object proxy, Method method, Object[] args) {
                        String name = method.getName();
                        if ("getCurrentMediaItemIndex".equals(name)) return 0;
                        if ("getContentPosition".equals(name) || "getCurrentPosition".equals(name)) {
                            return h.currentPosMs.get();
                        }
                        if ("getBufferedPosition".equals(name)) return h.currentPosMs.get();
                        if ("getDuration".equals(name)) return 10_000_000L;
                        if ("getCurrentTimeline".equals(name)) return Timeline.EMPTY;
                        if ("getPlaybackParameters".equals(name)) return params;
                        if ("setPlaybackParameters".equals(name) && args != null && args.length == 1) {
                            params = (PlaybackParameters) args[0];
                            return null;
                        }
                        if ("getPlayWhenReady".equals(name)) return h.playWhenReady.get();
                        if ("setPlayWhenReady".equals(name) && args != null && args.length == 1) {
                            h.playWhenReady.set((Boolean) args[0]);
                            return null;
                        }
                        if ("getPlayerError".equals(name)) return h.playerErrorRef.get();
                        if ("getPlaybackState".equals(name)) return Player.STATE_IDLE;
                        if ("isPlaying".equals(name)) return false;
                        if ("setMediaSource".equals(name)) {
                            h.setMediaSourceCalls.incrementAndGet();
                            if (args != null && args.length == 2 && args[1] instanceof Long) {
                                h.installedStartPosMs.set((Long) args[1]);
                            }
                            return null;
                        }
                        if ("play".equals(name)) {
                            h.playWhenReady.set(true);
                            h.playCalls.incrementAndGet();
                            return null;
                        }
                        if ("getMediaItemCount".equals(name)) return 1;
                        Class<?> ret = method.getReturnType();
                        if (ret == boolean.class) return false;
                        if (ret == int.class) return 0;
                        if (ret == long.class) return 0L;
                        if (ret == float.class) return 0f;
                        return null;
                    }
                });
    }
}
