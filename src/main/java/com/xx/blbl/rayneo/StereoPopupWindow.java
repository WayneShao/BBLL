package com.xx.blbl.rayneo;

import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.PopupWindow;

/** The existing player's RecyclerView and OnDismissListener remain the sole business owners. */
public final class StereoPopupWindow extends PopupWindow {
    private StereoLayout stereo;
    private WindowInput input;
    private int physicalWidth;
    private int panelWidth;
    private View anchor;

    public StereoPopupWindow(View content, int width, int height, boolean focusable) {
        super(content, width, height, focusable);
        if (!RayNeoRuntime.enabled(content.getContext())) return;
        physicalWidth = RayNeoRuntime.displayWidth(content.getContext());
        panelWidth = width;
        stereo = new StereoLayout(content.getContext());
        stereo.addView(content, new FrameLayout.LayoutParams(-1, -1));
        stereo.setOutside(new StereoLayout.OutsideTouch() {
            @Override public boolean onOutside(MotionEvent event) { dismiss(); return true; }
        });
        super.setContentView(stereo);
        super.setWidth(physicalWidth);
        input = new WindowInput(stereo, new WindowInput.Target() {
            public boolean touch(MotionEvent event) { return stereo.dispatchTouchEvent(event); }
            public boolean generic(MotionEvent event) { return stereo.dispatchGenericMotionEvent(event); }
            public boolean key(android.view.KeyEvent event) { return stereo.dispatchKeyEvent(event); }
            public void back() { dismiss(); }
            public void cursor(float x, float y, boolean visible) { stereo.cursor(x, y, visible); }
            public int width() { return Math.max(1, physicalWidth / 2); }
            public int height() { return Math.max(1, stereo.getHeight()); }
        });
        stereo.setInput(input);
        setTouchInterceptor(new View.OnTouchListener() {
            @Override public boolean onTouch(View view, MotionEvent event) { return input.motion(event); }
        });
        stereo.setDetached(new Runnable() { public void run() { input.cancel(); } });
    }

    @Override public void setWidth(int width) {
        // PopupWindow's Java constructor may call this before subclass fields are initialized.
        if (stereo == null) { super.setWidth(width); return; }
        panelWidth = width;
        stereo.setPanelWidth(Math.max(1, Math.min(physicalWidth / 2, panelWidth)));
        super.setWidth(physicalWidth);
    }

    @Override public void showAsDropDown(View anchor, int xOffset, int yOffset) {
        if (stereo == null) { super.showAsDropDown(anchor, xOffset, yOffset); return; }
        this.anchor = anchor;
        setWidth(panelWidth);
        int[] location = new int[2];
        anchor.getLocationOnScreen(location);
        int top = Math.max(0, location[1] + anchor.getHeight() + yOffset);
        super.showAtLocation(anchor, Gravity.TOP | Gravity.LEFT, 0, top);
    }

    @Override public void update(View anchor, int xOffset, int yOffset, int width, int height) {
        if (stereo == null) { super.update(anchor, xOffset, yOffset, width, height); return; }
        this.anchor = anchor;
        int[] location = new int[2];
        anchor.getLocationOnScreen(location);
        if (width > 0 && width != physicalWidth) setWidth(width);
        if (height >= 0) setHeight(height);
        super.update(0, Math.max(0, location[1] + anchor.getHeight() + yOffset), physicalWidth, getHeight());
    }

    @Override public void dismiss() {
        if (input != null) input.cancel();
        super.dismiss();
        anchor = null;
    }
}
