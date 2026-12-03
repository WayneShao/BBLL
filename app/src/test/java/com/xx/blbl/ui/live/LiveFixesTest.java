package com.xx.blbl.ui.live;

import android.app.Activity;
import android.app.Application;
import android.os.Looper;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import com.xx.blbl.model.live.LiveRoomItem;
import com.xx.blbl.model.live.LiveRoomModule;
import com.xx.blbl.model.live.LiveRoomWrapper;
import com.xx.blbl.network.response.LiveListWrapper;
import com.xx.blbl.ui.adapter.live.LiveHomeLaneAdapter;
import com.xx.blbl.ui.view.InAppToast;
import com.xx.blbl.ui.view.WrapContentGirdLayoutManager;
import java.util.Collections;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class LiveFixesTest {

    @Test
    public void wrapContentGridLayoutManagerKeepsAutoMeasureEnabled() {
        try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
            WrapContentGirdLayoutManager lm = new WrapContentGirdLayoutManager(host.get(), 4);
            assertTrue("Nested wrap_content live lanes require auto-measure", lm.isAutoMeasureEnabled());
            assertFalse("Predictive animations stay disabled", lm.supportsPredictiveItemAnimations());
        }
    }

    @Test
    public void liveRoomItemCoverFallsBackToUserAndSystemCover() {
        LiveRoomItem item = new LiveRoomItem();
        assertEquals("", item.getCover());

        com.google.gson.Gson gson = new com.google.gson.Gson();
        LiveRoomItem fromUser = gson.fromJson("{\"user_cover\":\"https://i0.hdslb.com/u.jpg\",\"system_cover\":\"https://i0.hdslb.com/s.jpg\"}", LiveRoomItem.class);
        assertEquals("https://i0.hdslb.com/u.jpg", fromUser.getCover());

        LiveRoomItem fromSystem = gson.fromJson("{\"cover\":\"\",\"user_cover\":\"\",\"system_cover\":\"https://i0.hdslb.com/s.jpg\"}", LiveRoomItem.class);
        assertEquals("https://i0.hdslb.com/s.jpg", fromSystem.getCover());

        LiveRoomItem fromPrimary = gson.fromJson("{\"cover\":\"https://i0.hdslb.com/p.jpg\",\"user_cover\":\"https://i0.hdslb.com/u.jpg\"}", LiveRoomItem.class);
        assertEquals("https://i0.hdslb.com/p.jpg", fromPrimary.getCover());
    }

    @Test
    public void liveHomeLaneAdapterCountsWithAndWithoutRecommend() {
        LiveHomeLaneAdapter adapter = new LiveHomeLaneAdapter();
        LiveListWrapper wrapper = new LiveListWrapper();
        LiveRoomWrapper lane = new LiveRoomWrapper();
        LiveRoomModule mod = new LiveRoomModule();
        mod.setTitle("网游");
        lane.setModule_info(mod);
        lane.setList(Collections.singletonList(new LiveRoomItem()));
        wrapper.setRoom_list(Collections.singletonList(lane));
        adapter.liveList = wrapper;
        assertEquals(1, adapter.getItemCount());

        wrapper.setRecommend_room_list(Collections.singletonList(new LiveRoomItem()));
        assertEquals(2, adapter.getItemCount());
    }

    @Test
    public void inAppToastUsesResponsiveMaxWidthAndCompactFont() {
        try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = host.get();
            FrameLayout root = new FrameLayout(activity);
            activity.setContentView(root);
            shadowOf(Looper.getMainLooper()).idle();

            // TV 1920x1080 viewport
            root.setRight(1920);
            root.setBottom(1080);
            InAppToast.show(activity, "即将从上次位置开始播放，此时按返回可以重新播放", 0);
            shadowOf(Looper.getMainLooper()).idle();

            assertTrue(root.getChildCount() >= 1);
            ViewGroup toastOverlay = (ViewGroup) root.getChildAt(root.getChildCount() - 1);
            TextView tv = (TextView) toastOverlay.getChildAt(0);
            assertTrue("TV toast maxWidth should exceed legacy 500px, got " + tv.getMaxWidth(), tv.getMaxWidth() > 1000);
            assertTrue("TV toast text size should be smaller than legacy 16sp", tv.getTextSize() < 16f * activity.getResources().getDisplayMetrics().scaledDensity);

            // Narrow RayNeo eye (640px) uses compact sizing without overflowing
            root.setRight(640);
            root.setBottom(480);
            InAppToast.show(activity, "即将从上次位置开始播放，此时按返回可以重新播放", 0);
            shadowOf(Looper.getMainLooper()).idle();
            ViewGroup compactOverlay = (ViewGroup) root.getChildAt(root.getChildCount() - 1);
            TextView compactTv = (TextView) compactOverlay.getChildAt(0);
            assertTrue("Compact toast maxWidth should fit within 640px, got " + compactTv.getMaxWidth(),
                    compactTv.getMaxWidth() > 500 && compactTv.getMaxWidth() <= 600);
            assertTrue("Compact toast font should be smaller than TV font",
                    compactTv.getTextSize() < tv.getTextSize());

            shadowOf(Looper.getMainLooper()).runToEndOfTasks();
        }
    }
}
