package com.xx.blbl.rayneo;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewTreeObserver;
import java.util.Locale;

/** Owns all delayed input for one window, including the full synthetic touch stream. */
public final class WindowInput implements View.OnAttachStateChangeListener, ViewTreeObserver.OnWindowFocusChangeListener, ViewTreeObserver.OnGlobalFocusChangeListener {
    public interface Target {
        boolean touch(MotionEvent event);
        boolean key(KeyEvent event);
        boolean generic(MotionEvent event);
        void back();
        void cursor(float x, float y, boolean visible);
        int width();
        int height();
    }
    private final View host;
    private final Target target;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final CursorGesture gesture;
    private final DirectKeys keys;
    private java.lang.ref.WeakReference<View> lastFocus = new java.lang.ref.WeakReference<>(null);
    private boolean television;
    private final NavigationGesture navigation = new NavigationGesture();
    private final ModeConfirmGate modeConfirm = new ModeConfirmGate();
    private Runnable unchangedConfirm;
    private boolean sending;
    private boolean streamDown;
    private boolean paused;
    private int generation;
    private long syntheticDown;
    private float streamX, streamY;
    private float x = 320, y = 240;
    private boolean positioned;
    private long lastMultiTime = -1000;
    private Runnable pendingMedia;
    private int deviceId = Integer.MIN_VALUE;
    private long lastTime = -1, lastDown = -1;
    private int lastAction = -1;
    private ViewTreeObserver observer;
    public static boolean tracing;
    public static boolean isTracing() { return tracing || Log.isLoggable("BBLLRayNeoInput", Log.DEBUG); }

    public WindowInput(View host, Target target) {
        this.host = host;
        this.target = target;
        television = RayNeoSettings.television(host.getContext());
        keys = new DirectKeys(new DirectKeys.Owner() {
            public void cancelKey(KeyEvent event) { if (WindowInput.this.host.isAttachedToWindow()) WindowInput.this.target.key(event); }
            public void failed() { if (active()) RayNeoSettings.failure(WindowInput.this.host.getContext()); }
        });
        gesture = new CursorGesture(new TapState.Scheduler() {
            public void post(Runnable task, long delay) { handler.postDelayed(task, delay); }
            public void remove(Runnable task) { handler.removeCallbacks(task); }
        }, new CursorGesture.Actions() {
            public void beginScroll() { cancelOutput(); navigation.cancel(); }
            public void scroll(float dy) { modeConfirm.move(0, dy); scrollBy(dy); }
            public void click() { if (confirmUnchanged()) return; if (television) { if (active()) sendNavigationKey(KeyEvent.KEYCODE_DPAD_CENTER); } else clickNow(); }
            public void back() { if (active()) { if (television) keys.send(KeyEvent.KEYCODE_BACK); else target.back(); } }
            public void move(float dx, float dy) { modeConfirm.move(dx, dy); if (!television) moveBy(dx, dy); }
        });
        host.addOnAttachStateChangeListener(this);
        if (host.isAttachedToWindow()) onViewAttachedToWindow(host);
        if (television) target.cursor(x, y, false);
    }

    private void sendNavigationKey(int code) {
        if (!active()) return;
        final int token = generation;
        boolean wasTouchMode = host.isInTouchMode();
        View current = host.findFocus(), remembered = lastFocus.get();
        View focus = wasTouchMode && usableFocus(remembered) ? remembered : current;
        if (isTracing()) Log.d("BBLLRayNeoInput", "prepare key=" + code + " touchMode=" + wasTouchMode
                + " current=" + RayNeoRuntime.describeFocus(current) + " remembered=" + RayNeoRuntime.describeFocus(remembered));
        if (wasTouchMode) {
            if (usableFocus(focus)) {
                boolean originalTouchFocusable = focus.isFocusableInTouchMode();
                focus.setFocusableInTouchMode(true);
                try {
                    // Establish the saved focus before leaving touch mode, avoiding default-search focus callbacks.
                    if (focus.requestFocus() && generation == token && active()) focus.requestFocusFromTouch();
                } finally { focus.setFocusableInTouchMode(originalTouchFocusable); }
            } else host.requestFocusFromTouch();
        }
        if (generation != token || !active()) return;
        if (isTracing()) Log.d("BBLLRayNeoInput", "prepared key=" + code + " touchMode=" + host.isInTouchMode()
                + " focus=" + RayNeoRuntime.describeFocus(host.findFocus()));
        keys.send(code);
    }
    private boolean usableFocus(View view) {
        return view != null && view.isAttachedToWindow() && view.isShown() && belongsToHost(view)
                && view.getGlobalVisibleRect(new android.graphics.Rect());
    }
    private boolean belongsToHost(View view) {
        while (view != host && view.getParent() instanceof View) view = (View) view.getParent();
        return view == host;
    }
    @Override public void onGlobalFocusChanged(View oldFocus, View newFocus) {
        // Touch mode may move focus to an ancestor; keep the previous keyboard selection instead.
        if (!host.isInTouchMode() && newFocus != null && belongsToHost(newFocus))
            lastFocus = new java.lang.ref.WeakReference<>(newFocus);
    }

