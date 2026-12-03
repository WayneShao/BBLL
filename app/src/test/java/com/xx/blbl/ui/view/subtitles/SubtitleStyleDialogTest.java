package com.xx.blbl.ui.view.subtitles;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Application;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatDialog;
import com.xx.blbl.R;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class SubtitleStyleDialogTest {

    private ActivityController<Activity> controller;
    private Activity activity;
    private TextView preview;
    private int hiddenBase;

    @Before
    public void setUp() {
        controller = Robolectric.buildActivity(Activity.class).setup();
        activity = controller.get();
        activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);
        hiddenBase = activity.getResources().getDimensionPixelSize(R.dimen.px60);

        Application application = RuntimeEnvironment.getApplication();
        application.getSharedPreferences(SubtitlePreferences.FILE, 0).edit().clear().commit();

        preview = new TextView(activity);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = hiddenBase;
        FrameLayout host = new FrameLayout(activity);
        host.addView(preview, params);
        activity.setContentView(host);
    }

    @After
    public void tearDown() {
        controller.close();
    }

    @Test
    public void everyOptionAndActionIsRemoteReachable() {
        AppCompatDialog dialog = SubtitleStyleDialog.show(activity, preview);
        View decor = dialog.getWindow().getDecorView();

        for (int alpha : SubtitleStyle.backgroundAlphaOptions()) {
            assertReachable(decor, SubtitleStyleDialog.TAG_BACKGROUND_PREFIX + alpha);
        }
        for (int bottom : SubtitleStyle.bottomOffsetOptionsDp()) {
            assertReachable(decor, SubtitleStyleDialog.TAG_BOTTOM_PREFIX + bottom);
        }
        assertReachable(decor, SubtitleStyleDialog.TAG_RESET);
        assertReachable(decor, SubtitleStyleDialog.TAG_DONE);
        assertTrue(dialog.isShowing());
        dialog.dismiss();
    }

    @Test
    public void choosingOpacityPreviewsAndSavesImmediately() {
        AppCompatDialog dialog = SubtitleStyleDialog.show(activity, preview);
        View decor = dialog.getWindow().getDecorView();

        click(decor, SubtitleStyleDialog.TAG_BACKGROUND_PREFIX + 0);
        assertEquals(0, previewAlpha());
        assertEquals(0, SubtitlePreferences.load(activity).getBackgroundAlpha());

        click(decor, SubtitleStyleDialog.TAG_BACKGROUND_PREFIX + 191);
        assertEquals(191, previewAlpha());
        assertEquals(191, SubtitlePreferences.load(activity).getBackgroundAlpha());
        dialog.dismiss();
    }

    @Test
    public void choosingBottomDistanceKeepsTheControlBarBaseline() {
        AppCompatDialog dialog = SubtitleStyleDialog.show(activity, preview);
        View decor = dialog.getWindow().getDecorView();

        click(decor, SubtitleStyleDialog.TAG_BOTTOM_PREFIX + 16);

        assertEquals(hiddenBase + SubtitleAppearance.dp(activity, 16), previewMargin());
        assertEquals(16, SubtitlePreferences.load(activity).getBottomOffsetDp());
        dialog.dismiss();
    }

    @Test
    public void resetRestoresTheShippedDefaults() {
        SubtitlePreferences.save(activity, new SubtitleStyle(191, 24));
        SubtitleAppearance.apply(preview);

        AppCompatDialog dialog = SubtitleStyleDialog.show(activity, preview);
        View decor = dialog.getWindow().getDecorView();

        click(decor, SubtitleStyleDialog.TAG_RESET);

        SubtitleStyle style = SubtitlePreferences.load(activity);
        assertEquals(SubtitleStyle.DEFAULT_BACKGROUND_ALPHA, style.getBackgroundAlpha());
        assertEquals(SubtitleStyle.DEFAULT_BOTTOM_OFFSET_DP, style.getBottomOffsetDp());
        assertEquals(SubtitleStyle.DEFAULT_BACKGROUND_ALPHA, previewAlpha());
        assertEquals(hiddenBase, previewMargin());
        dialog.dismiss();
    }

    /**
     * The width is a fraction of the usable window with a dp clamp, never a
     * fixed pixel size, so the same dialog fits a TV and one X3 Pro eye.
     */
    @Test
    public void dialogWidthFitsTheAvailableWindow() {
        AppCompatDialog dialog = SubtitleStyleDialog.show(activity, preview);
        int width = dialog.getWindow().getAttributes().width;
        int available = activity.getResources().getDisplayMetrics().widthPixels;

        assertTrue("width must be explicit", width > 0);
        assertTrue("dialog must fit the window: " + width + " <= " + available,
                width <= available);
        dialog.dismiss();
    }

    @Test
    public void doneClosesTheDialog() {
        AppCompatDialog dialog = SubtitleStyleDialog.show(activity, preview);
        View decor = dialog.getWindow().getDecorView();

        click(decor, SubtitleStyleDialog.TAG_DONE);

        assertFalse(dialog.isShowing());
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

    private int previewMargin() {
        return ((FrameLayout.LayoutParams) preview.getLayoutParams()).bottomMargin;
    }

    private int previewAlpha() {
        return ((GradientDrawable) preview.getBackground()).getColor().getDefaultColor() >>> 24;
    }
}
