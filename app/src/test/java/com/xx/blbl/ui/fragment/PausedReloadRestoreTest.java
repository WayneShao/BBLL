package com.xx.blbl.ui.fragment;

import androidx.fragment.app.FragmentActivity;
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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Success path of a manual reload that was started from a paused player.
 *
 * <p>The test does not re-implement the reload policy: it enters through the real
 * {@link u#reloadCurrentPlayback()}, replaces only the two network calls with an
 * offline recording shadow, and hands the captured answer to the real
 * {@code o5.b}/{@code o5.e#applyReloadResponse} callback. That runs the production
 * chain {@code applyReloadResponse -> u.Y -> applyReloadedPlayback}.</p>
 *
 * <p>The player is a recording {@link ExoPlayer} stand-in, so the assertions are
 * about what the fragment actually asked it to do: install a new media source,
 * prepare it, seek to the captured window/position, keep speed and pitch, and
 * <em>not</em> call {@code play()} for a reload that was paused.</p>
 *
 * <p>The captured snapshot is real: the first {@link u#Y(PlayInfoModel)} installs
 * a 720P/AVC track from a response that was requested for 1080P, which records
 * the served tier in {@code playbackVideo}. The reload request must therefore be
 * 720P (64), not the 1080P (80) preference. The reload answer carries both tiers,
 * so an implementation that reused the request tier would install 1080P and the
 * assertions would catch it.</p>
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = AppController.class,
        shadows = {PausedReloadRestoreTest.ShadowNetworkManager.class})
@LooperMode(LooperMode.Mode.PAUSED)
public class PausedReloadRestoreTest {

    private static final long AID = 9L;
    private static final long CID = 101L;
    private static final long POSITION_MS = 123_456L;
    private static final float SPEED = 1.5f;
    private static final float PITCH = 1.1f;

    /** Replaces the network calls this path makes; never touches the network. */
    @Implements(value = NetworkManager.class, isInAndroidSdk = false)
    public static class ShadowNetworkManager {

        static int wbiCalls;
        static int ordinaryCalls;
        static int commentCalls;
        static int lastQn = Integer.MIN_VALUE;
        static long lastAid = -1L;
        static long lastCid = -1L;
        static NetResultCallback lastCallback;

        static void reset() {
            wbiCalls = 0;
            ordinaryCalls = 0;
            commentCalls = 0;
            lastQn = Integer.MIN_VALUE;
            lastAid = -1L;
            lastCid = -1L;
            lastCallback = null;
        }

        @Implementation
        protected void getVideoPlayInfoWbi(Long aid, String bvid, long cid, int qn,
                int fnval, int fourk, NetResultCallback callback) {
            wbiCalls++;
            lastAid = aid == null ? -1L : aid.longValue();
            lastCid = cid;
            lastQn = qn;
            lastCallback = callback;
        }

        @Implementation
        protected void getVideoPlayInfo(Long aid, String bvid, long cid, int qn,
                int fnval, int fourk, NetResultCallback callback) {
            ordinaryCalls++;
        }

        @Implementation
        protected void getVideoCommentWbi(long cid, long aid, int page,
                NetResultCallback callback) {
            commentCalls++;
        }

        // The normal play entry also refreshes these side panels. They are not
        // part of a reload, so record and drop them instead of reaching the
        // network.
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

    /** Offline ExoPlayer stand-in that records what the fragment hands to it. */
    private static final class PlayerStub implements InvocationHandler {

        PlaybackParameters parameters = new PlaybackParameters(1.0f);
        boolean playWhenReady = true;
        long position = 1_000L;
        int window;
        int mediaItemCount = 1;
        MediaSource mediaSource;
        int prepareCount;
        int playCount;
        int seekCount;
        int soughtWindow = -1;
        long soughtPosition = -1L;

        ExoPlayer create() {
            return (ExoPlayer) Proxy.newProxyInstance(ExoPlayer.class.getClassLoader(),
                    new Class<?>[]{ExoPlayer.class}, this);
        }

        void resetInstallCounters() {
            prepareCount = 0;
            playCount = 0;
            seekCount = 0;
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
                    return mediaItemCount;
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
                    if (args != null && args.length == 2) {
                        soughtWindow = ((Integer) args[0]).intValue();
                        soughtPosition = ((Long) args[1]).longValue();
                    }
                    return null;
                default:
                    return defaultValue(method.getReturnType());
            }
        }
    }

    private ActivityController<FragmentActivity> activity;
    private VideoPlayerFragment fragment;
    private PlayerStub player;

    @Before
    public void setUp() {
        ShadowNetworkManager.reset();
        // Only CREATED: the fragment is attached to a real manager (so isAdded()
        // is true and Y does not bail out) but its view is never created, so the
        // test exercises the same null-view branches the player page uses while
        // its view is gone.
        activity = Robolectric.buildActivity(FragmentActivity.class).create();
        fragment = new VideoPlayerFragment();
        activity.get().getSupportFragmentManager().beginTransaction()
                .add(fragment, "player").commitNow();
        assertTrue("the fragment is attached", fragment.isAdded());
        assertNull("no view was created at CREATED", fragment.playerView);

        // onCreate clears G0.b (no arguments); install the playing title afterwards.
        fragment.controller.currentVideo = video();
        player = new PlayerStub();
        fragment.player = player.create();
        fragment.controller.playbackType = 0;
        fragment.controller.showDebugOverlay = false;
        // The user preference is 1080P, but the first response only serves 720P.
        fragment.controller.requestedVideoQuality = VideoQuality.Q1080P;
        fragment.controller.selectedVideoQuality = VideoQuality.Q1080P;
        fragment.controller.fallbackVideoCodec = VideoCodecEnum.AVC;
        fragment.controller.preferredVideoCodec = VideoCodecEnum.AVC;
        fragment.controller.defaultAudioQuality = AudioQuality.Q132K;
    }

    @After
    public void tearDown() {
        if (activity != null) {
            activity.close();
        }
        GlobalContext.INSTANCE.stopKoin();
    }

    @Test
    public void pausedReloadInstallsTheNewSourceAndRestoresPositionSpeedAndAudio() {
        // First play through the real normal-play entry. It was requested for
        // 1080P but serves only 720P/AVC, which records the track that is
        // actually on screen. That served tier is what the reload must ask for
        // and restore.
        fragment.controller.installPlayInfo(playInfo(64, new int[]{64},
                new String[]{"avc1.64001f"}, new int[]{AudioQuality.Q132K.getCode()}));
        assertNotNull("the first answer installed a source", player.mediaSource);
        assertEquals(1, player.prepareCount);
        assertEquals("a normal play starts the stream", 1, player.playCount);
        assertEquals(1, ShadowNetworkManager.commentCalls);
        assertEquals("the request tier stays the preference",
                VideoQuality.Q1080P, fragment.controller.selectedVideoQuality);
        assertNotNull(fragment.controller.playbackVideo.current());
        assertEquals("the served track is what is playing",
                VideoQuality.Q720P, fragment.controller.playbackVideo.current().quality());
        assertEquals(VideoCodecEnum.AVC, fragment.controller.playbackVideo.current().codec());
        assertTrue(fragment.controller.playbackVideo.current().dash());
        assertEquals(AudioQuality.Q132K, fragment.controller.selectedAudioQuality);

        // The user leaves the title paused at a non-zero position with a custom
        // speed/pitch and an audio preference of 132K.
        player.playWhenReady = false;
        player.parameters = new PlaybackParameters(SPEED, PITCH);
        player.position = POSITION_MS;
        MediaSource firstSource = player.mediaSource;
        player.resetInstallCounters();

        fragment.reloadCurrentPlayback();

        PlaybackReloadSession session = fragment.controller.reloadSlot.current();
        assertNotNull("a reload session is captured", session);
        assertEquals(PlaybackReloadSession.State.REQUESTED, session.state());
        assertTrue(session.snapshot().matches(AID, CID, 0L));
        assertEquals("the snapshot records the served tier, not the preference",
                VideoQuality.Q720P, session.snapshot().quality());
        assertEquals(VideoCodecEnum.AVC, session.snapshot().codec());
        assertEquals(AudioQuality.Q132K, session.snapshot().audio());
        assertEquals(SPEED, session.snapshot().speed(), 0.0001f);
        assertFalse("the paused intent is captured", session.snapshot().playWhenReady());
        assertEquals(POSITION_MS, session.snapshot().positionMs());
        assertTrue(session.snapshot().dash());

        assertEquals("the reload is routed to the WBI endpoint once",
                1, ShadowNetworkManager.wbiCalls);
        assertEquals("the reload asks for the tier that was playing, not the 1080P preference",
                VideoQuality.Q720P.getCode(), ShadowNetworkManager.lastQn);
        assertEquals(AID, ShadowNetworkManager.lastAid);
        assertEquals(CID, ShadowNetworkManager.lastCid);
        assertNotNull("the real o5.b callback is captured", ShadowNetworkManager.lastCallback);

        // The refreshed answer carries both tiers and both audio tracks. 80 is
        // listed first, so anything that uses the preference (or menu position 0)
        // would switch the paused title to 1080P.
        BaseResponse<PlayInfoModel> answer = new BaseResponse<>();
        answer.setCode(0);
        PlayInfoModel info = playInfo(64, new int[]{80, 64},
                new String[]{"hev1.1.6.L120.90", "avc1.64001f"},
                new int[]{AudioQuality.Q192K.getCode(), AudioQuality.Q132K.getCode()});
        answer.setData(info);
        assertTrue("the answer is installable", PlaybackReloadSources.installable(info));

        // Simulate the controller's current audio choice having moved on while the
        // answer was in flight: only the captured 132K preference must win.
        fragment.controller.defaultAudioQuality = AudioQuality.Q192K;

        ShadowNetworkManager.lastCallback.onResponse(answer);

        assertEquals("the answer is not retried through the ordinary endpoint",
                0, ShadowNetworkManager.ordinaryCalls);
        assertEquals("a reload must not refetch danmaku",
                1, ShadowNetworkManager.commentCalls);

        assertEquals(PlaybackReloadSession.State.APPLIED, session.state());
        assertNull("the slot is released", fragment.controller.reloadSlot.current());

        // A new source was installed and prepared.
        assertNotNull(player.mediaSource);
        assertNotSame("the reload replaced the media source", firstSource, player.mediaSource);
        assertEquals(1, player.prepareCount);
        assertEquals("a paused reload must not start playback, not even briefly",
                0, player.playCount);
        assertFalse(player.playWhenReady);

        // Window and position of the captured playback are restored.
        assertEquals(1, player.seekCount);
        assertEquals(0, player.soughtWindow);
        assertEquals(POSITION_MS, player.soughtPosition);

        // Speed and pitch survive.
        assertEquals(SPEED, player.parameters.speed, 0.0001f);
        assertEquals(PITCH, player.parameters.pitch, 0.0001f);

        // The installed tier and codec are the ones that were playing, even though
        // the answer also carries 1080P and the preference is 1080P.
        assertEquals(VideoQuality.Q720P, fragment.controller.selectedVideoQuality);
        assertEquals(2, fragment.controller.dashVideos.size());
        assertNotNull(fragment.controller.playbackVideo.current());
        assertEquals(VideoQuality.Q720P, fragment.controller.playbackVideo.current().quality());
        assertEquals(VideoCodecEnum.AVC, fragment.controller.playbackVideo.current().codec());
        assertTrue(fragment.controller.playbackVideo.current().dash());

        // The captured audio track is restored over the drifted controller value.
        assertEquals(AudioQuality.Q132K, fragment.controller.selectedAudioQuality);
        assertEquals(AudioQuality.Q132K, fragment.controller.defaultAudioQuality);

        // The refreshed response is the one now installed as the current stream.
        assertEquals(info, fragment.controller.installedPlayInfo);
    }

    private static VideoModel video() {
        VideoModel model = new VideoModel();
        model.setAid(AID);
        model.setBvid("BV1xx411c7mD");
        model.setCid(CID);
        model.setEpid(0L);
        model.setSid(0L);
        model.setTitle("reload while paused");
        return model;
    }

    /**
     * @param quality       the tier code the response says it serves
     * @param videoIds      DASH video track ids, in list order
     * @param codecs        codec string per video track
     * @param audioIds      DASH audio track ids, in list order
     */
    private static PlayInfoModel playInfo(int quality,
            int[] videoIds, String[] codecs, int[] audioIds) {
        DashInfoModel dash = new DashInfoModel();
        ArrayList<DashMediaModel> videos = new ArrayList<>();
        for (int i = 0; i < videoIds.length; i++) {
            videos.add(track(videoIds[i], codecs[i], "video/mp4"));
        }
        dash.setVideo(videos);
        ArrayList<DashMediaModel> audios = new ArrayList<>();
        for (int audioId : audioIds) {
            audios.add(track(audioId, "mp4a.40.2", "audio/mp4"));
        }
        dash.setAudio(audios);
        dash.setDuration(600_000L);

        PlayInfoModel info = new PlayInfoModel();
        info.setDash(dash);
        info.setQuality(quality);
        ArrayList<Integer> accept = new ArrayList<>();
        for (int videoId : videoIds) {
            accept.add(videoId);
        }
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