    public void setUnmovedConfirm(Runnable confirm) {
        cancel(); modeConfirm.reset(); unchangedConfirm = confirm;
    }
    private boolean confirmUnchanged() {
        if (!active() || unchangedConfirm == null || !modeConfirm.unchanged()) return false;
        Runnable confirm = unchangedConfirm;
        unchangedConfirm = null;
        cancel();
        confirm.run();
        return true;
    }

    private boolean active() { return !paused && host.isAttachedToWindow() && host.hasWindowFocus(); }
    public boolean isActive() { return active(); }

    public boolean motion(MotionEvent event) {
        if (sending || event == null) return false;
        if (isTracing()) {
            InputDevice source = event.getDevice();
            Log.d("BBLLRayNeoInput", "entry window=" + System.identityHashCode(host) + " active=" + active()
                    + " device=" + (source == null ? "unknown" : source.getName()) + " source=" + event.getSource()
                    + " action=" + event.getActionMasked() + " pointers=" + event.getPointerCount() + " tv=" + television);
        }
        if (!active()) return false;
        InputDevice device = event.getDevice();
        String name = device == null ? "" : device.getName().toLowerCase(Locale.ROOT);
        if (!name.contains("cyttsp5_mt")) {
            if (event.isFromSource(InputDevice.SOURCE_MOUSE)) cancel();
            return false;
        }
        int action = event.getActionMasked();
        if (isTracing()) Log.d("BBLLRayNeoInput", "window=" + System.identityHashCode(host) + " device=" + device.getName()
                + " source=" + event.getSource() + " action=" + action + " pointers=" + event.getPointerCount() + " tv=" + television + " xy=" + event.getX() + "," + event.getY());
        if (deviceId != event.getDeviceId()) { cancel(); deviceId = event.getDeviceId(); }
        if (lastTime == event.getEventTime() && lastDown == event.getDownTime() && lastAction == action) return true;
        lastTime = event.getEventTime(); lastDown = event.getDownTime(); lastAction = action;
        if (action == MotionEvent.ACTION_CANCEL) { cancel(); return true; }
        if (action == MotionEvent.ACTION_DOWN) {
            television = RayNeoSettings.television(host.getContext());
            navigation.cancel();
            cancelPendingMedia();
        }
        clampCursor();
        target.cursor(x, y, !television);
        int count = event.getPointerCount();
        float cx = 0, cy = 0;
        for (int i = 0; i < count; i++) { cx += event.getX(i); cy += event.getY(i); }
        if (count > 1 || gesture.isMultiTouch()) lastMultiTime = SystemClock.uptimeMillis();
        int direction = television ? navigation.event(action, count, cx / count, cy / count) : 0;
        gesture.event(action, count, cx / count, cy / count, event.getEventTime());
        if (direction != 0 && active()) {
            modeConfirm.markMoved();
            if (isTracing()) Log.d("BBLLRayNeoInput", "temple direction=" + direction + " endAction=" + action);
            sendNavigationKey(direction);
        }
        return true;
    }

