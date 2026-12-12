package com.xx.blbl.pico;

import android.view.TextureView;

/**
 * Playback seam the PICO follow stage drives.
 *
 * <p>The shared TV player implements this through
 * {@code com.xx.blbl.platform.Presentation.PlayerHost}; every member maps 1:1
 * to a Java method so {@code Presentation} can adapt the host without touching
 * the spatial module.</p>
 *
 * <p>The follow stage never owns the media session: it borrows the running
 * player by pushing the stage {@link TextureView} into
 * {@link #attachExternalTextureView(TextureView)} and hands the surface back
 * with {@link #restoreLocalVideoSurface()} when the stage goes away.</p>
 */
public interface PicoFollowHost {

    /** Fallback ratio used when the host does not know the video aspect. */
    float DEFAULT_VIDEO_ASPECT_RATIO = 16f / 9f;

    /** Current media title, used by the stage HUD. */
    String getTitle();

    /** Whether the underlying player is currently playing. */
    boolean isPlaying();

    /** Toggles play/pause on the shared player. */
    void togglePlayPause();

    /** Seeks relative to the current position; negative values rewind. */
    void seekByMs(long deltaMs);

    /**
     * Renders the running player into {@code textureView}. Implementations must
     * keep the media session alive and stop rendering into the 2D host surface.
     */
    void attachExternalTextureView(TextureView textureView);

    /** Returns rendering to the regular 2D player surface. */
    void restoreLocalVideoSurface();

    /**
     * Aspect ratio (width / height) of the current video. Values that are not
     * positive or not finite are treated as
     * {@link #DEFAULT_VIDEO_ASPECT_RATIO}.
     *
     * <p>Kept as a default method so the shared Java adapter that predates the
     * follow HUD keeps compiling unchanged.</p>
     */
    default float videoAspectRatio() {
        return DEFAULT_VIDEO_ASPECT_RATIO;
    }

    /**
     * The stage disappeared while the TV host activity was in the background,
     * so no surface is left to render into. Implementations must stop playback
     * instead of leaving audio running without a visible surface.
     */
    void onFollowStageStoppedWhileHostBackgrounded();

    /**
     * Closes the 2D player screen and returns to the underlying video list.
     * Invoked when exiting a follow screen that was opened automatically on
     * video click.
     */
    default void exitPlayerToList() {
    }
}
