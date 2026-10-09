package com.xx.blbl.focus.tests;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.Toast;
import com.xx.blbl.rayneo.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE, sdk=28, qualifiers="w1280dp-h480dp-land-mdpi",
        instrumentedPackages={"com.xx.blbl.rayneo"}, shadows=ModePersistenceTest.RayNeoDevice.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class WindowMessagesTest {
    Activity activity;
    Host root;
    WindowInput input;
    ViewGroup messageHost;
    static class Host extends FrameLayout {
        Host(Context c) { super(c); }
        @Override public boolean hasWindowFocus() { return true; }
    }
    @Before public void setup() {
        activity = Robolectric.buildActivity(Activity.class).setup().visible().get();
        root = new Host(activity); activity.setContentView(root);
        messageHost = root;
        input = new WindowInput(root, new WindowInput.Target() {
            public boolean touch(MotionEvent e) { return false; }
            public boolean generic(MotionEvent e) { return false; }
            public boolean key(KeyEvent e) { return false; }
            public void back() { }
            public void cursor(float x, float y, boolean visible) { }
            public int width() { return 640; }
            public int height() { return 480; }
            public ViewGroup messageRoot() { return messageHost; }
        });
        input.onWindowFocusChanged(true);
        ShadowLooper.idleMainLooper();
    }
    private void advance(long ms) { Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(ms)); }
    @After public void cleanup() { input.destroy(); activity.finish(); ShadowLooper.idleMainLooper(); }
    @Test public void applicationContextFromWorkerDisplaysInActiveWindowAndExpires() throws Exception {
        Thread worker = new Thread(() -> WindowMessages.show(activity.getApplicationContext(), "message", Toast.LENGTH_SHORT));
        worker.start(); worker.join();
        assertEquals(0, root.getChildCount()); ShadowLooper.idleMainLooper();
        assertEquals(1, root.getChildCount()); advance(2001); assertEquals(0, root.getChildCount());
    }
    @Test public void oldExpiryDoesNotRemoveReplacementMessage() {
        WindowMessages.show(activity, "first", 0); ShadowLooper.idleMainLooper(); advance(1000);
        WindowMessages.show(activity, "second", 1); ShadowLooper.idleMainLooper();
        View second = root.getChildAt(0); advance(1100);
        assertEquals(1, root.getChildCount()); assertSame(second, root.getChildAt(0));
        advance(2500); assertEquals(0, root.getChildCount());
    }
    @Test public void closingWindowRemovesItsMessage() {
        WindowMessages.show(activity, "message", 1); ShadowLooper.idleMainLooper();
        assertEquals(1, root.getChildCount()); input.onWindowFocusChanged(false);
        assertEquals(0, root.getChildCount());
    }
    @Test public void ordinaryGestureCancellationDoesNotRemoveMessageEarly() {
        WindowMessages.show(activity, "message", 0); ShadowLooper.idleMainLooper();
        input.cancel(); assertEquals(1, root.getChildCount());
        advance(2001); assertEquals(0, root.getChildCount());
    }
    @Test public void sdkFactoryRetainsResourceAndShowFlow() {
        Toast toast = WindowMessages.makeText(activity.getApplicationContext(), android.R.string.ok, 0);
        assertEquals(0, root.getChildCount()); toast.show(); ShadowLooper.idleMainLooper();
        assertEquals(1, root.getChildCount());
        android.widget.TextView text = (android.widget.TextView) ((ViewGroup) root.getChildAt(0)).getChildAt(0);
        assertEquals(activity.getText(android.R.string.ok).toString(), text.getText().toString());
    }
    @Test public void sdkCancelBeforeShowAndOldCancelDoNotAffectNewMessage() {
        Toast old = WindowMessages.makeText(activity, android.R.string.ok, 0);
        old.show(); old.cancel(); ShadowLooper.idleMainLooper(); assertEquals(0, root.getChildCount());
        old.show(); ShadowLooper.idleMainLooper();
        Toast newer = WindowMessages.makeText(activity, android.R.string.cancel, 1);
        newer.show(); ShadowLooper.idleMainLooper(); View content = root.getChildAt(0);
        old.cancel(); ShadowLooper.idleMainLooper(); assertSame(content, root.getChildAt(0));
        newer.cancel(); ShadowLooper.idleMainLooper(); assertEquals(0, root.getChildCount());
    }
    @Test public void sdkCancelAlsoCancelsFallbackSystemToast() {
        input.pause(true);
        Toast toast = WindowMessages.makeText(activity.getApplicationContext(), android.R.string.ok, 0);
        toast.show(); ShadowLooper.idleMainLooper(); Toast fallback = ShadowToast.getLatestToast();
        assertNotSame(toast, fallback); toast.cancel(); ShadowLooper.idleMainLooper();
        assertTrue(Shadows.shadowOf(fallback).isCancelled());
    }
    @Test public void stereoMessagePreservesShortPanelSizeAndOutsideClick() {
        StereoLayout stereo = new StereoLayout(activity);
        View shortContent = new View(activity) {
            @Override protected void onMeasure(int width, int height) { setMeasuredDimension(MeasureSpec.getSize(width), 40); }
        };
        stereo.addView(shortContent); stereo.setPanelWidth(300); root.addView(stereo); messageHost = stereo;
        final int[] outside = {0}; stereo.setOutside(e -> { outside[0]++; return true; });
        WindowMessages.show(activity, "A long message on a short dialog", 0); ShadowLooper.idleMainLooper();
        stereo.measure(View.MeasureSpec.makeMeasureSpec(1280, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(480, View.MeasureSpec.AT_MOST));
        stereo.layout(0, 0, 1280, stereo.getMeasuredHeight());
        assertEquals(40, stereo.getMeasuredHeight()); assertEquals(40, shortContent.getHeight());
        assertEquals(640, stereo.eyeWidth()); assertEquals(3, stereo.getChildCount());
        View message = stereo.getChildAt(2);
        assertEquals(300, message.getMeasuredWidth()); assertEquals(40, message.getMeasuredHeight());
        android.widget.TextView label = (android.widget.TextView) ((ViewGroup) message).getChildAt(0);
        assertTrue(label.getHeight() > label.getPaddingTop() + label.getPaddingBottom());
        assertTrue("height=" + label.getHeight() + " padding=" + (label.getPaddingTop() + label.getPaddingBottom()) + " line=" + label.getLineHeight(),
                label.getHeight() - label.getPaddingTop() - label.getPaddingBottom() >= label.getLineHeight());
        MotionEvent e = MotionEvent.obtain(0, 1, MotionEvent.ACTION_DOWN, 10, 10, 0);
        try { assertTrue(stereo.dispatchTouchEvent(e)); } finally { e.recycle(); }
        assertEquals(1, outside[0]);
    }
    @Test public void dialogInstalledBeforeShowWrapsAfterContentArrivesAndOnlyOnce() {
        AlertDialog dialog = new AlertDialog.Builder(activity).setTitle("SDK").setMessage("Update")
                .setPositiveButton("OK", (d, which) -> { }).create();
        RayNeoRuntime.installDialog(dialog);
        dialog.show(); ShadowLooper.idleMainLooper();
        ViewGroup decor = (ViewGroup) dialog.getWindow().getDecorView();
        decor.getViewTreeObserver().dispatchOnGlobalLayout();
        assertEquals(1, countStereo(decor));
        RayNeoRuntime.installDialog(dialog); decor.getViewTreeObserver().dispatchOnGlobalLayout();
        assertEquals(1, countStereo(decor));
        assertNotNull(dialog.getButton(AlertDialog.BUTTON_POSITIVE));
        dialog.dismiss(); dialog.show(); ShadowLooper.idleMainLooper();
        decor.getViewTreeObserver().dispatchOnGlobalLayout(); assertEquals(1, countStereo(decor)); dialog.dismiss();
    }
    private int countStereo(View view) {
        int result = view instanceof StereoLayout ? 1 : 0;
        if (view instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++)
            result += countStereo(((ViewGroup) view).getChildAt(i));
        return result;
    }
}
