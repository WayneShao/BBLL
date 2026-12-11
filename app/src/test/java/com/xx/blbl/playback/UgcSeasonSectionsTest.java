package com.xx.blbl.playback;

import android.app.Activity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.AppController;
import com.xx.blbl.R;
import com.xx.blbl.model.ContinuationPlayEnum;
import com.xx.blbl.model.series.UgcEpisodeModel;
import com.xx.blbl.model.series.UgcSectionModel;
import com.xx.blbl.model.series.UgcSeriesModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.model.video.VideoPvModel;
import com.xx.blbl.model.video.detail.VideoDetailModel;
import com.xx.blbl.ui.adapter.detail.video.VideoDetailAdapter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import com.xx.blbl.player.PlaybackController;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.koin.core.context.GlobalContext;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * App-layer regression for the "all sections" UGC season.
 *
 * <p>The season in these cases has more than one non-empty {@code section}
 * group, and the episode that is open sits in the later group. Before the
 * aggregation change the detail rail, the next-episode action and the resume
 * index only looked at {@code sections[0]}, so such an episode had no rail
 * entry, no next episode and no index.</p>
 *
 * <p>Everything below runs the real {@link VideoDetailAdapter} with the real
 * {@code cell_series_lane} layout and the real {@link e} play controller; the
 * only thing this test does not do is play a stream. The application under test
 * is the real {@link AppController}, so Koin, the HTTP client and the session
 * object are the production ones.</p>
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = AppController.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class UgcSeasonSectionsTest {

    @After
    public void stopApplicationScope() {
        GlobalContext.INSTANCE.stopKoin();
    }

    /**
     * The detail rail is one row that lists every non-empty group, including an
     * empty group in the middle and an episode that only exists in the second
     * group.
     */
    @Test
    public void detailRailListsEpisodesOfEveryNonEmptySection() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_Blbl);

        UgcSeriesModel season = season("合集标题",
                episodes(101L, 102L, 103L),
                null,
                episodes(201L, 202L));

        VideoModel view = new VideoModel();
        view.setCid(202L);
        view.setUgc_season(season);

        VideoDetailModel detail = new VideoDetailModel();
        detail.setView(view);

        VideoDetailAdapter adapter = new VideoDetailAdapter();
        adapter.setDetail(detail);
        adapter.setVideo(view);

        assertEquals("header + UGC rail", 2, adapter.getItemCount());
        int ugcType = adapter.getItemViewType(1);

        ViewGroup parent = new FrameLayout(activity);
        RecyclerView.ViewHolder holder = adapter.createViewHolder(parent, ugcType);
        adapter.bindViewHolder(holder, 1);

        RecyclerView rail = holder.itemView.findViewById(R.id.recyclerView);
        assertNotNull("UGC rail", rail);
        assertNotNull("UGC rail adapter", rail.getAdapter());
        assertEquals("both groups are listed", 5, rail.getAdapter().getItemCount());
    }

    /** A season whose first group is empty still produces a rail from the later group. */
    @Test
    public void detailRailSurvivesAnEmptyFirstGroup() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_Blbl);

        UgcSeriesModel season = season("空首组", Collections.emptyList(), episodes(301L, 302L));

        VideoModel view = new VideoModel();
        view.setCid(301L);
        view.setUgc_season(season);

        VideoDetailModel detail = new VideoDetailModel();
        detail.setView(view);

        VideoDetailAdapter adapter = new VideoDetailAdapter();
        adapter.setDetail(detail);
        adapter.setVideo(view);

        assertEquals(2, adapter.getItemCount());
        ViewGroup parent = new FrameLayout(activity);
        RecyclerView.ViewHolder holder =
                adapter.createViewHolder(parent, adapter.getItemViewType(1));
        adapter.bindViewHolder(holder, 1);

        RecyclerView rail = holder.itemView.findViewById(R.id.recyclerView);
        assertNotNull(rail);
        assertNotNull(rail.getAdapter());
        assertEquals(2, rail.getAdapter().getItemCount());
    }

    /**
     * Next-episode on a controller whose stored index still points into the
     * first group: the playing CID decides the position, so the next episode is
     * the one after it, not the second episode of the first group.
     */
    @Test
    public void nextEpisodeFollowsThePlayingCidAcrossGroups() {
        UgcSeriesModel season = season("跨组",
                episodes(101L, 102L, 103L),
                episodes(201L, 202L, 203L));

        VideoModel playing = new VideoModel();
        playing.setCid(201L);
        playing.setTitle("第二组第一集");

        PlaybackController controller = new PlaybackController(null);
        controller.playbackType = 0; // UGC
        controller.ugcSeries = season;
        controller.currentVideo = playing;
        controller.currentEpisodeIndex = 0; // stale index from the first group

        controller.playNext(true);

        assertEquals("next episode is 202, not 102", 202L, playing.getCid());
    }

    /**
     * An unknown playing CID must not be treated as "before the first episode":
     * with no index either, the controller must not jump to the first episode.
     */
    @Test
    public void unknownPlayingCidAndIndexNeverSelectsTheFirstEpisode() {
        UgcSeriesModel season = season("未知", episodes(101L, 102L), episodes(201L, 202L));

        VideoModel playing = new VideoModel();
        playing.setCid(999L);
        playing.setTitle("不在合集里");

        PlaybackController controller = new PlaybackController(null);
        controller.playbackType = 0;
        controller.ugcSeries = season;
        controller.currentVideo = playing;
        controller.currentEpisodeIndex = -1; // no usable index either

        controller.playNext(true);

        assertTrue("unknown CID must not resolve to the first episode",
                playing.getCid() != 101L);
        assertEquals(999L, playing.getCid());
    }

    /**
     * An unknown CID with a usable controller index keeps the shipped
     * index-based advance: the index the caller already has is not thrown away
     * just because the CID lookup missed.
     */
    @Test
    public void unknownPlayingCidKeepsTheShippedIndexAdvance() {
        UgcSeriesModel season = season("未知索引", episodes(101L, 102L, 103L), episodes(201L, 202L));

        VideoModel playing = new VideoModel();
        playing.setCid(999L);

        PlaybackController controller = new PlaybackController(null);
        controller.playbackType = 0;
        controller.ugcSeries = season;
        controller.currentVideo = playing;
        controller.currentEpisodeIndex = 2; // last episode of the first group

        controller.playNext(true);

        assertEquals("index 2 advances to the next flat episode", 201L, playing.getCid());
    }

    /**
     * A playing multipart page whose CID is not a season episode must advance
     * within the pages. The stored index collides with the season index here
     * (P2 is index 1 in both lists), so an index-only decision would pick the
     * season's second episode (cid 22) instead of the next page (cid 13).
     */
    @Test
    public void multipartPageAdvancesWithinThePagesInsteadOfTheSeason() {
        UgcSeriesModel season = season("页与合集", episodes(11L), episodes(21L, 22L));

        VideoModel playing = new VideoModel();
        playing.setCid(12L);
        playing.setTitle("第二P");

        PlaybackController controller = new PlaybackController(null);
        controller.playbackType = 0; // UGC
        controller.ugcSeries = season;
        controller.videoPages = pages(11L, 12L, 13L);
        controller.currentVideo = playing;
        controller.currentEpisodeIndex = 1; // stale: the season index that collides with page 2

        // The pre-fix decision used this index against the flat season and
        // would have selected cid 22 (the season's second episode).
        List<UgcEpisodeModel> flat = UgcEpisodes.flatten(season);
        assertEquals(1, UgcEpisodes.currentIndex(flat, 1, playing));
        assertEquals(22L, flat.get(2).getCid());

        controller.playNext(true);

        assertEquals("next page 13, not the season episode 22", 13L, playing.getCid());
    }

    /**
     * The last page must not borrow the season index and jump to the next
     * season episode. Both the next-episode action and the end-of-video preview
     * read {@link UgcEpisodes#next}, so this is their shared decision.
     */
    @Test
    public void lastPageDoesNotJumpIntoTheSeason() {
        UgcSeriesModel season = season("末页", episodes(11L), episodes(21L, 22L));
        List<UgcEpisodeModel> flat = UgcEpisodes.flatten(season);
        List<VideoPvModel> pages = pages(11L, 12L, 13L);

        // The collision that caused the bug: flat index 1 is season episode 21,
        // so an index-based "next" would be 22.
        assertEquals(21L, flat.get(1).getCid());

        VideoModel onLastPage = new VideoModel();
        onLastPage.setCid(13L);
        assertEquals(UgcEpisodes.Next.PAGE_END,
                UgcEpisodes.next(flat, pages, onLastPage, 1).kind);

        VideoModel onSecondPage = new VideoModel();
        onSecondPage.setCid(12L);
        UgcEpisodes.Next nextPage = UgcEpisodes.next(flat, pages, onSecondPage, 1);
        assertEquals(UgcEpisodes.Next.PAGE, nextPage.kind);
        assertEquals(13L, pages.get(nextPage.index).getCid());

        PlaybackController controller = new PlaybackController(null);
        controller.playbackType = 0;
        controller.ugcSeries = season;
        controller.videoPages = pages;
        controller.currentVideo = onLastPage;
        controller.currentEpisodeIndex = 2;
        controller.playNext(true);
        assertTrue("the last page must not jump to season episode 22",
                onLastPage.getCid() != 22L);
        assertEquals(13L, onLastPage.getCid());
    }

    /**
     * Reverse mix: the playing CID is the season's last episode and also the
     * first page. The season has no next, so the page cursor must come from the
     * CID. The stored X=1 is the season index and would advance to page 23.
     */
    @Test
    public void seasonEndThatIsAlsoAPageAdvancesWithinThePages() {
        UgcSeriesModel season = season("季末即P1", episodes(11L), episodes(21L));

        VideoModel playing = new VideoModel();
        playing.setCid(21L);

        PlaybackController controller = new PlaybackController(null);
        controller.playbackType = 0;
        controller.ugcSeries = season;
        controller.videoPages = pages(21L, 22L, 23L);
        controller.currentVideo = playing;
        controller.currentEpisodeIndex = 1; // season index, not the page index

        // The old fallback used X + 1 = 2, i.e. page 23.
        assertEquals(0, UgcEpisodes.indexOfPageCid(controller.videoPages, 21L));

        controller.playNext(true);

        assertEquals("page 22, not 23", 22L, playing.getCid());
    }

    /**
     * A multipart video that is also in the collection moves from its last
     * part to the next collection entry. The entry is found by aid/bvid, not
     * by the page CID the model carries at that moment.
     */
    @Test
    public void lastPartAdvancesToTheNextCollectionEntryByVideoIdentity() {
        List<UgcEpisodeModel> first = new ArrayList<>();
        first.add(video(11L, 100L, "BV100"));
        List<UgcEpisodeModel> second = new ArrayList<>();
        second.add(video(21L, 200L, "BV200"));
        UgcSeriesModel season = season("多P合集", first, second);

        VideoModel playing = new VideoModel();
        playing.setCid(12L);
        playing.setAid(100L);
        playing.setBvid("BV100");

        PlaybackController controller = new PlaybackController(null);
        controller.playbackType = 0;
        controller.ugcSeries = season;
        controller.videoPages = pages(11L, 12L);
        controller.currentVideo = playing;
        controller.currentEpisodeIndex = 0;

        controller.playNext(true);

        assertEquals("next collection entry, not a page of the old video", 21L, playing.getCid());
        assertEquals("BV200", playing.getBvid());
        assertEquals(1, controller.currentEpisodeIndex);
    }

    /**
     * List loop ends with its own list: the last entry of the collection does
     * not wrap to the first one and does not start a recommendation.
     */
    @Test
    public void listLoopStopsAtTheEndOfTheCollection() {
        UgcSeriesModel season = season("列表结尾", episodes(11L));

        VideoModel playing = new VideoModel();
        playing.setCid(11L);
        playing.setAid(11L);
        playing.setBvid("BV11");

        VideoModel recommended = new VideoModel();
        recommended.setCid(900L);
        recommended.setTitle("推荐视频");

        PlaybackController controller = new PlaybackController(null);
        controller.playbackType = 0;
        controller.ugcSeries = season;
        controller.currentVideo = playing;
        controller.currentEpisodeIndex = 0;
        controller.relatedVideos = new ArrayList<>(Collections.singletonList(recommended));
        controller.appSession.continuationPlayType = ContinuationPlayEnum.ListLoop.getOrder();

        controller.playNext(false);

        assertEquals("the playing video is unchanged", 11L, playing.getCid());
        assertNotNull("the recommendation is not consumed", controller.relatedVideos);
        assertEquals(900L, ((VideoModel) controller.relatedVideos.get(0)).getCid());
    }

    /**
     * The last part of the last entry is the end of a list-loop list as well:
     * the page end is not followed by the recommendation queue.
     */
    @Test
    public void listLoopStopsAtTheLastPartInsteadOfRecommendations() {
        List<UgcEpisodeModel> group = new ArrayList<>();
        group.add(video(11L, 100L, "BV100"));
        UgcSeriesModel season = season("多P列表结尾", group);

        VideoModel playing = new VideoModel();
        playing.setCid(12L);
        playing.setAid(100L);
        playing.setBvid("BV100");

        VideoModel recommended = new VideoModel();
        recommended.setCid(900L);
        recommended.setTitle("推荐视频");

        PlaybackController controller = new PlaybackController(null);
        controller.playbackType = 0;
        controller.ugcSeries = season;
        controller.videoPages = pages(11L, 12L);
        controller.currentVideo = playing;
        controller.currentEpisodeIndex = 0;
        controller.relatedVideos = new ArrayList<>(Collections.singletonList(recommended));
        controller.appSession.continuationPlayType = ContinuationPlayEnum.ListLoop.getOrder();

        controller.playNext(false);

        assertEquals("the last part stays selected", 12L, playing.getCid());
        assertNotNull("the recommendation is not consumed", controller.relatedVideos);
        assertEquals(900L, ((VideoModel) controller.relatedVideos.get(0)).getCid());
    }

    @SafeVarargs
    private static UgcSeriesModel season(String title, List<UgcEpisodeModel>... groups) {
        List<UgcSectionModel> sections = new ArrayList<>();
        for (List<UgcEpisodeModel> group : groups) {
            UgcSectionModel section = new UgcSectionModel();
            section.setEpisodes(group);
            sections.add(section);
        }
        UgcSeriesModel season = new UgcSeriesModel();
        season.setTitle(title);
        season.setSections(sections);
        return season;
    }

    private static List<VideoPvModel> pages(long... cids) {
        List<VideoPvModel> list = new ArrayList<>();
        for (long cid : cids) {
            VideoPvModel page = new VideoPvModel();
            page.setCid(cid);
            page.setPart("P" + cid);
            list.add(page);
        }
        return list;
    }

    private static List<UgcEpisodeModel> episodes(long... cids) {
        List<UgcEpisodeModel> list = new ArrayList<>();
        for (long cid : cids) {
            UgcEpisodeModel episode = new UgcEpisodeModel();
            episode.setCid(cid);
            episode.setBvid("BV" + cid);
            episode.setAid(cid);
            episode.setTitle("第" + cid + "集");
            list.add(episode);
        }
        return list;
    }

    /** Season entry that belongs to one video and carries its aid/bvid. */
    private static UgcEpisodeModel video(long cid, long aid, String bvid) {
        UgcEpisodeModel episode = new UgcEpisodeModel();
        episode.setCid(cid);
        episode.setAid(aid);
        episode.setBvid(bvid);
        episode.setTitle("视频" + aid);
        return episode;
    }
}
