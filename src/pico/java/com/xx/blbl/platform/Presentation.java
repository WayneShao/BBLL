package com.xx.blbl.platform;

import android.app.Activity;
import android.app.Dialog;
import android.view.KeyEvent;
import android.view.View;
import android.widget.PopupWindow;
import com.xx.blbl.pico.PicoFollowHost;
import com.xx.blbl.pico.PicoRuntime;
import com.xx.blbl.pico.PicoSettings;

/**
 * PICO Space Pro keeps the TV 2D single-panel layout and only adds an optional
 * follow-screen stage.  Playback/UI logic stays the shared TV tree; the spatial
 * window, the external TextureView and the follow lifecycle live behind
 * {@link PicoRuntime}.
 */
public final class Presentation {
    private Presentation() { }

    /**
     * Playback seam the follow stage drives.  It is identical in every flavour
     * so the shared player code compiles unchanged; PICO adapts it to
     * {@link PicoFollowHost} below.
     */
    public interface PlayerHost {
        String getTitle();
        boolean isPlaying();
        void togglePlayPause();
        void seekByMs(long deltaMs);
        void attachExternalTextureView(android.view.TextureView textureView);
        void restoreLocalVideoSurface();
        void onFollowStageStoppedWhileHostBackgrounded();

        default void exitPlayerToList() {
        }

        default float videoAspectRatio() {
            return 0f;
        }
    }

    public static int contentWidth(Activity activity, int windowWidth) { return windowWidth; }
    public static void attach(Activity activity) { }
    public static void pause(Activity activity, boolean paused) { }
    public static void destroy(Activity activity) { }
    public static void settings(View root) { PicoSettings.install(root); }
    public static void bound(View view) { }
    public static boolean isRayNeo(android.content.Context context) { return false; }
    public static boolean deferPagerArrow(View pager, KeyEvent event) { return false; }
    public static void show(Dialog dialog) { dialog.show(); }
    public static PopupWindow popup(View content, int width, int height, boolean focusable) {
        return new PopupWindow(content, width, height, focusable);
    }

    public static void onApplicationCreate(android.app.Application app) {
        PicoRuntime.onApplicationCreate(app);
    }
    public static boolean requiresTextureView(android.content.Context context) { return true; }
    public static boolean preferSurfaceView(android.content.Context context) { return true; }
    public static boolean requiresSafeSurfaceSwitch(android.content.Context context) { return false; }
    public static void attachPlayer(android.app.Activity activity, android.view.View playerRoot, PlayerHost host) {
        PicoRuntime.attachPlayer(activity, playerRoot, host == null ? null : new FollowHostAdapter(host));
    }
    public static void detachPlayer(android.app.Activity activity, android.view.View playerRoot) {
        PicoRuntime.detachPlayer(activity, playerRoot);
    }
    public static boolean keepPlaybackAliveOnStop(android.app.Activity activity) {
        return PicoRuntime.keepPlaybackAliveOnStop(activity);
    }
    public static void onPlayerHostStarted(android.app.Activity activity) {
        PicoRuntime.onPlayerHostStarted(activity);
    }
    public static void onPlayerHostStopped(android.app.Activity activity) {
        PicoRuntime.onPlayerHostStopped(activity);
    }

    /** Adapts the shared, Android-only seam to the PICO follow-stage contract. */
    private static final class FollowHostAdapter implements PicoFollowHost {
        private final PlayerHost host;

        FollowHostAdapter(PlayerHost host) {
            this.host = host;
        }

        @Override public String getTitle() { return host.getTitle(); }
        @Override public boolean isPlaying() { return host.isPlaying(); }
        @Override public void togglePlayPause() { host.togglePlayPause(); }
        @Override public void seekByMs(long deltaMs) { host.seekByMs(deltaMs); }
        @Override public void attachExternalTextureView(android.view.TextureView textureView) {
            host.attachExternalTextureView(textureView);
        }
        @Override public void restoreLocalVideoSurface() { host.restoreLocalVideoSurface(); }
        @Override public void onFollowStageStoppedWhileHostBackgrounded() {
            host.onFollowStageStoppedWhileHostBackgrounded();
        }

        @Override public void exitPlayerToList() {
            host.exitPlayerToList();
        }

        @Override public float videoAspectRatio() {
            return host.videoAspectRatio();
        }
    }
}
