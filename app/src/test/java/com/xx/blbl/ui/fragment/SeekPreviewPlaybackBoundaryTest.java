package com.xx.blbl.ui.fragment;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import androidx.fragment.app.FragmentActivity;
import androidx.media3.common.PlaybackParameters;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.MediaSource;

import com.xx.blbl.AppController;
import com.xx.blbl.R;
import com.xx.blbl.model.player.DashInfoModel;
import com.xx.blbl.model.player.DashMediaModel;
import com.xx.blbl.model.player.PlayInfoModel;
import com.xx.blbl.model.player.VideoCodecEnum;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.model.video.quality.AudioQuality;
import com.xx.blbl.model.video.quality.VideoQuality;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.network.response.Base2Response;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.ui.view.exoplayer.MyPlayerControlView;
import com.xx.blbl.ui.view.exoplayer.MyPlayerView;
import com.xx.blbl.ui.view.seekpreview.SeekPreviewController;
import com.xx.blbl.ui.view.seekpreview.SeekPreviewLoader;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.koin.core.context.GlobalContext;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.annotation.LooperMode;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Preview identity across the real play-info request chain.
 *
 * <p>These cases enter through the real {@link u#G0} ({@code o5.e}) entry and
 * only replace {@link NetworkManager} with an offline recorder, so the token
 * travels through the production callbacks: {@code getVideoPlayInfoWbi ->
 * o5.b -> WbiPlayInfo -> o5.e.b/c -> u.Y -> bindSeekPreview}, and likewise for
 * the PGC endpoint and the ordinary fallback. No request leaves the JVM and no
 * account is involved.</p>
 *
 * <p>They pin the rules that a shared "newest requested" field could not keep:
 * a response may only move the preview while its own request is still current;
 * a superseded success must not bind its part to the newer stream, a superseded
 * failure must not abort the newer request or clear its installed part; a part
 * change hides the old image synchronously; PGC never previews; and a passed
 * quality switch of the same cid keeps the already bound part.</p>
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = AppController.class,
        shadows = {SeekPreviewPlaybackBoundaryTest.ShadowNetworkManager.class})
@LooperMode(LooperMode.Mode.PAUSED)
public class SeekPreviewPlaybackBoundaryTest {

    private static final long AID = 7L;
    private static final String BVID = "BV1xx411c7mD";
    private static final long INSTALLED_CID = 100L;
    private static final long A_CID = 101L;
    private static final long B_CID = 202L;
    private static final long PGC_CID = 303L;

    /** One captured play-info request: endpoint, cid and the real callback. */
    private static final class Call {
        final String endpoint;
        final long cid;
        final NetResultCallback callback;

        Call(String endpoint, long cid, NetResultCallback callback) {
            this.endpoint = endpoint;
            this.cid = cid;
            this.callback = callback;
        }
    }

    /**
     * Offline stand-in for the endpoints this path reaches. It records the
     * request callback instead of sending anything, which lets the test deliver
     * A and B in any order.
     */
    @Implements(value = NetworkManager.class, isInAndroidSdk = false)
    public static class ShadowNetworkManager {

        static final List<Call> calls = new ArrayList<>();
        static int commentCalls;

        static void reset() {
            calls.clear();
            commentCalls = 0;
        }

        static Call last(String endpoint) {
            for (int i = calls.size() - 1; i >= 0; i--) {
                if (calls.get(i).endpoint.equals(endpoint)) {
                    return calls.get(i);
                }
            }
            return null;
        }

        @Implementation
        protected void getVideoPlayInfoWbi(Long aid, String bvid, long cid, int qn,
                int fnval, int fourk, NetResultCallback callback) {
            calls.add(new Call("wbi", cid, callback));
        }

        @Implementation
        protected void getVideoPlayInfo(Long aid, String bvid, long cid, int qn,
                int fnval, int fourk, NetResultCallback callback) {
            calls.add(new Call("ordinary", cid, callback));
        }

        @Implementation
        protected void getVideoPlayPgcInfo(Long aid, String bvid, Long epid, Long cid,
                int qn, int fnval, int fourk, NetResultCallback callback) {
            calls.add(new Call("pgc", cid == null ? -1L : cid.longValue(), callback));
        }

