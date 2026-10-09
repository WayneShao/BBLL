package com.xx.blbl.rayneo;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

/** Only independent ordinary-View windows use this; the main media renderer is preserved. */
public final class StereoLayout extends FrameLayout {
    public interface OutsideTouch { boolean onOutside(MotionEvent event); }
    private final View anchor;
    private final Paint cursorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int panelWidth;
    private int touchEye;
    private boolean cursorVisible;
    private float cursorX, cursorY;
    private OutsideTouch outside;
    private Runnable detached;
    private WindowInput input;
    private final Runnable hideCursor = new Runnable() {
        @Override public void run() { cursorVisible = false; invalidate(); }
    };

    public StereoLayout(Context context) {
        super(context);
        anchor = new View(context);
        anchor.setFocusable(false);
        anchor.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(anchor);
        setClipChildren(true);
    }

    public void setPanelWidth(int width) { panelWidth = width; requestLayout(); }
    public void setOutside(OutsideTouch listener) { outside = listener; }
    public void setDetached(Runnable listener) { detached = listener; }
    public void setInput(WindowInput value) { input = value; }
    public int eyeWidth() { return Math.max(1, getWidth() / 2); }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        if (width == 0) width = getResources().getDisplayMetrics().widthPixels;
        int eye = Math.max(1, width / 2);
        int contentWidth = panelWidth > 0 ? Math.min(panelWidth, eye) : eye;
        int desiredHeight = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child == anchor || child.getVisibility() == GONE || WindowMessages.isOverlay(child)) continue;
            child.measure(MeasureSpec.makeMeasureSpec(contentWidth, MeasureSpec.EXACTLY), heightSpec);
            desiredHeight = Math.max(desiredHeight, child.getMeasuredHeight());
        }
        int height = resolveSize(desiredHeight, heightSpec);
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (WindowMessages.isOverlay(child)) child.measure(MeasureSpec.makeMeasureSpec(contentWidth, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
        }
        anchor.measure(MeasureSpec.makeMeasureSpec(eye, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
        setMeasuredDimension(width, height);
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        int eye = eyeWidth();
        anchor.layout(eye, 0, getWidth(), getHeight());
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child == anchor) continue;
            int x = (eye - child.getMeasuredWidth()) / 2;
            child.layout(x, 0, x + child.getMeasuredWidth(), child.getMeasuredHeight());
        }
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        for (int eye = 0; eye < 2; eye++) {
            int saved = canvas.save();
            canvas.translate(eye * eyeWidth(), 0);
            canvas.clipRect(0, 0, eyeWidth(), getHeight());
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                if (child != anchor && child.getVisibility() == VISIBLE) drawChild(canvas, child, getDrawingTime());
            }
            if (cursorVisible) {
                cursorPaint.setColor(0x80ffffff);
                canvas.drawCircle(cursorX, cursorY, 7, cursorPaint);
            }
            canvas.restoreToCount(saved);
        }
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) touchEye = event.getX() >= eyeWidth() ? 1 : 0;
        MotionEvent copy = MotionEvent.obtain(event);
        try {
            copy.offsetLocation(-touchEye * eyeWidth(), 0);
            if (copy.getActionMasked() == MotionEvent.ACTION_DOWN && outside != null) {
                boolean hit = false;
                for (int i = 0; i < getChildCount(); i++) {
                    View child = getChildAt(i);
                    if (child != anchor && !WindowMessages.isOverlay(child) && child.getVisibility() == VISIBLE && copy.getX() >= child.getLeft()
                            && copy.getX() < child.getRight() && copy.getY() >= child.getTop() && copy.getY() < child.getBottom()) hit = true;
                }
                if (!hit) return outside.onOutside(copy);
            }
            return super.dispatchTouchEvent(copy);
        } finally { copy.recycle(); }
    }

    @Override public boolean dispatchGenericMotionEvent(MotionEvent event) {
        if (input != null && input.motion(event)) return true;
        MotionEvent copy = MotionEvent.obtain(event);
        try {
            if (copy.getX() >= eyeWidth()) copy.offsetLocation(-eyeWidth(), 0);
            return super.dispatchGenericMotionEvent(copy);
        } finally { copy.recycle(); }
    }

    @Override public boolean dispatchKeyEvent(android.view.KeyEvent event) {
        if (input != null && input.key(event)) return true;
        return super.dispatchKeyEvent(event);
    }

    public void cursor(float x, float y, boolean visible) {
        if (visible && RayNeoSettings.television(getContext())) visible = false;
        cursorX = x;
        cursorY = y;
        cursorVisible = visible;
        removeCallbacks(hideCursor);
        if (visible) postDelayed(hideCursor, 3000);
        invalidate();
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(hideCursor);
        cursorVisible = false;
        if (detached != null) detached.run();
        super.onDetachedFromWindow();
    }
}
