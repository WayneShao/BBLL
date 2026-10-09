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
public final class WindowInput implements View.OnAttachStateChangeListener, ViewTreeObserver.OnWindowFocusChangeListener, ViewTreeObserver.OnGlobalFocusChangeListener, ViewTreeObserver.OnPreDrawListener {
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
    private final NavigationFocus navigationFocus;
    private final java.util.ArrayDeque<PendingKey> pendingNavigation = new java.util.ArrayDeque<>();
    private final Runnable expireNavigation = new Runnable() { public void run() { pendingNavigation.clear(); } };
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
        navigationFocus = new NavigationFocus(host);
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
        boolean ready = navigationFocus.prepare();
        if (generation != token || !active()) return;
        View focus = navigationFocus.target();
        if (focus == null) return;
        if (pendingNavigation.size() >= 4) return;
        pendingNavigation.addLast(new PendingKey(code, focus));
        handler.removeCallbacks(expireNavigation);
        if (ready) flushNavigation();
        if (!pendingNavigation.isEmpty()) handler.postDelayed(expireNavigation, 400);
    }
    @Override public void onGlobalFocusChanged(View oldFocus, View newFocus) {
        if (!pendingNavigation.isEmpty() && !pendingNavigation.peekFirst().matches(host)) clearNavigation();
        navigationFocus.remember();
    }
    private void clearNavigation() { pendingNavigation.clear(); handler.removeCallbacks(expireNavigation); }
    private void flushNavigation() {
        final int token = generation;
        while (active() && token == generation && !pendingNavigation.isEmpty()) {
            PendingKey next = pendingNavigation.removeFirst();
            if (!next.matches(host)) { clearNavigation(); break; }
            keys.send(next.code);
        }
        if (pendingNavigation.isEmpty()) handler.removeCallbacks(expireNavigation);
    }
    @Override public boolean onPreDraw() {
        if (television && active()) {
            navigationFocus.remember();
            if (!pendingNavigation.isEmpty() && !pendingNavigation.peekFirst().matches(host)) clearNavigation();
            int token = generation;
            if (!pendingNavigation.isEmpty() && navigationFocus.prepare() && token == generation && active()) flushNavigation();
        }
        return true;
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
            if (television) {
                int token = generation;
                navigationFocus.prepare();
                if (token != generation || !active() || navigationFocus.target() == null) return true;
            }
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
        pendingNavigation.clear();
        handler.removeCallbacks(expireNavigation);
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
            observer.removeOnPreDrawListener(this);
        }
        observer = null;
    }
    @Override public void onViewAttachedToWindow(View view) {
        if (observer != null && observer.isAlive()) {
            observer.removeOnWindowFocusChangeListener(this);
            observer.removeOnGlobalFocusChangeListener(this);
            observer.removeOnPreDrawListener(this);
        }
        observer = host.getViewTreeObserver();
        observer.addOnWindowFocusChangeListener(this);
        observer.addOnGlobalFocusChangeListener(this);
        observer.addOnPreDrawListener(this);
        navigationFocus.remember();
    }
    @Override public void onViewDetachedFromWindow(View view) {
        cancel();
        keys.close();
        if (observer != null && observer.isAlive()) {
            observer.removeOnWindowFocusChangeListener(this);
            observer.removeOnGlobalFocusChangeListener(this);
            observer.removeOnPreDrawListener(this);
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

    /** A postponed key belongs to the original focused content, not whatever appears next. */
    private static final class PendingKey {
        final int code;
        final java.lang.ref.WeakReference<View> focus;
        final java.lang.ref.WeakReference<android.widget.ListAdapter> adapter;
        final int position, count;
        final long id;
        final Object item;
        PendingKey(int code, View target) {
            this.code = code; focus = new java.lang.ref.WeakReference<>(target);
            android.widget.ListView list = target instanceof android.widget.ListView ? (android.widget.ListView) target : null;
            android.widget.ListAdapter data = list == null ? null : list.getAdapter();
            adapter = new java.lang.ref.WeakReference<>(data);
            position = list == null ? -1 : list.getSelectedItemPosition();
            count = data == null ? 0 : data.getCount();
            boolean valid = position >= 0 && position < count;
            id = valid ? data.getItemId(position) : 0;
            item = valid ? data.getItem(position) : null;
        }
        boolean matches(View host) {
            View target = focus.get();
            if (target == null || target != host.findFocus() || !target.isAttachedToWindow() || !target.isShown() || !target.isEnabled()) return false;
            if (!(target instanceof android.widget.ListView)) return true;
            android.widget.ListAdapter data = ((android.widget.ListView) target).getAdapter();
            return data != null && data == adapter.get() && data.getCount() == count
                    && position >= 0 && position < count && data.isEnabled(position)
                    && (!data.hasStableIds() || data.getItemId(position) == id)
                    && java.util.Objects.equals(data.getItem(position), item);
        }
    }
}
