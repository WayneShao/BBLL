package com.xx.blbl.ui.view.exoplayer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import com.xx.blbl.playback.pbp.TimelineNode;
import com.xx.blbl.playback.skip.SkipSegment;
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

    private static final int BAND_SPONSOR = 0xB826C281;
    private static final int BAND_SPONSOR_ACTIVE = 0xE02EE08F;
    private static final int BAND_SELFPROMO = 0xB8FFC400;
    private static final int BAND_SELFPROMO_ACTIVE = 0xE0FFD740;
    private static final int BAND_INTERACTION = 0xB8B86BFF;
    private static final int BAND_INTERACTION_ACTIVE = 0xE0CC88FF;
    private static final int BAND_INTRO = 0xB800BCD4;
    private static final int BAND_INTRO_ACTIVE = 0xE026D8F0;
    private static final int BAND_OUTRO = 0xB8448AFF;
    private static final int BAND_OUTRO_ACTIVE = 0xE069A3FF;

    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint outlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bandPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private List<TimelineNode> nodes = Collections.emptyList();
    private List<SkipSegment> skipSegments = Collections.emptyList();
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
        bandPaint.setStyle(Paint.Style.FILL);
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

    public void setSkipSegments(List<SkipSegment> segments) {
        if (segments == null || segments.isEmpty()) {
            this.skipSegments = Collections.emptyList();
        } else {
            this.skipSegments = new ArrayList<>(segments);
        }
        invalidate();
    }

    public void clearSkipSegments() {
        if (!this.skipSegments.isEmpty()) {
            this.skipSegments = Collections.emptyList();
            invalidate();
        }
    }

    /** Clears only chapter/AI node ticks; independently bound skip bands stay. */
    public void clearNodes() {
        if (!this.nodes.isEmpty()) {
            this.nodes = Collections.emptyList();
            invalidate();
        }
    }

    public boolean hasMarkers() {
        return !this.nodes.isEmpty() || !this.skipSegments.isEmpty();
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
        this.skipSegments = Collections.emptyList();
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
        if (this.durationMs <= 0L || (this.nodes.isEmpty() && this.skipSegments.isEmpty())) {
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

        // Layer 1: skip-segment interval bands, behind the node ticks.
        if (!this.skipSegments.isEmpty()) {
            drawSkipBands(canvas, left, right, cy);
        }

        // Layer 2: chapter / AI node ticks stay readable above any band.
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

    private void drawSkipBands(Canvas canvas, int left, int right, float cy) {
        float bandHeight = dp(this.emphasized ? 4.5f : 3.5f);
        float radius = bandHeight * 0.5f;
        float minWidth = dp(2.5f);
        float top = cy - bandHeight * 0.5f;
        float bottom = top + bandHeight;
        int trackWidth = right - left;
        for (SkipSegment segment : this.skipSegments) {
            if (segment == null) {
                continue;
            }
            long start = segment.startMs;
            long end = segment.endMs;
            if (start < 0L) {
                start = 0L;
            }
            if (end > this.durationMs) {
                end = this.durationMs;
            }
            if (end <= start) {
                continue;
            }
            float x1 = left + trackWidth * (float) ((double) start / (double) this.durationMs);
            float x2 = left + trackWidth * (float) ((double) end / (double) this.durationMs);
            if (x2 - x1 < minWidth) {
                x2 = x1 + minWidth;
            }
            if (x2 > right) {
                x2 = right;
                x1 = Math.max(left, right - minWidth);
            }
            if (x1 < left) {
                x1 = left;
            }
            if (x2 <= x1) {
                continue;
            }
            bandPaint.setColor(bandColor(segment.kind));
            canvas.drawRoundRect(x1, top, x2, bottom, radius, radius, bandPaint);
        }
    }

    private int bandColor(SkipSegment.Kind kind) {
        if (kind == null) {
            return this.emphasized ? BAND_SPONSOR_ACTIVE : BAND_SPONSOR;
        }
        switch (kind) {
            case SELFPROMO:
                return this.emphasized ? BAND_SELFPROMO_ACTIVE : BAND_SELFPROMO;
            case INTERACTION:
                return this.emphasized ? BAND_INTERACTION_ACTIVE : BAND_INTERACTION;
            case OP:
            case INTRO:
                return this.emphasized ? BAND_INTRO_ACTIVE : BAND_INTRO;
            case ED:
            case OUTRO:
                return this.emphasized ? BAND_OUTRO_ACTIVE : BAND_OUTRO;
            case SPONSOR:
            default:
                return this.emphasized ? BAND_SPONSOR_ACTIVE : BAND_SPONSOR;
        }
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }
}