        @Implementation
        protected void getVideoCommentWbi(long cid, long aid, int page,
                NetResultCallback callback) {
            commentCalls++;
        }

        // Side panels refreshed by an applied answer: recorded and dropped so the
        // test never reaches the network.
        @Implementation
        protected void getVideoDetail(Long aid, String bvid, NetResultCallback callback) {
        }

        @Implementation
        protected void getPlayerInfoWbi(Long aid, String bvid, long cid,
                NetResultCallback callback) {
        }

        @Implementation
        protected void getWatchingNumber(Long aid, String bvid, long cid,
                NetResultCallback callback) {
        }
    }

    /** Offline ExoPlayer stand-in; the assertions are about the preview, not playback. */
    private static final class PlayerStub implements InvocationHandler {

        PlaybackParameters parameters = new PlaybackParameters(1.0f);
        boolean playWhenReady = true;
        long position = 1_000L;
        int window;
        MediaSource mediaSource;

        ExoPlayer create() {
            return (ExoPlayer) Proxy.newProxyInstance(ExoPlayer.class.getClassLoader(),
                    new Class<?>[]{ExoPlayer.class}, this);
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) {
            if (method.getDeclaringClass() == Object.class) {
                if ("equals".equals(method.getName())) {
                    return proxy == args[0];
                }
                if ("hashCode".equals(method.getName())) {
                    return System.identityHashCode(proxy);
                }
                return "PlayerStub";
            }
            switch (method.getName()) {
                case "getPlaybackParameters":
                    return parameters;
                case "getPlayWhenReady":
                    return playWhenReady;
                case "getContentPosition":
                case "getCurrentPosition":
                    return position;
                case "getCurrentMediaItemIndex":
                    return window;
                case "getMediaItemCount":
                    return 1;
                case "setPlayWhenReady":
                    playWhenReady = (Boolean) args[0];
                    return null;
                case "setPlaybackParameters":
                    parameters = (PlaybackParameters) args[0];
                    return null;
                case "setMediaSource":
                    if (args != null && args.length > 0 && args[0] instanceof MediaSource) {
                        mediaSource = (MediaSource) args[0];
                    }
                    return null;
                default:
                    return defaultValue(method.getReturnType());
            }
        }
    }

    private ActivityController<FragmentActivity> activityController;
    private FragmentActivity activity;
    private VideoPlayerFragment fragment;
    private MyPlayerView playerView;

    @Before
    public void setUp() {
        ShadowNetworkManager.reset();
        // AppController starts the real Koin modules, so the fragment's o5.e and
        // the player view's control view (which resolves the session object in its
        // constructor) are the production objects.
        activityController = Robolectric.buildActivity(FragmentActivity.class);
        activityController.get().setTheme(R.style.Theme_Blbl);
        activity = activityController.setup().get();
        fragment = new VideoPlayerFragment();
        activity.getSupportFragmentManager().beginTransaction()
                .add(fragment, "boundary").commitNow();
        assertTrue("the fragment is attached", fragment.isAdded());

        // Y only binds into an attached view; the real control view owns the
        // SeekPreviewController/SeekPreviewLoader the assertions read.
        playerView = new MyPlayerView(activity);
        fragment.playerView = playerView;
        fragment.player = new PlayerStub().create();
        fragment.controller.currentVideo = video(INSTALLED_CID);
        fragment.controller.playbackType = 0;
        fragment.controller.showDebugOverlay = false;
        fragment.controller.requestedVideoQuality = VideoQuality.Q1080P;
        fragment.controller.selectedVideoQuality = VideoQuality.Q1080P;
        fragment.controller.fallbackVideoCodec = VideoCodecEnum.AVC;
        fragment.controller.preferredVideoCodec = VideoCodecEnum.AVC;
        fragment.controller.defaultAudioQuality = AudioQuality.Q132K;
        fragment.controller.selectedAudioQuality = AudioQuality.Q132K;
    }

