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
        @org.robolectric.annotation.RealObject DirectKeys actual;
        @Implementation public void send(int code) {
            delivery.accept(code);
            DirectKeys.Owner owner = org.robolectric.util.ReflectionHelpers.getField(actual, "owner");
            owner.completed(code);
        }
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
        // Hold automatic regain recovery while exercising the separate input-time recovery path.
        input.pause(true);
        new android.app.Instrumentation().setInTouchMode(true);
        Object root = org.robolectric.util.ReflectionHelpers.callInstanceMethod(host, "getViewRootImpl");
        org.robolectric.shadows.ShadowViewRootImpl shadow = org.robolectric.shadow.api.Shadow.extract(root);
        shadow.callWindowFocusChanged(true); ShadowLooper.idleMainLooper();
        assertTrue("framework root is really in touch mode", host.isInTouchMode());
        input.pause(false);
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

    private void advance(long millis) {
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(millis));
    }
    private void tap() {
        long down = android.os.SystemClock.uptimeMillis();
        temple(MotionEvent.ACTION_DOWN, down); advance(20); temple(MotionEvent.ACTION_UP, down);
    }
    @Test public void delayedTapDoesNotConfirmAnotherSelectedRow() {
        tap(); list.setSelection(1); layout(); advance(350); layout();
        assertEquals("tap belongs to row C, not newly selected B", 0, clicks);
    }
    @Test public void delayedTapDoesNotConfirmReplacementContent() {
        tap(); host.removeView(list);
        android.widget.Button button = new android.widget.Button(activity);
        button.setOnClickListener(v -> clicks++);
        host.addView(button, new FrameLayout.LayoutParams(200, 100)); button.requestFocus();
        layout(); advance(350); layout();
        assertEquals(0, clicks);
    }
    @Test public void emptyContentStillAcceptsDoubleTapBack() {
        host.removeAllViews(); layout();
        java.util.List<Integer> codes = new java.util.ArrayList<>(); delivery = codes::add;
        tap(); advance(60); tap(); advance(350);
        assertEquals(java.util.Arrays.asList(KeyEvent.KEYCODE_BACK), codes);
    }
    @Test public void regainedWindowRestoresSelectionWithoutAnotherGesture() {
        input.onWindowFocusChanged(false); loseSelection();
        input.onWindowFocusChanged(true); layout(); advance(30); layout();
        assertEquals(2, list.getSelectedItemPosition()); assertEquals(0, clicks);
    }
    @Test public void reorderedStableIdIsRecoveredAtNewPosition() throws Exception {
        java.util.List<String> data = new java.util.ArrayList<>(java.util.Arrays.asList("A", "B", "C", "D"));
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(activity, android.R.layout.simple_list_item_1, data) {
            @Override public boolean hasStableIds() { return true; }
            @Override public long getItemId(int position) { return getItem(position).charAt(0); }
        };
        list.setAdapter(adapter); list.setSelection(2); layout();
        loseSelection(); java.util.Collections.swap(data, 1, 2);
        key(KeyEvent.KEYCODE_DPAD_CENTER);
        assertEquals("C moved from 2 to 1", 1, clicked);
    }
    private void multi(int action, long down, int[] ids, float[] xs, float[] ys, int flags) {
        MotionEvent.PointerProperties[] props = new MotionEvent.PointerProperties[ids.length];
        MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[ids.length];
        for (int i = 0; i < ids.length; i++) {
            props[i] = new MotionEvent.PointerProperties(); props[i].id = ids[i]; props[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
            coords[i] = new MotionEvent.PointerCoords(); coords[i].x = xs[i]; coords[i].y = ys[i]; coords[i].pressure = 1; coords[i].size = 1;
        }
        MotionEvent e = MotionEvent.obtain(down, android.os.SystemClock.uptimeMillis(), action, ids.length, props, coords, 0, 0, 1, 1, 42, 0, 0x5002, flags);
        org.robolectric.Shadows.shadowOf(e).setDevice(org.robolectric.shadows.ShadowInputDevice.makeInputDeviceNamed("cyttsp5_mt"));
        try { assertTrue(input.motion(e)); } finally { e.recycle(); }
        advance(10);
    }
    private void twoFinger(boolean firstUp, boolean moveRemaining, int flags) {
        long down = android.os.SystemClock.uptimeMillis();
        multi(0, down, new int[]{4}, new float[]{100}, new float[]{100}, 0);
        multi(5 | (1 << 8), down, new int[]{4, 9}, new float[]{100, 150}, new float[]{100, 150}, 0);
        multi(6 | ((firstUp ? 0 : 1) << 8), down, new int[]{4, 9}, new float[]{100, 150}, new float[]{100, 150}, flags);
        int id = firstUp ? 9 : 4; float x = firstUp ? 150 : 100;
        if (moveRemaining) multi(2, down, new int[]{id}, new float[]{x + 60}, new float[]{100}, 0);
        multi(1, down, new int[]{id}, new float[]{x}, new float[]{firstUp ? 150 : 100}, 0);
        multi(1, down, new int[]{id}, new float[]{x}, new float[]{firstUp ? 150 : 100}, 0);
    }
    @Test public void twoFingerTapCancelsOldTapAndSendsMenuOnceForEitherLiftOrder() {
        java.util.List<Integer> codes = new java.util.ArrayList<>(); delivery = codes::add;
        tap(); twoFinger(true, false, 0); advance(350);
        twoFinger(false, false, 0); advance(350);
        assertEquals(java.util.Arrays.asList(KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_MENU), codes);
        assertEquals(0, clicks);
    }
    @Test public void remainingPointerMoveOrCanceledLiftMustNotBecomeMenu() {
        java.util.List<Integer> codes = new java.util.ArrayList<>(); delivery = codes::add;
        twoFinger(true, true, 0); twoFinger(false, false, 0x20); advance(350);
        assertTrue(codes.isEmpty());
    }
    @Test public void lostSelectionAfterDirectionRecoversWithoutReplayingIt() throws Exception {
        final int[] delivered = {0};
        delivery = code -> { delivered[0]++; list.onTouchModeChanged(true); };
        key(KeyEvent.KEYCODE_DPAD_DOWN); advance(450); layout();
        assertEquals(1, delivered[0]); assertEquals(2, list.getSelectedItemPosition()); assertEquals(0, clicks);
    }
    @Test public void handledDirectionWithoutMovementAndBoundaryDoNotResetOrRepeat() throws Exception {
        final int[] delivered = {0}; delivery = code -> delivered[0]++;
        key(KeyEvent.KEYCODE_DPAD_DOWN); advance(450); layout();
        assertEquals(2, list.getSelectedItemPosition()); assertEquals(1, delivered[0]);
        list.setSelection(3); layout(); key(KeyEvent.KEYCODE_DPAD_DOWN); advance(450); layout();
        assertEquals(3, list.getSelectedItemPosition()); assertEquals(2, delivered[0]);
    }
    @Test public void emptyListCanAcquireLaterDataWithoutAnAutomaticConfirm() {
        list.setAdapter(new ArrayAdapter<String>(activity, android.R.layout.simple_list_item_1));
        layout(); input.onGlobalLayout(); advance(450); layout();
        list.setAdapter(new ArrayAdapter<>(activity, android.R.layout.simple_list_item_1, new String[]{"new A"}));
        layout(); input.onGlobalLayout(); advance(450); layout();
        assertEquals(0, list.getSelectedItemPosition()); assertEquals(0, clicks);
    }
    @Test public void recycledFocusedCardCancelsDelayedConfirmation() {
        host.removeAllViews(); android.widget.Button card = new android.widget.Button(activity);
        host.addView(card, new FrameLayout.LayoutParams(640, 480)); card.setOnClickListener(v -> clicks++);
        card.requestFocus(); layout(); com.xx.blbl.rayneo.ViewIdentity.bound(card);
        tap(); com.xx.blbl.rayneo.ViewIdentity.bound(card); advance(350);
        assertEquals(0, clicks);
    }
    @Test public void twoFingerGestureCannotOpenMenuAfterContentReplacement() {
        java.util.List<Integer> codes = new java.util.ArrayList<>(); delivery = codes::add;
        long down = android.os.SystemClock.uptimeMillis();
        multi(0, down, new int[]{4}, new float[]{100}, new float[]{100}, 0);
        multi(261, down, new int[]{4, 9}, new float[]{100, 150}, new float[]{100, 150}, 0);
        host.removeView(list); android.widget.Button other = new android.widget.Button(activity);
        host.addView(other); other.requestFocus(); layout();
        multi(262, down, new int[]{4, 9}, new float[]{100, 150}, new float[]{100, 150}, 0);
        multi(1, down, new int[]{4}, new float[]{100}, new float[]{100}, 0); advance(350);
        assertTrue(codes.isEmpty()); assertEquals(0, clicks);
    }
    @Test public void twoFingerScrollReturnToOriginThirdPointerAndTimeoutDoNotOpenMenu() {
        java.util.List<Integer> codes = new java.util.ArrayList<>(); delivery = codes::add;
        for (int invalid = 0; invalid < 4; invalid++) {
            long down = android.os.SystemClock.uptimeMillis();
            multi(0, down, new int[]{4}, new float[]{100}, new float[]{100}, 0);
            multi(261, down, new int[]{4, 9}, new float[]{100, 150}, new float[]{100, 150}, 0);
            if (invalid == 0) {
                multi(2, down, new int[]{4, 9}, new float[]{100, 150}, new float[]{160, 210}, 0);
                multi(2, down, new int[]{4, 9}, new float[]{100, 150}, new float[]{100, 150}, 0);
            } else if (invalid == 1) multi(517, down, new int[]{4, 9, 12}, new float[]{100, 150, 200}, new float[]{100, 150, 200}, 0);
            else if (invalid == 2) advance(501);
            else multi(3, down, new int[]{4, 9}, new float[]{100, 150}, new float[]{100, 150}, 0);
            multi(262, down, new int[]{4, 9}, new float[]{100, 150}, new float[]{100, 150}, 0);
            multi(1, down, new int[]{4}, new float[]{100}, new float[]{100}, 0); advance(350);
        }
        assertTrue(codes.isEmpty()); assertEquals(0, clicks);
    }
    @Test public void leftTouchpadAndBluetoothMouseRemainOutsideTempleRecognizer() {
        for (String name : new String[]{"cyttsp6_mt", "CapSense buttons", "Bluetooth Mouse"}) {
            MotionEvent e = MotionEvent.obtain(0, 1, MotionEvent.ACTION_DOWN, 100, 100, 0);
            org.robolectric.Shadows.shadowOf(e).setDevice(org.robolectric.shadows.ShadowInputDevice.makeInputDeviceNamed(name));
            try { assertFalse(input.motion(e)); } finally { e.recycle(); }
        }
    }
    @Test public void tapsOnDifferentContentNeverCombineIntoBack() {
        java.util.List<Integer> codes = new java.util.ArrayList<>(); delivery = codes::add;
        tap(); host.removeView(list); android.widget.Button next = new android.widget.Button(activity);
        host.addView(next, new FrameLayout.LayoutParams(640, 480)); next.requestFocus(); layout();
        tap(); advance(350);
        assertFalse(codes.contains(KeyEvent.KEYCODE_BACK));
        assertEquals(java.util.Arrays.asList(KeyEvent.KEYCODE_DPAD_CENTER), codes);
    }
    @Test public void directionStartedOnRemovedContentDoesNotMoveReplacement() {
        java.util.List<Integer> codes = new java.util.ArrayList<>(); delivery = codes::add;
        long down = android.os.SystemClock.uptimeMillis();
        multi(0, down, new int[]{4}, new float[]{100}, new float[]{100}, 0);
        host.removeView(list); android.widget.Button next = new android.widget.Button(activity);
        host.addView(next, new FrameLayout.LayoutParams(640, 480)); next.requestFocus(); layout();
        multi(2, down, new int[]{4}, new float[]{100}, new float[]{300}, 0);
        multi(1, down, new int[]{4}, new float[]{100}, new float[]{300}, 0); advance(350);
        assertTrue(codes.isEmpty());
    }
    @Test public void newHoverSessionWorksAfterCancellationInBothModes() {
        java.util.List<Integer> codes = new java.util.ArrayList<>(); delivery = codes::add;
        for (boolean tv : new boolean[]{true, false}) {
            activity.getSharedPreferences("rayneo_adaptation", 0).edit().putBoolean("television", tv).commit();
            input.cancel();
            long time = android.os.SystemClock.uptimeMillis();
            multi(9, time, new int[]{4}, new float[]{100}, new float[]{100}, 0);
            multi(7, time, new int[]{4}, new float[]{180}, new float[]{100}, 0);
            multi(10, time, new int[]{4}, new float[]{180}, new float[]{100}, 0);
            if (tv) assertEquals(java.util.Arrays.asList(KeyEvent.KEYCODE_DPAD_RIGHT), codes);
            else {
                float x = org.robolectric.util.ReflectionHelpers.getField(input, "x");
                assertTrue(x > 320); assertEquals(1, codes.size());
            }
        }
    }
}
