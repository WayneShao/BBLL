package com.xx.blbl.rayneo;

import android.app.Activity;
import android.app.Application;
import android.view.ContextThemeWrapper;
import android.view.Display;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.widget.FrameLayout;
import com.xx.blbl.ui.view.BbllViewPager;
import com.xx.blbl.ui.view.InAppToast;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowBuild;
import org.robolectric.shadows.ShadowDisplay;
import org.robolectric.shadows.ShadowLooper;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class, qualifiers = "w1280dp-h480dp")
public class RayNeoSkillComplianceTest {

    @Before
    public void setUpX3Pro() {
        ShadowBuild.setModel("ARGF20");
        ShadowBuild.setDevice("MercuryLiteXR");
    }

    private static void simulateX3ProDisplay(Activity activity) {
        WindowManager wm = (WindowManager) activity.getSystemService(Activity.WINDOW_SERVICE);
        Display display = wm.getDefaultDisplay();
        ShadowDisplay shadow = Shadows.shadowOf(display);
        shadow.setWidth(1280);
        shadow.setHeight(480);
        shadow.setRealWidth(1280);
        shadow.setRealHeight(480);
    }

    private static MotionEvent multiEvent(long downTime, long eventTime, int action, int flags,
                                          int[] ids, float[] xs, float[] ys) {
        MotionEvent.PointerProperties[] props = new MotionEvent.PointerProperties[ids.length];
        MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[ids.length];
        for (int i = 0; i < ids.length; i++) {
            props[i] = new MotionEvent.PointerProperties();
            props[i].id = ids[i];
            props[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
            coords[i] = new MotionEvent.PointerCoords();
            coords[i].x = xs[i];
            coords[i].y = ys[i];
            coords[i].pressure = 1.0f;
            coords[i].size = 1.0f;
        }
        return MotionEvent.obtain(downTime, eventTime, action, ids.length, props, coords,
                0, 0, 1.0f, 1.0f, 1, 0, InputDevice.SOURCE_TOUCHPAD, flags);
    }

    @Test
    public void twoFingerMenuHandlesBothLiftOrdersAndRejectsCancelMoveAndThirdFinger() {
        TwoFingerMenu menu = new TwoFingerMenu();
        // Order A: pointer 0 lifts first, pointer 1 lifts last
        assertFalse(menu.event(multiEvent(0, 0, MotionEvent.ACTION_DOWN, 0, new int[]{0}, new float[]{100}, new float[]{100})));
        assertFalse(menu.event(multiEvent(0, 20, MotionEvent.ACTION_POINTER_DOWN | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), 0,
                new int[]{0, 1}, new float[]{100, 140}, new float[]{100, 100})));
        assertFalse(menu.event(multiEvent(0, 80, MotionEvent.ACTION_POINTER_UP | (0 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), 0,
                new int[]{0, 1}, new float[]{101, 141}, new float[]{100, 100})));
        assertTrue(menu.event(multiEvent(0, 110, MotionEvent.ACTION_UP, 0, new int[]{1}, new float[]{141}, new float[]{100})));

        // Order B: pointer 1 lifts first, pointer 0 lifts last
        assertFalse(menu.event(multiEvent(200, 200, MotionEvent.ACTION_DOWN, 0, new int[]{0}, new float[]{100}, new float[]{100})));
        assertFalse(menu.event(multiEvent(200, 220, MotionEvent.ACTION_POINTER_DOWN | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), 0,
                new int[]{0, 1}, new float[]{100, 140}, new float[]{100, 100})));
        assertFalse(menu.event(multiEvent(200, 280, MotionEvent.ACTION_POINTER_UP | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), 0,
                new int[]{0, 1}, new float[]{100, 141}, new float[]{100, 100})));
        assertTrue(menu.event(multiEvent(200, 310, MotionEvent.ACTION_UP, 0, new int[]{0}, new float[]{100}, new float[]{100})));

        // FLAG_CANCELED (0x20) on pointer up rejects menu
        assertFalse(menu.event(multiEvent(400, 400, MotionEvent.ACTION_DOWN, 0, new int[]{0}, new float[]{100}, new float[]{100})));
        assertFalse(menu.event(multiEvent(400, 420, MotionEvent.ACTION_POINTER_DOWN | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), 0,
                new int[]{0, 1}, new float[]{100, 140}, new float[]{100, 100})));
        assertFalse(menu.event(multiEvent(400, 460, MotionEvent.ACTION_POINTER_UP | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), 0x20,
                new int[]{0, 1}, new float[]{100, 140}, new float[]{100, 100})));
        assertFalse(menu.event(multiEvent(400, 490, MotionEvent.ACTION_UP, 0, new int[]{0}, new float[]{100}, new float[]{100})));

        // Drag out (>8px) and return to start rejects menu
        assertFalse(menu.event(multiEvent(600, 600, MotionEvent.ACTION_DOWN, 0, new int[]{0}, new float[]{100}, new float[]{100})));
        assertFalse(menu.event(multiEvent(600, 620, MotionEvent.ACTION_POINTER_DOWN | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), 0,
                new int[]{0, 1}, new float[]{100, 140}, new float[]{100, 100})));
        assertFalse(menu.event(multiEvent(600, 650, MotionEvent.ACTION_MOVE, 0,
                new int[]{0, 1}, new float[]{100, 160}, new float[]{100, 100})));
        assertFalse(menu.event(multiEvent(600, 680, MotionEvent.ACTION_MOVE, 0,
                new int[]{0, 1}, new float[]{100, 140}, new float[]{100, 100})));
        assertFalse(menu.event(multiEvent(600, 700, MotionEvent.ACTION_POINTER_UP | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), 0,
                new int[]{0, 1}, new float[]{100, 140}, new float[]{100, 100})));
        assertFalse(menu.event(multiEvent(600, 720, MotionEvent.ACTION_UP, 0, new int[]{0}, new float[]{100}, new float[]{100})));

        // Third finger down rejects menu
        assertFalse(menu.event(multiEvent(800, 800, MotionEvent.ACTION_DOWN, 0, new int[]{0}, new float[]{100}, new float[]{100})));
        assertFalse(menu.event(multiEvent(800, 820, MotionEvent.ACTION_POINTER_DOWN | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), 0,
                new int[]{0, 1}, new float[]{100, 140}, new float[]{100, 100})));
        assertFalse(menu.event(multiEvent(800, 840, MotionEvent.ACTION_POINTER_DOWN | (2 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), 0,
                new int[]{0, 1, 2}, new float[]{100, 140, 180}, new float[]{100, 100, 100})));
        assertFalse(menu.event(multiEvent(800, 880, MotionEvent.ACTION_UP, 0, new int[]{0}, new float[]{100}, new float[]{100})));
    }

    @Test
    public void remainingFingerAfterTwoFingerReleaseDoesNotTriggerClickOrBack() {
        List<String> events = new ArrayList<>();
        CursorGesture gesture = new CursorGesture(new TapState.Scheduler() {
            @Override public void post(Runnable task, long delayMillis) { task.run(); }
            @Override public void remove(Runnable task) { }
        }, new CursorGesture.Actions() {
            @Override public void beginScroll() { }
            @Override public void scroll(float dy) { }
            @Override public void click() { events.add("click"); }
            @Override public void back() { events.add("back"); }
            @Override public void move(float dx, float dy) { }
        });

        gesture.event(MotionEvent.ACTION_DOWN, 1, 100f, 100f, 0L);
        gesture.event(MotionEvent.ACTION_POINTER_DOWN, 2, 120f, 100f, 20L);
        gesture.event(MotionEvent.ACTION_POINTER_UP, 2, 120f, 100f, 80L);
        gesture.event(MotionEvent.ACTION_UP, 1, 100f, 100f, 120L);
        assertTrue("two-finger release must never degrade into click/back", events.isEmpty());
    }

    @Test
    public void bbllViewPagerDefersHorizontalArrowsOnX3ProOnly() {
        try (ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = controller.get();
            simulateX3ProDisplay(activity);
            BbllViewPager pager = new BbllViewPager(activity);
            KeyEvent left = new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_LEFT);
            KeyEvent right = new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT);
            assertTrue(RayNeoRuntime.deferPagerArrow(pager, left));
            assertTrue(RayNeoRuntime.deferPagerArrow(pager, right));
            assertFalse(pager.executeKeyEvent(left));
            assertFalse(pager.executeKeyEvent(right));

            ShadowBuild.setModel("VIDAA_TV");
            ShadowBuild.setDevice("MT9669");
            assertFalse(RayNeoRuntime.deferPagerArrow(pager, left));
        }
    }

    @Test
    public void failureDialogDoesNotOverwriteSavedTelevisionMode() {
        try (ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = controller.get();
            simulateX3ProDisplay(activity);
            RayNeoSettings.television(activity, true);
            assertTrue(RayNeoSettings.television(activity));
            RayNeoSettings.failure(activity);
            assertTrue("DirectKeys failure must not silently switch persisted mode to mouse",
                    RayNeoSettings.television(activity));
        }
    }

    @Test
    public void mainStereoRendererAdoptsReplacedSourceRootOnce() throws Exception {
        try (ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = controller.get();
            simulateX3ProDisplay(activity);
            FrameLayout initial = new FrameLayout(activity);
            activity.setContentView(initial);
            MainStereoRenderer renderer = MainStereoRenderer.attach(activity);
            assertNotNull(renderer);

            FrameLayout replacement = new FrameLayout(activity);
            activity.setContentView(replacement);
            renderer.updateContent();

            Field f = MainStereoRenderer.class.getDeclaredField("sourceRoot");
            f.setAccessible(true);
            assertSame("adoptSourceRoot must store replacement root", replacement, f.get(renderer));
            renderer.destroy();
        }
    }

    @Test
    public void inAppToastUnwrapsContextThemeWrapperToActivity() {
        try (ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = controller.get();
            FrameLayout root = new FrameLayout(activity);
            activity.setContentView(root);
            ContextThemeWrapper wrapped = new ContextThemeWrapper(activity, androidx.appcompat.R.style.Theme_AppCompat_Dialog);
            InAppToast.show(wrapped, "hello from dialog", 0);
            ShadowLooper.idleMainLooper();
            assertEquals("toast overlay should attach to Activity root even from ContextThemeWrapper",
                    1, root.getChildCount());
        }
    }

    @Test
    public void installMainAttachesRendererImmediatelyAndPopulatesRightEyeSynchronously() throws Exception {
        try (ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = controller.get();
            simulateX3ProDisplay(activity);
            FrameLayout root = new FrameLayout(activity);
            activity.setContentView(root);
            FrameLayout content = activity.findViewById(android.R.id.content);
            content.measure(android.view.View.MeasureSpec.makeMeasureSpec(1280, android.view.View.MeasureSpec.EXACTLY),
                    android.view.View.MeasureSpec.makeMeasureSpec(480, android.view.View.MeasureSpec.EXACTLY));
            content.layout(0, 0, 1280, 480);

            RayNeoRuntime.installMain(activity);
            Object rendererObj = content.getTag(0x7e00bb03);
            assertTrue("installMain must attach MainStereoRenderer immediately before first draw",
                    rendererObj instanceof MainStereoRenderer);

            Field hasDisplayed = MainStereoRenderer.class.getDeclaredField("hasDisplayedFrame");
            hasDisplayed.setAccessible(true);
            assertTrue("right eye must be populated immediately on laid-out attach without waiting for post/vsync",
                    hasDisplayed.getBoolean(rendererObj));

            Field mirrorField = MainStereoRenderer.class.getDeclaredField("mirrorView");
            mirrorField.setAccessible(true);
            android.view.View mirrorView = (android.view.View) mirrorField.get(rendererObj);
            assertEquals("mirrorView must stay VISIBLE during capture (no visibility thrashing)",
                    android.view.View.VISIBLE, mirrorView.getVisibility());

            RayNeoRuntime.destroyMain(activity);
        }
    }

    @Test
    public void maskedDanmakuContainerRendersOnceAndSharesExactFrameAcrossBothEyes() {
        try (ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = controller.get();
            com.xx.blbl.ui.view.exoplayer.MaskedDanmakuContainer container =
                    new com.xx.blbl.ui.view.exoplayer.MaskedDanmakuContainer(activity);
            final int[] drawCalls = {0};
            android.view.View child = new android.view.View(activity) {
                @Override protected void onDraw(android.graphics.Canvas canvas) {
                    drawCalls[0]++;
                    canvas.drawColor(android.graphics.Color.RED);
                }
            };
            container.addView(child, new FrameLayout.LayoutParams(320, 120));
            container.measure(
                    android.view.View.MeasureSpec.makeMeasureSpec(320, android.view.View.MeasureSpec.EXACTLY),
                    android.view.View.MeasureSpec.makeMeasureSpec(120, android.view.View.MeasureSpec.EXACTLY));
            container.layout(0, 0, 320, 120);

            android.graphics.Bitmap captured = container.captureStereoFrame();
            assertNotNull("captureStereoFrame must render a bitmap for right eye", captured);
            assertFalse("captureStereoFrame must enable drawing so HWUI re-records dispatchDraw",
                    container.willNotDraw());
            assertEquals("right-eye capture draws danmaku child once", 1, drawCalls[0]);

            android.graphics.Bitmap leftTarget = android.graphics.Bitmap.createBitmap(
                    320, 120, android.graphics.Bitmap.Config.ARGB_8888);
            container.draw(new android.graphics.Canvas(leftTarget));
            assertEquals("left-eye draw must reuse captured frame without re-drawing child",
                    1, drawCalls[0]);
            assertTrue("left and right eyes must receive pixel-identical danmaku frame",
                    captured.sameAs(leftTarget));

            android.graphics.Bitmap captured2 = container.captureStereoFrame();
            assertNotNull(captured2);
            assertNotSame("consecutive captures must swap double-buffered bitmaps to avoid RenderThread races",
                    captured, captured2);
            container.draw(new android.graphics.Canvas(leftTarget));
            assertEquals("second stereo pair draws child once", 2, drawCalls[0]);

            // Subsequent draw without capture falls back to normal draw
            container.draw(new android.graphics.Canvas(leftTarget));
            assertEquals("subsequent draw without capture draws normally", 3, drawCalls[0]);

            container.clearStereoFrame();
            leftTarget.recycle();
        }
    }
}