    @After
    public void tearDown() {
        if (fragment != null) {
            fragment.mainHandler.removeCallbacks(fragment.progressUpdateTask);
            if (fragment.isAdded()) {
                activity.getSupportFragmentManager().beginTransaction()
                        .remove(fragment).commitNow();
            }
        }
        if (activityController != null) {
            activityController.close();
        }
        GlobalContext.INSTANCE.stopKoin();
    }

    /**
     * A successful answer for an older request must not rebind the newer
     * request's stream and must not clear it either; the newer answer still
     * installs its own part.
     */
    @Test
    public void lateSuccessOfOlderRequestNeverBindsOverNewerRequest() {
        install(INSTALLED_CID);
        assertTrue("the first answer binds its part", previewIs(INSTALLED_CID));

        // A: the model was already rewritten to A when the request left.
        fragment.controller.currentVideo.setCid(A_CID);
        fragment.controller.requestPlayInfo();
        Call a = ShadowNetworkManager.last("wbi");
        assertNotNull(a);
        assertEquals("A was requested for its snapshot cid", A_CID, a.cid);
        assertFalse("starting another part hides the old image synchronously",
                previewHasMedia());

        // B supersedes A before A answers.
        fragment.controller.currentVideo.setCid(B_CID);
        fragment.controller.requestPlayInfo();
        Call b = ShadowNetworkManager.last("wbi");
        assertNotNull(b);
        assertEquals(B_CID, b.cid);
        assertFalse(previewHasMedia());

        // A answers late and successfully. Its stream may install, but it must
        // not attach A's part to the preview of the newer stream.
        a.callback.onResponse(wbiAnswer(playInfo()));
        assertFalse("a superseded success must not enable A's preview",
                previewHasMedia());
        assertFalse(previewIs(A_CID));

        // B's own answer still binds B.
        b.callback.onResponse(wbiAnswer(playInfo()));
        assertTrue("B's install and preview are not lost", previewIs(B_CID));
    }

    /**
     * A failure for a request that was already superseded must not clear the
     * newer request, otherwise the newer successful answer would bind nothing.
     */
    @Test
    public void lateFailureOfOlderRequestDoesNotAbortNewerRequest() {
        fragment.controller.currentVideo.setCid(A_CID);
        fragment.controller.requestPlayInfo();
        Call a = ShadowNetworkManager.last("wbi");

        fragment.controller.currentVideo.setCid(B_CID);
        fragment.controller.requestPlayInfo();
        Call b = ShadowNetworkManager.last("wbi");
        assertNotNull(a);
        assertNotNull(b);

        a.callback.onFailure(new IOException("offline A"));
        assertFalse("a failure never enables a preview by itself", previewHasMedia());

        b.callback.onResponse(wbiAnswer(playInfo()));
        assertTrue("A's late failure must not abort B's request", previewIs(B_CID));
    }

    /** A late failure must not clear a part that the newer answer already installed. */
    @Test
    public void lateFailureOfOlderRequestKeepsInstalledNewerPreview() {
        fragment.controller.currentVideo.setCid(A_CID);
        fragment.controller.requestPlayInfo();
        Call a = ShadowNetworkManager.last("wbi");

        fragment.controller.currentVideo.setCid(B_CID);
        fragment.controller.requestPlayInfo();
        Call b = ShadowNetworkManager.last("wbi");
        b.callback.onResponse(wbiAnswer(playInfo()));
        assertTrue(previewIs(B_CID));

        a.callback.onFailure(new IOException("offline A"));
        assertTrue("the installed part survives an older request's failure",
                previewIs(B_CID));
    }

    /** A quality switch of the same cid is not a part change: keep the preview. */
    @Test
    public void qualitySwitchOfSamePartKeepsBoundPreview() {
        install(INSTALLED_CID);
        assertTrue(previewIs(INSTALLED_CID));

        // Same model (same cid) requested again for another tier.
        fragment.controller.requestPlayInfo();
        Call again = ShadowNetworkManager.last("wbi");
        assertEquals(INSTALLED_CID, again.cid);
        assertTrue("the same part keeps its preview while the request is in flight",
                previewIs(INSTALLED_CID));

        again.callback.onResponse(wbiAnswer(playInfo()));
        assertTrue(previewIs(INSTALLED_CID));
    }

