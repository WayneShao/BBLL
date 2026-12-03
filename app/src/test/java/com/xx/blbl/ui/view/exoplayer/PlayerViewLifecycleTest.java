package com.xx.blbl.ui.view.exoplayer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.os.Looper;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.TextureView;
import android.view.View;

import androidx.media3.common.AudioAttributes;
import androidx.media3.common.BasePlayer;
import androidx.media3.common.C;
import androidx.media3.common.DeviceInfo;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.PlaybackParameters;
import androidx.media3.common.Player;
import androidx.media3.common.Timeline;
import androidx.media3.common.TrackSelectionParameters;
import androidx.media3.common.Tracks;
import androidx.media3.common.VideoSize;
import androidx.media3.common.text.CueGroup;
import androidx.media3.common.util.Size;

import com.xx.blbl.R;
import com.xx.blbl.ui.view.youtubeTapView.youtube.YouTubeOverlay;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.koin.core.Koin;
import org.koin.core.context.GlobalContext;
import org.koin.core.definition.BeanDefinition;
import org.koin.core.definition.BeanDefinitionKt;
import org.koin.core.definition.Kind;
import org.koin.core.instance.SingleInstanceFactory;
import org.koin.core.qualifier.Qualifier;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import c5.d;
import kotlin.Unit;
import kotlin.jvm.internal.Reflection;
import kotlin.reflect.KClass;

