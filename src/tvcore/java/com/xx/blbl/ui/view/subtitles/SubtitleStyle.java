package com.xx.blbl.ui.view.subtitles;

/**
 * User-adjustable subtitle appearance: background opacity and the extra
 * distance between the subtitle and the bottom edge.
 *
 * <p>Only the two values this feature owns live here.  The font size, the
 * selected subtitle track and the player's own control-bar avoidance remain
 * untouched.</p>
 *
 * <p>Values are normalised on construction so a corrupted preference can never
 * remove the background entirely or push the subtitle off screen.</p>
 */
public final class SubtitleStyle {

    /** The shipped caption background is {@code #77000000}; keep it the default. */
    public static final int DEFAULT_BACKGROUND_ALPHA = 0x77;

    /** The shipped caption sits on the layout's own bottom margin. */
    public static final int DEFAULT_BOTTOM_OFFSET_DP = 0;

    public static final int MIN_BOTTOM_OFFSET_DP = 0;
    public static final int MAX_BOTTOM_OFFSET_DP = 48;

    private static final int[] BACKGROUND_ALPHAS = {0, 64, 119, 153, 191, 230};
    private static final int[] BOTTOM_OFFSETS_DP = {0, 8, 16, 24, 32, 48};

    private final int backgroundAlpha;
    private final int bottomOffsetDp;

    public SubtitleStyle(int backgroundAlpha, int bottomOffsetDp) {
        this.backgroundAlpha = clampBackgroundAlpha(backgroundAlpha);
        this.bottomOffsetDp = clampBottomOffsetDp(bottomOffsetDp);
    }

    public static SubtitleStyle defaults() {
        return new SubtitleStyle(DEFAULT_BACKGROUND_ALPHA, DEFAULT_BOTTOM_OFFSET_DP);
    }

    /** 0 (transparent) to 255 (opaque), matching {@link android.graphics.Color#argb}. */
    public static int clampBackgroundAlpha(int value) {
        return Math.max(0, Math.min(255, value));
    }

    public static int clampBottomOffsetDp(int value) {
        return Math.max(MIN_BOTTOM_OFFSET_DP, Math.min(MAX_BOTTOM_OFFSET_DP, value));
    }

    /** Moderate presets; the default ({@code 0x77}) is one of them. */
    public static int[] backgroundAlphaOptions() {
        return BACKGROUND_ALPHAS.clone();
    }

    /** Moderate presets in dp; 0 keeps the shipped position. */
    public static int[] bottomOffsetOptionsDp() {
        return BOTTOM_OFFSETS_DP.clone();
    }

    /** Rounded opacity percentage used by the settings labels. */
    public static int percent(int alpha) {
        return Math.round(clampBackgroundAlpha(alpha) * 100f / 255f);
    }

    public int getBackgroundAlpha() {
        return backgroundAlpha;
    }

    public int getBottomOffsetDp() {
        return bottomOffsetDp;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof SubtitleStyle)) {
            return false;
        }
        SubtitleStyle style = (SubtitleStyle) other;
        return backgroundAlpha == style.backgroundAlpha && bottomOffsetDp == style.bottomOffsetDp;
    }

    @Override
    public int hashCode() {
        return 31 * backgroundAlpha + bottomOffsetDp;
    }

    @Override
    public String toString() {
        return "SubtitleStyle{alpha=" + backgroundAlpha + ", bottomDp=" + bottomOffsetDp + '}';
    }
}
