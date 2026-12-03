package com.xx.blbl.ui.fragment;

import androidx.media3.common.PlaybackParameters;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.MediaSource;
import com.xx.blbl.AppController;
import com.xx.blbl.model.player.DashInfoModel;
import com.xx.blbl.model.player.DashMediaModel;
import com.xx.blbl.model.player.PlayInfoModel;
import com.xx.blbl.model.player.VideoCodecEnum;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.model.video.quality.AudioQuality;
import com.xx.blbl.model.video.quality.VideoQuality;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.playback.reload.PlaybackReloadSession;
import com.xx.blbl.playback.reload.PlaybackReloadSources;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.koin.core.context.GlobalContext;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.annotation.LooperMode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Cross-feature regression: a manual reload's answer must be dropped when the
 * page has moved on to another group/episode while the request was in flight.
 *
 * <p>The test enters through the real {@link u#reloadCurrentPlayback()} (so the
 * real capture, request routing and reload session are exercised), replaces only
 * the network call with an offline recording shadow, and then hands the captured
 * answer to the real callback object after the playing model has been switched
 * to the second group. The stale answer must fail the reload and leave the
 * current source, its track lists and the player untouched.</p>
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = AppController.class,
        shadows = {PlaybackReloadIntegrationTest.ShadowNetworkManager.class})
@LooperMode(LooperMode.Mode.PAUSED)
public class PlaybackReloadIntegrationTest {

    private static final long AID = 9L;
    /** CID of the group/episode the reload was captured for. */
    private static final long FIRST_CID = 101L;
    /** CID of the second group the page switches to. */
    private static final long SECOND_GROUP_CID = 202L;

    /** Replaces only the WBI play-info request; never touches the network. */
    @Implements(value = NetworkManager.class, isInAndroidSdk = false)
    public static class ShadowNetworkManager {

        static int calls;
        static int lastQn;
        static long lastAid = -1L;
        static long lastCid = -1L;
        static NetResultCallback lastCallback;

        static void reset() {
            calls = 0;
            lastQn = Integer.MIN_VALUE;
            lastAid = -1L;
            lastCid = -1L;
            lastCallback = null;
        }

        @Implementation
        protected void getVideoPlayInfoWbi(Long aid, String bvid, long cid, int qn,
                int fnval, int fourk, NetResultCallback callback) {
            calls++;
            lastAid = aid == null ? -1L : aid.longValue();
            lastCid = cid;
            lastQn = qn;
            lastCallback = callback;
        }
    }

    /** Offline ExoPlayer stand-in: answers the reads the reload capture performs. */
    private static final class PlayerStub implements InvocationHandler {

