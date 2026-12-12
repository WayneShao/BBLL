package com.xx.blbl.platform;

import android.app.Activity;
import android.app.Dialog;
import android.view.KeyEvent;
import android.view.View;
import android.widget.PopupWindow;
import com.xx.blbl.rayneo.RayNeoRuntime;
import com.xx.blbl.rayneo.RayNeoSettings;
import com.xx.blbl.rayneo.StereoPopupWindow;
import com.xx.blbl.rayneo.ViewIdentity;

/** Selects X3 Pro window presentation without replacing any TV playback code. */
public final class Presentation {
    private Presentation() { }

    /**
     * Playback seam a spatial presentation layer drives.  The RayNeo build
     * keeps its existing player wiring, but every flavour declares the same
     * nested type so the shared player code compiles unchanged.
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

    public static int contentWidth(Activity activity, int windowWidth) {
        return RayNeoRuntime.enabled(activity) ? windowWidth / 2 : windowWidth;
    }
    public static void attach(Activity activity) { RayNeoRuntime.installMain(activity); }
    public static void pause(Activity activity, boolean paused) { RayNeoRuntime.pause(activity, paused); }
    public static void destroy(Activity activity) { RayNeoRuntime.destroyMain(activity); }
    public static void settings(View root) { RayNeoSettings.install(root); }
    public static void bound(View view) { ViewIdentity.bound(view); }
    public static boolean isRayNeo(android.content.Context context) {
        return context != null && RayNeoRuntime.enabled(context);
    }
    public static boolean deferPagerArrow(View pager, KeyEvent event) {
        return RayNeoRuntime.deferPagerArrow(pager, event);
    }
    public static void show(Dialog dialog) { RayNeoRuntime.show(dialog); }
    public static PopupWindow popup(View content, int width, int height, boolean focusable) {
        return new StereoPopupWindow(content, width, height, focusable);
    }

    public static void onApplicationCreate(android.app.Application app) { }
    public static boolean requiresTextureView(android.content.Context context) { return true; }
    public static boolean preferSurfaceView(android.content.Context context) { return false; }
    public static boolean requiresSafeSurfaceSwitch(android.content.Context context) { return false; }
    public static void attachPlayer(android.app.Activity activity, android.view.View playerRoot, PlayerHost host) { }
    public static void detachPlayer(android.app.Activity activity, android.view.View playerRoot) { }
    public static boolean keepPlaybackAliveOnStop(android.app.Activity activity) { return false; }
    public static void onPlayerHostStarted(android.app.Activity activity) { }
    public static void onPlayerHostStopped(android.app.Activity activity) { }
}
