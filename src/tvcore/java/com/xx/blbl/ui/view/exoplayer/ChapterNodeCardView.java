package com.xx.blbl.ui.view.exoplayer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.xx.blbl.R;
import com.xx.blbl.playback.pbp.TimelineNode;

/**
 * Floating tooltip card anchored directly above the currently highlighted
 * chapter / AI node on {@link HighEnergyOverlayView}.
 *
 * <p>Draws a single unified dark translucent card with a bottom pointer arrow
 * that tracks the highlighted node's X coordinate even when the card itself is
 * clamped to the left or right screen margin.</p>
 */
public final class ChapterNodeCardView extends LinearLayout {

    private static final int COLOR_BG = 0xEC141926;
    private static final int COLOR_BORDER = 0x52FFFFFF;
    private static final int COLOR_BADGE_CHAPTER_BG = 0x38FFD86B;
    private static final int COLOR_BADGE_CHAPTER_FG = 0xFFFFE08A;
    private static final int COLOR_BADGE_AI_BG = 0x385CE1FF;
    private static final int COLOR_BADGE_AI_FG = 0xFF7BE8FF;
    private static final int COLOR_BADGE_COMBINED_BG = 0x40FFC857;
    private static final int COLOR_BADGE_COMBINED_FG = 0xFFFFDF80;

    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path bubblePath = new Path();

    private final TextView badgeView;
    private final TextView timeView;
    private final TextView indexView;
    private final TextView titleView;
    private final TextView summaryView;
    private final TextView hintView;
    private final GradientDrawable badgeBackground;

    private final int maxCardWidthPx;
    private final int minCardWidthPx;
    private final float cornerRadiusPx;
    private final float arrowHeightPx;
    private final float arrowHalfWidthPx;
    private float arrowCenterLocalX = -1f;

    public ChapterNodeCardView(Context context) {
        super(context);
        setOrientation(VERTICAL);
        setWillNotDraw(false);
        setVisibility(GONE);
        setFocusable(false);
        setFocusableInTouchMode(false);
        setClickable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);

        this.maxCardWidthPx = Math.round(getResources().getDimension(R.dimen.px560));
        this.minCardWidthPx = Math.round(getResources().getDimension(R.dimen.px320));
        this.cornerRadiusPx = dp(10f);
        this.arrowHeightPx = dp(8f);
        this.arrowHalfWidthPx = dp(8f);

        int padH = Math.round(dp(16f));
        int padTop = Math.round(dp(12f));
        int padBottom = Math.round(dp(10f) + this.arrowHeightPx);
        setPadding(padH, padTop, padH, padBottom);

        this.bgPaint.setStyle(Paint.Style.FILL);
        this.bgPaint.setColor(COLOR_BG);
        this.borderPaint.setStyle(Paint.Style.STROKE);
        this.borderPaint.setStrokeWidth(dp(1f));
        this.borderPaint.setColor(COLOR_BORDER);

