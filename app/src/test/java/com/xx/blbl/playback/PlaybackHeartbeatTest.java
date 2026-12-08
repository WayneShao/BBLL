package com.xx.blbl.playback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;
import com.franmontiel.persistentcookiejar.persistence.SerializableCookie;
import com.franmontiel.persistentcookiejar.persistence.SharedPrefsCookiePersistor;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.network.ApiService;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.network.response.BaseResponse;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import okhttp3.Cookie;
import okhttp3.FormBody;
import okhttp3.Request;
import okio.Timeout;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.koin.core.context.GlobalContext;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PlaybackHeartbeatTest {

    @After
    public void tearDownKoin() {
        GlobalContext.INSTANCE.stopKoin();
    }

    @Test
    public void web15SecondCadenceBoundaryAndNoCatchUpBurst() {
        PlaybackHeartbeatPolicy policy = new PlaybackHeartbeatPolicy();
        policy.onVisitStarted("100:200:0:0", 1_765_000_000L);

        // First playing tick emits START (1)
        PlaybackHeartbeatPolicy.Emission start = policy.onPlayingTick(500L, 600_000L, 10_000L);
        assertNotNull(start);
        assertEquals(0L, start.playedTimeSec);
        assertEquals(PlaybackHeartbeatPolicy.PLAY_TYPE_START, start.playType);
        assertEquals(1_765_000_000L, start.startTsSec);

        // 14,999ms later -> must NOT fire
        assertNull(policy.onPlayingTick(15_499L, 600_000L, 24_999L));

        // Exactly 15,000ms later -> fires ONGOING (0)
        PlaybackHeartbeatPolicy.Emission tick1 = policy.onPlayingTick(15_500L, 600_000L, 25_000L);
        assertNotNull(tick1);
        assertEquals(15L, tick1.playedTimeSec);
        assertEquals(PlaybackHeartbeatPolicy.PLAY_TYPE_ONGOING, tick1.playType);
        assertEquals(1_765_000_000L, tick1.startTsSec);

        // Long stall (50s elapsed before next playing tick): fires ONCE, then waits full 15s (no burst!)
        PlaybackHeartbeatPolicy.Emission afterStall = policy.onPlayingTick(42_000L, 600_000L, 75_000L);
        assertNotNull(afterStall);
        assertEquals(42L, afterStall.playedTimeSec);
        assertEquals(PlaybackHeartbeatPolicy.PLAY_TYPE_ONGOING, afterStall.playType);

        assertNull(policy.onPlayingTick(43_000L, 600_000L, 76_000L));
        assertNull(policy.onPlayingTick(56_000L, 600_000L, 89_999L));
        PlaybackHeartbeatPolicy.Emission nextRegular = policy.onPlayingTick(57_000L, 600_000L, 90_000L);
        assertNotNull(nextRegular);
        assertEquals(57L, nextRegular.playedTimeSec);
    }

    @Test
    public void genuinePauseResumeVsBufferingAndDeduplicatedTeardown() {
        PlaybackHeartbeatPolicy policy = new PlaybackHeartbeatPolicy();
        policy.onVisitStarted("100:200:0:0", 1_765_000_100L);

        // Unstarted visit flush emits nothing
        assertNull(policy.onFlushBeforeExitOrSwitch(0L, 300_000L, 1_000L));

        // Start playback
        assertEquals(PlaybackHeartbeatPolicy.PLAY_TYPE_START,
                policy.onPlayingTick(1_000L, 300_000L, 2_000L).playType);

        // Buffering does NOT call onGenuinePause -> resuming playback 3s later emits nothing (not RESUME)
        assertNull(policy.onPlayingTick(4_000L, 300_000L, 5_000L));

        // Genuine pause emits PAUSE (2)
        PlaybackHeartbeatPolicy.Emission pause = policy.onGenuinePause(8_400L, 300_000L, 9_000L);
        assertNotNull(pause);
        assertEquals(8L, pause.playedTimeSec);
        assertEquals(PlaybackHeartbeatPolicy.PLAY_TYPE_PAUSE, pause.playType);

        // Duplicate pause / teardown chain at same second emits NOTHING
        assertNull(policy.onGenuinePause(8_900L, 300_000L, 9_200L));
        assertNull(policy.onFlushBeforeExitOrSwitch(8_500L, 300_000L, 9_500L));

        // Resume emits RESUME (3) immediately
        PlaybackHeartbeatPolicy.Emission resume = policy.onPlayingTick(9_000L, 300_000L, 15_000L);
        assertNotNull(resume);
        assertEquals(9L, resume.playedTimeSec);
        assertEquals(PlaybackHeartbeatPolicy.PLAY_TYPE_RESUME, resume.playType);

        // Exit chain: Back -> onStop -> onDestroyView flushes ONLY ONCE
        PlaybackHeartbeatPolicy.Emission exit1 = policy.onFlushBeforeExitOrSwitch(21_300L, 300_000L, 27_000L);
        assertNotNull(exit1);
        assertEquals(21L, exit1.playedTimeSec);
        assertEquals(PlaybackHeartbeatPolicy.PLAY_TYPE_PAUSE, exit1.playType);
        assertNull(policy.onFlushBeforeExitOrSwitch(21_300L, 300_000L, 27_100L));
        assertNull(policy.onFlushBeforeExitOrSwitch(21_300L, 300_000L, 27_200L));
    }

    @Test
    public void userSeekReportsImmediatelyResetsDeadlineAndAllowsPausedSeek() {
        PlaybackHeartbeatPolicy policy = new PlaybackHeartbeatPolicy();
        policy.onVisitStarted("100:200:0:0", 1_765_000_200L);

        assertNotNull(policy.onPlayingTick(1_000L, 600_000L, 1_000L));

        // Confirmed forward seek resets 15s deadline
        PlaybackHeartbeatPolicy.Emission seek1 = policy.onUserSeek(120_500L, 600_000L, 5_000L);
        assertNotNull(seek1);
        assertEquals(120L, seek1.playedTimeSec);
        assertEquals(PlaybackHeartbeatPolicy.PLAY_TYPE_ONGOING, seek1.playType);

        // Same-second burst within <1s is deduplicated
        assertNull(policy.onUserSeek(120_900L, 600_000L, 5_400L));

        // Next periodic tick waits full 15s from 5_000ms (at 20_000ms, not 16_000ms)
        assertNull(policy.onPlayingTick(134_000L, 600_000L, 19_999L));
        PlaybackHeartbeatPolicy.Emission afterSeekPeriodic =
                policy.onPlayingTick(135_000L, 600_000L, 20_000L);
        assertNotNull(afterSeekPeriodic);
        assertEquals(135L, afterSeekPeriodic.playedTimeSec);

        // Paused backward seek still reports updated position
        assertNotNull(policy.onGenuinePause(140_000L, 600_000L, 25_000L));
        PlaybackHeartbeatPolicy.Emission pausedSeek = policy.onUserSeek(30_000L, 600_000L, 28_000L);
        assertNotNull(pausedSeek);
        assertEquals(30L, pausedSeek.playedTimeSec);
    }

    @Test
    public void completionSendsMinusOneLatchesAcrossTeardownAndResetsOnReplay() {
        PlaybackHeartbeatPolicy policy = new PlaybackHeartbeatPolicy();
        policy.onVisitStarted("100:200:0:0", 1_765_000_300L);
        assertNotNull(policy.onPlayingTick(1_000L, 60_000L, 1_000L));

        PlaybackHeartbeatPolicy.Emission done = policy.onCompleted(61_000L);
        assertNotNull(done);
        assertEquals(PlaybackHeartbeatPolicy.PLAYED_TIME_COMPLETED, done.playedTimeSec);
        assertEquals(PlaybackHeartbeatPolicy.PLAY_TYPE_PAUSE, done.playType);
        assertTrue(policy.isCompleted());

        // Second completion or exit flush must NOT overwrite -1
        assertNull(policy.onCompleted(61_100L));
        assertNull(policy.onFlushBeforeExitOrSwitch(60_000L, 60_000L, 61_200L));

        // Explicit replay from 0s clears completion latch and emits fresh START
        PlaybackHeartbeatPolicy.Emission replay = policy.onPlayingTick(0L, 60_000L, 65_000L);
        assertNotNull(replay);
        assertFalse(policy.isCompleted());
        assertEquals(0L, replay.playedTimeSec);
        assertEquals(PlaybackHeartbeatPolicy.PLAY_TYPE_START, replay.playType);
    }

    @Test
    public void sameVisitReloadPreservesCadenceWhileNewPartResets() {
        PlaybackHeartbeatPolicy policy = new PlaybackHeartbeatPolicy();
        policy.onVisitStarted("100:200:0:0", 1_765_000_400L);
        assertNotNull(policy.onPlayingTick(1_000L, 600_000L, 1_000L));

        // Same part reinstalled (quality/CDN/decoder rebuild) -> retains startTs & deadline
        policy.onVisitStarted("100:200:0:0", 1_765_000_999L);
        assertEquals(1_765_000_400L, policy.getStartTsSec());
        assertNull(policy.onPlayingTick(10_000L, 600_000L, 10_000L));
        PlaybackHeartbeatPolicy.Emission periodic = policy.onPlayingTick(16_000L, 600_000L, 16_000L);
        assertNotNull(periodic);
        assertEquals(PlaybackHeartbeatPolicy.PLAY_TYPE_ONGOING, periodic.playType);
        assertEquals(1_765_000_400L, periodic.startTsSec);

        // Switching to a new part resets state & captures fresh startTsSec
        policy.onVisitStarted("100:201:0:0", 1_765_001_000L);
        PlaybackHeartbeatPolicy.Emission newPartStart = policy.onPlayingTick(0L, 600_000L, 17_000L);
        assertNotNull(newPartStart);
        assertEquals(PlaybackHeartbeatPolicy.PLAY_TYPE_START, newPartStart.playType);
        assertEquals(1_765_001_000L, newPartStart.startTsSec);
    }

    @Test
    public void networkManagerPlayHeartbeatRequiresAuthCookiesAndEncodesUgcAndPgcForms() throws Exception {
        NetworkManager nm = new NetworkManager();
        AtomicReference<FormBody> capturedBody = new AtomicReference<>();
        ApiService fakeApi = (ApiService) Proxy.newProxyInstance(
                ApiService.class.getClassLoader(),
                new Class<?>[] { ApiService.class },
                (proxy, method, args) -> {
                    if ("playVideoHeartbeat".equals(method.getName())) {
                        capturedBody.set((FormBody) args[0]);
                        return new NoOpCall<>();
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
        Field netField = NetworkManager.class.getDeclaredField("netService");
        netField.setAccessible(true);
        netField.set(nm, fakeApi);

        Field cookieField = NetworkManager.class.getDeclaredField("cookiePersistor");
        cookieField.setAccessible(true);
        SharedPrefsCookiePersistor persistor = (SharedPrefsCookiePersistor) cookieField.get(nm);
        assertNotNull(persistor);
        SharedPreferences cookiePrefs = persistor.sharedPreferences;

        VideoModel ugc = new VideoModel();
        ugc.setAid(123456L);
        ugc.setBvid("BV1test123456");
        ugc.setCid(789012L);

        // 1. Only bili_jct without SESSDATA -> rejected
        setStoredCookies(cookiePrefs, Collections.singletonList(cookie("bili_jct", "csrf_token")));
        AtomicReference<Throwable> err = new AtomicReference<>();
        nm.playHeartbeat(ugc, 999L, 45L, 0, 1_765_000_500L, 0, new NetResultCallback<BaseResponse<String>>() {
            @Override public void onFailure(Throwable th) { err.set(th); }
            @Override public void onResponse(BaseResponse<String> response) {}
        });
        assertNotNull(err.get());
        assertNull(capturedBody.get());

        // 2. Both SESSDATA + bili_jct -> UGC form encoded with epoch-sec start_ts and no realtime field
        setStoredCookies(cookiePrefs, Arrays.asList(
                cookie("SESSDATA", "sess_val"),
                cookie("bili_jct", "csrf_token")));
        err.set(null);
        // Pass milliseconds to verify defensive normalization to epoch seconds
        nm.playHeartbeat(ugc, 999L, 45L, 0, 1_765_000_500_000L, 0, new NetResultCallback<BaseResponse<String>>() {
            @Override public void onFailure(Throwable th) { err.set(th); }
            @Override public void onResponse(BaseResponse<String> response) {}
        });
        assertNull(err.get());
        Map<String, String> ugcParams = formMap(capturedBody.get());
        assertEquals("BV1test123456", ugcParams.get("bvid"));
        assertEquals("123456", ugcParams.get("aid"));
        assertEquals("789012", ugcParams.get("cid"));
        assertEquals("999", ugcParams.get("mid"));
        assertEquals("45", ugcParams.get("played_time"));
        assertEquals("0", ugcParams.get("play_type"));
        assertEquals("3", ugcParams.get("type"));
        assertEquals("1765000500", ugcParams.get("start_ts"));
        assertEquals("csrf_token", ugcParams.get("csrf"));
        assertFalse("Must not fabricate realtime from played_time", ugcParams.containsKey("realtime"));

        // 3. PGC completion (-1) encodes type=4, epid, sid, sub_type, played_time=-1
        capturedBody.set(null);
        VideoModel pgc = new VideoModel();
        pgc.setAid(222L);
        pgc.setCid(333L);
        pgc.setEpid(444L);
        pgc.setSid(555L);
        nm.playHeartbeat(pgc, 999L, -1L, 2, 1_765_000_600L, 1, new NetResultCallback<BaseResponse<String>>() {
            @Override public void onFailure(Throwable th) { err.set(th); }
            @Override public void onResponse(BaseResponse<String> response) {}
        });
        Map<String, String> pgcParams = formMap(capturedBody.get());
        assertEquals("4", pgcParams.get("type"));
        assertEquals("444", pgcParams.get("epid"));
        assertEquals("555", pgcParams.get("sid"));
        assertEquals("1", pgcParams.get("sub_type"));
        assertEquals("-1", pgcParams.get("played_time"));
        assertEquals("2", pgcParams.get("play_type"));
        assertFalse(pgcParams.containsKey("realtime"));

        // 4. Missing cid (<= 0) rejected
        capturedBody.set(null);
        err.set(null);
        VideoModel noCid = new VideoModel();
        noCid.setAid(123L);
        noCid.setCid(0L);
        nm.playHeartbeat(noCid, 999L, 10L, 0, 1_765_000_600L, 0, new NetResultCallback<BaseResponse<String>>() {
            @Override public void onFailure(Throwable th) { err.set(th); }
            @Override public void onResponse(BaseResponse<String> response) {}
        });
        assertNotNull(err.get());
        assertNull(capturedBody.get());
    }

    private static void setStoredCookies(SharedPreferences prefs, List<Cookie> cookies) {
        SharedPreferences.Editor editor = prefs.edit().clear();
        for (Cookie cookie : cookies) {
            editor.putString(cookie.name(), new SerializableCookie().encode(cookie));
        }
        editor.commit();
    }

    private static Cookie cookie(String name, String value) {
        return new Cookie.Builder()
                .name(name)
                .value(value)
                .domain("bilibili.com")
                .path("/")
                .build();
    }

    private static Map<String, String> formMap(FormBody body) {
        assertNotNull(body);
        Map<String, String> map = new HashMap<>();
        for (int i = 0; i < body.size(); i++) {
            map.put(body.name(i), body.value(i));
        }
        return map;
    }

    private static final class NoOpCall<T> implements Call<T> {
        @Override public Response<T> execute() { return Response.success(null); }
        @Override public void enqueue(Callback<T> callback) {}
        @Override public boolean isExecuted() { return false; }
        @Override public void cancel() {}
        @Override public boolean isCanceled() { return false; }
        @Override public Call<T> clone() { return this; }
        @Override public Request request() { return new Request.Builder().url("https://api.bilibili.com/").build(); }
        @Override public Timeout timeout() { return Timeout.NONE; }
    }
}
