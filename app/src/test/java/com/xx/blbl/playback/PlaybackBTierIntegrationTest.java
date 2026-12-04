package com.xx.blbl.playback;

import android.app.Activity;
import android.app.Application;
import android.view.View;
import com.xx.blbl.R;
import com.xx.blbl.model.search.SearchAllCount;
import com.xx.blbl.model.search.SearchAllCountWrapper;
import com.xx.blbl.model.search.SearchAllResponseData;
import com.xx.blbl.model.search.SearchVideoFilter;
import com.xx.blbl.network.response.LiveFollowingItem;
import com.xx.blbl.network.response.PlayerInfoDataWrapper;
import com.xx.blbl.player.live.LivePlayInfoParser;
import com.xx.blbl.ui.adapter.search.SearchResultsPager;
import com.xx.blbl.ui.view.exoplayer.HighEnergyOverlayView;
import com.xx.blbl.ui.view.exoplayer.MaskedDanmakuContainer;
import com.google.gson.Gson;
import java.util.Collections;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class PlaybackBTierIntegrationTest {

    @Test
    public void playerInfoDataWrapperParsesViewPointsAndDmMask() {
        String json = "{"
                + "\"view_points\":[{\"type\":2,\"from\":10,\"to\":45,\"content\":\"核心演示\"}],"
                + "\"dm_mask\":{\"cid\":123,\"plat\":1,\"fps\":15,\"time\":60000,\"mask_url\":\"https://i0.hdslb.com/mask.webmask\"}"
                + "}";
        PlayerInfoDataWrapper data = new Gson().fromJson(json, PlayerInfoDataWrapper.class);
        assertNotNull(data.getViewPoints());
        assertEquals(1, data.getViewPoints().size());
        assertEquals("核心演示", data.getViewPoints().get(0).getContent());
        assertNotNull(data.getDmMask());
        assertTrue(data.getDmMask().hasMaskUrl());
        assertEquals("https://i0.hdslb.com/mask.webmask", data.getDmMask().getMaskUrl());
    }

    @Test
    public void searchResultsPagerIdentifiesVideoTabAndStoresFilter() {
        try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = host.get();
            SearchResultsPager pager = new SearchResultsPager();

            SearchAllCountWrapper counts = new SearchAllCountWrapper();
            SearchAllCount anim = new SearchAllCount();
            anim.setNumResults(5);
            counts.setMedia_bangumi(anim);
            SearchAllResponseData onlyAnim = new SearchAllResponseData();
            onlyAnim.setPageinfo(counts);
            pager.submit(activity, "test", onlyAnim);

            assertFalse(pager.isVideoTab(0));
            assertEquals(-1, pager.videoTabIndex());

            SearchAllCount vid = new SearchAllCount();
            vid.setNumResults(20);
            counts.setVideo(vid);
            pager.submit(activity, "test", onlyAnim);
            assertTrue(pager.isVideoTab(0));
            assertEquals(0, pager.videoTabIndex());

            SearchVideoFilter filtered = SearchVideoFilter.of(2, 36);
            pager.setVideoFilter(filtered);
            assertEquals(filtered, pager.getVideoFilter());
        }
    }

    @Test
    public void liveFollowingParserUsesTextSmallWhenOnlineZero() {
        LiveFollowingItem item = new LiveFollowingItem();
        item.setRoomid(777L);
        item.setUid(888L);
        item.setLiveStatus(1);
        item.setOnline(0L);
        item.setTextSmall("1.5万");
        List<com.xx.blbl.model.live.LiveRoomItem> rooms =
                LivePlayInfoParser.toFollowingLiveRooms(Collections.singletonList(item), null);
        assertEquals(1, rooms.size());
        assertEquals(15000L, rooms.get(0).getOnline());
    }

    @Test
    public void playerLayoutsContainMaskedDanmakuContainerAndHighEnergyOverlay() {
        try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = host.get();
            activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);
            HighEnergyOverlayView overlay = new HighEnergyOverlayView(activity);
            MaskedDanmakuContainer maskContainer = new MaskedDanmakuContainer(activity);
            assertFalse(overlay.isFocusable());
            assertFalse(overlay.isClickable());
            assertFalse(maskContainer.isMaskActive());
            assertTrue(R.id.dmk_mask_container != 0);
            assertTrue(R.id.view_high_energy != 0);
            assertTrue(R.id.button_filter != 0);
            assertTrue(R.id.button_dynamic_type != 0);
        }
    }

    @Test
    public void liveV1QualityMappingMatchesExpectedTiers() {
        assertEquals(4, com.xx.blbl.player.PlaybackController.mapLiveQnToV1Quality(10000, 1));
        assertEquals(3, com.xx.blbl.player.PlaybackController.mapLiveQnToV1Quality(400, 1));
        assertEquals(2, com.xx.blbl.player.PlaybackController.mapLiveQnToV1Quality(250, 1));
        assertEquals(1, com.xx.blbl.player.PlaybackController.mapLiveQnToV1Quality(150, 4));
        assertEquals(3, com.xx.blbl.player.PlaybackController.mapLiveQnToV1Quality(0, 3));
    }
}
