package com.xx.blbl.rayneo;

import android.app.Activity;
import android.app.Instrumentation;
import android.os.Handler;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;

/** Included only by --diagnostic-keys. Run via am start, never am instrument. */
public final class PlainKeyProbe {
    public static void run(final Activity activity) {
        PlainSurfaceProbe.run(activity);
        if (!activity.getIntent().getBooleanExtra("bbll.rayneo.key_probe", false)) return;
        activity.getIntent().removeExtra("bbll.rayneo.key_probe");
        activity.getWindow().addFlags(128);
        final Handler handler = new Handler();
        final long readyDeadline = android.os.SystemClock.uptimeMillis() + 12000;
        handler.postDelayed(new Runnable() {
            public void run() {
                if (visibleCards(activity.getWindow().getDecorView()) == 0 && android.os.SystemClock.uptimeMillis() < readyDeadline) {
                    handler.postDelayed(this, 300); return;
                }
                int id = activity.getResources().getIdentifier("button_home", "id", activity.getPackageName());
                View home = activity.findViewById(id);
                Log.i("BBLLPlainKeyProbe", "uid=" + android.os.Process.myUid() + " pid=" + android.os.Process.myPid()
                        + " flags=" + activity.getApplicationInfo().flags + " focusWindow=" + activity.hasWindowFocus());
                Log.i("BBLLPlainKeyProbe", "adapter=" + RayNeoRuntime.enabled(activity) + " callback=" + activity.getWindow().getCallback().getClass().getName()
                        + " state=" + activity.getWindow().getDecorView().getTag(0x7e00bb01) + " tv=" + RayNeoSettings.television(activity)
                        + " width=" + activity.getWindow().getDecorView().getWidth());
                if (!activity.hasWindowFocus()) { Log.i("BBLLPlainKeyProbe", "Probe skipped: target window not focused"); return; }
                if (home == null || !home.isShown()) {
                    Log.i("BBLLPlainKeyProbe", "probe-complete skipped: home navigation is not visible");
                    return;
                }
                home.requestFocusFromTouch();
                Log.i("BBLLPlainKeyProbe", "before=" + activity.getCurrentFocus());
                new Thread(new Runnable() {
                    public void run() {
                        try {
                            int[] sequence = activity.getIntent().getIntArrayExtra("bbll.rayneo.key_sequence");
                            if (sequence == null) sequence = new int[]{KeyEvent.KEYCODE_DPAD_DOWN};
                            final boolean gestures = activity.getIntent().getBooleanExtra("bbll.rayneo.gesture_probe", false);
                            WindowInput.tracing = true;
                            for (int step = 0; step < sequence.length; step++) {
                                final int code = sequence[step];
                                final int stepIndex = step;
                                if (gestures) {
                                    activity.runOnUiThread(new Runnable() { public void run() { gesture(activity, code); } });
                                    android.os.SystemClock.sleep(1500);
                                } else {
                                    new Instrumentation().sendKeyDownUpSync(code);
                                    Log.i("BBLLPlainKeyProbe", "sendKeyDownUpSync returned normally key=" + code);
                                    android.os.SystemClock.sleep(800);
                                }
                                final java.util.concurrent.CountDownLatch observed = new java.util.concurrent.CountDownLatch(1);
                                activity.runOnUiThread(new Runnable() { public void run() {
                                    try {
                                        View focused = activity.getCurrentFocus();
                                        android.graphics.Rect visible = new android.graphics.Rect();
                                        boolean shown = focused != null && focused.getGlobalVisibleRect(visible);
                                        String id = "";
                                        if (focused != null) try { id = focused.getResources().getResourceEntryName(focused.getId()); } catch (Exception ignored) { }
                                        String region = id.equals("click_view") ? "list" : id.startsWith("button_") || id.equals("image_avatar") ? "sidebar" : "other";
                                        Log.i("BBLLPlainKeyProbe", "step=" + stepIndex + " key=" + code + " region=" + region + " id=" + id
                                                + " visible=" + shown + " rect=" + visible);
                                        pagerPosition(focused);
                                    } finally { observed.countDown(); }
                                } });
                                if (!observed.await(5, java.util.concurrent.TimeUnit.SECONDS)) throw new IllegalStateException("Focus observation timed out");
                            }
                            WindowInput.tracing = false;
                        } catch (Throwable error) { Log.e("BBLLPlainKeyProbe", "sendKeyDownUpSync failed", error); }
                        activity.runOnUiThread(new Runnable() {
                            public void run() { Log.i("BBLLPlainKeyProbe", "probe-complete after=" + activity.getCurrentFocus()); }
                        });
                    }
                }, "BBLLPlainKeyProbe").start();
            }
        }, 1000);
    }