        // Top metadata row: [Badge] 04:25          3 / 12
        LinearLayout metaRow = new LinearLayout(context);
        metaRow.setOrientation(HORIZONTAL);
        metaRow.setGravity(Gravity.CENTER_VERTICAL);
        addView(metaRow, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        this.badgeBackground = new GradientDrawable();
        this.badgeBackground.setCornerRadius(dp(4f));

        this.badgeView = new TextView(context);
        this.badgeView.setBackground(this.badgeBackground);
        this.badgeView.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.px20));
        this.badgeView.setTypeface(Typeface.DEFAULT_BOLD);
        this.badgeView.setSingleLine(true);
        int badgePadH = Math.round(dp(6f));
        int badgePadV = Math.round(dp(2f));
        this.badgeView.setPadding(badgePadH, badgePadV, badgePadH, badgePadV);
        metaRow.addView(this.badgeView,
                new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

        this.timeView = new TextView(context);
        this.timeView.setTextColor(0xFFF1F5F9);
        this.timeView.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.px22));
        this.timeView.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        this.timeView.setSingleLine(true);
        LayoutParams timeLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        timeLp.setMarginStart(Math.round(dp(8f)));
        metaRow.addView(this.timeView, timeLp);

        View spacer = new View(context);
        metaRow.addView(spacer, new LayoutParams(0, 1, 1f));

        this.indexView = new TextView(context);
        this.indexView.setTextColor(0x99CBD5E1);
        this.indexView.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.px20));
        this.indexView.setSingleLine(true);
        LayoutParams idxLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        idxLp.setMarginStart(Math.round(dp(8f)));
        metaRow.addView(this.indexView, idxLp);

        // Headline
        this.titleView = new TextView(context);
        this.titleView.setTextColor(Color.WHITE);
        this.titleView.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.px28));
        this.titleView.setTypeface(Typeface.DEFAULT_BOLD);
        this.titleView.setMaxLines(2);
        this.titleView.setEllipsize(TextUtils.TruncateAt.END);
        LayoutParams titleLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        titleLp.topMargin = Math.round(dp(6f));
        addView(this.titleView, titleLp);

        // Optional AI / chapter detail
        this.summaryView = new TextView(context);
        this.summaryView.setTextColor(0xD8E2E8F0);
        this.summaryView.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.px24));
        this.summaryView.setMaxLines(3);
        this.summaryView.setEllipsize(TextUtils.TruncateAt.END);
        this.summaryView.setLineSpacing(dp(2f), 1.0f);
        LayoutParams summaryLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        summaryLp.topMargin = Math.round(dp(4f));
        addView(this.summaryView, summaryLp);

        // Subtle remote control hint
        this.hintView = new TextView(context);
        this.hintView.setTextColor(0x8FCBD5E1);
        this.hintView.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.px20));
        this.hintView.setSingleLine(true);
        this.hintView.setEllipsize(TextUtils.TruncateAt.END);
        this.hintView.setText(R.string.pbp_node_card_hint);
        LayoutParams hintLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        hintLp.topMargin = Math.round(dp(8f));
        addView(this.hintView, hintLp);
    }

    public void bind(TimelineNode node, int index, int total) {
        if (node == null) {
            setVisibility(GONE);
            return;
        }
        if (node.isCombined()) {
            this.badgeView.setText(R.string.pbp_node_badge_combined);
            this.badgeView.setTextColor(COLOR_BADGE_COMBINED_FG);
            this.badgeBackground.setColor(COLOR_BADGE_COMBINED_BG);
        } else if (node.isAi()) {
            this.badgeView.setText(R.string.pbp_node_badge_ai);
            this.badgeView.setTextColor(COLOR_BADGE_AI_FG);
            this.badgeBackground.setColor(COLOR_BADGE_AI_BG);
        } else {
            this.badgeView.setText(R.string.pbp_node_badge_chapter);
            this.badgeView.setTextColor(COLOR_BADGE_CHAPTER_FG);
            this.badgeBackground.setColor(COLOR_BADGE_CHAPTER_BG);
        }

        this.timeView.setText(TimelineNode.formatTimestamp(node.getTimestampMs()));
        this.indexView.setText((index + 1) + "/" + Math.max(1, total));
        this.titleView.setText(node.displayTitle());

        String detail = node.displaySummary();
        if (detail.isEmpty()) {
            this.summaryView.setText("");
            this.summaryView.setVisibility(GONE);
        } else {
            this.summaryView.setText(detail);
            this.summaryView.setVisibility(VISIBLE);
        }
    }

    public void setArrowCenterLocalX(float localX) {
        this.arrowCenterLocalX = localX;
        invalidate();
    }

    public int maxCardWidthPx() {
        return this.maxCardWidthPx;
    }

    public int minCardWidthPx() {
        return this.minCardWidthPx;
    }

    public String currentTitle() {
        return this.titleView.getText().toString();
    }

    public String currentSummary() {
        return this.summaryView.getText().toString();
    }

    public String currentTime() {
        return this.timeView.getText().toString();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int maxSpec = MeasureSpec.makeMeasureSpec(this.maxCardWidthPx, MeasureSpec.AT_MOST);
        super.onMeasure(maxSpec, heightMeasureSpec);
        int measuredW = Math.max(this.minCardWidthPx, Math.min(getMeasuredWidth(), this.maxCardWidthPx));
        if (measuredW != getMeasuredWidth()) {
            super.onMeasure(MeasureSpec.makeMeasureSpec(measuredW, MeasureSpec.EXACTLY), heightMeasureSpec);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        return false;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= this.arrowHeightPx + 4f) {
            super.onDraw(canvas);
            return;
        }
        float stroke = this.borderPaint.getStrokeWidth() * 0.5f;
        float left = stroke;
        float top = stroke;
        float right = w - stroke;
        float bodyBottom = h - this.arrowHeightPx - stroke;
        float r = Math.min(this.cornerRadiusPx, Math.min((right - left) * 0.5f, (bodyBottom - top) * 0.5f));

        float minArrowX = left + r + this.arrowHalfWidthPx + dp(2f);
        float maxArrowX = right - r - this.arrowHalfWidthPx - dp(2f);
        float arrowX = this.arrowCenterLocalX >= 0f ? this.arrowCenterLocalX : w * 0.5f;
        if (minArrowX <= maxArrowX) {
            if (arrowX < minArrowX) {
                arrowX = minArrowX;
            } else if (arrowX > maxArrowX) {
                arrowX = maxArrowX;
            }
        } else {
            arrowX = w * 0.5f;
        }

        this.bubblePath.reset();
        this.bubblePath.moveTo(left + r, top);
        this.bubblePath.lineTo(right - r, top);
        this.bubblePath.quadTo(right, top, right, top + r);
        this.bubblePath.lineTo(right, bodyBottom - r);
        this.bubblePath.quadTo(right, bodyBottom, right - r, bodyBottom);
        this.bubblePath.lineTo(arrowX + this.arrowHalfWidthPx, bodyBottom);
        this.bubblePath.lineTo(arrowX, h - stroke);
        this.bubblePath.lineTo(arrowX - this.arrowHalfWidthPx, bodyBottom);
        this.bubblePath.lineTo(left + r, bodyBottom);
        this.bubblePath.quadTo(left, bodyBottom, left, bodyBottom - r);
        this.bubblePath.lineTo(left, top + r);
        this.bubblePath.quadTo(left, top, left + r, top);
        this.bubblePath.close();

        canvas.drawPath(this.bubblePath, this.bgPaint);
        canvas.drawPath(this.bubblePath, this.borderPaint);
        super.onDraw(canvas);
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }
}
