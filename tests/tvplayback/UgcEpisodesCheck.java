package com.xx.blbl.playback;

import com.xx.blbl.model.series.UgcEpisodeModel;
import com.xx.blbl.model.series.UgcSectionModel;
import com.xx.blbl.model.series.UgcSeriesModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.model.video.VideoPvModel;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Checks the flat collection view used by the detail rail, the previous/next
 * buttons and the in-player chooser.
 *
 * <p>{@code UgcEpisodesCheck} is not wired into a Gradle exec task (the build
 * files are owned elsewhere); {@link PreviousEpisodeCheck} calls
 * {@link #verify()} so the registered playback check still exercises it.</p>
 */
public final class UgcEpisodesCheck {

    public static void main(String[] args) {
        verify();
        System.out.println("UgcEpisodesCheck OK (empty groups skipped, season order kept, "
                + "CID restore, section lookup, cross-group next, page ownership, "
                + "reverse season-end/page mix, page cursor by CID)");
    }

    static void verify() {
        UgcEpisodeModel a = episode(1001, "BVA", 11, "A");
        UgcEpisodeModel b = episode(1002, "BVB", 12, "B");
        UgcEpisodeModel c = episode(1003, "BVC", 13, "C");
        UgcEpisodeModel d = episode(1004, "BVD", 14, "D");

        UgcSectionModel nullGroup = new UgcSectionModel();
        UgcSectionModel first = section(a);
        UgcSectionModel blankGroup = new UgcSectionModel();
        blankGroup.setTitle("empty");
        blankGroup.setEpisodes(Collections.<UgcEpisodeModel>emptyList());
        UgcSectionModel second = section(b, c);
        UgcSectionModel third = section(d);
        List<UgcSectionModel> sections =
                Arrays.asList(nullGroup, first, blankGroup, second, third);
        UgcSeriesModel series = new UgcSeriesModel();
        series.setSections(sections);

        List<UgcEpisodeModel> flat = UgcEpisodes.flatten(series);
        check(flat.size() == 4);
        check(flat.get(0) == a && flat.get(1) == b && flat.get(2) == c && flat.get(3) == d);
        check(UgcEpisodes.flatten(sections).size() == 4);
        check(UgcEpisodes.flatten((UgcSeriesModel) null).isEmpty());
        check(UgcEpisodes.flatten((List<UgcSectionModel>) null).isEmpty());
        check(UgcEpisodes.flatten(Collections.singletonList(nullGroup)).isEmpty());

        check(UgcEpisodes.indexOfCid(flat, 1001) == 0);
        check(UgcEpisodes.indexOfCid(flat, 1003) == 2);
        check(UgcEpisodes.indexOfCid(flat, 1004) == 3);
        check(UgcEpisodes.indexOfCid(flat, 9999) == -1);
        check(UgcEpisodes.indexOfCid(flat, 0) == -1);
        check(UgcEpisodes.indexOfCid(Collections.<UgcEpisodeModel>emptyList(), 1001) == -1);

        VideoModel stale = new VideoModel();
        stale.setCid(1003);
        check(UgcEpisodes.currentIndex(flat, 0, stale) == 2);
        check(UgcEpisodes.currentIndex(flat, 3, stale) == 2);
        VideoModel unknown = new VideoModel();
        check(UgcEpisodes.currentIndex(flat, 3, unknown) == 3);
        check(UgcEpisodes.currentIndex(flat, 9, unknown) == -1);
        check(UgcEpisodes.currentIndex(Collections.<UgcEpisodeModel>emptyList(), 3, unknown) == -1);

        check(UgcEpisodes.sectionIndexAt(sections, 0) == 1);
        check(UgcEpisodes.sectionIndexAt(sections, 1) == 3);
        check(UgcEpisodes.sectionIndexAt(sections, 2) == 3);
        check(UgcEpisodes.sectionIndexAt(sections, 3) == 4);
        check(UgcEpisodes.sectionIndexAt(sections, 4) == -1);
        check(UgcEpisodes.sectionIndexAt(sections, -1) == -1);
        check(UgcEpisodes.sectionIndexAt(null, 0) == -1);

        // The next button reads the same flat index, so it crosses section edges.
        check(flat.get(UgcEpisodes.indexOfCid(flat, 1002) + 1) == c);
        check(flat.get(UgcEpisodes.indexOfCid(flat, 1003) + 1) == d);
        check(UgcEpisodes.indexOfCid(flat, 1004) + 1 == flat.size());

        // A multipart page CID belongs to the pages even when the caller's
        // season index points at an episode, and a CID in both collections
        // keeps the season first (the shipped priority).
        UgcSeriesModel scenario = new UgcSeriesModel();
        scenario.setSections(Arrays.asList(
                section(episode(11, "BV11", 11, "season page 1")),
                section(episode(21, "BV21", 21, "season 2"), episode(22, "BV22", 22, "season 3"))));
        List<UgcEpisodeModel> scenarioEpisodes = UgcEpisodes.flatten(scenario);
        check(scenarioEpisodes.size() == 3);

        List<VideoPvModel> pages = Arrays.asList(page(11), page(12), page(13));
        // The old index-only advance used the season list at index 1 + 1, i.e.
        // cid 22, while the actual next item is page cid 13.
        check(scenarioEpisodes.get(2).getCid() == 22);
        VideoModel p2 = new VideoModel();
        p2.setCid(12);
        check(UgcEpisodes.owner(scenarioEpisodes, pages, p2) == UgcEpisodes.OWNER_PAGES);
        UgcEpisodes.Next pageNext = UgcEpisodes.next(scenarioEpisodes, pages, p2, 1);
        check(pageNext.kind == UgcEpisodes.Next.PAGE && pageNext.index == 2);

        VideoModel both = new VideoModel();
        both.setCid(11);
        check(UgcEpisodes.owner(scenarioEpisodes, pages, both) == UgcEpisodes.OWNER_EPISODES);
        // A CID in both collections is a part first: the pages are the inner
        // cursor, so P1 continues with P2 before the collection entry.
        UgcEpisodes.Next bothNext = UgcEpisodes.next(scenarioEpisodes, pages, both, 0);
        check(bothNext.kind == UgcEpisodes.Next.PAGE && bothNext.index == 1);

        VideoModel unknownCid = new VideoModel();
        unknownCid.setCid(999);
        check(UgcEpisodes.owner(scenarioEpisodes, pages, unknownCid) == UgcEpisodes.OWNER_UNKNOWN);
        UgcEpisodes.Next fallbackNext = UgcEpisodes.next(scenarioEpisodes, pages, unknownCid, 1);
        check(fallbackNext.kind == UgcEpisodes.Next.EPISODE && fallbackNext.index == 2);
        check(UgcEpisodes.next(scenarioEpisodes, pages, unknownCid, -1).kind == UgcEpisodes.Next.NONE);

        VideoModel lastPage = new VideoModel();
        lastPage.setCid(13);
        check(UgcEpisodes.next(scenarioEpisodes, pages, lastPage, 1).kind
                == UgcEpisodes.Next.PAGE_END);
        check(UgcEpisodes.next(scenarioEpisodes, pages, new VideoModel(), 1).kind
                == UgcEpisodes.Next.EPISODE);
        check(UgcEpisodes.indexOfPageCid(pages, 13) == 2);
        check(UgcEpisodes.indexOfPageCid(pages, 99) == -1);
        check(UgcEpisodes.indexOfPageCid(null, 11) == -1);

        // Reverse mix: the CID is the season's last episode and also the first
        // page. The season has no next, so the page cursor must be found by the
        // CID; the caller's X=1 is a season index and would skip page 22.
        UgcSeriesModel reverse = new UgcSeriesModel();
        reverse.setSections(Arrays.asList(
                section(episode(11, "BV11", 11, "season 1")),
                section(episode(21, "BV21", 21, "season 2"))));
        List<UgcEpisodeModel> reverseEpisodes = UgcEpisodes.flatten(reverse);
        List<VideoPvModel> reversePages = Arrays.asList(page(21), page(22), page(23));
        VideoModel seasonEndPage = new VideoModel();
        seasonEndPage.setCid(21);
        check(UgcEpisodes.owner(reverseEpisodes, reversePages, seasonEndPage)
                == UgcEpisodes.OWNER_EPISODES);
        UgcEpisodes.Next reverseNext =
                UgcEpisodes.next(reverseEpisodes, reversePages, seasonEndPage, 1);
        check(reverseNext.kind == UgcEpisodes.Next.PAGE && reverseNext.index == 1);
        check(UgcEpisodes.pageCursor(reversePages, seasonEndPage, 1) == 0);
        VideoModel noPageCid = new VideoModel();
        noPageCid.setCid(999);
        check(UgcEpisodes.pageCursor(reversePages, noPageCid, 2) == 2);
        check(UgcEpisodes.pageCursor(reversePages, noPageCid, 9) == -1);
    }

    private static VideoPvModel page(long cid) {
        VideoPvModel page = new VideoPvModel();
        page.setCid(cid);
        page.setPart("P" + cid);
        return page;
    }

    private static UgcEpisodeModel episode(long cid, String bvid, long aid, String title) {
        UgcEpisodeModel episode = new UgcEpisodeModel();
        episode.setCid(cid);
        episode.setBvid(bvid);
        episode.setAid(aid);
        episode.setTitle(title);
        return episode;
    }

    private static UgcSectionModel section(UgcEpisodeModel... episodes) {
        UgcSectionModel section = new UgcSectionModel();
        section.setEpisodes(Arrays.asList(episodes));
        return section;
    }

    private static void check(boolean condition) {
        if (!condition) {
            throw new AssertionError();
        }
    }
}