    private static int visibleCards(View view) {
        android.graphics.Rect rect = new android.graphics.Rect();
        try {
            if ("click_view".equals(view.getResources().getResourceEntryName(view.getId())) && view.getGlobalVisibleRect(rect)
                    && rect.left >= 0 && rect.right <= 640 && view.isFocusable()) return 1;
        } catch (Exception ignored) { }
        if (view instanceof android.view.ViewGroup) {
            int count = 0;
            for (int i = 0; i < ((android.view.ViewGroup) view).getChildCount(); i++) count += visibleCards(((android.view.ViewGroup) view).getChildAt(i));
            return count;
        }
        return 0;
    }

    private static void pagerPosition(View focused) {
        View child = focused;
        while (child != null && child.getParent() instanceof View) {
            View parent = (View) child.getParent();
            if (parent.getClass().getName().equals("androidx.viewpager.widget.ViewPager")) {
                try {
                    int selected = (Integer) parent.getClass().getMethod("getCurrentItem").invoke(parent);
                    Object item = parent.getClass().getMethod("h", View.class).invoke(parent, child);
                    int actual = item == null ? -1 : item.getClass().getField("b").getInt(item);
                    Log.i("BBLLPlainKeyProbe", "legacy pager selected=" + selected + " focusedPage=" + actual + " scrollX=" + parent.getScrollX());
                } catch (Exception error) { Log.i("BBLLPlainKeyProbe", "legacy pager inspection: " + error); }
            }
            if (parent.getParent() instanceof View && parent.getParent().getClass().getName().equals("androidx.viewpager2.widget.ViewPager2")) {
                try {
                    Object pager = parent.getParent();
                    int selected = (Integer) pager.getClass().getMethod("getCurrentItem").invoke(pager);
                    int actual = (Integer) Class.forName("androidx.recyclerview.widget.N").getMethod("S", View.class).invoke(null, child);
                    Log.i("BBLLPlainKeyProbe", "pager selected=" + selected + " focusedPage=" + actual + " pageLeft=" + child.getLeft());
                } catch (Exception error) { Log.i("BBLLPlainKeyProbe", "pager inspection: " + error); }
            }
            child = parent;
        }
    }

    private static void gesture(Activity activity, int key) {
        if (!activity.hasWindowFocus()) { Log.i("BBLLPlainKeyProbe", "Gesture skipped: another window owns focus"); return; }
        int deviceId = -1;
        for (int id : android.view.InputDevice.getDeviceIds()) {
            android.view.InputDevice device = android.view.InputDevice.getDevice(id);
            if (device != null && device.getName().contains("cyttsp5_mt")) deviceId = id;
        }
        if (deviceId < 0) throw new IllegalStateException("No current temple device");
        long now = android.os.SystemClock.uptimeMillis();
        android.view.MotionEvent.PointerProperties prop = new android.view.MotionEvent.PointerProperties(); prop.id = 0; prop.toolType = 1;
        android.view.MotionEvent.PointerCoords coords = new android.view.MotionEvent.PointerCoords(); coords.x = 300; coords.y = 100; coords.pressure = 1; coords.size = 1;
        for (int action : new int[]{0, 2, 1}) {
            if (action == 2) {
                if (key == KeyEvent.KEYCODE_DPAD_RIGHT) coords.x += 100;
                if (key == KeyEvent.KEYCODE_DPAD_LEFT) coords.x -= 100;
                if (key == KeyEvent.KEYCODE_DPAD_DOWN) coords.y += 60;
                if (key == KeyEvent.KEYCODE_DPAD_UP) coords.y -= 60;
            }
            android.view.MotionEvent event = android.view.MotionEvent.obtain(now, android.os.SystemClock.uptimeMillis(), action, 1,
                    new android.view.MotionEvent.PointerProperties[]{prop}, new android.view.MotionEvent.PointerCoords[]{coords}, 0, 0, 1, 1,
                    deviceId, 0, 0x5002, 0);
            try { activity.getWindow().getCallback().dispatchTouchEvent(event); } finally { event.recycle(); }
        }
    }
}