    /** PGC playback must drop a UGC preview before its request and never rebind it. */
    @Test
    public void pgcStartClearsUgcPreviewAndNeverBinds() {
        install(INSTALLED_CID);
        assertTrue(previewIs(INSTALLED_CID));

        fragment.controller.playbackType = 1;
        fragment.controller.currentVideo.setEpid(500L);
        fragment.controller.currentVideo.setCid(PGC_CID);
        fragment.controller.requestPlayInfo();
        Call pgc = ShadowNetworkManager.last("pgc");
        assertNotNull("the PGC endpoint is used", pgc);
        assertEquals(PGC_CID, pgc.cid);
        assertFalse("a PGC start hides the previous UGC image synchronously",
                previewHasMedia());

        pgc.callback.onResponse(pgcAnswer(playInfo()));
        assertFalse("a PGC answer never enables seek previews", previewHasMedia());
    }

    /**
     * The ordinary fallback is the same request; its late success must not bind
     * after a newer request and its failure must not abort that newer request.
     */
    @Test
    public void ordinaryFallbackStaysBoundToItsOwnRequest() {
        fragment.controller.currentVideo.setCid(A_CID);
        fragment.controller.requestPlayInfo();
        Call aWbi = ShadowNetworkManager.last("wbi");
        // A WBI answer without DASH video hands the same request to the ordinary
        // endpoint, exactly like the shipped fallback.
        aWbi.callback.onResponse(wbiAnswer(noDashInfo()));
        Call aOrdinary = ShadowNetworkManager.last("ordinary");
        assertNotNull("the ordinary fallback was requested", aOrdinary);
        assertEquals(A_CID, aOrdinary.cid);

        fragment.controller.currentVideo.setCid(B_CID);
        fragment.controller.requestPlayInfo();
        Call bWbi = ShadowNetworkManager.last("wbi");

        // A's fallback could still answer; it is no longer current.
        aOrdinary.callback.onResponse(wbiAnswer(playInfo()));
        assertFalse(previewHasMedia());
        aOrdinary.callback.onFailure(new IOException("offline A fallback"));
        assertFalse(previewHasMedia());

        bWbi.callback.onResponse(wbiAnswer(playInfo()));
        assertTrue("the newer request still binds after the old fallback came back",
                previewIs(B_CID));
    }

    /**
     * Pausing/stopping releases the player but keeps the bound part (a resume
     * rebuild rebinds it) and hides the bubble so no late answer repaints it.
     */
    @Test
    public void stoppingKeepsBoundPartForResume() {
        install(INSTALLED_CID);
        assertTrue(previewIs(INSTALLED_CID));

        fragment.onPause();
        fragment.onStop();

        assertTrue("the installed part is kept for the resume rebuild",
                previewIs(INSTALLED_CID));
        assertFalse("the bubble is not shown while stopped", bubbleShown());
    }

    // --- helpers ---------------------------------------------------------

    /** Sends one real request for {@code cid} and applies its successful answer. */
    private void install(long cid) {
        fragment.controller.currentVideo.setCid(cid);
        fragment.controller.requestPlayInfo();
        Call call = ShadowNetworkManager.last("wbi");
        assertNotNull(call);
        assertEquals(cid, call.cid);
        call.callback.onResponse(wbiAnswer(playInfo()));
    }

    /** True while the control view's loader has this exact part bound. */
    private boolean previewIs(long cid) {
        SeekPreviewLoader loader = loader();
        return loader != null && loader.isSameMedia(AID, BVID, cid);
    }

    private boolean previewHasMedia() {
        SeekPreviewLoader loader = loader();
        return loader != null && loader.hasMedia();
    }

    private boolean bubbleShown() {
        try {
            Method method = SeekPreviewController.class.getDeclaredMethod("isBubbleShown");
            method.setAccessible(true);
            return (Boolean) method.invoke(controller());
        } catch (ReflectiveOperationException error) {
            throw new AssertionError("cannot read the seek preview bubble state", error);
        }
    }

