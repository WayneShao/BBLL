package com.xx.blbl.focus.tests;

import android.app.Activity;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import com.xx.blbl.rayneo.DirectKeys;
import com.xx.blbl.rayneo.WindowInput;
import java.time.Duration;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;

/** A stable content item and a transient touch-mode focus are not the same navigation target. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE, sdk=28, instrumentedPackages={"com.xx.blbl.rayneo"}, shadows=TempleFocusContinuityTest.LocalKeys.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class TempleFocusContinuityTest {
    Activity activity;
    FrameLayout host;
    Button tab, video;
    WindowInput input;
    int refreshes, opens, backs;
    static java.util.function.IntConsumer delivery;

    @Implements(value=DirectKeys.class, isInAndroidSdk=false)
    public static class LocalKeys {
        @Implementation public void send(int code) { delivery.accept(code); }
    }

    @Before public void setup() {
        activity = Robolectric.buildActivity(Activity.class).setup().visible().get();
        activity.getSharedPreferences("rayneo_adaptation", 0).edit().putBoolean("television", true).commit();
        host = new FrameLayout(activity) { @Override public boolean hasWindowFocus() { return true; } };
        tab = new Button(activity); tab.setText("Selected tab"); tab.setFocusableInTouchMode(true);
        video = new Button(activity); video.setText("Video card"); video.setFocusableInTouchMode(false);
        FrameLayout.LayoutParams left = new FrameLayout.LayoutParams(160, 100);
        FrameLayout.LayoutParams right = new FrameLayout.LayoutParams(200, 100); right.leftMargin = 200;
        host.addView(tab, left); host.addView(video, right); activity.setContentView(host);
        tab.setOnClickListener(v -> refreshes++); video.setOnClickListener(v -> opens++);
        input = new WindowInput(host, new WindowInput.Target() {
            public boolean touch(MotionEvent e) { return host.dispatchTouchEvent(e); }
            public boolean generic(MotionEvent e) { return host.dispatchGenericMotionEvent(e); }
            public boolean key(KeyEvent e) { return host.dispatchKeyEvent(e); }
            public void back() { backs++; }
            public void cursor(float x, float y, boolean visible) { }
            public int width() { return 640; }
            public int height() { return 480; }
        });
        delivery = code -> {
            if (code == KeyEvent.KEYCODE_BACK) { backs++; return; }
            host.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code));
            host.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, code));
        };
        video.requestFocusFromTouch(); layout(); ShadowLooper.idleMainLooper(); layout();
        assertSame(video, host.findFocus()); assertFalse(host.isInTouchMode());
    }

    private void layout() {
        host.measure(View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(480, View.MeasureSpec.EXACTLY));
        host.layout(0, 0, 640, 480); host.getViewTreeObserver().dispatchOnPreDraw();
    }
    private void touchModeTemporarilyFocusesTab() {
        Object root = ReflectionHelpers.callInstanceMethod(host, "getViewRootImpl");
        // Run the framework's local transition synchronously, without fabricating a window switch.
        ReflectionHelpers.callInstanceMethod(root, "ensureTouchModeLocally", ReflectionHelpers.ClassParameter.from(boolean.class, true));
        tab.requestFocus();
        assertTrue("framework touch mode", host.isInTouchMode());
        assertSame("transient touch-mode focus", tab, host.findFocus());
    }
    private void advance(long ms) { Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms)); }
    private void event(int action, long down) {
        eventAt(action, down, 100);
    }
    private void eventAt(int action, long down, float x) {
        MotionEvent e = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x, 100, 1, 1, 0, 1, 1, 42, 0);
        e.setSource(0x5002);
        Shadows.shadowOf(e).setDevice(ShadowInputDevice.makeInputDeviceNamed("cyttsp5_mt"));
        try { assertTrue(input.motion(e)); } finally { e.recycle(); }
    }
    private void tap() {
        long down = SystemClock.uptimeMillis(); event(MotionEvent.ACTION_DOWN, down);
        advance(20); event(MotionEvent.ACTION_UP, down);
    }

    @Test public void confirmRestoresRememberedVideoInsteadOfRefreshingTransientTab() {
        touchModeTemporarilyFocusesTab(); tap(); advance(350); layout();
        assertEquals("must not confirm transient tab", 0, refreshes);
        assertEquals("confirm belongs to remembered video", 1, opens);
    }
    @Test public void touchModeBetweenTapsMustNotBreakDoubleTapBack() {
        tap(); advance(40); touchModeTemporarilyFocusesTab(); tap(); advance(350); layout();
        assertEquals("two contacts in same content/window must produce one BACK", 1, backs);
        assertEquals(0, refreshes); assertEquals(0, opens);
    }
    @Test public void temporaryTouchFocusDuringSingleTapDelayStillConfirmsVideo() {
        tap(); advance(40); touchModeTemporarilyFocusesTab(); advance(350); layout();
        assertEquals(1, opens); assertEquals(0, refreshes); assertEquals(0, backs);
    }
    @Test public void swipeThenFirstTapConfirmsNewSelectionWithoutDeadTap() {
        delivery = code -> {
            if (code == KeyEvent.KEYCODE_DPAD_LEFT) { tab.requestFocusFromTouch(); return; }
            host.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code));
            host.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, code));
        };
        long down = SystemClock.uptimeMillis();
        eventAt(MotionEvent.ACTION_DOWN, down, 100); advance(20);
        eventAt(MotionEvent.ACTION_MOVE, down, 20); advance(20);
        eventAt(MotionEvent.ACTION_UP, down, 20); advance(20); layout();
        assertSame(tab, host.findFocus());
        tap(); advance(350); layout();
        assertEquals("first tap after movement must be delivered", 1, refreshes);
        assertEquals(0, opens);
    }
    @After public void cleanup() {
        if (input != null) input.destroy(); if (activity != null) activity.finish(); delivery = null;
    }
}
