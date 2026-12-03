package com.xx.blbl.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Insets;
import android.graphics.Point;
import android.util.DisplayMetrics;
import android.view.WindowInsets;
import android.view.WindowMetrics;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(application = android.app.Application.class)
public class PlaybackViewportTest {
    @Test @Config(sdk = 34, qualifiers = "w1280dp-h720dp-land-xhdpi")
    public void usesTheCurrentActivityWindowOnModernTv() {
        try (ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = controller.get();
            WindowMetrics window = activity.getWindowManager().getCurrentWindowMetrics();
            Insets bars = window.getWindowInsets().getInsetsIgnoringVisibility(WindowInsets.Type.systemBars());
            int sides = bars.left + bars.right;
            assertTrue(window.getBounds().width() - sides > 640);
            assertEquals(new Point(window.getBounds().width() - sides, window.getBounds().height() - sides),
                    PlaybackViewport.measure(activity));
        }
    }

    @Test @Config(sdk = 28, qualifiers = "w960dp-h540dp-land-mdpi")
    public void usesDisplayPixelsOnOlderTv() {
        try (ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = controller.get();
            DisplayMetrics metrics = new DisplayMetrics();
            activity.getWindowManager().getDefaultDisplay().getMetrics(metrics);
            assertTrue(metrics.widthPixels > 640);
            assertEquals(new Point(metrics.widthPixels, metrics.heightPixels), PlaybackViewport.measure(activity));
        }
    }
}