/**
 * Lifecycle regression test for the canonical {@link MyPlayerView}.
 *
 * <p>It runs the real view against the real canonical resources (the layout that
 * inflates {@link MyPlayerControlView}, {@link MyPlayerSettingView},
 * {@link YouTubeOverlay} and the danmaku view) and a recording
 * {@link Player}, and pins the surface/listener contract of
 * {@code setPlayer(Player)}:</p>
 *
 * <ul>
 *   <li>player A gets the view's texture surface and the listeners;</li>
 *   <li>switching to player B detaches A completely before B is attached;</li>
 *   <li>{@code setPlayer(null)} detaches B completely;</li>
 *   <li>repeating the same player is a no-op;</li>
 *   <li>a player can be attached again after a detach;</li>
 *   <li>{@code destroy()} detaches the current player.</li>
 * </ul>
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class PlayerViewLifecycleTest {

    /** The Koin instance this test started, so {@link #tearDown()} only stops its own. */
    private static Koin ownedKoin;

    private Activity activity;
    private MyPlayerView playerView;

    @Before
    public void setUp() {
        Context application = RuntimeEnvironment.getApplication();
        Koin existing = GlobalContext.INSTANCE.getOrNull();
        if (existing != null) {
            if (existing != ownedKoin) {
                // Never stop a Koin instance this test did not start.
                throw new IllegalStateException(
                        "global Koin was already started by another component");
            }
            GlobalContext.INSTANCE.stopKoin();
        }
        ownedKoin = GlobalContext.INSTANCE.startKoin(koinApplication -> {
            koinApplication.modules();
            return Unit.INSTANCE;
        }).getKoin();
        // AppController.onCreate() starts Koin with the real modules, including the
        // c5.d session/cache object that the settings panel resolves in its
        // constructor. This test does not boot AppController (@Config(application =
        // Application.class)), so it starts Koin itself and registers the real c5.d
        // instead of a stub.
        declareInstance(ownedKoin, new d(application), d.class);

        activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_Blbl);
        playerView = new MyPlayerView(activity);
    }

    @After
    public void tearDown() {
        if (playerView != null) {
            playerView.setPlayer(null);
        }
        if (GlobalContext.INSTANCE.getOrNull() == ownedKoin) {
            GlobalContext.INSTANCE.stopKoin();
        }
    }

    /**
     * Registers a real Koin singleton for {@code type}.
     *
     * <p>Koin 3.5.6's {@code declareRootInstance} is an inline function with a
     * reified type parameter, so it cannot be called from Java at all (the
     * compiled body throws {@code UnsupportedOperationException} from
     * {@code Intrinsics.needClassReification()}). This reproduces exactly what
     * that function does, using the same public Koin building blocks: one
     * {@code BeanDefinition} with the requested primary type, a
     * {@code SingleInstanceFactory} around it, and the same
     * {@code BeanDefinitionKt.indexKey(...)} mapping in the root registry. No
     * Koin behaviour is stubbed.</p>
     */
    private static void declareInstance(Koin koin, Object instance, Class<?> type) {
        Qualifier scopeQualifier = koin.getScopeRegistry().getRootScope().getScopeQualifier();
        KClass<?> primaryType = Reflection.getOrCreateKotlinClass(type);
        BeanDefinition<Object> definition = new BeanDefinition<>(
                scopeQualifier,
                primaryType,
                null,
                (scope, parameters) -> instance,
                Kind.Scoped,
                Collections.emptyList());
        SingleInstanceFactory<Object> factory = new SingleInstanceFactory<>(definition);
        koin.getInstanceRegistry().saveMapping(
                false,
                BeanDefinitionKt.indexKey(primaryType, null, scopeQualifier),
                factory,
                false);
    }

    @Test
    public void constructorInflatesRealControllerSettingsOverlayAndSurface() {
        View surface = playerView.getVideoSurfaceView();
        assertNotNull("video surface view must be created", surface);
        assertTrue("video surface must be a TextureView", surface instanceof TextureView);
        assertNotNull("aspect ratio frame", playerView.findViewById(R.id.exo_content_frame));

        View controller = playerView.findViewById(androidx.media3.ui.R.id.exo_controller);
        assertNotNull("real MyPlayerControlView must replace the placeholder", controller);
        assertTrue(controller instanceof MyPlayerControlView);

        View settings = playerView.findViewById(R.id.setting_view);
        assertNotNull("settings panel must be inflated", settings);
        assertTrue(settings instanceof MyPlayerSettingView);

        View overlay = playerView.findViewById(R.id.view_youtube_overlay);
        assertNotNull("youtube tap overlay must be inflated", overlay);
        assertTrue(overlay instanceof YouTubeOverlay);
    }

    @Test
    public void setPlayerAttachesSurfaceAndListeners() {
        RecordingPlayer a = new RecordingPlayer();

        playerView.setPlayer(a);

        TextureView surface = (TextureView) playerView.getVideoSurfaceView();
        assertEquals("surface must be attached once", 1, a.attachCount);
        assertSame("the view's real texture surface must be attached", surface, a.textureView);
        assertEquals("view + control listeners must be registered", 2, a.listenerCount());

        YouTubeOverlay overlay = playerView.findViewById(R.id.view_youtube_overlay);
        assertSame("the tap overlay must be bound to the attached player", a, overlay.P);
        assertSame("the tap overlay must point back at the view", playerView, overlay.O);

        playerView.setPlayer(a);
        assertEquals("same player must not be attached twice", 1, a.attachCount);
        assertEquals("same player must not register listeners twice", 2, a.listenerCount());
    }

    @Test
    public void switchingPlayersDetachesOldPlayerBeforeAttachingNewOne() {
        List<String> sequence = new ArrayList<>();
        RecordingPlayer a = new RecordingPlayer("A", sequence);
        RecordingPlayer b = new RecordingPlayer("B", sequence);
        playerView.setPlayer(a);

        playerView.setPlayer(b);

        assertEquals("old player must lose every listener", 0, a.listenerCount());
        assertEquals("old player must have its surface cleared", 1, a.clearCount);
        assertNull("old player must not keep the surface", a.textureView);

        int oldDetached = sequence.lastIndexOf("A:removeListener");
        int oldCleared = sequence.indexOf("A:clearVideoTextureView");
        int newListening = sequence.indexOf("B:addListener");
        int newAttached = sequence.indexOf("B:setVideoTextureView");
        assertTrue("old player must be detached", oldDetached >= 0);
        assertTrue("old player's surface must be cleared", oldCleared >= 0);
        assertTrue("old player must be detached before the new player is attached",
                oldDetached < newAttached);
        assertTrue("old player must be detached before the new player registers listeners",
                oldDetached < newListening);
        assertTrue("old player's surface must be cleared before the new player gets it",
                oldCleared < newAttached);

        int lastOld = -1;
        int firstNew = Integer.MAX_VALUE;
        for (int i = 0; i < sequence.size(); i++) {
            String event = sequence.get(i);
            if (event.startsWith("A:")) {
                lastOld = i;
            } else if (event.startsWith("B:") && firstNew == Integer.MAX_VALUE) {
                firstNew = i;
            }
        }
        assertTrue("old player must be fully detached before the new player is attached",
                lastOld >= 0 && lastOld < firstNew);

        assertSame("the new player must receive the view's surface",
                playerView.getVideoSurfaceView(), b.textureView);
        assertEquals("new player must be attached once", 1, b.attachCount);
        assertEquals("new player must get view + control listeners", 2, b.listenerCount());
    }

    @Test
    public void setPlayerNullDetachesEverything() {
        RecordingPlayer a = new RecordingPlayer();
        playerView.setPlayer(a);

        playerView.setPlayer(null);

        assertEquals("player must lose every listener", 0, a.listenerCount());
        assertEquals("player must have its surface cleared", 1, a.clearCount);
        assertNull("player must not keep the surface", a.textureView);
        assertEquals("a null player must not attach anything", 1, a.attachCount);

        YouTubeOverlay overlay = playerView.findViewById(R.id.view_youtube_overlay);
        assertNull("the tap overlay must be unbound from the player", overlay.P);
        assertNull("the tap overlay must not keep the view", overlay.O);
    }

    @Test
    public void detachedPlayerCanBeAttachedAgain() {
        RecordingPlayer a = new RecordingPlayer();
        playerView.setPlayer(a);
        playerView.setPlayer(null);

        playerView.setPlayer(a);

        assertEquals("re-attach must set the surface again", 2, a.attachCount);
        assertSame("re-attach must use the same surface",
                playerView.getVideoSurfaceView(), a.textureView);
        assertEquals("re-attach must register listeners again", 2, a.listenerCount());
    }

    @Test
    public void destroyDetachesCurrentPlayer() {
        RecordingPlayer a = new RecordingPlayer();
        playerView.setPlayer(a);

        playerView.destroy();
        playerView = null;

        assertEquals("destroy must remove every listener", 0, a.listenerCount());
        assertEquals("destroy must clear the surface", 1, a.clearCount);
        assertNull("destroy must not keep the surface", a.textureView);
    }

    /**
     * Recording {@link Player} used as the test double. It is a real
     * {@link BasePlayer} so every unrecorded query keeps the published Media3
     * defaults instead of a hand-written stub.
     */
    static final class RecordingPlayer extends BasePlayer {

        final List<Player.Listener> listeners = new ArrayList<>();

        private final String label;
        private final List<String> events;

        TextureView textureView;
        int attachCount;
        int clearCount;
        boolean playWhenReady;
        int playbackState = Player.STATE_IDLE;

        RecordingPlayer() {
            this("player", new ArrayList<>());
        }

        RecordingPlayer(String label, List<String> sharedEvents) {
            this.label = label;
            this.events = sharedEvents;
        }

        private void record(String event) {
            events.add(label + ":" + event);
        }

        int listenerCount() {
            return listeners.size();
        }

        @Override
        public Looper getApplicationLooper() {
            return Looper.getMainLooper();
        }

        @Override
        public void addListener(Player.Listener listener) {
            listeners.add(listener);
            record("addListener");
        }

        @Override
        public void removeListener(Player.Listener listener) {
            listeners.remove(listener);
            record("removeListener");
        }

        @Override
        public void setVideoTextureView(TextureView textureView) {
            this.textureView = textureView;
            attachCount++;
            record("setVideoTextureView");
        }

        @Override
        public void clearVideoTextureView(TextureView textureView) {
            if (this.textureView == textureView) {
                this.textureView = null;
            }
            clearCount++;
            record("clearVideoTextureView");
        }

        @Override
        public void setVideoSurfaceView(SurfaceView surfaceView) {
            throw new AssertionError("the canonical view uses a TextureView");
        }

        @Override
        public void clearVideoSurfaceView(SurfaceView surfaceView) {
            throw new AssertionError("the canonical view uses a TextureView");
        }

        @Override
        public Player.Commands getAvailableCommands() {
            return new Player.Commands.Builder()
                    .addAll(
                            Player.COMMAND_SET_VIDEO_SURFACE,
                            Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
                            Player.COMMAND_GET_TIMELINE,
                            Player.COMMAND_GET_METADATA,
                            Player.COMMAND_GET_TRACKS,
                            Player.COMMAND_GET_TEXT,
                            Player.COMMAND_GET_AUDIO_ATTRIBUTES)
                    .build();
        }

        @Override
        public int getPlaybackState() {
            return playbackState;
        }

        @Override
        public PlaybackException getPlayerError() {
            return null;
        }

        @Override
        public long getCurrentPosition() {
            return 0;
        }

        @Override
        public long getDuration() {
            return C.TIME_UNSET;
        }

        @Override
        public Tracks getCurrentTracks() {
            return Tracks.EMPTY;
        }

        @Override
        public PlaybackParameters getPlaybackParameters() {
            return PlaybackParameters.DEFAULT;
        }

        @Override
        public VideoSize getVideoSize() {
            return VideoSize.UNKNOWN;
        }

        @Override
        public boolean getPlayWhenReady() {
            return playWhenReady;
        }

        @Override
        public void setPlayWhenReady(boolean playWhenReady) {
            this.playWhenReady = playWhenReady;
        }

        @Override
        public void prepare() {
        }

        @Override
        public void stop() {
        }

        @Override
        public void release() {
        }

        @Override
        public void seekTo(int mediaItemIndex, long positionMs, int seekCommand, boolean isRepeatingCurrentItem) {
        }

        @Override
        public void setPlaybackParameters(PlaybackParameters playbackParameters) {
        }

        @Override
        public void setAudioAttributes(AudioAttributes audioAttributes, boolean handleAudioFocus) {
        }

        // ---- remaining Player contract -------------------------------------------------
        // BasePlayer only implements a small part of Player, so the recording player
        // supplies the rest explicitly. Values are the published Media3 defaults and
        // are recorded where the canonical view reads them.

        private int repeatMode = Player.REPEAT_MODE_OFF;
        private boolean shuffleModeEnabled;
        private float volume = 1f;

        @Override
        public void setMediaItems(List<MediaItem> mediaItems, boolean resetPosition) {
        }

        @Override
        public void setMediaItems(List<MediaItem> mediaItems, int startIndex, long startPositionMs) {
        }

        @Override
        public void addMediaItems(int index, List<MediaItem> mediaItems) {
        }

        @Override
        public void moveMediaItems(int fromIndex, int toIndex, int newIndex) {
        }

        @Override
        public void replaceMediaItems(int fromIndex, int toIndex, List<MediaItem> mediaItems) {
        }

        @Override
        public void removeMediaItems(int fromIndex, int toIndex) {
        }

        @Override
        public int getPlaybackSuppressionReason() {
            return Player.PLAYBACK_SUPPRESSION_REASON_NONE;
        }

        @Override
        public void setRepeatMode(int repeatMode) {
            this.repeatMode = repeatMode;
        }

        @Override
        public int getRepeatMode() {
            return repeatMode;
        }

        @Override
        public void setShuffleModeEnabled(boolean shuffleModeEnabled) {
            this.shuffleModeEnabled = shuffleModeEnabled;
        }

        @Override
        public boolean getShuffleModeEnabled() {
            return shuffleModeEnabled;
        }

        @Override
        public boolean isLoading() {
            return false;
        }

        @Override
        public long getSeekBackIncrement() {
            return 10_000L;
        }

        @Override
        public long getSeekForwardIncrement() {
            return 10_000L;
        }

        @Override
        public long getMaxSeekToPreviousPosition() {
            return 3_000L;
        }

        @Override
        public TrackSelectionParameters getTrackSelectionParameters() {
            return TrackSelectionParameters.DEFAULT_WITHOUT_CONTEXT;
        }

        @Override
        public void setTrackSelectionParameters(TrackSelectionParameters parameters) {
        }

        @Override
        public MediaMetadata getMediaMetadata() {
            return MediaMetadata.EMPTY;
        }

        @Override
        public MediaMetadata getPlaylistMetadata() {
            return MediaMetadata.EMPTY;
        }

        @Override
        public void setPlaylistMetadata(MediaMetadata mediaMetadata) {
        }

        @Override
        public Timeline getCurrentTimeline() {
            return Timeline.EMPTY;
        }

        @Override
        public int getCurrentPeriodIndex() {
            return 0;
        }

        @Override
        public int getCurrentMediaItemIndex() {
            return 0;
        }

        @Override
        public long getBufferedPosition() {
            return 0;
        }

        @Override
        public long getTotalBufferedDuration() {
            return 0;
        }

        @Override
        public boolean isPlayingAd() {
            return false;
        }

        @Override
        public int getCurrentAdGroupIndex() {
            return C.INDEX_UNSET;
        }

        @Override
        public int getCurrentAdIndexInAdGroup() {
            return C.INDEX_UNSET;
        }

        @Override
        public long getContentPosition() {
            return 0;
        }

        @Override
        public long getContentBufferedPosition() {
            return 0;
        }

        @Override
        public AudioAttributes getAudioAttributes() {
            return AudioAttributes.DEFAULT;
        }

        @Override
        public void setVolume(float volume) {
            this.volume = volume;
        }

        @Override
        public float getVolume() {
            return volume;
        }

        @Override
        public void setVideoSurface(Surface surface) {
            throw new AssertionError("the canonical view uses a TextureView");
        }

        @Override
        public void clearVideoSurface() {
            record("clearVideoSurface");
        }

        @Override
        public void clearVideoSurface(Surface surface) {
            throw new AssertionError("the canonical view uses a TextureView");
        }

        @Override
        public void setVideoSurfaceHolder(SurfaceHolder surfaceHolder) {
            throw new AssertionError("the canonical view uses a TextureView");
        }

        @Override
        public void clearVideoSurfaceHolder(SurfaceHolder surfaceHolder) {
            throw new AssertionError("the canonical view uses a TextureView");
        }

        @Override
        public Size getSurfaceSize() {
            return Size.ZERO;
        }

        @Override
        public CueGroup getCurrentCues() {
            return CueGroup.EMPTY_TIME_ZERO;
        }

        @Override
        public DeviceInfo getDeviceInfo() {
            return DeviceInfo.UNKNOWN;
        }

        @Override
        public int getDeviceVolume() {
            return 0;
        }

        @Override
        public boolean isDeviceMuted() {
            return false;
        }

        @Override
        public void setDeviceVolume(int volume) {
        }

        @Override
        public void setDeviceVolume(int volume, int flags) {
        }

        @Override
        public void increaseDeviceVolume() {
        }

        @Override
        public void increaseDeviceVolume(int flags) {
        }

        @Override
        public void decreaseDeviceVolume() {
        }

        @Override
        public void decreaseDeviceVolume(int flags) {
        }

        @Override
        public void setDeviceMuted(boolean muted) {
        }

        @Override
        public void setDeviceMuted(boolean muted, int flags) {
        }
    }
}
