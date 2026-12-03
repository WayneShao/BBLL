package com.xx.blbl.rayneo;

import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Point;
import android.os.SystemClock;
import android.view.Display;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import com.xx.blbl.R;
import com.xx.blbl.platform.Presentation;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowBuild;
import org.robolectric.shadows.ShadowDisplay;
import org.robolectric.shadows.ShadowLooper;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * A real RayNeo dialog must accept the same touch from either eye.
 *
 * <p>The cases run the production chain for the {@code rayneo} flavour:
 * {@link Presentation#show(Dialog)} → {@link RayNeoRuntime#show(Dialog)} →
 * {@link RayNeoRuntime#installDialog(Dialog)}. {@code installDialog} wraps the
 * dialog decor in a real {@link StereoLayout} and replaces the window
 * {@code Window.Callback} with the runtime proxy; {@link StereoLayout} paints
 * the content into both eye halves and, on {@code ACTION_DOWN}, maps a touch in
 * the right half back to the same local coordinate before normal dispatch.</p>
 *
 * <p>The dialog is a real {@link Dialog} with the real {@code dialog_action}
 * layout and its real clickable rows; touches are dispatched through the real
 * decor view so the callback proxy, {@code StereoLayout.dispatchTouchEvent} and
 * the ordinary Android {@code ViewGroup} touch path all run. The simulated
 * device is an X3 Pro display (1280×480, {@code ARGF20}/{@code MercuryLiteXR}),
 * which is exactly what {@link RayNeoRuntime#enabled(Context)} checks.</p>
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class, qualifiers = "w1280dp-h480dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class StereoDialogInteractionTest {

    private static final int WIDTH = 1280;
    private static final int HEIGHT = 480;
    private static final int EYE = WIDTH / 2;

    @Before
    public void x3ProIdentity() {
        ShadowBuild.setModel("ARGF20");
        ShadowBuild.setDevice("MercuryLiteXR");
    }

    /**
     * A touch at the button's centre in the left half and the identical local
     * point in the right half must both reach the same real button, once each.
     */
    @Test
    public void leftAndRightEyeReachTheSameRealButtonExactlyOnce() {
        try (ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = controller.get();
            simulateX3ProDisplay(activity);
            assertTrue("the simulated X3 Pro must enable the RayNeo window path",
                    RayNeoRuntime.enabled(activity));

            Recorder recorder = new Recorder();
            Dialog dialog = dialogWithRealActions(activity, recorder);

            Presentation.show(dialog);

            Window window = dialog.getWindow();
            assertNotNull("the dialog must own a window", window);
            assertTrue("installDialog must replace the window callback with its proxy",
                    Proxy.isProxyClass(window.getCallback().getClass()));

            FrameLayout decor = (FrameLayout) window.getDecorView();
            // Let the window attach (and run any first traversal) before the
            // test lays the decor out at the real X3 Pro size.
            ShadowLooper.idleMainLooper();

            StereoLayout stereo = onlyStereoChild(decor);
            layout(decor);
            assertEquals(WIDTH, stereo.getWidth());
            assertEquals(EYE, stereo.eyeWidth());

            View content = stereo.getChildAt(1);
            assertTrue("the dialog content must fit inside a single eye",
                    content.getWidth() > 0 && content.getWidth() <= EYE);
            assertEquals("the dialog content must be centred in the left eye",
                    (EYE - content.getWidth()) / 2, content.getLeft());
            assertEquals("the dialog content must start at the top of the eye", 0, content.getTop());

            View button = dialog.findViewById(R.id.button_like);
            assertNotNull("the real dialog button is missing", button);
            assertTrue("the button must be a descendant of the stereo container", isInside(stereo, button));
            assertEquals(View.VISIBLE, button.getVisibility());
            assertTrue("the real button must be clickable", button.isClickable());
            assertTrue("the button must have been laid out", button.getWidth() > 0 && button.getHeight() > 0);

            Point local = centerInside(stereo, button);
            assertTrue("the button must sit inside the left eye", local.x >= 0 && local.x < EYE);
            assertTrue("the button must sit inside the display height", local.y >= 0 && local.y < HEIGHT);

            tap(decor, local.x, local.y);
            assertEquals("the left eye must hit the button exactly once", 1, recorder.clicks());
            assertSame("the left eye must hit the real button", button, recorder.lastView());

            tap(decor, local.x + EYE, local.y);
            assertEquals("the right eye must hit the button exactly once", 2, recorder.clicks());
            assertSame("the right eye must hit the same real button", button, recorder.lastView());
            assertEquals("both eyes must reach one and the same view instance",
                    1, recorder.distinctViews().size());
            assertEquals("exactly one click per eye, no double-trigger",
                    2, recorder.count(button));
        }
    }

    /**
     * The right eye is offset by one eye width, not mirrored onto whatever the
     * first child is: the right-eye point of a different button must reach that
     * button and leave the first one alone.
     */
    @Test
    public void eachEyeMapsToItsOwnHalfInsteadOfTheFirstButton() {
        try (ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = controller.get();
            simulateX3ProDisplay(activity);
            assertTrue(RayNeoRuntime.enabled(activity));

            Recorder recorder = new Recorder();
            Dialog dialog = dialogWithRealActions(activity, recorder);
            Presentation.show(dialog);

            FrameLayout decor = (FrameLayout) dialog.getWindow().getDecorView();
            ShadowLooper.idleMainLooper();
            StereoLayout stereo = onlyStereoChild(decor);
            layout(decor);

            View like = dialog.findViewById(R.id.button_like);
            View coin = dialog.findViewById(R.id.button_coin);
            Point likePoint = centerInside(stereo, like);
            Point coinPoint = centerInside(stereo, coin);
            assertNotEquals("the two real buttons must be distinct targets", likePoint.x, coinPoint.x);

            tap(decor, likePoint.x, likePoint.y);
            assertEquals(1, recorder.count(like));
            assertEquals(0, recorder.count(coin));

            tap(decor, coinPoint.x + EYE, coinPoint.y);
            assertEquals("the right eye must reach the button at the mirrored local point",
                    1, recorder.count(coin));
            assertEquals("the left-eye click must not be replayed", 1, recorder.count(like));
            assertEquals(2, recorder.clicks());
        }
    }

    /**
     * The same dialog must actually be painted into both eye halves. A real
     * {@link Bitmap}/{@link Canvas} records what the attached decor draws; the
     * two halves must be non-empty and pixel-identical, because
     * {@code StereoLayout.dispatchDraw} re-draws one copy at x=0 and the other
     * translated by exactly one eye width.
     */
    @Test
    public void paintsTheRealDialogIntoBothEyesIdentically() {
        try (ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = controller.get();
            simulateX3ProDisplay(activity);
            assertTrue(RayNeoRuntime.enabled(activity));

            Dialog dialog = dialogWithRealActions(activity, new Recorder());
            Presentation.show(dialog);

            FrameLayout decor = (FrameLayout) dialog.getWindow().getDecorView();
            ShadowLooper.idleMainLooper();
            StereoLayout stereo = onlyStereoChild(decor);
            layout(decor);
            assertTrue("the dialog must have real content to paint",
                    stereo.getChildAt(1).getWidth() > 0 && stereo.getChildAt(1).getHeight() > 0);

            Bitmap frame = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
            Bitmap left = null;
            Bitmap right = null;
            try {
                Canvas canvas = new Canvas(frame);
                canvas.drawColor(Color.TRANSPARENT);
                decor.draw(canvas);

                left = Bitmap.createBitmap(frame, 0, 0, EYE, HEIGHT);
                right = Bitmap.createBitmap(frame, EYE, 0, EYE, HEIGHT);

                assertTrue("the left eye must contain painted dialog content", inked(left) > 0);
                assertTrue("the right eye must contain painted dialog content", inked(right) > 0);
                assertTrue("both eye halves must receive the same pixels", left.sameAs(right));
            } finally {
                if (left != null) left.recycle();
                if (right != null) right.recycle();
                frame.recycle();
            }
        }
    }

    /** Counts sampled pixels that are not fully transparent. */
    private static int inked(Bitmap bitmap) {
        int count = 0;
        for (int y = 0; y < bitmap.getHeight(); y += 2) {
            for (int x = 0; x < bitmap.getWidth(); x += 2) {
                if (Color.alpha(bitmap.getPixel(x, y)) != 0) count++;
            }
        }
        return count;
    }

    private static void simulateX3ProDisplay(Activity activity) {
        Display display = ((WindowManager) activity.getSystemService(Context.WINDOW_SERVICE))
                .getDefaultDisplay();
        Point size = new Point();
        display.getSize(size);
        if (size.x != WIDTH || size.y != HEIGHT) {
            ShadowDisplay shadow = Shadows.shadowOf(display);
            shadow.setWidth(WIDTH);
            shadow.setHeight(HEIGHT);
            shadow.setRealWidth(WIDTH);
            shadow.setRealHeight(HEIGHT);
        }
    }

    private static Dialog dialogWithRealActions(Activity activity, Recorder recorder) {
        Dialog dialog = new Dialog(activity, androidx.appcompat.R.style.Theme_AppCompat_Dialog);
        dialog.setContentView(R.layout.dialog_action);
        int[] ids = {R.id.button_like, R.id.button_coin, R.id.button_collection, R.id.button_triple};
        for (int id : ids) {
            View button = dialog.findViewById(id);
            assertNotNull("dialog_action is missing view " + id, button);
            button.setOnClickListener(recorder);
        }
        return dialog;
    }

    private static void layout(FrameLayout decor) {
        decor.measure(View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, WIDTH, HEIGHT);
        assertEquals(WIDTH, decor.getWidth());
        assertEquals(HEIGHT, decor.getHeight());
    }

    private static StereoLayout onlyStereoChild(FrameLayout decor) {
        StereoLayout found = null;
        for (int i = 0; i < decor.getChildCount(); i++) {
            View child = decor.getChildAt(i);
            if (child instanceof StereoLayout) {
                assertNull("installDialog must add exactly one stereo container", found);
                found = (StereoLayout) child;
            } else {
                fail("unexpected decor child after installDialog: " + child.getClass().getName());
            }
        }
        assertNotNull("installDialog must wrap the dialog in a StereoLayout", found);
        assertEquals("the stereo container must hold the anchor and the wrapped dialog",
                2, found.getChildCount());
        View wrapped = found.getChildAt(1);
        assertTrue("the wrapped dialog must be a view group", wrapped instanceof ViewGroup);
        assertTrue("the wrapped dialog must still hold the dialog content",
                ((ViewGroup) wrapped).getChildCount() > 0);
        return found;
    }

    private static Point centerInside(View ancestor, View view) {
        int x = view.getWidth() / 2;
        int y = view.getHeight() / 2;
        View current = view;
        while (current != ancestor) {
            assertNotNull("view is not inside the expected ancestor", current.getParent());
            x += current.getLeft();
            y += current.getTop();
            current = (View) current.getParent();
        }
        return new Point(x, y);
    }

    private static boolean isInside(View ancestor, View view) {
        View current = view;
        while (current != null) {
            if (current == ancestor) return true;
            current = current.getParent() instanceof View ? (View) current.getParent() : null;
        }
        return false;
    }

    private static void tap(View decor, int x, int y) {
        dispatch(decor, MotionEvent.ACTION_DOWN, x, y);
        dispatch(decor, MotionEvent.ACTION_UP, x, y);
        // View.onTouchEvent posts the click to the attached window handler.
        ShadowLooper.idleMainLooper();
    }

    private static void dispatch(View decor, int action, int x, int y) {
        long now = SystemClock.uptimeMillis();
        MotionEvent event = MotionEvent.obtain(now, now, action, x, y, 0);
        event.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        try {
            decor.dispatchTouchEvent(event);
        } finally {
            event.recycle();
        }
    }

    private static final class Recorder implements View.OnClickListener {
        private final List<View> clicks = new ArrayList<>();
        private final Set<View> distinct = new LinkedHashSet<>();

        @Override public void onClick(View view) {
            clicks.add(view);
            distinct.add(view);
        }

        int clicks() { return clicks.size(); }

        int count(View view) {
            int count = 0;
            for (View click : clicks) if (click == view) count++;
            return count;
        }

        View lastView() { return clicks.isEmpty() ? null : clicks.get(clicks.size() - 1); }

        Set<View> distinctViews() { return distinct; }
    }
}
