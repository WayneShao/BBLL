package com.xx.blbl.rayneo;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Point;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import com.xx.blbl.x3.RayneoMirrorHelper;
import java.lang.ref.WeakReference;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

public final class RayNeoRuntime {
    // Tag namespace is separate from the pinned APK's 0x7f resource package.
    private static final int STATE_TAG = 0x7e00bb01;
    private static WeakReference<WindowInput> active = new WeakReference<>(null);
    private RayNeoRuntime() { }

    public static int displayWidth(Context context) {
        Point size = new Point();
        ((WindowManager) context.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getSize(size);
        return size.x;
    }
    public static boolean enabled(Context context) {
        if (!("ARGF20".equals(Build.MODEL) || "MercuryLiteXR".equals(Build.DEVICE))) return false;
        Point size = new Point();
        ((WindowManager) context.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getSize(size);
        return size.x == 1280 && size.y == 480;
    }
    static void active(WindowInput input) { active = new WeakReference<>(input); }
    public static void bridgeMove(float dx, float dy) { WindowInput i = active.get(); if (i != null) i.moveBy(dx, dy); }
    public static void bridgeClick() { WindowInput i = active.get(); if (i != null) i.clickNow(); }
    public static void bridgeBack() { WindowInput i = active.get(); if (i != null) i.backNow(); }
    public static void bridgeShow() { bridgeMove(0, 0); }

    public static String describeFocus(View view) {
        if (view == null) return "none";
        String id;
        try { id = view.getResources().getResourceEntryName(view.getId()); }
        catch (Exception ignored) { id = view.getClass().getSimpleName(); }
        android.graphics.Rect rect = new android.graphics.Rect();
        boolean visible = view.getGlobalVisibleRect(rect);
        return id + "#" + System.identityHashCode(view) + " visible=" + visible + " rect=" + rect.toShortString();
    }

    public static boolean deferPagerArrow(View pager, android.view.KeyEvent event) {
        int code = event.getKeyCode();
        return enabled(pager.getContext()) && event.hasNoModifiers()
                && (code == android.view.KeyEvent.KEYCODE_DPAD_LEFT || code == android.view.KeyEvent.KEYCODE_DPAD_RIGHT);
    }

    public static void installMain(Activity activity) {
        if (!enabled(activity)) return;
        Window window = activity.getWindow();
        if (activity.getIntent().getBooleanExtra("bbll.rayneo.input_debug", false)) {
            WindowInput.tracing = true;
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            android.util.Log.i("BBLLRayNeoInput", "input-debug initialized; keeping only this app window awake");
        }
        if (window.getDecorView().getTag(STATE_TAG) instanceof State) return;
        State state = new State(window, activity, null);
        window.getDecorView().setTag(STATE_TAG, state);
        state.bind();
    }
    public static void installDialog(Dialog dialog) {
        if (!enabled(dialog.getContext()) || dialog.getWindow() == null) return;
        Window window = dialog.getWindow();
        State state = (State) window.getDecorView().getTag(STATE_TAG);
        if (state == null) {
            state = new State(window, null, dialog);
            window.getDecorView().setTag(STATE_TAG, state);
        }
        state.wrapDialog();
        state.bind();
    }
    /** The reusable keyboard owns its stereo surface; attach only this app's proven input routing. */
    public static void installInputDialog(Dialog dialog, io.github.wayneshao.rayneo.ime.KeyboardSurface surface) {
        Window window = dialog.getWindow();
        if (window == null || !enabled(dialog.getContext())) return;
        State state = (State) window.getDecorView().getTag(STATE_TAG);
        if (state == null) {
            state = new State(window, null, dialog);
            window.getDecorView().setTag(STATE_TAG, state);
        }
        state.keyboardSurface = surface;
        state.bind();
    }
    public static void setUnmovedConfirm(Dialog dialog, Runnable confirm) {
        if (dialog.getWindow() == null) return;
        Object state = dialog.getWindow().getDecorView().getTag(STATE_TAG);
        if (state instanceof State) ((State) state).input.setUnmovedConfirm(confirm);
    }
    public static void pause(Activity activity, boolean value) {
        Object tag = activity.getWindow().getDecorView().getTag(STATE_TAG);
        if (tag instanceof State) ((State) tag).input.pause(value);
    }
    public static void destroyMain(Activity activity) {
        View decor = activity.getWindow().getDecorView();
        Object tag = decor.getTag(STATE_TAG);
        if (tag instanceof State) ((State) tag).destroy();
        decor.setTag(STATE_TAG, null);
    }

    private static final class State implements InvocationHandler, WindowInput.Target, View.OnAttachStateChangeListener, ViewTreeObserver.OnGlobalLayoutListener {
        final Window window;
        final Activity activity;
        final Dialog dialog;
        final ViewGroup decor;
        final WindowInput input;
        final Window.Callback proxy;
        Window.Callback original;
        StereoLayout stereo;
        io.github.wayneshao.rayneo.ime.KeyboardSurface keyboardSurface;
        View mainRoot;
        ViewTreeObserver observer;
        int requestedWidth, requestedHeight;
        int touchEye;
        boolean applying;
        State(Window window, Activity activity, Dialog dialog) {
            this.window = window; this.activity = activity; this.dialog = dialog;
            decor = (ViewGroup) window.getDecorView();
            requestedWidth = window.getAttributes().width;
            requestedHeight = window.getAttributes().height;
            input = new WindowInput(decor, this);
            // Reflection is only a forwarding adapter for the public Window.Callback interface.
            proxy = (Window.Callback) Proxy.newProxyInstance(RayNeoRuntime.class.getClassLoader(), new Class<?>[]{Window.Callback.class}, this);
            decor.addOnAttachStateChangeListener(this);
            if (decor.isAttachedToWindow()) onViewAttachedToWindow(decor);
        }

        void bind() {
            if (window.getCallback() != proxy) { original = window.getCallback(); window.setCallback(proxy); }
            if (input.isActive()) active(input);
        }

        void wrapDialog() {
            if (stereo != null) { applySize(); return; }
            if (decor.getChildCount() == 0) return;
            View focus = decor.findFocus();
            FrameLayout inner = new FrameLayout(dialog.getContext());
            inner.setBackground(decor.getBackground());
            inner.setPadding(decor.getPaddingLeft(), decor.getPaddingTop(), decor.getPaddingRight(), decor.getPaddingBottom());
            while (decor.getChildCount() > 0) {
                View child = decor.getChildAt(0);
                ViewGroup.LayoutParams params = child.getLayoutParams();
                decor.removeViewAt(0);
                inner.addView(child, params);
            }
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            decor.setPadding(0, 0, 0, 0);
            stereo = new StereoLayout(dialog.getContext());
            stereo.addView(inner, new FrameLayout.LayoutParams(-1, -2));
            stereo.setOutside(new StereoLayout.OutsideTouch() {
                @Override public boolean onOutside(MotionEvent event) {
                    MotionEvent outside = MotionEvent.obtain(event);
                    outside.setAction(MotionEvent.ACTION_OUTSIDE);
                    try { return dialog.onTouchEvent(outside); } finally { outside.recycle(); }
                }
            });
            stereo.setDetached(new Runnable() { public void run() { input.cancel(); } });
            decor.addView(stereo, new ViewGroup.LayoutParams(-1, -1));
            if (focus != null) focus.requestFocus();
            applySize();
        }

        void applySize() {
            if (stereo == null || applying) return;
            applying = true;
            try {
                int width = displayWidth(decor.getContext());
                int eye = width / 2;
                int panel = requestedWidth == -1 ? eye : requestedWidth <= 0 ? eye - 48
                        : requestedWidth > eye ? requestedWidth / 2 : requestedWidth;
                stereo.setPanelWidth(Math.max(1, Math.min(eye, panel)));
                WindowManager.LayoutParams attrs = window.getAttributes();
                attrs.width = width; attrs.height = requestedHeight; attrs.x = 0;
                attrs.gravity = Gravity.CENTER_HORIZONTAL | (attrs.gravity & Gravity.VERTICAL_GRAVITY_MASK);
                window.setAttributes(attrs);
            } finally { applying = false; }
        }

        @Override public Object invoke(Object proxyObject, Method method, Object[] args) throws Throwable {
            String name = method.getName();
            if (name.equals("dispatchTouchEvent") || name.equals("dispatchGenericMotionEvent")) {
                MotionEvent event = (MotionEvent) args[0];
                if (keyboardSurface != null && io.github.wayneshao.rayneo.ime.EmbeddedInput.motion(dialog, event)) {
                    input.cancel();
                    return true;
                }
                if (input.motion(event)) return true;
                if (activity != null) {
                    MotionEvent copy = MotionEvent.obtain(event);
                    try {
                        if (name.equals("dispatchTouchEvent")) {
                            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) touchEye = event.getX() >= width() ? 1 : 0;
                            copy.offsetLocation(-touchEye * width(), 0);
                        } else if (event.getX() >= width()) copy.offsetLocation(-width(), 0);
                        return call(method, new Object[]{copy});
                    } finally { copy.recycle(); }
                }
            }
            if (name.equals("dispatchKeyEvent")) {
                android.view.KeyEvent event = (android.view.KeyEvent) args[0];
                if (keyboardSurface != null && io.github.wayneshao.rayneo.ime.EmbeddedInput.key(dialog, event)) return true;
                if (WindowInput.isTracing()) android.util.Log.d("BBLLRayNeoInput", "received key=" + event.getKeyCode()
                        + " action=" + event.getAction() + " source=" + event.getSource() + " device=" + event.getDeviceId());
                if (input.key(event)) return true;
            }
            Object result = call(method, args);
            if (WindowInput.isTracing() && (name.equals("dispatchKeyEvent") || name.equals("onWindowFocusChanged"))) {
                View focus = decor.findFocus();
                String id = "none";
                if (focus != null) {
                    try { id = focus.getResources().getResourceEntryName(focus.getId()); }
                    catch (Exception ignored) { id = focus.getClass().getSimpleName(); }
                }
                android.util.Log.d("BBLLRayNeoInput", "after-original=" + name + " handled=" + result + " focused=" + id
                        + " callbackOwned=" + (window.getCallback() == proxy) + " dialog=" + (dialog != null));
            }
            if (WindowInput.isTracing() && name.equals("dispatchKeyEvent")) {
                final android.view.KeyEvent key = (android.view.KeyEvent) args[0];
                final String event = key.getDownTime() + "/" + key.getEventTime() + "/" + key.getKeyCode() + "/" + key.getAction();
                decor.post(new Runnable() {
                    @Override public void run() {
                        View focus = decor.findFocus();
                        String id = "none";
                        if (focus != null) {
                            try { id = focus.getResources().getResourceEntryName(focus.getId()); }
                            catch (Exception ignored) { id = focus.getClass().getSimpleName(); }
                        }
                        android.util.Log.d("BBLLRayNeoInput", "focus-after-queue event=" + event + " focus=" + describeFocus(focus) + " windowFocused=" + decor.hasWindowFocus());
                    }
                });
            }
            if (name.equals("onWindowAttributesChanged") && stereo != null && !applying) {
                WindowManager.LayoutParams attrs = (WindowManager.LayoutParams) args[0];
                if (attrs.width != displayWidth(decor.getContext())) requestedWidth = attrs.width;
                requestedHeight = attrs.height;
                applySize();
            }
            return result;
        }
        Object call(Method method, Object[] args) throws Throwable {
            try { return method.invoke(original, args); }
            catch (InvocationTargetException error) { throw error.getCause(); }
        }
        @Override public boolean touch(MotionEvent event) { return original.dispatchTouchEvent(event); }
        @Override public boolean generic(MotionEvent event) { return original.dispatchGenericMotionEvent(event); }
        @Override public boolean key(android.view.KeyEvent event) { return original.dispatchKeyEvent(event); }
        @Override public void back() {
            long now = android.os.SystemClock.uptimeMillis();
            original.dispatchKeyEvent(new android.view.KeyEvent(now, now, android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_BACK, 0));
            original.dispatchKeyEvent(new android.view.KeyEvent(now, now, android.view.KeyEvent.ACTION_UP, android.view.KeyEvent.KEYCODE_BACK, 0));
        }
        @Override public void cursor(float x, float y, boolean visible) {
            if (activity != null) RayneoMirrorHelper.rayneoCursor(activity, x, y, visible);
            else if (keyboardSurface != null) keyboardSurface.cursor(x, y, visible);
            else if (stereo != null) stereo.cursor(x, y, visible);
        }
        @Override public int width() { return Math.max(1, decor.getWidth() / 2); }
        @Override public int height() { return Math.max(1, decor.getHeight()); }
        @Override public void onGlobalLayout() {
            if (activity == null) return;
            ViewGroup content = (ViewGroup) decor.findViewById(android.R.id.content);
            if (content == null || content.getChildCount() == 0) return;
            View root = content.getChildAt(0);
            if (root != mainRoot) {
                if (mainRoot != null) { input.cancel(); RayneoMirrorHelper.uninstall(activity); }
                mainRoot = root;
                RayneoMirrorHelper.install(activity);
            }
        }
        @Override public void onViewAttachedToWindow(View view) {
            if (observer != null && observer.isAlive()) observer.removeOnGlobalLayoutListener(this);
            observer = decor.getViewTreeObserver(); observer.addOnGlobalLayoutListener(this);
            if (proxy != null) bind();
        }
        @Override public void onViewDetachedFromWindow(View view) {
            input.cancel();
            if (observer != null && observer.isAlive()) observer.removeOnGlobalLayoutListener(this);
            observer = null;
            if (window.getCallback() == proxy) window.setCallback(original);
        }
        void destroy() {
            input.destroy();
            decor.removeOnAttachStateChangeListener(this);
            if (observer != null && observer.isAlive()) observer.removeOnGlobalLayoutListener(this);
            observer = null;
            if (window.getCallback() == proxy) window.setCallback(original);
        }
    }
}
