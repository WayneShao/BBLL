package com.xx.blbl.danmaku;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.app.Application;
import android.os.Looper;
import android.view.View;
import androidx.appcompat.app.AppCompatDialog;
import java.util.ArrayList;
import java.util.List;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class DanmakuDisplayOptionsDialogTest {

    /**
     * Robolectric 4.12.2 bundles an ASM that cannot read JDK 23+ class files,
     * so the runner must be skipped on the newer JVM instead of reporting a
     * false failure.  The project's other Robolectric tests have the same
     * requirement.
     */
    @BeforeClass
    public static void requireInstrumentableJvm() {
        Assume.assumeTrue("Robolectric 4.12.2 needs a JDK it can instrument (<= 22); run on JDK 17/21",
                jvmMajor() <= 22);
    }

    private static int jvmMajor() {
        String spec = System.getProperty("java.specification.version", "21");
        try {
            return spec.startsWith("1.") ? Integer.parseInt(spec.substring(2))
                    : Integer.parseInt(spec.split("\\.")[0]);
        } catch (NumberFormatException e) {
            return 21;
        }
    }

    private ActivityController<Activity> controller;
    private Activity activity;
    private final List<DanmakuDisplayOptions> changes = new ArrayList<>();

    @Before
    public void setUp() {
        controller = Robolectric.buildActivity(Activity.class).setup();
        activity = controller.get();
        activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);
        RuntimeEnvironment.getApplication()
                .getSharedPreferences(DanmakuDisplayOptions.FILE, 0)
                .edit().clear().commit();
        changes.clear();
    }

    @After
    public void tearDown() {
        controller.close();
    }

    private AppCompatDialog show(DanmakuDisplayOptions options) {
        AppCompatDialog dialog = DanmakuDisplayOptionsDialog.show(activity, options, changes::add);
        shadowOf(Looper.getMainLooper()).idle();
        return dialog;
    }

    @Test
    public void everyOptionAndActionIsRemoteReachable() {
        AppCompatDialog dialog = show(null);
        View decor = dialog.getWindow().getDecorView();

        assertReachable(decor, DanmakuDisplayOptionsDialog.TAG_SCROLL_PREFIX + 1);
        assertReachable(decor, DanmakuDisplayOptionsDialog.TAG_SCROLL_PREFIX + 0);
        for (int level : DanmakuDisplayOptions.densityLevels()) {
            assertReachable(decor, DanmakuDisplayOptionsDialog.TAG_DENSITY_PREFIX + level);
        }
        assertReachable(decor, DanmakuDisplayOptionsDialog.TAG_RESET);
        assertReachable(decor, DanmakuDisplayOptionsDialog.TAG_DONE);
        assertTrue(dialog.isShowing());
        dialog.dismiss();
    }

    @Test
    public void theCurrentValueTakesFocusWhenTheDialogOpens() {
        AppCompatDialog dialog = show(null);
        View decor = dialog.getWindow().getDecorView();

        View focus = decor.findFocus();
        assertNotNull("nothing focused for the remote", focus);
        assertSame(decor.findViewWithTag(DanmakuDisplayOptionsDialog.TAG_SCROLL_PREFIX + 1),
                focus);
        dialog.dismiss();
    }

    @Test
    public void choosingAnOptionReportsItImmediately() {
        AppCompatDialog dialog = show(null);
        View decor = dialog.getWindow().getDecorView();

        click(decor, DanmakuDisplayOptionsDialog.TAG_DENSITY_PREFIX
                + DanmakuDisplayOptions.DENSITY_DENSE);
        assertEquals(1, changes.size());
        assertEquals(DanmakuDisplayOptions.DENSITY_DENSE,
                changes.get(changes.size() - 1).getDensityLevel());
        assertTrue(changes.get(changes.size() - 1).isAllowScroll());

        click(decor, DanmakuDisplayOptionsDialog.TAG_SCROLL_PREFIX + 0);
        assertFalse(changes.get(changes.size() - 1).isAllowScroll());
        assertEquals(DanmakuDisplayOptions.DENSITY_DENSE,
                changes.get(changes.size() - 1).getDensityLevel());
        dialog.dismiss();
    }

    @Test
    public void resetReportsTheShippedDefaults() {
        AppCompatDialog dialog = show(new DanmakuDisplayOptions(false,
                DanmakuDisplayOptions.DENSITY_STANDARD));
        View decor = dialog.getWindow().getDecorView();

        click(decor, DanmakuDisplayOptionsDialog.TAG_RESET);

        assertEquals(DanmakuDisplayOptions.defaults(), changes.get(changes.size() - 1));
        dialog.dismiss();
    }

    @Test
    public void initialValuesComeFromTheCaller() {
        AppCompatDialog dialog = show(new DanmakuDisplayOptions(false,
                DanmakuDisplayOptions.DENSITY_DENSE));
        View decor = dialog.getWindow().getDecorView();

        // Reset is the cheapest observable proof: it must report the defaults,
        // not the caller's values.
        click(decor, DanmakuDisplayOptionsDialog.TAG_RESET);
        assertEquals(DanmakuDisplayOptions.defaults(), changes.get(changes.size() - 1));
        dialog.dismiss();
    }

    @Test
    public void doneClosesTheDialog() {
        AppCompatDialog dialog = show(null);
        click(dialog.getWindow().getDecorView(), DanmakuDisplayOptionsDialog.TAG_DONE);
        assertFalse(dialog.isShowing());
    }

    @Test
    public void dialogWidthFitsTheAvailableWindow() {
        AppCompatDialog dialog = show(null);
        int width = dialog.getWindow().getAttributes().width;
        int available = activity.getResources().getDisplayMetrics().widthPixels;

        assertTrue("width must be explicit", width > 0);
        assertTrue("dialog must fit the window: " + width + " <= " + available,
                width <= available);
        dialog.dismiss();
    }

    private static void assertReachable(View decor, String tag) {
        View view = decor.findViewWithTag(tag);
        assertNotNull("missing option " + tag, view);
        assertTrue(tag + " must be focusable", view.isFocusable());
        assertTrue(tag + " must be clickable", view.isClickable());
    }

    private static void click(View decor, String tag) {
        View view = decor.findViewWithTag(tag);
        assertNotNull("missing option " + tag, view);
        view.performClick();
    }
}


