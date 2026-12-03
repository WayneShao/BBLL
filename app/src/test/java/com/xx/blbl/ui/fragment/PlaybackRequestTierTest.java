package com.xx.blbl.ui.fragment;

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
import com.xx.blbl.playback.PlaybackVideoState;
import com.xx.blbl.playback.reload.PlaybackReloadSession;
import com.xx.blbl.playback.reload.PlaybackReloadSnapshot;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.koin.core.context.GlobalContext;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Regression for the DASH track target of {@link u#Y(PlayInfoModel, PlaybackReloadSession)}.
 *
 * <p>The quality menu is built from {@code accept_quality}, which is the list of tiers the
 * server will accept for <em>future</em> requests. It is not a description of the tracks the
 * current answer carries. The two can disagree: an answer fetched for 1080P can contain the
 * 1080P DASH track while {@code accept_quality} only lists 720P. The track selector must
 * therefore target the tier the answer was requested with (for a normal load {@code k0}, for a
 * manual reload the snapshot's tier), while the menu entry nearest to it is only a position.
 *
 * <p>These cases drive the real {@code Y} through a real attached fragment. Only the player and
 * the network-independent view are replaced: the fragment has no {@code MyPlayerView}, and the
 * player is a recording proxy, so nothing touches a device, a network or a surface. The
 * assertion reads {@link PlaybackVideoState}, the same record the player rows and the reload
 * snapshot consume.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = AppController.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class PlaybackRequestTierTest {

    private static final long AID = 7L;
    private static final long CID = 70L;

    /** Offline ExoPlayer stand-in: records the install and answers the reload capture reads. */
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

    private FragmentActivity activity;
    private VideoPlayerFragment fragment;
    private PlayerStub player;

    @Before
    public void setUp() {
        // AppController starts the real Koin modules, so the fragment's o5.e exists as soon as
        // the fragment is constructed. No network request is made: the normal cases have no
        // video model (the comment fetch is skipped) and the reload case skips it by design.
        ActivityController<FragmentActivity> controller =
                Robolectric.buildActivity(FragmentActivity.class);
        controller.get().setTheme(R.style.Theme_Blbl);
        activity = controller.setup().get();
        fragment = new VideoPlayerFragment();
        player = new PlayerStub();
        // Y only applies a response while the fragment is added.
        activity.getSupportFragmentManager().beginTransaction()
                .add(fragment, "playback").commitNow();
        assertTrue(fragment.isAdded());
        // The state below is what a request already issued by T() leaves behind, so it must be
        // applied after attach: onCreate resets K and onViewCreated's d() reloads K from the
        // saved defaultResolution preference and then copies it into k0.
        fragment.player = player.create();
        fragment.controller.selectedVideoQuality = VideoQuality.Q480P;      // u.onCreate resets K independently of the pref
        fragment.controller.requestedVideoQuality = VideoQuality.Q1080P;    // the tier the normal request is issued with
        fragment.controller.preferredVideoCodec = VideoCodecEnum.AVC;
        fragment.controller.fallbackVideoCodec = VideoCodecEnum.HEVC;
        fragment.controller.defaultAudioQuality = AudioQuality.Q192K;
        fragment.controller.selectedAudioQuality = AudioQuality.Q192K;
        fragment.controller.playbackType = 0;
        fragment.controller.showDebugOverlay = false;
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
        GlobalContext.INSTANCE.stopKoin();
    }

    /**
     * The reported live case: the request is 1080P, the accept menu only offers 720P, but the
     * answer carries both a 1080P and a 720P track. The 1080P track must be installed.
     */
    @Test
    public void requestedTierWinsOverLowerAcceptMenuEntry() {
        PlayInfoModel info = playInfo(
                Collections.singletonList(64),
                Arrays.asList(track(80, "hev1.1.6.L120.90"), track(64, "avc1.64001f")));

        deliverNormal(info);

        PlaybackVideoState.State installed = installedState();
        assertEquals("the requested 1080P track must be installed, not the accept menu's 720P",
                VideoQuality.Q1080P, installed.quality());
        assertTrue("the installed source is DASH", installed.dash());
        assertNotNull("a media source was handed to the player", player.mediaSource);
        assertEquals(1, player.prepareCount);
        assertEquals("K keeps the request tier for later in-place switches",
                VideoQuality.Q1080P, fragment.controller.selectedVideoQuality);
        assertEquals("the menu still offers only the accepted tier",
                Collections.singletonList(VideoQuality.Q720P), fragment.controller.availableVideoQualities);
        assertEquals("the menu position follows the accepted 720P entry", 0, fragment.controller.selectedQualityIndex);
    }

    /**
     * The genuine degradation case: the request is 1080P but the answer really has no 1080P
     * track. The ladder keeps the request as the target and installs the closest tier below.
     */
    @Test
    public void absentRequestedTrackStillFallsBackToClosestBelow() {
        PlayInfoModel info = playInfo(
                Arrays.asList(80, 64),
                Collections.singletonList(track(64, "avc1.64001f")));

        deliverNormal(info);

        PlaybackVideoState.State installed = installedState();
        assertEquals("with 1080P absent the closest lower track must play",
                VideoQuality.Q720P, installed.quality());
        assertEquals(1, player.prepareCount);
        assertEquals("the request tier is not rewritten by the fallback",
                VideoQuality.Q1080P, fragment.controller.selectedVideoQuality);
        assertEquals(Arrays.asList(VideoQuality.Q1080P, VideoQuality.Q720P),
                fragment.controller.availableVideoQualities);
    }

    /**
     * A manual reload is requested with the snapshot's tier, not with the stored preference.
     * The accept menu can still omit that tier while the refreshed answer carries its track.
     */
    @Test
    public void reloadTargetsSnapshotTierInsteadOfAcceptMenu() {
        fragment.controller.currentVideo = video();
        fragment.controller.requestedVideoQuality = VideoQuality.Q720P; // stored preference now lower than what is playing
        PlaybackReloadSnapshot snapshot = new PlaybackReloadSnapshot(
                PlaybackReloadSnapshot.KIND_UGC, AID, CID, 0L, 0L, 0, 5_000L,
                VideoQuality.Q1080P, VideoCodecEnum.HEVC, AudioQuality.Q192K,
                1.0f, true, true);
        PlaybackReloadSession session = fragment.controller.reloadSlot.begin(snapshot);
        assertNotNull(session);
        PlayInfoModel info = playInfo(
                Arrays.asList(64),
                Arrays.asList(track(80, "hev1.1.6.L120.90"), track(64, "avc1.64001f")));

        fragment.controller.applyReloadResponse(session, info);

        PlaybackVideoState.State installed = installedState();
        assertEquals("the reload must restore the snapshot's 1080P track",
                VideoQuality.Q1080P, installed.quality());
        assertEquals("K holds the reload request tier",
                VideoQuality.Q1080P, fragment.controller.selectedVideoQuality);
        assertEquals("the reload is applied", PlaybackReloadSession.State.APPLIED,
                session.state());
        assertEquals(1, player.prepareCount);
    }

    /**
     * Mirrors what the normal play-info callbacks store before handing the answer to Y:
     * the response itself and its DASH/durl source fields. No audio URL is installed, so the
     * plan uses the video-only branch and the assertion stays about the video track.
     */
    private void deliverNormal(PlayInfoModel info) {
        fragment.controller.installedPlayInfo = info;
        fragment.controller.dashVideos = info.getDash() != null ? info.getDash().getVideo() : null;
        fragment.controller.dashAudios = null;
        fragment.controller.durlSegments = info.getDurl();
        fragment.applyPlayInfo(info, null);
    }

    private PlaybackVideoState.State installedState() {
        PlaybackVideoState.State state = fragment.controller.playbackVideo.current();
        assertNotNull("Y must record the installed track", state);
        return state;
    }

    private static VideoModel video() {
        VideoModel model = new VideoModel();
        model.setAid(AID);
        model.setBvid("");
        model.setCid(CID);
        model.setEpid(0L);
        model.setSid(0L);
        model.setTitle("request tier");
        return model;
    }

    private static PlayInfoModel playInfo(java.util.List<Integer> accept,
            java.util.List<DashMediaModel> tracks) {
        DashInfoModel dash = new DashInfoModel();
        dash.setVideo(tracks);
        dash.setAudio(Collections.singletonList(
                track(AudioQuality.Q192K.getCode(), "mp4a.40.2")));
        dash.setDuration(600_000L);

        PlayInfoModel info = new PlayInfoModel();
        info.setDash(dash);
        info.setQuality(64);
        info.setAccept_quality(new ArrayList<>(accept));
        return info;
    }

    private static DashMediaModel track(int id, String codecs) {
        DashMediaModel media = new DashMediaModel();
        media.setId(id);
        media.setCodecs(codecs);
        media.setMime_type("video/mp4");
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
