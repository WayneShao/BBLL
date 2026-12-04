package com.xx.blbl.ui.view.exoplayer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import com.xx.blbl.playback.pbp.TimelineNode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Subtle chapter and AI node ticks drawn directly on top of {@code exo_progress}.
 *
 * <p>Deliberately low-contrast and completely non-interactive so the primary
 * seek bar keeps full focus, touch and key handling while still hinting where
 * chapter boundaries sit.</p>
 */
public final class ProgressBarChapterOverlayView extends View {

    private static final int COLOR_CHAPTER_AMBIENT = 0x70FFFFFF;
    private static final int COLOR_CHAPTER_ACTIVE = 0xB8FFF3D4;
    private static final int COLOR_AI_AMBIENT = 0x667CE8FF;
    private static final int COLOR_AI_ACTIVE = 0xB07CE8FF;
    private static final int COLOR_OUTLINE = 0x66000000;

    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint outlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private List<TimelineNode> nodes = Collections.emptyList();
    private long durationMs;
    private int leftInsetPx;
    private int rightInsetPx;
    private boolean emphasized;

    public ProgressBarChapterOverlayView(Context context) {
        super(context);
        init();
    }

    public ProgressBarChapterOverlayView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public ProgressBarChapterOverlayView(Context context, AttributeSet attrs, int defStyleAttr) {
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

        dotPaint.setStyle(Paint.Style.FILL);
        outlinePaint.setStyle(Paint.Style.STROKE);
        outlinePaint.setStrokeWidth(dp(0.8f));
        outlinePaint.setColor(COLOR_OUTLINE);
    }

    public void setNodes(List<TimelineNode> nodes) {
        if (nodes == null || nodes.isEmpty()) {
            this.nodes = Collections.emptyList();
        } else {
            this.nodes = new ArrayList<>(nodes);
        }
        invalidate();
    }

    public void setDurationMs(long durationMs) {
        long safe = Math.max(0L, durationMs);
        if (this.durationMs != safe) {
            this.durationMs = safe;
            invalidate();
        }
    }

    public void setTrackHorizontalInsets(int leftPx, int rightPx) {
        int safeLeft = Math.max(0, leftPx);
        int safeRight = Math.max(0, rightPx);
        if (this.leftInsetPx != safeLeft || this.rightInsetPx != safeRight) {
            this.leftInsetPx = safeLeft;
            this.rightInsetPx = safeRight;
            invalidate();
        }
    }

    public void setEmphasized(boolean emphasized) {
        if (this.emphasized != emphasized) {
            this.emphasized = emphasized;
            invalidate();
        }
    }

    public boolean hasNodes() {
        return !this.nodes.isEmpty();
    }

    public void clear() {
        this.nodes = Collections.emptyList();
        this.durationMs = 0L;
        this.emphasized = false;
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        return false;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (this.durationMs <= 0L || this.nodes.isEmpty()) {
            return;
        }
        int width = getWidth();
        int height = getHeight();
        int left = Math.min(this.leftInsetPx, width);
        int right = Math.max(left, width - this.rightInsetPx);
        int trackWidth = right - left;
        if (trackWidth <= 0 || height <= 0) {
            return;
        }

        float cy = height * 0.5f;
        float radius = dp(this.emphasized ? 2.4f : 1.9f);

        for (TimelineNode node : this.nodes) {
            if (node == null) {
                continue;
            }
            long ts = node.getTimestampMs();
            if (ts < 0L || ts > this.durationMs) {
                continue;
            }
            float fraction = (float) ((double) ts / (double) this.durationMs);
            if (fraction < 0f) {
                fraction = 0f;
            } else if (fraction > 1f) {
                fraction = 1f;
            }
            float cx = left + trackWidth * fraction;
            boolean isAiOnly = node.isAi();
            if (isAiOnly) {
                dotPaint.setColor(this.emphasized ? COLOR_AI_ACTIVE : COLOR_AI_AMBIENT);
            } else {
                dotPaint.setColor(this.emphasized ? COLOR_CHAPTER_ACTIVE : COLOR_CHAPTER_AMBIENT);
            }
            canvas.drawCircle(cx, cy, radius, dotPaint);
            canvas.drawCircle(cx, cy, radius, outlinePaint);
        }
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }
}
