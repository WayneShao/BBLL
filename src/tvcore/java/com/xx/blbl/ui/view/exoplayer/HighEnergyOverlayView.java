package com.xx.blbl.ui.view.exoplayer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import com.xx.blbl.playback.pbp.PbpCurve;
import com.xx.blbl.playback.pbp.TimelineNode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Interactive high-energy mountain curve and chapter/AI node rail positioned
 * directly above the main seek bar.
 *
 * <p>Three visual and focus states match the TV remote hierarchy:
 * <ol>
 *     <li>{@link #DISPLAY_AMBIENT} (bottom buttons focused): ultra-subtle
 *     mountain silhouette only, no baseline or dots, non-focusable so pressing
 *     UP always lands on the primary seek bar first. Hidden altogether when
 *     there is no PBP curve so pause never looks like two stacked bars.</li>
 *     <li>{@link #DISPLAY_PREVIEW} (primary seek bar focused/scrubbing): vivid
 *     gradient mountain plus a dashed bottom baseline carrying translucent
 *     official/AI chapter dots. Becomes focusable only when nodes exist so
 *     pressing UP steps cleanly into the node rail.</li>
 *     <li>{@link #DISPLAY_FOCUSED} (node rail focused): solid glowing baseline,
 *     solid chapter dots, vertical beam + enlarged halo on the selected node,
 *     and D-pad LEFT/RIGHT/OK/DOWN handling.</li>
 * </ol></p>
 */
public final class HighEnergyOverlayView extends View {

    public static final int DISPLAY_AMBIENT = 0;
    public static final int DISPLAY_PREVIEW = 1;
    public static final int DISPLAY_FOCUSED = 2;

    public interface OnNodeInteractionListener {
        /** Called whenever the focused cursor lands on a node. */
        void onNodeHighlighted(TimelineNode node, int index, int total, float anchorXInOverlay);

        /** Called when the user presses OK/Enter on the highlighted node. */
        void onNodeActivated(TimelineNode node);

        /** Called when focus leaves the rail or the user presses DOWN/BACK. */
        void onNodeRailExited();
    }

    // Mountain palette (warm coral-pink silhouette with vertical fade)
    private static final int FILL_TOP_AMBIENT = 0x2AFF7A9C;
    private static final int FILL_BOTTOM_AMBIENT = 0x04FF7A9C;
    private static final int STROKE_AMBIENT = 0x4DFF90AD;

    private static final int FILL_TOP_PREVIEW = 0x58FF5C87;
    private static final int FILL_BOTTOM_PREVIEW = 0x0AFF5C87;
    private static final int STROKE_PREVIEW = 0xCCFF82A3;

    private static final int FILL_TOP_FOCUSED = 0x72FF5C87;
    private static final int FILL_BOTTOM_FOCUSED = 0x16FF5C87;
    private static final int STROKE_FOCUSED = 0xF5FF94B2;

    // Rail & node palette
    private static final int RAIL_DASH_PREVIEW = 0x72FFFFFF;
    private static final int RAIL_SOLID_FOCUSED = 0xC4FFFFFF;
    private static final int RAIL_GLOW_FOCUSED = 0x337BE8FF;
    private static final int ACTIVE_SEG_PREVIEW = 0xAAFF94B2;

    private static final int DOT_CHAPTER_PREVIEW = 0xC4FFF0CC;
    private static final int DOT_AI_PREVIEW = 0xC47AE8FF;
    private static final int DOT_COMBINED_PREVIEW = 0xCCFFD86B;

    private static final int DOT_CHAPTER_FOCUSED = 0xFFFFE082;
    private static final int DOT_AI_FOCUSED = 0xFF5CE1FF;
    private static final int DOT_COMBINED_FOCUSED = 0xFFFFD54F;

    private static final int DOT_RING_DARK = 0xB80E121C;
    private static final int DOT_RING_LIGHT = 0xFFFFFFFF;

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint railPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint railGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint activeSegmentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint beamPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotHaloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path linePath = new Path();
    private final Path fillPath = new Path();
    private final Path railPath = new Path();

    private DashPathEffect dashEffect;
    private LinearGradient cachedFillGradient;
    private int cachedGradientState = -1;
    private float cachedGradientTop = -1f;
    private float cachedGradientBottom = -1f;

    private float[] points;
    private long curveDurationMs;
    private long explicitDurationMs;
    private long currentPositionMs;
    private List<TimelineNode> nodes = Collections.emptyList();
    private int leftInsetPx;
    private int rightInsetPx;

    private int displayState = DISPLAY_AMBIENT;
    private int selectedNodeIndex = -1;
    private OnNodeInteractionListener interactionListener;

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

        this.dashEffect = new DashPathEffect(new float[]{dp(6f), dp(4f)}, 0f);

        this.fillPaint.setStyle(Paint.Style.FILL);

        this.strokePaint.setStyle(Paint.Style.STROKE);
        this.strokePaint.setStrokeCap(Paint.Cap.ROUND);
        this.strokePaint.setStrokeJoin(Paint.Join.ROUND);

        this.railPaint.setStyle(Paint.Style.STROKE);
        this.railPaint.setStrokeCap(Paint.Cap.ROUND);

        this.railGlowPaint.setStyle(Paint.Style.STROKE);
        this.railGlowPaint.setStrokeWidth(dp(5f));
        this.railGlowPaint.setStrokeCap(Paint.Cap.ROUND);
        this.railGlowPaint.setColor(RAIL_GLOW_FOCUSED);

        this.activeSegmentPaint.setStyle(Paint.Style.STROKE);
        this.activeSegmentPaint.setStrokeWidth(dp(2f));
        this.activeSegmentPaint.setStrokeCap(Paint.Cap.ROUND);
        this.activeSegmentPaint.setColor(ACTIVE_SEG_PREVIEW);

        this.beamPaint.setStyle(Paint.Style.STROKE);
        this.beamPaint.setStrokeWidth(dp(1.5f));
        this.beamPaint.setStrokeCap(Paint.Cap.ROUND);

        this.dotFillPaint.setStyle(Paint.Style.FILL);
        this.dotHaloPaint.setStyle(Paint.Style.FILL);
        this.dotRingPaint.setStyle(Paint.Style.STROKE);
    }

    public void setOnNodeInteractionListener(OnNodeInteractionListener listener) {
        this.interactionListener = listener;
    }

    /** Replaces the drawn curve; {@code null} clears it without dropping chapters. */
    public void setPbpCurve(PbpCurve curve) {
        this.points = curve == null ? null : curve.getValues();
        this.curveDurationMs = curve == null ? 0L : curve.getDurationMs();
        invalidate();
    }

    /** Supplies the player's known duration so chapters render even without a PBP curve. */
    public void setDurationMs(long durationMs) {
        long safe = Math.max(0L, durationMs);
        if (this.explicitDurationMs != safe) {
            this.explicitDurationMs = safe;
            invalidate();
        }
    }

    /** Tracks playback/scrub position for active-segment emphasis and initial focus snap. */
    public void setCurrentPositionMs(long positionMs) {
        long safe = Math.max(0L, positionMs);
        if (this.currentPositionMs != safe) {
            this.currentPositionMs = safe;
            if (this.displayState == DISPLAY_PREVIEW && hasNodes()) {
                invalidate();
            }
        }
    }

    /** Replaces the chapter ticks using the legacy chapter list API. */
    public void setChapters(List<PbpCurve.Chapter> chapters) {
        if (chapters == null || chapters.isEmpty()) {
            setTimelineNodes(Collections.<TimelineNode>emptyList());
            return;
        }
        setTimelineNodes(TimelineNode.merge(chapters, null, effectiveDurationMs()));
    }

    /** Replaces the merged official + AI timeline nodes. */
    public void setTimelineNodes(List<TimelineNode> nodes) {
        if (nodes == null || nodes.isEmpty()) {
            this.nodes = Collections.emptyList();
            this.selectedNodeIndex = -1;
        } else {
            List<TimelineNode> copy = new ArrayList<>(nodes.size());
            for (TimelineNode node : nodes) {
                if (node != null) {
                    copy.add(node);
                }
            }
            this.nodes = copy;
            if (this.selectedNodeIndex >= this.nodes.size()) {
                this.selectedNodeIndex = this.nodes.size() - 1;
            }
        }
        syncFocusability();
        invalidate();
        if (this.displayState == DISPLAY_FOCUSED && isFocused()) {
            if (this.nodes.isEmpty()) {
                setDisplayState(DISPLAY_PREVIEW);
                notifyExited();
            } else {
                if (this.selectedNodeIndex < 0) {
                    this.selectedNodeIndex = TimelineNode.nearestIndex(this.nodes, this.currentPositionMs);
                }
                notifyHighlighted();
            }
        }
    }

    /** Horizontal room kept free on each side so ticks align pixel-for-pixel with the time bar. */
    public void setTrackHorizontalInsets(int leftPx, int rightPx) {
        int safeLeft = Math.max(0, leftPx);
        int safeRight = Math.max(0, rightPx);
        if (this.leftInsetPx != safeLeft || this.rightInsetPx != safeRight) {
            this.leftInsetPx = safeLeft;
            this.rightInsetPx = safeRight;
            invalidate();
            if (this.displayState == DISPLAY_FOCUSED && this.selectedNodeIndex >= 0) {
                notifyHighlighted();
            }
        }
    }

    /** Transitions between {@link #DISPLAY_AMBIENT}, {@link #DISPLAY_PREVIEW} and {@link #DISPLAY_FOCUSED}. */
    public void setDisplayState(int state) {
        int clamped = state;
        if (clamped == DISPLAY_FOCUSED && !hasNodes()) {
            clamped = DISPLAY_PREVIEW;
        }
        if (clamped < DISPLAY_AMBIENT || clamped > DISPLAY_FOCUSED) {
            clamped = DISPLAY_AMBIENT;
        }
        if (this.displayState == clamped) {
            syncFocusability();
            return;
        }
        this.displayState = clamped;
        this.cachedGradientState = -1;
        syncFocusability();
        if (clamped != DISPLAY_FOCUSED) {
            this.selectedNodeIndex = -1;
        } else if (this.selectedNodeIndex < 0 && hasNodes()) {
            this.selectedNodeIndex = TimelineNode.nearestIndex(this.nodes, this.currentPositionMs);
        }
        invalidate();
    }

    public int getDisplayState() {
        return this.displayState;
    }

    public int getSelectedNodeIndex() {
        return this.selectedNodeIndex;
    }

    public TimelineNode getSelectedNode() {
        if (this.selectedNodeIndex < 0 || this.selectedNodeIndex >= this.nodes.size()) {
            return null;
        }
        return this.nodes.get(this.selectedNodeIndex);
    }

    public boolean hasCurve() {
        return this.points != null && this.points.length >= 2;
    }

    public boolean hasNodes() {
        return !this.nodes.isEmpty();
    }

    public boolean hasAnyContent() {
        return hasCurve() || hasNodes();
    }

    /**
     * In ambient state (pause default, focus on bottom action row) only a PBP
     * mountain silhouette is drawn; chapter-only videos stay hidden until the
     * user moves focus up onto the seek bar.
     */
    public boolean shouldBeVisible() {
        if (this.displayState == DISPLAY_AMBIENT) {
            return hasCurve();
        }
        return hasCurve() || hasNodes();
    }

    public long effectiveDurationMs() {
        return this.explicitDurationMs > 0L ? this.explicitDurationMs : this.curveDurationMs;
    }

    /** Removes curve, nodes and focus state when switching source or releasing. */
    public void clear() {
        this.points = null;
        this.curveDurationMs = 0L;
        this.explicitDurationMs = 0L;
        this.currentPositionMs = 0L;
        this.nodes = Collections.emptyList();
        this.selectedNodeIndex = -1;
        this.displayState = DISPLAY_AMBIENT;
        this.cachedGradientState = -1;
        syncFocusability();
        invalidate();
    }

    /** Steps the selected node left or right; returns true if the rail consumed the step. */
    public boolean stepSelection(int delta) {
        if (this.nodes.isEmpty()) {
            return false;
        }
        int current = this.selectedNodeIndex;
        if (current < 0) {
            current = TimelineNode.nearestIndex(this.nodes, this.currentPositionMs);
        }
        int next = Math.max(0, Math.min(this.nodes.size() - 1, current + delta));
        this.selectedNodeIndex = next;
        invalidate();
        notifyHighlighted();
        return true;
    }

    /** X coordinate of a node in this view's local coordinates. */
    public float nodeAnchorX(int index) {
        int width = getWidth();
        int left = Math.min(this.leftInsetPx, width);
        int right = Math.max(left, width - this.rightInsetPx);
        int trackWidth = right - left;
        long dur = effectiveDurationMs();
        if (trackWidth <= 0 || index < 0 || index >= this.nodes.size()) {
            return width * 0.5f;
        }
        if (dur <= 0L) {
            float frac = this.nodes.size() == 1 ? 0.5f : (float) index / (float) (this.nodes.size() - 1);
            return left + trackWidth * frac;
        }
        float frac = clampUnit((float) ((double) this.nodes.get(index).getTimestampMs() / (double) dur));
        return left + trackWidth * frac;
    }

    private void syncFocusability() {
        boolean canFocus = hasNodes()
                && (this.displayState == DISPLAY_PREVIEW || this.displayState == DISPLAY_FOCUSED);
        setFocusable(canFocus);
        setClickable(canFocus);
        setImportantForAccessibility(canFocus
                ? IMPORTANT_FOR_ACCESSIBILITY_YES
                : IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override
    protected void onFocusChanged(boolean gainFocus, int direction, Rect previouslyFocusedRect) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect);
        if (gainFocus && hasNodes()) {
            this.displayState = DISPLAY_FOCUSED;
            this.cachedGradientState = -1;
            this.selectedNodeIndex = TimelineNode.nearestIndex(this.nodes, this.currentPositionMs);
            invalidate();
            notifyHighlighted();
        } else if (!gainFocus && this.displayState == DISPLAY_FOCUSED) {
            this.displayState = DISPLAY_PREVIEW;
            this.cachedGradientState = -1;
            this.selectedNodeIndex = -1;
            invalidate();
            notifyExited();
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (this.displayState != DISPLAY_FOCUSED || !hasNodes()) {
            return super.onKeyDown(keyCode, event);
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
            return stepSelection(-1);
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
            return stepSelection(1);
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER
                || keyCode == KeyEvent.KEYCODE_ENTER
                || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER) {
            TimelineNode node = getSelectedNode();
            if (node != null && this.interactionListener != null) {
                this.interactionListener.onNodeActivated(node);
                return true;
            }
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
            // Keep focus pinned to the node rail rather than escaping off-screen.
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (this.interactionListener != null) {
                this.interactionListener.onNodeRailExited();
                return true;
            }
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        // Keep touch/scrub ownership on the time bar unless explicitly focused on nodes.
        return false;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        this.cachedGradientState = -1;
        if (this.displayState == DISPLAY_FOCUSED && this.selectedNodeIndex >= 0 && w > 0) {
            notifyHighlighted();
        }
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

        float railBottomMargin = this.displayState == DISPLAY_AMBIENT ? dp(2f) : dp(9f);
        float top = dp(5f);
        float baselineY = Math.max(top + dp(4f), height - railBottomMargin);

        float[] values = this.points;
        if (values != null && values.length >= 2) {
            drawMountainCurve(canvas, values, left, right, trackWidth, top, baselineY);
        }

        if (this.displayState != DISPLAY_AMBIENT && hasNodes()) {
            drawNodeRailAndDots(canvas, left, right, trackWidth, top, baselineY);
        }
    }

    private void drawMountainCurve(Canvas canvas, float[] values, int left, int right,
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

        ensureFillGradient(top, bottom);
        fillPaint.setShader(this.cachedFillGradient);

        fillPath.set(linePath);
        fillPath.lineTo(right, bottom);
        fillPath.lineTo(left, bottom);
        fillPath.close();
        canvas.drawPath(fillPath, fillPaint);

        if (this.displayState == DISPLAY_FOCUSED) {
            strokePaint.setColor(STROKE_FOCUSED);
            strokePaint.setStrokeWidth(dp(2.0f));
        } else if (this.displayState == DISPLAY_PREVIEW) {
            strokePaint.setColor(STROKE_PREVIEW);
            strokePaint.setStrokeWidth(dp(1.6f));
        } else {
            strokePaint.setColor(STROKE_AMBIENT);
            strokePaint.setStrokeWidth(dp(1.0f));
        }
        canvas.drawPath(linePath, strokePaint);
    }

    private void drawNodeRailAndDots(Canvas canvas, int left, int right,
            int trackWidth, float top, float baselineY) {
        boolean focused = this.displayState == DISPLAY_FOCUSED;

        // 1. Bottom chapter baseline (dashed in preview state, solid & glowing in focused state)
        railPath.reset();
        railPath.moveTo(left, baselineY);
        railPath.lineTo(right, baselineY);
        if (focused) {
            canvas.drawPath(railPath, railGlowPaint);
            railPaint.setPathEffect(null);
            railPaint.setColor(RAIL_SOLID_FOCUSED);
            railPaint.setStrokeWidth(dp(2.0f));
        } else {
            railPaint.setPathEffect(this.dashEffect);
            railPaint.setColor(RAIL_DASH_PREVIEW);
            railPaint.setStrokeWidth(dp(1.4f));
        }
        canvas.drawPath(railPath, railPaint);

        long dur = effectiveDurationMs();
        if (dur <= 0L) {
            return;
        }

        // In preview state, gently highlight the active chapter segment on the baseline.
        if (!focused && this.currentPositionMs >= 0L) {
            int activeIdx = TimelineNode.nearestIndex(this.nodes, this.currentPositionMs);
            if (activeIdx >= 0 && this.nodes.get(activeIdx).getTimestampMs() <= this.currentPositionMs) {
                float segStart = left + trackWidth * clampUnit(
                        (float) ((double) this.nodes.get(activeIdx).getTimestampMs() / (double) dur));
                float segEnd;
                if (activeIdx + 1 < this.nodes.size()) {
                    segEnd = left + trackWidth * clampUnit(
                            (float) ((double) this.nodes.get(activeIdx + 1).getTimestampMs() / (double) dur));
                } else {
                    segEnd = right;
                }
                if (segEnd > segStart + dp(1f)) {
                    canvas.drawLine(segStart, baselineY, segEnd, baselineY, activeSegmentPaint);
                }
            }
        }

        // 2. Unselected node dots
        float unselectedRadius = dp(focused ? 3.8f : 3.0f);
        dotRingPaint.setStrokeWidth(dp(1.1f));
        for (int i = 0; i < this.nodes.size(); i++) {
            if (focused && i == this.selectedNodeIndex) {
                continue;
            }
            TimelineNode node = this.nodes.get(i);
            long ts = node.getTimestampMs();
            if (ts < 0L || ts > dur) {
                continue;
            }
            float x = left + trackWidth * clampUnit((float) ((double) ts / (double) dur));
            dotFillPaint.setColor(dotColorFor(node, focused));
            canvas.drawCircle(x, baselineY, unselectedRadius, dotFillPaint);
            dotRingPaint.setColor(focused ? DOT_RING_DARK : DOT_RING_DARK);
            canvas.drawCircle(x, baselineY, unselectedRadius, dotRingPaint);
        }

        // 3. Highlighted node (vertical guide beam + glowing halo + enlarged solid dot)
        if (focused && this.selectedNodeIndex >= 0 && this.selectedNodeIndex < this.nodes.size()) {
            TimelineNode selected = this.nodes.get(this.selectedNodeIndex);
            long ts = selected.getTimestampMs();
            if (ts >= 0L && ts <= dur) {
                float x = left + trackWidth * clampUnit((float) ((double) ts / (double) dur));
                int accent = dotColorFor(selected, true);

                // Vertical alignment beam spanning mountain peak down to progress bar edge
                beamPaint.setColor((accent & 0x00FFFFFF) | 0xA8000000);
                canvas.drawLine(x, top, x, getHeight(), beamPaint);

                // Soft outer glow halo
                dotHaloPaint.setColor((accent & 0x00FFFFFF) | 0x48000000);
                canvas.drawCircle(x, baselineY, dp(10.5f), dotHaloPaint);

                // Enlarged solid core + crisp white ring
                float selectedRadius = dp(6.0f);
                dotFillPaint.setColor(accent);
                canvas.drawCircle(x, baselineY, selectedRadius, dotFillPaint);
                dotRingPaint.setColor(DOT_RING_LIGHT);
                dotRingPaint.setStrokeWidth(dp(1.8f));
                canvas.drawCircle(x, baselineY, selectedRadius, dotRingPaint);
            }
        }
    }

    private int dotColorFor(TimelineNode node, boolean focused) {
        if (node.isCombined()) {
            return focused ? DOT_COMBINED_FOCUSED : DOT_COMBINED_PREVIEW;
        }
        if (node.isAi()) {
            return focused ? DOT_AI_FOCUSED : DOT_AI_PREVIEW;
        }
        return focused ? DOT_CHAPTER_FOCUSED : DOT_CHAPTER_PREVIEW;
    }

    private void ensureFillGradient(float top, float bottom) {
        if (this.cachedFillGradient != null
                && this.cachedGradientState == this.displayState
                && this.cachedGradientTop == top
                && this.cachedGradientBottom == bottom) {
            return;
        }
        int topColor;
        int bottomColor;
        if (this.displayState == DISPLAY_FOCUSED) {
            topColor = FILL_TOP_FOCUSED;
            bottomColor = FILL_BOTTOM_FOCUSED;
        } else if (this.displayState == DISPLAY_PREVIEW) {
            topColor = FILL_TOP_PREVIEW;
            bottomColor = FILL_BOTTOM_PREVIEW;
        } else {
            topColor = FILL_TOP_AMBIENT;
            bottomColor = FILL_BOTTOM_AMBIENT;
        }
        this.cachedFillGradient = new LinearGradient(
                0f, top, 0f, bottom, topColor, bottomColor, Shader.TileMode.CLAMP);
        this.cachedGradientState = this.displayState;
        this.cachedGradientTop = top;
        this.cachedGradientBottom = bottom;
    }

    private void notifyHighlighted() {
        if (this.interactionListener == null || this.selectedNodeIndex < 0
                || this.selectedNodeIndex >= this.nodes.size()) {
            return;
        }
        TimelineNode node = this.nodes.get(this.selectedNodeIndex);
        this.interactionListener.onNodeHighlighted(
                node, this.selectedNodeIndex, this.nodes.size(),
                nodeAnchorX(this.selectedNodeIndex));
    }

    private void notifyExited() {
        if (this.interactionListener != null) {
            this.interactionListener.onNodeRailExited();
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
