package com.xx.blbl.ui.view.exoplayer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import com.xx.blbl.playback.pbp.PbpCurve;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Transparent, non-interactive overlay that draws the PBP high-energy curve and
 * chapter ticks above the seek bar.
 *
 * <p>The view is intentionally inert: it is not focusable, not clickable and
 * never consumes touch events, so remote focus and touch seek behaviour stay
 * with the player controls underneath. It is also hidden from accessibility so
 * a screen reader cannot land on an unlabelled decoration.</p>
 */
public final class HighEnergyOverlayView extends View {

    private static final int COLOR_FILL = 0x40FF3B5C;
    private static final int COLOR_STROKE = 0xCCFF6B8A;
    private static final int COLOR_CHAPTER = 0x66FFFFFF;

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint chapterPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path linePath = new Path();
    private final Path fillPath = new Path();

    private float[] points;
    private long durationMs;
    private List<PbpCurve.Chapter> chapters = Collections.emptyList();
    private int leftInsetPx;
    private int rightInsetPx;

    public HighEnergyOverlayView(Context context) {
        super(context);
        init();
    }

    public HighEnergyOverlayView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public HighEnergyOverlayView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        setWillNotDraw(false);
        setClickable(false);
        setLongClickable(false);
        setFocusable(false);
        setFocusableInTouchMode(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setContentDescription(null);

        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(COLOR_FILL);

        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(dp(1.5f));
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);
        strokePaint.setColor(COLOR_STROKE);

        chapterPaint.setStyle(Paint.Style.STROKE);
        chapterPaint.setStrokeWidth(dp(1f));
        chapterPaint.setColor(COLOR_CHAPTER);
    }

    /** Replaces the drawn curve; {@code null} clears it. */
    public void setPbpCurve(PbpCurve curve) {
        this.points = curve == null ? null : curve.getValues();
        this.durationMs = curve == null ? 0L : curve.getDurationMs();
        invalidate();
    }

    /** Replaces the chapter ticks; {@code null} clears them. */
    public void setChapters(List<PbpCurve.Chapter> chapters) {
        if (chapters == null || chapters.isEmpty()) {
            this.chapters = Collections.emptyList();
        } else {
            List<PbpCurve.Chapter> copy = new ArrayList<>(chapters.size());
            for (PbpCurve.Chapter chapter : chapters) {
                if (chapter != null) {
                    copy.add(chapter);
                }
            }
            this.chapters = copy;
        }
        invalidate();
    }

    /** Horizontal room kept free on each side, for example control padding. */
    public void setTrackHorizontalInsets(int leftPx, int rightPx) {
        this.leftInsetPx = Math.max(0, leftPx);
        this.rightInsetPx = Math.max(0, rightPx);
        invalidate();
    }

    /** Removes both the curve and the chapter ticks. */
    public void clear() {
        this.points = null;
        this.durationMs = 0L;
        this.chapters = Collections.emptyList();
        invalidate();
    }

    public boolean hasCurve() {
        return this.points != null && this.points.length >= 2;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        // Never consume a gesture: taps and swipes belong to the seek bar.
        return false;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int width = getWidth();
        int height = getHeight();
        int left = Math.min(this.leftInsetPx, width);
        int right = Math.max(left, width - this.rightInsetPx);
        int trackWidth = right - left;
        if (trackWidth <= 0 || height <= 0) {
            return;
        }

        float top = height * 0.08f;
        float bottom = height * 0.92f;

        float[] values = this.points;
        if (values != null && values.length >= 2) {
            drawCurve(canvas, values, left, right, trackWidth, top, bottom);
        }
        drawChapters(canvas, left, trackWidth, top, bottom);
    }

    private void drawCurve(Canvas canvas, float[] values, int left, int right,
            int trackWidth, float top, float bottom) {
        int last = values.length - 1;
        float span = bottom - top;

        linePath.reset();
        float startX = left;
        float startY = bottom - span * clampUnit(values[0]);
        linePath.moveTo(startX, startY);
        float previousX = startX;
        float previousY = startY;
        for (int i = 1; i <= last; i++) {
            float x = left + trackWidth * ((float) i / (float) last);
            float y = bottom - span * clampUnit(values[i]);
            float midX = (previousX + x) * 0.5f;
            float midY = (previousY + y) * 0.5f;
            linePath.quadTo(previousX, previousY, midX, midY);
            previousX = x;
            previousY = y;
        }
        linePath.lineTo(previousX, previousY);

        canvas.drawPath(linePath, strokePaint);

        fillPath.set(linePath);
        fillPath.lineTo(right, bottom);
        fillPath.lineTo(left, bottom);
        fillPath.close();
        canvas.drawPath(fillPath, fillPaint);
    }

    private void drawChapters(Canvas canvas, int left, int trackWidth, float top, float bottom) {
        if (this.durationMs <= 0L || this.chapters.isEmpty()) {
            return;
        }
        for (PbpCurve.Chapter chapter : this.chapters) {
            long fromMs = chapter.getFromMs();
            if (fromMs < 0L || fromMs >= this.durationMs) {
                continue;
            }
            float fraction = (float) ((double) fromMs / (double) this.durationMs);
            float x = left + trackWidth * clampUnit(fraction);
            canvas.drawLine(x, top, x, bottom, chapterPaint);
        }
    }

    private static float clampUnit(float value) {
        if (value < 0f) {
            return 0f;
        }
        return value > 1f ? 1f : value;
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }
}
