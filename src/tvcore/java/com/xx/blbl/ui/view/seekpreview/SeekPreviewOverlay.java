package com.xx.blbl.ui.view.seekpreview;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import com.xx.blbl.R;
import java.util.Locale;

/**
 * Thumbnail bubble drawn above the seek bar while the user scrubs.
 *
 * <p>It has two states: a loaded sprite tile, and a text-only fallback showing
 * the target time when no picture is available (still loading, failed request,
 * or a video without video-shot data). The bubble never takes focus, so TV
 * remote handling stays on the time bar.</p>
 */
public final class SeekPreviewOverlay extends FrameLayout {

    private final ImageView imageView;
    private final TextView timeView;
    private final FrameLayout.LayoutParams placeholderParams;
    private final FrameLayout.LayoutParams captionParams;
    private final int tileWidth;
    private final int tileHeight;

    public SeekPreviewOverlay(Context context) {
        super(context);
        this.tileWidth = Math.round(getResources().getDimension(R.dimen.px320));
        this.tileHeight = Math.round(getResources().getDimension(R.dimen.px180));

        setVisibility(GONE);
        setFocusable(false);
        setFocusableInTouchMode(false);
        setClickable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setClipChildren(false);

        GradientDrawable background = new GradientDrawable();
        background.setColor(0xE6101010);
        background.setCornerRadius(getResources().getDimension(R.dimen.px8));
        setBackground(background);

        this.imageView = new ImageView(context);
        this.imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        this.imageView.setBackgroundColor(0xFF101010);
        LayoutParams imageParams = new LayoutParams(this.tileWidth, this.tileHeight);
        imageParams.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        addView(this.imageView, imageParams);

        this.timeView = new TextView(context);
        this.timeView.setTextColor(Color.WHITE);
        this.timeView.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.px30));
        this.timeView.setGravity(Gravity.CENTER);
        this.timeView.setSingleLine(true);
        this.timeView.setBackgroundColor(0x99000000);
        this.placeholderParams = new LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT);
        this.captionParams = new LayoutParams(LayoutParams.MATCH_PARENT,
                Math.round(getResources().getDimension(R.dimen.px40)));
        this.captionParams.gravity = Gravity.BOTTOM;
        addView(this.timeView, this.placeholderParams);
    }

    public int bubbleWidth() {
        return this.tileWidth;
    }

    public int bubbleHeight() {
        return this.tileHeight;
    }

    /** Shows the target time without a picture. */
    public void showTime(int seconds) {
        this.imageView.setImageDrawable(null);
        this.imageView.setVisibility(GONE);
        if (this.timeView.getLayoutParams() != this.placeholderParams) {
            this.timeView.setLayoutParams(this.placeholderParams);
        }
        updateTime(seconds);
        setVisibility(VISIBLE);
    }

    /** Updates only the time label, keeping whatever picture is shown. */
    public void updateTime(int seconds) {
        String text = formatTime(seconds);
        if (!text.contentEquals(this.timeView.getText())) {
            this.timeView.setText(text);
        }
    }

    /** Shows a decoded sprite tile plus the target time below it. */
    public void showTile(Bitmap bitmap, int seconds) {
        if (bitmap == null) {
            showTime(seconds);
            return;
        }
        this.imageView.setVisibility(VISIBLE);
        this.imageView.setImageBitmap(bitmap);
        if (this.timeView.getLayoutParams() != this.captionParams) {
            this.timeView.setLayoutParams(this.captionParams);
        }
        updateTime(seconds);
        setVisibility(VISIBLE);
    }

    public void hidePreview() {
        setVisibility(GONE);
        this.imageView.setImageDrawable(null);
    }

    public boolean isPreviewShown() {
        return getVisibility() == View.VISIBLE;
    }

    /** Whether the bubble currently draws a picture rather than only the time. */
    boolean hasPicture() {
        return this.imageView.getVisibility() == View.VISIBLE
                && this.imageView.getDrawable() != null;
    }

    /** Bubble caption, for tests. */
    String text() {
        return this.timeView.getText().toString();
    }

    /** Formats seconds as {@code m:ss}, or {@code h:mm:ss} past one hour. */
    public static String formatTime(int seconds) {
        int safe = Math.max(0, seconds);
        int hours = safe / 3600;
        int minutes = (safe % 3600) / 60;
        int remainder = safe % 60;
        if (hours > 0) {
            return String.format(Locale.US, "%d:%02d:%02d", hours, minutes, remainder);
        }
        return String.format(Locale.US, "%d:%02d", minutes, remainder);
    }
}
