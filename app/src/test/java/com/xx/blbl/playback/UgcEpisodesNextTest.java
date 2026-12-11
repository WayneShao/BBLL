package com.xx.blbl.playback;

import com.xx.blbl.model.series.UgcEpisodeModel;
import com.xx.blbl.model.series.UgcSectionModel;
import com.xx.blbl.model.series.UgcSeriesModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.model.video.VideoPvModel;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * The shared "next" decision of a UGC video that has parts and a collection.
 *
 * <p>Parts are a cursor of their own: P1 → P2 → … → Pn comes before the
 * collection, and only the last part continues with the next collection entry.
 * The playing video is identified by {@code aid}/{@code bvid}, because a part
 * switch leaves the playing CID on a page while the entry keeps its first
 * page. A playing model that carries neither must not borrow the season index
 * as a page index.</p>
 */
public class UgcEpisodesNextTest {

    /** Two videos: A (aid 100) has parts 11/12, B (aid 200) has parts 21/22. */
    @Test
    public void partsAdvanceBeforeTheCollection() {
        List<UgcEpisodeModel> season = episodes(video(11L, 100L, "BV100"), video(21L, 200L, "BV200"));
        List<VideoPvModel> parts = pages(11L, 12L);

        VideoModel playing = playing(11L, 0L, null);
        UgcEpisodes.Next next = UgcEpisodes.next(season, parts, playing, 0);

        assertEquals(UgcEpisodes.Next.PAGE, next.kind);
        assertEquals(1, next.index);
    }

    /** The last part of an entry continues with the next collection entry. */
    @Test
    public void lastPartContinuesWithTheNextCollectionEntry() {
        List<UgcEpisodeModel> season = episodes(video(11L, 100L, "BV100"), video(21L, 200L, "BV200"));
        List<VideoPvModel> parts = pages(11L, 12L);

        VideoModel playing = playing(12L, 100L, "BV100");
        UgcEpisodes.Next next = UgcEpisodes.next(season, parts, playing, 0);

        assertEquals(UgcEpisodes.Next.EPISODE, next.kind);
        assertEquals(21L, season.get(next.index).getCid());
    }

    /** The aid alone identifies the entry after a part switch. */
    @Test
    public void lastPartMatchesTheEntryByAid() {
        List<UgcEpisodeModel> season = episodes(video(11L, 100L, "BV100"), video(21L, 200L, "BV200"));

        VideoModel playing = playing(12L, 100L, null);
        assertEquals(0, UgcEpisodes.indexOfVideo(season, playing));
        assertEquals(UgcEpisodes.Next.EPISODE,
                UgcEpisodes.next(season, pages(11L, 12L), playing, 0).kind);
    }

    /** The bvid identifies the entry when the model has no aid. */
    @Test
    public void lastPartMatchesTheEntryByBvid() {
        List<UgcEpisodeModel> season = episodes(video(11L, 100L, "BV100"), video(21L, 200L, "BV200"));

        VideoModel playing = playing(12L, 0L, "BV100");
        assertEquals(0, UgcEpisodes.indexOfVideo(season, playing));
        assertEquals(UgcEpisodes.Next.EPISODE,
                UgcEpisodes.next(season, pages(11L, 12L), playing, 0).kind);
    }

    /** The last part of the last entry ends the collection instead of wrapping. */
    @Test
    public void lastPartOfTheLastEntryEndsTheCollection() {
        List<UgcEpisodeModel> season = episodes(video(11L, 100L, "BV100"), video(21L, 200L, "BV200"));

        VideoModel playing = playing(22L, 200L, "BV200");
        assertEquals(UgcEpisodes.Next.PAGE_END,
                UgcEpisodes.next(season, pages(21L, 22L), playing, 1).kind);
    }

    /**
     * A last part whose video is not identifiable must stop, not fall back to
     * the season index: the index is a season cursor, not a page cursor.
     */
    @Test
    public void unknownLastPartDoesNotBorrowTheSeasonIndex() {
        List<UgcEpisodeModel> season = episodes(video(11L, 100L, "BV100"), video(21L, 200L, "BV200"));

        // The last part is playing, but the model carries neither aid nor bvid
        // and its page CID is not an entry's CID.
        VideoModel playing = playing(12L, 0L, null);
        assertEquals(UgcEpisodes.Next.PAGE_END,
                UgcEpisodes.next(season, pages(11L, 12L), playing, 1).kind);
    }

    /** A single-part entry still continues with the next entry by its CID. */
    @Test
    public void singlePartEntryContinuesWithTheNextEntry() {
        List<UgcEpisodeModel> season = episodes(
                newEpisode(21L, 0L, null, "只有一P"),
                newEpisode(31L, 0L, null, "下一集"));

        VideoModel playing = playing(21L, 0L, null);
        UgcEpisodes.Next next = UgcEpisodes.next(season, pages(21L), playing, 0);

        assertEquals(UgcEpisodes.Next.EPISODE, next.kind);
        assertEquals(31L, season.get(next.index).getCid());
    }

    /** An episode CID that is not one of the parts advances within the season. */
    @Test
    public void episodeCidOutsideThePartsAdvancesWithinTheCollection() {
        List<UgcEpisodeModel> season = episodes(video(11L, 100L, "BV100"), video(21L, 200L, "BV200"));

        VideoModel playing = playing(11L, 100L, "BV100");
        UgcEpisodes.Next next = UgcEpisodes.next(season, null, playing, 0);

        assertEquals(UgcEpisodes.Next.EPISODE, next.kind);
        assertEquals(21L, season.get(next.index).getCid());
    }

    /** The entry identity is the video, even when the CID points at a later part. */
    @Test
    public void indexOfVideoIgnoresThePageCidWhenTheVideoMatches() {
        List<UgcEpisodeModel> season = episodes(video(11L, 100L, "BV100"), video(21L, 200L, "BV200"));

        VideoModel secondPart = playing(13L, 100L, "BV100");
        assertEquals(0, UgcEpisodes.indexOfVideo(season, secondPart));
        assertTrue(UgcEpisodes.isSameVideo(secondPart, season.get(0)));
        assertFalse(UgcEpisodes.isSameVideo(secondPart, season.get(1)));
    }

    private static VideoModel playing(long cid, long aid, String bvid) {
        VideoModel model = new VideoModel();
        model.setCid(cid);
        model.setAid(aid);
        if (bvid != null) {
            model.setBvid(bvid);
        }
        return model;
    }

    private static UgcEpisodeModel video(long cid, long aid, String bvid) {
        return newEpisode(cid, aid, bvid, "第" + cid + "集");
    }

    private static UgcEpisodeModel newEpisode(long cid, long aid, String bvid, String title) {
        UgcEpisodeModel episode = new UgcEpisodeModel();
        episode.setCid(cid);
        episode.setAid(aid);
        if (bvid != null) {
            episode.setBvid(bvid);
        }
        episode.setTitle(title);
        return episode;
    }

    private static List<UgcEpisodeModel> episodes(UgcEpisodeModel... items) {
        List<UgcEpisodeModel> group = new ArrayList<>();
        for (UgcEpisodeModel item : items) {
            group.add(item);
        }
        UgcSectionModel section = new UgcSectionModel();
        section.setEpisodes(group);
        List<UgcSectionModel> sections = new ArrayList<>();
        sections.add(section);
        UgcSeriesModel series = new UgcSeriesModel();
        series.setSections(sections);
        return UgcEpisodes.flatten(series);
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
}
