package com.xx.blbl.ui.view.subtitles;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import com.xx.blbl.R;

/**
 * Applies {@link SubtitleStyle} to the player's caption view without taking
 * over any of the player's own layout rules.
 *
 * <p>The player moves the caption between {@code px60} (controls hidden) and
 * {@code px300} (controls visible).  A user bottom offset is therefore always
 * added to that current baseline, never used as the whole margin.  The first
 * {@link #apply(TextView)} call records the view's existing margin as its
 * baseline, so an in-flight control-bar offset is preserved instead of being
 * reset to zero.</p>
 *
 * <p>The background is rebuilt as a rounded black drawable with the requested
 * alpha.  The corner radius is the same {@code px15} resource the shipped
 * caption uses, so the default look is unchanged apart from the opacity.</p>
 */
public final class SubtitleAppearance {

    /** Key for the baseline margin currently owned by the control-bar rule. */
    private static final int TAG_BASE_MARGIN = R.id.subtitle_style_base_margin;
    /** Key for the user's bottom offset in pixels. */
    private static final int TAG_BOTTOM_OFFSET = R.id.subtitle_style_bottom_offset;

    private SubtitleAppearance() {
    }

    /** Applies the saved style; safe to call before the first playback frame. */
    public static void apply(TextView subtitle) {
        if (subtitle == null) {
            return;
        }
        apply(subtitle, SubtitlePreferences.load(subtitle.getContext()));
    }

    public static void apply(TextView subtitle, SubtitleStyle style) {
        if (subtitle == null || style == null) {
            return;
        }
        Context context = subtitle.getContext();
        subtitle.setBackground(background(context, style.getBackgroundAlpha()));

        int offset = dp(context, style.getBottomOffsetDp());
        subtitle.setTag(TAG_BOTTOM_OFFSET, offset);

        int base = baseMargin(subtitle);
        subtitle.setTag(TAG_BASE_MARGIN, base);
        setBottomMargin(subtitle, base + offset);
    }

    /**
     * Called by the player's controller-visibility listener.
     *
     * <p>Reproduces the shipped {@code px300}/{@code px60} movement and adds the
     * saved user offset.  It works even if {@link #apply(TextView)} has not run
     * yet (offset defaults to zero).</p>
     */
    public static void onControllerVisibilityChanged(TextView subtitle, boolean controlsVisible) {
        if (subtitle == null) {
            return;
        }
        Context context = subtitle.getContext();
        int base = context.getResources().getDimensionPixelSize(
                controlsVisible ? R.dimen.px300 : R.dimen.px60);
        subtitle.setTag(TAG_BASE_MARGIN, base);
        setBottomMargin(subtitle, base + bottomOffset(subtitle));
    }

    /**
     * The margin the control-bar rule last established, or the view's current
     * margin when this view has not been seen before.
     */
    static int baseMargin(TextView subtitle) {
        Object tag = subtitle.getTag(TAG_BASE_MARGIN);
        if (tag instanceof Integer) {
            return (Integer) tag;
        }
        ViewGroup.LayoutParams params = subtitle.getLayoutParams();
        if (params instanceof FrameLayout.LayoutParams) {
            return ((FrameLayout.LayoutParams) params).bottomMargin;
        }
        return 0;
    }

    static int bottomOffset(TextView subtitle) {
        Object tag = subtitle.getTag(TAG_BOTTOM_OFFSET);
        return tag instanceof Integer ? (Integer) tag : 0;
    }

    static int dp(Context context, int value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                context.getResources().getDisplayMetrics()));
    }

    static Drawable background(Context context, int alpha) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(Color.argb(SubtitleStyle.clampBackgroundAlpha(alpha), 0, 0, 0));
        drawable.setCornerRadius(context.getResources().getDimension(R.dimen.px15));
        return drawable;
    }

    private static void setBottomMargin(TextView subtitle, int margin) {
        ViewGroup.LayoutParams params = subtitle.getLayoutParams();
        if (!(params instanceof FrameLayout.LayoutParams)) {
            return;
        }
        FrameLayout.LayoutParams frame = (FrameLayout.LayoutParams) params;
        if (frame.bottomMargin == margin) {
            return;
        }
        frame.bottomMargin = margin;
        subtitle.requestLayout();
    }
}