    public boolean key(KeyEvent event) {
        if (!active() || event.getDevice() == null) return false;
        String name = event.getDevice().getName().toLowerCase(Locale.ROOT);
        int code = event.getKeyCode();
        if (!(name.contains("cyttsp") || name.contains("capsense"))
                || (code != KeyEvent.KEYCODE_MEDIA_NEXT && code != KeyEvent.KEYCODE_MEDIA_PREVIOUS)) return false;
        if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0
                && !gesture.isMultiTouch() && SystemClock.uptimeMillis() - lastMultiTime > 250) {
            cancelOutput();
            gesture.cancel();
            navigation.cancel();
            final boolean forward = code == KeyEvent.KEYCODE_MEDIA_PREVIOUS;
            pendingMedia = new Runnable() {
                @Override public void run() {
                    pendingMedia = null;
                    if (active() && !gesture.isMultiTouch() && SystemClock.uptimeMillis() - lastMultiTime > 250) swipe(forward);
                }
            };
            handler.postDelayed(pendingMedia, 70);
        }
        return true;
    }

    public void moveBy(float dx, float dy) {
        if (!active()) return;
        clampCursor();
        x = Math.max(0, Math.min(target.width() - 1, x + dx));
        y = Math.max(0, Math.min(target.height() - 1, y + dy));
        target.cursor(x, y, true);
    }

    public void clickNow() {
        if (!active()) return;
        if (streamDown) cancel();
        clampCursor();
        int token = generation;
        syntheticDown = SystemClock.uptimeMillis();
        streamDown = true;
        send(MotionEvent.ACTION_DOWN, x, y);
        // DOWN callbacks may synchronously close or replace this window.
        if (token == generation && streamDown && active()) {
            streamDown = false;
            send(MotionEvent.ACTION_UP, x, y);
        } else if (streamDown) cancel();
    }

    public void backNow() { cancel(); if (active()) target.back(); }

    private void swipe(boolean forward) {
        cancel();
        if (!active()) return;
        final int token = generation;
        final float sx = Math.max(1, target.width() / 2f);
        final float from = target.height() * (forward ? 0.75f : 0.25f);
        final float to = target.height() * (forward ? 0.25f : 0.75f);
        syntheticDown = SystemClock.uptimeMillis();
        streamDown = true;
        send(MotionEvent.ACTION_DOWN, sx, from);
        for (int i = 1; i <= 4; i++) {
            final int step = i;
            handler.postDelayed(new Runnable() {
                @Override public void run() {
                    if (generation != token || !streamDown || !active()) return;
                    if (step == 4) streamDown = false;
                    send(step == 4 ? MotionEvent.ACTION_UP : MotionEvent.ACTION_MOVE, sx, from + (to - from) * step / 4);
                }
            }, i * 35L);
        }
    }

    private void scrollBy(float dy) {
        if (!active() || dy == 0) return;
        clampCursor();
        MotionEvent.PointerProperties property = new MotionEvent.PointerProperties();
        property.id = 0; property.toolType = MotionEvent.TOOL_TYPE_MOUSE;
        MotionEvent.PointerCoords coords = new MotionEvent.PointerCoords();
        coords.x = x; coords.y = y;
        coords.setAxisValue(MotionEvent.AXIS_VSCROLL, dy / 24f);
        long now = SystemClock.uptimeMillis();
        MotionEvent event = MotionEvent.obtain(now, now, MotionEvent.ACTION_SCROLL, 1,
                new MotionEvent.PointerProperties[]{property}, new MotionEvent.PointerCoords[]{coords},
                0, 0, 1, 1, 0, 0, InputDevice.SOURCE_MOUSE, 0);
        sending = true;
        try { target.generic(event); }
        finally { sending = false; event.recycle(); }
    }

    private void cancelPendingMedia() {
        if (pendingMedia != null) handler.removeCallbacks(pendingMedia);
        pendingMedia = null;
    }

    private void cancelOutput() {
        generation++;
        keys.cancel();
        cancelPendingMedia();
        if (streamDown) {
            streamDown = false;
            if (host.isAttachedToWindow()) send(MotionEvent.ACTION_CANCEL, streamX, streamY);
        }
    }

    private void clampCursor() {
        int width = Math.max(1, target.width()), height = Math.max(1, target.height());
        if (!positioned && width > 1 && height > 1) {
            x = width / 2f; y = height / 2f; positioned = true;
        }
        x = Math.max(0, Math.min(width - 1, x));
        y = Math.max(0, Math.min(height - 1, y));
    }

    private void send(int action, float px, float py) {
        MotionEvent event = MotionEvent.obtain(syntheticDown, SystemClock.uptimeMillis(), action, px, py, 0);
        event.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        streamX = px; streamY = py;
        boolean wasSending = sending;
        sending = true;
        try { target.touch(event); }
        finally { sending = wasSending; event.recycle(); }
    }

    public void cancel() {
        cancelOutput();
        navigation.cancel();
        gesture.cancel();
        handler.removeCallbacksAndMessages(null);
        lastAction = -1; lastTime = lastDown = -1;
        target.cursor(x, y, false);
    }

    public void pause(boolean value) { paused = value; if (value) cancel(); }
    public void destroy() {
        cancel();
        keys.close();
        host.removeOnAttachStateChangeListener(this);
        if (observer != null && observer.isAlive()) {
            observer.removeOnWindowFocusChangeListener(this);
            observer.removeOnGlobalFocusChangeListener(this);
        }
        observer = null;
    }
    @Override public void onViewAttachedToWindow(View view) {
        if (observer != null && observer.isAlive()) {
            observer.removeOnWindowFocusChangeListener(this);
            observer.removeOnGlobalFocusChangeListener(this);
        }
        observer = host.getViewTreeObserver();
        observer.addOnWindowFocusChangeListener(this);
        observer.addOnGlobalFocusChangeListener(this);
        View focused = host.findFocus();
        if (focused != null) lastFocus = new java.lang.ref.WeakReference<>(focused);
    }
    @Override public void onViewDetachedFromWindow(View view) {
        cancel();
        keys.close();
        if (observer != null && observer.isAlive()) {
            observer.removeOnWindowFocusChangeListener(this);
            observer.removeOnGlobalFocusChangeListener(this);
        }
        observer = null;
    }
    @Override public void onWindowFocusChanged(boolean focused) {
        if (!focused) cancel();
        else {
            television = RayNeoSettings.television(host.getContext());
            if (television) target.cursor(x, y, false);
            RayNeoRuntime.active(this);
        }
    }
}
