package com.xx.blbl.ui;

import android.app.Activity;
import android.graphics.Insets;
import android.graphics.Point;
import android.os.Build;
import android.util.DisplayMetrics;
import android.view.WindowInsets;
import android.view.WindowMetrics;
import com.xx.blbl.platform.Presentation;

/** Window size in pixels used for subtitles and interactive-video choice coordinates. */
final class PlaybackViewport {
    private PlaybackViewport() { }

    @SuppressWarnings("deprecation")
    static Point measure(Activity activity) {
        Point size;
        if (Build.VERSION.SDK_INT >= 30) {
            size = Api30.measure(activity);
        } else {
            DisplayMetrics display = new DisplayMetrics();
            activity.getWindowManager().getDefaultDisplay().getMetrics(display);
            size = new Point(display.widthPixels, display.heightPixels);
        }
        size.x = Presentation.contentWidth(activity, size.x);
        return size;
    }

    private static final class Api30 {
        static Point measure(Activity activity) {
            WindowMetrics metrics = activity.getWindowManager().getCurrentWindowMetrics();
            Insets bars = metrics.getWindowInsets().getInsetsIgnoringVisibility(WindowInsets.Type.systemBars());
            // BBLL 1.5.2 subtracts the lateral insets from both dimensions.
            int sides = bars.left + bars.right;
            return new Point(metrics.getBounds().width() - sides, metrics.getBounds().height() - sides);
        }
    }
}
