package com.xx.blbl.playback;

import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.view.View;
import android.widget.ListView;
import androidx.appcompat.app.AlertDialog;
import com.google.gson.Gson;
import com.xx.blbl.R;
import com.xx.blbl.model.dynamic.DynamicTypeFilter;
import com.xx.blbl.model.search.SearchVideoFilter;
import com.xx.blbl.model.series.FollowStatusFilter;
import com.xx.blbl.network.response.DynamicFeedAllResponse;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.ui.dialog.DynamicTypeDialog;
import com.xx.blbl.ui.dialog.FollowStatusDialog;
import com.xx.blbl.ui.fragment.main.SearchFilterDialog;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class B3FilterModelsTest {

    @Test public void searchFilterNormalizesAndBuildsCompactLabels() {
        assertTrue(SearchVideoFilter.DEFAULT.isDefault());
        assertTrue(SearchVideoFilter.of(9, 999).isDefault());
        assertEquals(SearchVideoFilter.DEFAULT, SearchVideoFilter.of(0, 0));
        assertEquals(SearchVideoFilter.DEFAULT.hashCode(), SearchVideoFilter.of(0, 0).hashCode());

        SearchVideoFilter durationOnly = SearchVideoFilter.of(2, 0);
        assertEquals("10-30分钟", durationOnly.durationLabel());
        assertEquals("全部区", durationOnly.zoneLabel());
        assertEquals("10-30分钟", durationOnly.summaryLabel());

        SearchVideoFilter zoneOnly = SearchVideoFilter.of(0, 1);
        assertEquals("动画", zoneOnly.zoneLabel());
        assertEquals("动画", zoneOnly.summaryLabel());

        SearchVideoFilter both = SearchVideoFilter.of(2, 1);
        assertEquals("10-30分钟 · 动画", both.summaryLabel());
        assertEquals("全部", SearchVideoFilter.DEFAULT.summaryLabel());
        assertEquals(both, SearchVideoFilter.of(2, 1));
        assertFalse(both.equals(SearchVideoFilter.of(3, 1)));
        assertEquals(15, SearchVideoFilter.tidValues().length);
        assertEquals(5, SearchVideoFilter.durationValues().length);
    }

    @Test public void searchFilterDialogAppliesChipsAndResetsToDefault() {
        try (ActivityController<Activity> controller =
                     Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = controller.get();
            activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);

            AtomicReference<SearchVideoFilter> selected = new AtomicReference<>();
            SearchFilterDialog.show(activity, SearchVideoFilter.DEFAULT, selected::set);
            Dialog dialog = ShadowDialog.getLatestDialog();
            assertTrue(dialog.isShowing());
            click(dialog, SearchFilterDialog.TAG_DURATION_PREFIX + 2);
            click(dialog, SearchFilterDialog.TAG_TID_PREFIX + 1);
            click(dialog, SearchFilterDialog.TAG_APPLY);
            assertEquals(SearchVideoFilter.of(2, 1), selected.get());
            assertFalse(dialog.isShowing());

            AtomicReference<SearchVideoFilter> reset = new AtomicReference<>();
            SearchFilterDialog.show(activity, SearchVideoFilter.of(3, 181), reset::set);
            Dialog resetDialog = ShadowDialog.getLatestDialog();
            assertTrue(resetDialog.isShowing());
            click(resetDialog, SearchFilterDialog.TAG_RESET);
            assertEquals(SearchVideoFilter.DEFAULT, reset.get());
            assertFalse(resetDialog.isShowing());
        }
    }

    @Test public void followStatusCodesRoundTripAndUnknownFallsBackToAll() {
        assertEquals(0, FollowStatusFilter.ALL.getCode());
        assertEquals(1, FollowStatusFilter.WANT.getCode());
        assertEquals(2, FollowStatusFilter.WATCHING.getCode());
        assertEquals(3, FollowStatusFilter.WATCHED.getCode());
        assertSame(FollowStatusFilter.WATCHING, FollowStatusFilter.fromCode(2));
        assertSame(FollowStatusFilter.ALL, FollowStatusFilter.fromCode(-1));
    }

    @Test public void followStatusDialogShowsFourChoicesAndReportsSelection() {
        try (ActivityController<Activity> controller =
                     Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = controller.get();
            activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);

            AtomicReference<FollowStatusFilter> selected = new AtomicReference<>();
            FollowStatusDialog.show(activity, FollowStatusFilter.ALL, selected::set);
            AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();
            assertTrue(dialog.isShowing());
            ListView list = dialog.getListView();
            assertEquals(4, list.getCount());
            assertEquals(activity.getString(R.string.follow_status_all),
                    list.getItemAtPosition(0).toString());
            assertEquals(activity.getString(R.string.follow_status_want),
                    list.getItemAtPosition(1).toString());
            assertEquals(activity.getString(R.string.follow_status_watching),
                    list.getItemAtPosition(2).toString());
            assertEquals(activity.getString(R.string.follow_status_watched),
                    list.getItemAtPosition(3).toString());
            list.performItemClick(list.getAdapter().getView(2, null, list), 2, 2);
            assertSame(FollowStatusFilter.WATCHING, selected.get());
            assertFalse(dialog.isShowing());
        }
    }

    @Test public void dynamicTypeFilterValuesAndDialogAreStable() {
        assertEquals("video", DynamicTypeFilter.VIDEO.getValue());
        assertEquals("pgc", DynamicTypeFilter.PGC.getValue());
        assertEquals("all", DynamicTypeFilter.ALL.getValue());
        assertEquals("投稿视频", DynamicTypeFilter.VIDEO.getLabel());
        assertEquals("番剧影视", DynamicTypeFilter.PGC.getLabel());
        assertEquals("全部可播动态", DynamicTypeFilter.ALL.getLabel());
        assertSame(DynamicTypeFilter.PGC, DynamicTypeFilter.fromValue("PGC"));
        assertSame(DynamicTypeFilter.ALL, DynamicTypeFilter.fromValue("unknown"));

        try (ActivityController<Activity> controller =
                     Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = controller.get();
            activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);
            AtomicReference<DynamicTypeFilter> selected = new AtomicReference<>();
            DynamicTypeDialog.show(activity, DynamicTypeFilter.ALL, selected::set);
            AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();
            assertTrue(dialog.isShowing());
            ListView list = dialog.getListView();
            assertEquals(3, list.getCount());
            assertEquals("投稿视频", list.getItemAtPosition(0).toString());
            assertEquals("番剧影视", list.getItemAtPosition(1).toString());
            assertEquals("全部可播动态", list.getItemAtPosition(2).toString());
            list.performItemClick(list.getAdapter().getView(1, null, list), 1, 1);
            assertSame(DynamicTypeFilter.PGC, selected.get());
            assertFalse(dialog.isShowing());
        }
    }

    @Test public void dynamicFeedParsesStringsAndExtractsPlayableVideos() {
        DynamicFeedAllResponse response =
                new Gson().fromJson(FEED_JSON, DynamicFeedAllResponse.class);
        assertTrue(response.getHas_more());
        assertEquals("1234567890", response.getOffset());
        assertEquals(5, response.getItems().size());
        assertEquals("d1", response.getItems().get(0).getId_str());

        List<VideoModel> videos = DynamicFeedAllResponse.toVideoModels(response);
        assertEquals(3, videos.size());

        VideoModel archive = videos.get(0);
        assertEquals(1001L, archive.getAid());
        assertEquals("BV1xx411c7mD", archive.getBvid());
        assertEquals("测试视频", archive.getTitle());
        assertEquals("https://i0.hdslb.com/a.jpg", archive.getPic());
        assertEquals("https://i0.hdslb.com/a.jpg", archive.getCover());
        assertEquals("简介", archive.getDesc());
        assertEquals(754L, archive.getDuration());
        assertNotNull(archive.getOwner());
        assertEquals("42", archive.getOwner().getMid());
        assertEquals("UP主", archive.getOwner().getName());
        assertEquals("https://i0.hdslb.com/u.jpg", archive.getOwner().getFace());
        assertEquals(1700000000L, archive.getPubdate());
        assertNotNull(archive.getStat());
        assertEquals(1234L, archive.getStat().getView());
        assertEquals(56L, archive.getStat().getDanmaku());

        VideoModel pgc = videos.get(1);
        assertEquals(777L, pgc.getEpid());
        assertEquals(9001L, pgc.getSid());
        assertEquals("测试番剧", pgc.getTitle());
        assertEquals("https://i0.hdslb.com/p.jpg", pgc.getPic());
        assertEquals(1440L, pgc.getDuration());
        assertEquals("UP主", pgc.getOwner().getName());

        VideoModel longArchive = videos.get(2);
        assertEquals(1005L, longArchive.getAid());
        assertEquals("3分", longArchive.getTitle());
        assertEquals(3723L, longArchive.getDuration());
    }

    @Test public void dynamicFeedSkipsNullAndEmptyPayloads() {
        assertTrue(DynamicFeedAllResponse.toVideoModels(null).isEmpty());
        assertTrue(DynamicFeedAllResponse.toVideoModels(new DynamicFeedAllResponse()).isEmpty());
    }

    private static void click(Dialog dialog, String tag) {
        View view = dialog.getWindow().getDecorView().findViewWithTag(tag);
        assertNotNull("missing view " + tag, view);
        assertTrue("unclickable " + tag, view.performClick());
    }

    private static final String FEED_JSON = ""
            + "{\"has_more\":true,\"offset\":\"1234567890\",\"items\":["
            + "{\"id_str\":\"d1\",\"type\":\"DYNAMIC_TYPE_AV\",\"modules\":{"
            + "\"module_author\":{\"mid\":42,\"name\":\"UP主\","
            + "\"face\":\"https://i0.hdslb.com/u.jpg\",\"pub_ts\":1700000000},"
            + "\"module_dynamic\":{\"major\":{\"type\":\"MAJOR_TYPE_ARCHIVE\","
            + "\"archive\":{\"aid\":\"1001\",\"bvid\":\"BV1xx411c7mD\","
            + "\"title\":\"测试视频\",\"cover\":\"https://i0.hdslb.com/a.jpg\","
            + "\"desc\":\"简介\",\"duration_text\":\"12:34\","
            + "\"stat\":{\"play\":\"1234\",\"danmaku\":\"56\"}}}}}},"
            + "{\"id_str\":\"d2\",\"type\":\"DYNAMIC_TYPE_PGC\",\"modules\":{"
            + "\"module_author\":{\"mid\":42,\"name\":\"UP主\","
            + "\"face\":\"https://i0.hdslb.com/u.jpg\"},"
            + "\"module_dynamic\":{\"major\":{\"type\":\"MAJOR_TYPE_PGC\","
            + "\"pgc\":{\"epid\":777,\"season_id\":9001,\"title\":\"测试番剧\","
            + "\"cover\":\"https://i0.hdslb.com/p.jpg\",\"duration\":1440}}}}},"
            + "{\"id_str\":\"d3\",\"type\":\"DYNAMIC_TYPE_WORD\","
            + "\"modules\":{\"module_dynamic\":{}}},"
            + "{\"id_str\":\"d4\",\"type\":\"DYNAMIC_TYPE_AV\",\"modules\":{"
            + "\"module_dynamic\":{\"major\":{\"type\":\"MAJOR_TYPE_ARCHIVE\","
            + "\"archive\":{\"aid\":\"\",\"bvid\":\"\",\"title\":\"\"}}}}},"
            + "{\"id_str\":\"d5\",\"type\":\"DYNAMIC_TYPE_AV\",\"modules\":{"
            + "\"module_dynamic\":{\"major\":{\"type\":\"MAJOR_TYPE_ARCHIVE\","
            + "\"archive\":{\"aid\":\"1005\",\"title\":\"3分\","
            + "\"duration_text\":\"1:02:03\"}}}}}"
            + "]}";
}
