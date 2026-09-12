package com.xx.blbl.focus.tests;

import com.xx.blbl.rayneo.DirectKeys;
import com.xx.blbl.rayneo.WindowInput;

import android.app.Activity;
import android.graphics.Color;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.FrameLayout;
import android.widget.ListView;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.annotation.LooperMode;
import org.robolectric.shadows.ShadowLooper;
import static org.junit.Assert.*;

/** Real Android ListView selection behavior; only Binder key injection is replaced locally. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE, sdk=28, instrumentedPackages={"com.xx.blbl.rayneo"}, shadows=WindowFocusRecoveryTest.LocalKeys.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class WindowFocusRecoveryTest {
    private Activity activity;
    private Host host;
    private ListView list;
    private WindowInput input;
    private int clicked = -1, clicks;
    static java.util.function.IntConsumer delivery;

    @Implements(value=DirectKeys.class, isInAndroidSdk=false)
    public static class LocalKeys {
        @Implementation public void send(int code) { delivery.accept(code); }
    }

    static class Host extends FrameLayout {
        boolean windowFocused = true;
        Host(Activity context) { super(context); }
        // Robolectric does not dispatch the device WindowManager focus handshake.
        @Override public boolean hasWindowFocus() { return windowFocused; }
    }

    @Before public void setup() {
        activity = Robolectric.buildActivity(Activity.class).setup().visible().get();
        activity.getSharedPreferences("rayneo_adaptation", 0).edit().putBoolean("television", true).commit();
        host = new Host(activity);
        list = new ListView(activity);
        list.setBackgroundColor(Color.BLACK);
        list.setAdapter(new ArrayAdapter<>(activity, android.R.layout.simple_list_item_1, new String[]{"A", "B", "C", "D"}));
        list.setOnItemClickListener((parent, view, position, id) -> { clicked = position; clicks++; });
        host.addView(list, new FrameLayout.LayoutParams(-1, -1));
        activity.setContentView(host);
        input = new WindowInput(host, new WindowInput.Target() {
            public boolean touch(MotionEvent event) { return host.dispatchTouchEvent(event); }
            public boolean generic(MotionEvent event) { return host.dispatchGenericMotionEvent(event); }
            public boolean key(KeyEvent event) { return host.dispatchKeyEvent(event); }
            public void back() { }
            public void cursor(float x, float y, boolean visible) { }
            public int width() { return 640; }
            public int height() { return 480; }
        });
        delivery = code -> {
            host.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code));
            host.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, code));
        };
        list.requestFocusFromTouch(); list.setSelection(2); layout();
        assertTrue("attached window fixture", host.isAttachedToWindow());
        assertTrue("input recognizes focused window", input.isActive());
        assertEquals(2, list.getSelectedItemPosition());
    }

    private void layout() {
        host.measure(View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(480, View.MeasureSpec.EXACTLY));
        host.layout(0, 0, 640, 480);
        host.getViewTreeObserver().dispatchOnPreDraw();
    }
    private void loseSelection() {
        // This is the real framework callback used on entry to touch mode. A focused ListView
        // remains a focused View, but loses its selected row until explicitly restored.
        list.onTouchModeChanged(true);
        assertTrue(list.hasFocus());
        assertEquals(-1, list.getSelectedItemPosition());
    }
    private void queueKey(int code) throws Exception {
        java.lang.reflect.Method method = WindowInput.class.getDeclaredMethod("sendNavigationKey", int.class);
        method.setAccessible(true); method.invoke(input, code);
    }
    private void key(int code) throws Exception {
        queueKey(code);
        layout(); ShadowLooper.idleMainLooper(); layout();
    }

    @Test public void firstArrowAfterSelectionLossMovesFromRememberedRow() throws Exception {
        loseSelection(); key(KeyEvent.KEYCODE_DPAD_UP);
        assertEquals("first arrow must act, not merely resurrect the previous row", 1, list.getSelectedItemPosition());
    }
    @Test public void firstConfirmAfterSelectionLossClicksExactlyOnce() throws Exception {
        loseSelection(); key(KeyEvent.KEYCODE_DPAD_CENTER);
        assertEquals(2, clicked); assertEquals(1, clicks);
    }
    @Test public void healthySelectionIsNotResetToFirstItem() throws Exception {
        key(KeyEvent.KEYCODE_DPAD_DOWN); assertEquals(3, list.getSelectedItemPosition());
        key(KeyEvent.KEYCODE_DPAD_UP); assertEquals(2, list.getSelectedItemPosition());
        loseSelection(); key(KeyEvent.KEYCODE_DPAD_UP); assertEquals(1, list.getSelectedItemPosition());
    }
    @Test public void windowFocusLossCancelsDeferredConfirm() throws Exception {
        loseSelection(); queueKey(KeyEvent.KEYCODE_DPAD_CENTER);
        assertEquals(0, clicks);
        host.windowFocused = false; input.onWindowFocusChanged(false);
        layout(); ShadowLooper.idleMainLooper(); layout();
        host.windowFocused = true; input.onWindowFocusChanged(true);
        layout(); ShadowLooper.idleMainLooper(); layout();
        assertEquals("old confirm must not fire after window returns", 0, clicks);
        key(KeyEvent.KEYCODE_DPAD_CENTER); assertEquals(1, clicks);
    }
    @Test public void disabledRememberedRowUsesEnabledFallback() throws Exception {
        final boolean[] disabled = {false};
        list.setAdapter(new ArrayAdapter<String>(activity, android.R.layout.simple_list_item_1, new String[]{"A", "B", "C", "D"}) {
            @Override public boolean areAllItemsEnabled() { return false; }
            @Override public boolean isEnabled(int position) { return !disabled[0] || position != 2; }
        });
        list.setSelection(2); layout(); disabled[0] = true;
        loseSelection(); key(KeyEvent.KEYCODE_DPAD_CENTER);
        assertEquals(0, clicked); assertEquals(1, clicks);
    }
    @Test public void replacementAdapterDoesNotReuseOldPosition() throws Exception {
        list.setAdapter(new ArrayAdapter<>(activity, android.R.layout.simple_list_item_1, new String[]{"new A", "new B"}));
        list.onTouchModeChanged(true);
        key(KeyEvent.KEYCODE_DPAD_CENTER);
        assertEquals(0, clicked); assertEquals(1, clicks);
    }
    @Test public void removedTargetMustNotReceiveDeferredConfirm() throws Exception {
        loseSelection(); queueKey(KeyEvent.KEYCODE_DPAD_CENTER);
        host.removeView(list);
        android.widget.Button replacement = new android.widget.Button(activity);
        replacement.setText("Unrelated action"); replacement.setOnClickListener(v -> clicks++);
        host.addView(replacement, new FrameLayout.LayoutParams(200, 100));
        replacement.requestFocus(); layout(); ShadowLooper.idleMainLooper(); layout();
        assertEquals("deferred confirm must not migrate to replacement content", 0, clicks);
    }
    @Test public void replacedAdapterMustNotReceiveDeferredConfirm() throws Exception {
        loseSelection(); queueKey(KeyEvent.KEYCODE_DPAD_CENTER);
        list.setAdapter(new ArrayAdapter<>(activity, android.R.layout.simple_list_item_1, new String[]{"new A", "new B", "new C"}));
        layout(); ShadowLooper.idleMainLooper(); layout();
        assertEquals("old confirm must not click new list data", 0, clicks);
        key(KeyEvent.KEYCODE_DPAD_CENTER); assertEquals(1, clicks);
    }
    @Test public void frameworkTouchModeIsExitedBeforeArrowDelivery() throws Exception {
        enterTouchMode();
        key(KeyEvent.KEYCODE_DPAD_UP);
        assertFalse(host.isInTouchMode()); assertEquals(1, list.getSelectedItemPosition());
    }
    private void enterTouchMode() {
        new android.app.Instrumentation().setInTouchMode(true);
        Object root = org.robolectric.util.ReflectionHelpers.callInstanceMethod(host, "getViewRootImpl");
        org.robolectric.shadows.ShadowViewRootImpl shadow = org.robolectric.shadow.api.Shadow.extract(root);
        shadow.callWindowFocusChanged(true); ShadowLooper.idleMainLooper();
        assertTrue("framework root is really in touch mode", host.isInTouchMode());
    }
    private void temple(int action, long down) {
        MotionEvent event = MotionEvent.obtain(down, android.os.SystemClock.uptimeMillis(), action, 100, 100, 1, 1, 0, 1, 1, 42, 0);
        event.setSource(0x5002);
        org.robolectric.Shadows.shadowOf(event).setDevice(org.robolectric.shadows.ShadowInputDevice.makeInputDeviceNamed("cyttsp5_mt"));
        try {
            assertNotNull("synthetic device lookup", event.getDevice());
            assertEquals("cyttsp5_mt", event.getDevice().getName());
            assertTrue("window input active", input.isActive());
            assertTrue("temple event consumed", input.motion(event));
        } finally { event.recycle(); }
    }
    @Test public void focusCallbackCancellationMustNotRecreateTap() {
        enterTouchMode();
        host.setFocusableInTouchMode(true); host.requestFocus();
        assertFalse(list.hasFocus());
        list.setOnFocusChangeListener((view, focused) -> { if (focused) input.cancel(); });
        long down = android.os.SystemClock.uptimeMillis();
        temple(MotionEvent.ACTION_DOWN, down);
        temple(MotionEvent.ACTION_UP, down);
        layout(); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(350)); layout();
        assertEquals("focus callback cancelled this gesture", 0, clicks);
    }
    @Test public void replacementDuringFocusRestorationMustNotReceiveKey() throws Exception {
        enterTouchMode(); host.setFocusableInTouchMode(true); host.requestFocus();
        assertFalse(list.hasFocus());
        list.setOnFocusChangeListener((view, focused) -> {
            if (!focused) return;
            host.removeView(list);
            android.widget.Button replacement = new android.widget.Button(activity);
            replacement.setFocusableInTouchMode(true);
            replacement.setOnClickListener(v -> clicks++);
            host.addView(replacement, new FrameLayout.LayoutParams(200, 100)); replacement.requestFocus();
        });
        key(KeyEvent.KEYCODE_DPAD_CENTER);
        assertEquals("recovery callback changed content before queuing", 0, clicks);
    }
    @After public void cleanup() { if (input != null) input.destroy(); if (activity != null) activity.finish(); delivery = null; }
}
