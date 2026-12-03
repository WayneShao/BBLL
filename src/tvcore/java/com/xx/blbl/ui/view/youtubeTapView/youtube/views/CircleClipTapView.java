package com.xx.blbl.ui.view.youtubeTapView.youtube.views;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.util.DisplayMetrics;
import android.view.View;
import androidx.core.content.ContextCompat;
import com.xx.blbl.R;
import kotlin.Unit;
import kotlin.jvm.functions.Function0;
import kotlin.jvm.internal.Intrinsics;

/**
 * Draws the arc shaped background and the scaling circle used by the YouTube
 * style double tap overlay.
 */
public final class CircleClipTapView extends View {

    private static final Function0<Unit> NO_OP = new Function0<Unit>() {
        @Override
        public Unit invoke() {
            return Unit.INSTANCE;
        }
    };

    private final Paint backgroundPaint = new Paint();
    private final Paint circlePaint = new Paint();

    private int widthPx;
    private int heightPx;

    private final Path shapePath = new Path();
    private boolean isLeft = true;

    private float cX;
    private float cY;
    private float currentRadius;

    private final int minRadius;
    private final int maxRadius;

    private ValueAnimator valueAnimator;
    private boolean forceReset;

    private Function0<Unit> performAtEnd = NO_OP;
    private float arcSize;

    public CircleClipTapView(Context context, AttributeSet attrs) {
        super(context, attrs);
        Intrinsics.checkNotNullParameter(attrs, "attrs");
        if (context == null) {
            throw new IllegalArgumentException("Context is null.");
        }

        backgroundPaint.setStyle(Paint.Style.FILL);
        backgroundPaint.setAntiAlias(true);
        backgroundPaint.setColor(ContextCompat.getColor(context, R.color.dtpv_yt_background_circle_color));

        circlePaint.setStyle(Paint.Style.FILL);
        circlePaint.setAntiAlias(true);
        circlePaint.setColor(ContextCompat.getColor(context, R.color.dtpv_yt_tap_circle_color));

        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        widthPx = metrics.widthPixels;
        heightPx = metrics.heightPixels;
        minRadius = (int) (30.0f * metrics.density);
        maxRadius = (int) (400.0f * metrics.density);

        updatePathShape();
        valueAnimator = getCircleAnimator();

        // Property initialisers run after the init block in the Kotlin original,
        // so the very first path is built with the default 0f and is replaced by
        // the first setArcSize(...) call from YouTubeOverlay.
        arcSize = 80.0f;
    }

    private ValueAnimator getCircleAnimator() {
        if (valueAnimator == null) {
            ValueAnimator animator = ValueAnimator.ofFloat(0.0f, 1.0f);
            animator.setDuration(getAnimationDuration());
            animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator animation) {
                    float factor = ((Float) animation.getAnimatedValue()).floatValue();
                    currentRadius = minRadius + ((maxRadius - minRadius) * factor);
                    invalidate();
                }
            });
            animator.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationStart(Animator animation) {
                    setVisibility(VISIBLE);
                }

                @Override
                public void onAnimationEnd(Animator animation) {
                    if (!forceReset) {
                        performAtEnd.invoke();
                    }
                }
            });
            valueAnimator = animator;
        }
        return valueAnimator;
    }

    /**
     * Restarts the circle animation after running {@code body}, without letting
     * the forced end of the running animation trigger {@link #performAtEnd}.
     */
    public final void resetAnimation(Function0<Unit> body) {
        Intrinsics.checkNotNullParameter(body, "body");
        forceReset = true;
        getCircleAnimator().end();
        body.invoke();
        forceReset = false;
        getCircleAnimator().start();
    }

    /**
     * Places the tap circle and flips the background arc to the tapped side.
     */
    public final void updatePosition(float x, float y) {
        cX = x;
        cY = y;

        boolean newIsLeft = x <= ((float) (getResources().getDisplayMetrics().widthPixels / 2));
        if (isLeft != newIsLeft) {
            isLeft = newIsLeft;
            updatePathShape();
        }
    }

    private void updatePathShape() {
        float halfWidth = widthPx * 0.5f;

        shapePath.reset();

        float edge = isLeft ? 0.0f : (float) widthPx;
        float direction = isLeft ? 1.0f : -1.0f;

        shapePath.moveTo(edge, 0.0f);
        shapePath.lineTo((direction * (halfWidth - arcSize)) + edge, 0.0f);
        shapePath.quadTo(
                (direction * (halfWidth + arcSize)) + edge,
                ((float) heightPx) / 2.0f,
                (direction * (halfWidth - arcSize)) + edge,
                (float) heightPx);
        shapePath.lineTo(edge, (float) heightPx);
        shapePath.close();
        invalidate();
    }

    public final long getAnimationDuration() {
        ValueAnimator animator = valueAnimator;
        return animator != null ? animator.getDuration() : 650L;
    }

    public final float getArcSize() {
        return arcSize;
    }

    public final int getCircleBackgroundColor() {
        return backgroundPaint.getColor();
    }

    public final int getCircleColor() {
        return circlePaint.getColor();
    }

    public final Function0<Unit> getPerformAtEnd() {
        return performAtEnd;
    }

    @Override
    public final void onDraw(Canvas canvas) {
        Intrinsics.checkNotNullParameter(canvas, "canvas");
        super.onDraw(canvas);

        canvas.clipPath(shapePath);
        canvas.drawPath(shapePath, backgroundPaint);
        canvas.drawCircle(cX, cY, currentRadius, circlePaint);
    }

    @Override
    public final void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        widthPx = w;
        heightPx = h;
        updatePathShape();
    }

    public final void setAnimationDuration(long duration) {
        getCircleAnimator().setDuration(duration);
    }

    public final void setArcSize(float size) {
        arcSize = size;
        updatePathShape();
    }

    public final void setCircleBackgroundColor(int color) {
        backgroundPaint.setColor(color);
    }

    public final void setCircleColor(int color) {
        circlePaint.setColor(color);
    }

    public final void setPerformAtEnd(Function0<Unit> callback) {
        Intrinsics.checkNotNullParameter(callback, "<set-?>");
        performAtEnd = callback;
    }
}