        PlaybackParameters parameters = new PlaybackParameters(1.0f);
        boolean playWhenReady = true;
        long position = 1_000L;
        int window;
        MediaSource mediaSource;
        int prepareCount;
        int playCount;
        int seekCount;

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
                    return 0;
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
                case "prepare":
                    prepareCount++;
                    return null;
                case "play":
                    playCount++;
                    playWhenReady = true;
                    return null;
                case "pause":
                    playWhenReady = false;
                    return null;
                case "seekTo":
                    seekCount++;
                    return null;
                default:
                    return defaultValue(method.getReturnType());
            }
        }
    }

    private VideoPlayerFragment fragment;
    private PlayerStub player;

    @Before
    public void setUp() {
        ShadowNetworkManager.reset();
        // AppController already started Koin, so the fragment's real o5.e/c5.d
        // injections resolve. The fragment is never attached: this case rejects
        // the answer before u.Y runs, so no view is needed.
        fragment = new VideoPlayerFragment();
        player = new PlayerStub();
        fragment.player = player.create();
        fragment.controller.selectedVideoQuality = VideoQuality.Q1080P;
        fragment.controller.requestedVideoQuality = VideoQuality.Q1080P;
        fragment.controller.preferredVideoCodec = VideoCodecEnum.AVC;
        fragment.controller.fallbackVideoCodec = VideoCodecEnum.HEVC;
        fragment.controller.defaultAudioQuality = AudioQuality.Q192K;
        fragment.controller.selectedAudioQuality = AudioQuality.Q192K;
        fragment.controller.playbackType = 0;
        fragment.controller.showDebugOverlay = false;
    }

    @After
    public void tearDown() {
        GlobalContext.INSTANCE.stopKoin();
    }

    @Test
    public void staleReloadAnswerAfterSwitchingToSecondGroupLeavesPlaybackUntouched() {
        fragment.controller.currentVideo = video(FIRST_CID);

        fragment.reloadCurrentPlayback();

        PlaybackReloadSession session = fragment.controller.reloadSlot.current();
        assertNotNull("a reload session is captured for the playing title", session);
        assertEquals(PlaybackReloadSession.State.REQUESTED, session.state());
        assertTrue("the request belongs to the first group",
                session.snapshot().matches(AID, FIRST_CID, 0L));

        assertEquals("one reload request was routed to the WBI endpoint",
                1, ShadowNetworkManager.calls);
        assertEquals("the reload asks for the configured tier", VideoQuality.Q1080P.getCode(),
                ShadowNetworkManager.lastQn);
        assertEquals(AID, ShadowNetworkManager.lastAid);
        assertEquals(FIRST_CID, ShadowNetworkManager.lastCid);
        assertNotNull("the real o5.b callback is captured", ShadowNetworkManager.lastCallback);

        // The answer itself is usable, so a failure below can only come from the
        // title check and not from an uninstallable payload.
        BaseResponse<PlayInfoModel> answer = playInfo();
        assertTrue("the captured answer carries a playable DASH track",
                PlaybackReloadSources.installable(answer.getData()));

        // Switch the page to the second group's episode while the answer is in
        // flight, exactly as the episode selector does by replacing G0.b.
        fragment.controller.currentVideo = video(SECOND_GROUP_CID);
        assertTrue("the open session still describes the first group",
                session.snapshot().matches(AID, FIRST_CID, 0L));
        assertFalse("the open session no longer describes the second group",
                session.snapshot().matches(AID, SECOND_GROUP_CID, 0L));

        // Deliver the success answer that belongs to the first group.
        ShadowNetworkManager.lastCallback.onResponse(answer);
        assertEquals("the stale answer is not retried through the ordinary endpoint",
                1, ShadowNetworkManager.calls);

        assertEquals("the stale answer fails the reload",
                PlaybackReloadSession.State.FAILED, session.state());
        assertNull("the slot is released", fragment.controller.reloadSlot.current());

        // The current source and its menus were not replaced.
        assertNull(fragment.controller.installedPlayInfo);
        assertNull(fragment.controller.dashVideos);
        assertNull(fragment.controller.dashAudios);
        assertNull(fragment.controller.durlSegments);
        assertNull(fragment.controller.playbackVideo.current());

        // The player was not fed a new item or moved.
        assertNull(player.mediaSource);
        assertEquals(0, player.prepareCount);
        assertEquals(0, player.playCount);
        assertEquals(0, player.seekCount);

        assertEquals("the model still names the second group", SECOND_GROUP_CID,
                fragment.controller.currentVideo.getCid());
    }

    private static VideoModel video(long cid) {
        VideoModel model = new VideoModel();
        model.setAid(AID);
        model.setBvid("");
        model.setCid(cid);
        model.setEpid(0L);
        model.setSid(0L);
        model.setTitle("group c");
        return model;
    }

    private static BaseResponse<PlayInfoModel> playInfo() {
        DashInfoModel dash = new DashInfoModel();
        dash.setVideo(Arrays.asList(
                track(80, "hev1.1.6.L120.90", "video/mp4"),
                track(32, "avc1.64001f", "video/mp4")));
        dash.setAudio(Collections.singletonList(
                track(AudioQuality.Q192K.getCode(), "mp4a.40.2", "audio/mp4")));
        dash.setDuration(600_000L);

        PlayInfoModel info = new PlayInfoModel();
        info.setDash(dash);
        info.setQuality(32);
        ArrayList<Integer> accept = new ArrayList<>();
        accept.add(80);
        accept.add(32);
        info.setAccept_quality(accept);

        BaseResponse<PlayInfoModel> response = new BaseResponse<>();
        response.setCode(0);
        response.setData(info);
        return response;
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