    private SeekPreviewLoader loader() {
        try {
            Field field = SeekPreviewController.class.getDeclaredField("loader");
            field.setAccessible(true);
            return (SeekPreviewLoader) field.get(controller());
        } catch (ReflectiveOperationException error) {
            throw new AssertionError("cannot read the seek preview loader", error);
        }
    }

    private SeekPreviewController controller() {
        try {
            Field controlField = MyPlayerView.class.getDeclaredField("controller");
            controlField.setAccessible(true);
            MyPlayerControlView control = (MyPlayerControlView) controlField.get(playerView);
            Field controllerField =
                    MyPlayerControlView.class.getDeclaredField("seekPreviewController");
            controllerField.setAccessible(true);
            return (SeekPreviewController) controllerField.get(control);
        } catch (ReflectiveOperationException error) {
            throw new AssertionError("cannot read the seek preview controller", error);
        }
    }

    private static BaseResponse<PlayInfoModel> wbiAnswer(PlayInfoModel info) {
        BaseResponse<PlayInfoModel> response = new BaseResponse<>();
        response.setCode(0);
        response.setData(info);
        return response;
    }

    private static Base2Response<PlayInfoModel> pgcAnswer(PlayInfoModel info) {
        Base2Response<PlayInfoModel> response = new Base2Response<>();
        response.setCode(0);
        response.setResult(info);
        return response;
    }

    private static VideoModel video(long cid) {
        VideoModel model = new VideoModel();
        model.setAid(AID);
        model.setBvid(BVID);
        model.setCid(cid);
        model.setEpid(0L);
        model.setSid(0L);
        model.setTitle("preview boundary");
        return model;
    }

    private static PlayInfoModel noDashInfo() {
        PlayInfoModel info = new PlayInfoModel();
        ArrayList<Integer> accept = new ArrayList<>();
        accept.add(VideoQuality.Q1080P.getCode());
        info.setAccept_quality(accept);
        info.setQuality(VideoQuality.Q1080P.getCode());
        return info;
    }

    private static PlayInfoModel playInfo() {
        DashInfoModel dash = new DashInfoModel();
        dash.setVideo(new ArrayList<>(Arrays.asList(
                track(VideoQuality.Q1080P.getCode(), "avc1.64001f", "video/mp4"))));
        dash.setAudio(new ArrayList<>(Arrays.asList(
                track(AudioQuality.Q132K.getCode(), "mp4a.40.2", "audio/mp4"))));
        dash.setDuration(600_000L);

        PlayInfoModel info = new PlayInfoModel();
        info.setDash(dash);
        info.setQuality(VideoQuality.Q1080P.getCode());
        ArrayList<Integer> accept = new ArrayList<>();
        accept.add(VideoQuality.Q1080P.getCode());
        info.setAccept_quality(accept);
        return info;
    }

    private static DashMediaModel track(int id, String codecs, String mime) {
        DashMediaModel media = new DashMediaModel();
        media.setId(id);
        media.setCodecs(codecs);
        media.setMime_type(mime);
        media.setBase_url("https://example.invalid/" + id + ".m4s");
        media.setWidth(1920);
        media.setHeight(1080);
        media.setBandwidth(1_000_000);
        return media;
    }

    private static Object defaultValue(Class<?> type) {
        if (type == void.class || !type.isPrimitive()) {
            return null;
        }
        if (type == boolean.class) {
            return Boolean.FALSE;
        }
        if (type == char.class) {
            return Character.valueOf('\0');
        }
        if (type == byte.class) {
            return Byte.valueOf((byte) 0);
        }
        if (type == short.class) {
            return Short.valueOf((short) 0);
        }
        if (type == int.class) {
            return Integer.valueOf(0);
        }
        if (type == long.class) {
            return Long.valueOf(0L);
        }
        if (type == float.class) {
            return Float.valueOf(0.0f);
        }
        if (type == double.class) {
            return Double.valueOf(0.0d);
        }
        return null;
    }
}
