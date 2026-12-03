package com.xx.blbl.ui.adapter.video;

import android.app.Activity;
import android.app.Application;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;
import com.xx.blbl.R;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class VideoCardHolderMetaFitTest {

    @Test
    public void narrowCardHidesDanmakuWhileWideCardKeepsAllThree() {
        assertTrue(VideoCardHolder.shouldShowDanmaku(400, 110, 90, 80));
        assertFalse(VideoCardHolder.shouldShowDanmaku(129, 60, 50, 45));
        assertTrue(VideoCardHolder.shouldShowDanmaku(0, 60, 50, 45));

        try (ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = controller.get();
            activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);
            FrameLayout parent = new FrameLayout(activity);
            View card = LayoutInflater.from(activity).inflate(R.layout.cell_video, parent, false);
            VideoCardHolder holder = new VideoCardHolder(card, (v, pos) -> {}, false, null);

            assertEquals(TextUtils.TruncateAt.END, holder.owner.getEllipsize());
            assertEquals(TextUtils.TruncateAt.END, holder.playCount.getEllipsize());
            assertEquals(TextUtils.TruncateAt.END, holder.danmakuCount.getEllipsize());

            holder.playCount.setText("126万");
            holder.danmakuCount.setText("1277");
            holder.duration.setText("09:09");
            holder.setDanmakuRequested(true);

            // Narrow card tighter than the measured play+danmaku+duration row (Robolectric's
            // ShadowPaint reports ~1px/char, so use 105px to cross the icon+margin floor; real
            // Android font metrics for RayNeo's 129px card are covered by shouldShowDanmaku above).
            holder.applyMetaOverlay(105);
            assertEquals(View.VISIBLE, holder.playCount.getVisibility());
            assertEquals(View.VISIBLE, holder.duration.getVisibility());
            assertEquals(View.GONE, holder.danmakuIcon.getVisibility());
            assertEquals(View.GONE, holder.danmakuCount.getVisibility());

            // Wide TV card (~400px thumbnail): all three stats fit and danmaku reappears.
            holder.applyMetaOverlay(400);
            assertEquals(View.VISIBLE, holder.danmakuIcon.getVisibility());
            assertEquals(View.VISIBLE, holder.danmakuCount.getVisibility());

            // Explicit opt-out (e.g., live room / zero danmaku search) stays hidden even on wide cards.
            holder.setDanmakuRequested(false);
            holder.applyMetaOverlay(400);
            assertEquals(View.GONE, holder.danmakuIcon.getVisibility());
            assertEquals(View.GONE, holder.danmakuCount.getVisibility());
        }
    }
}
