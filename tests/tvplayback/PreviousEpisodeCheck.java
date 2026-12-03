package com.xx.blbl.playback;

import com.xx.blbl.model.episode.EpisodeModel;
import com.xx.blbl.model.series.UgcEpisodeModel;
import com.xx.blbl.model.series.UgcSectionModel;
import com.xx.blbl.model.series.UgcSeriesModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.model.video.VideoPvModel;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class PreviousEpisodeCheck {
    public static void main(String[] args) {
        // The helper checks run first so this registered task also covers them.
        UgcEpisodesCheck.verify();

        UgcEpisodeModel a = ugc(1001, "BVA", 11, "A");
        UgcEpisodeModel b = ugc(1002, "BVB", 12, "B");
        UgcEpisodeModel c = ugc(1003, "BVC", 13, "C");
        UgcEpisodeModel d = ugc(1004, "BVD", 14, "D");
        UgcSectionModel blank = new UgcSectionModel();
        UgcSectionModel first = ugcSection(a);
        UgcSectionModel empty = ugcSection();
        UgcSectionModel second = ugcSection(b, c);
        UgcSectionModel third = ugcSection(d);
        UgcSeriesModel series = new UgcSeriesModel();
        series.setSections(Arrays.asList(blank, first, empty, second, third));

        VideoPvModel p1 = new VideoPvModel(); p1.setCid(301);
        VideoPvModel p2 = new VideoPvModel(); p2.setCid(302);
        List<VideoPvModel> pages = Arrays.asList(p1, p2);

        // PGC keeps its single-list behaviour.
        EpisodeModel e0 = new EpisodeModel();
        e0.setCid(101); e0.setBvid("season0"); e0.setAid(102); e0.setId(103);
        EpisodeModel e1 = new EpisodeModel();
        e1.setCid(201); e1.setBvid("season1"); e1.setAid(202); e1.setId(203);
        VideoModel pgc = new VideoModel();
        pgc.setTitle("pgc");
        check(PreviousEpisode.select(1, 2, pgc, Arrays.asList(e0, e1), series, pages)
                == PreviousEpisode.EPISODE);
        check(pgc.getCid() == 201 && pgc.getBvid().equals("season1") && pgc.getAid() == 202
                && pgc.getEpid() == 203 && pgc.getTitle().equals("pgc"));
        check(PreviousEpisode.select(1, 3, pgc, Arrays.asList(e0, e1), series, pages)
                == PreviousEpisode.NONE);
        check(PreviousEpisode.select(1, 1, null, Collections.singletonList(e0), series, pages)
                == PreviousEpisode.EPISODE);

        // The playing CID wins over a stale index, so an episode in a later
        // section still finds the previous episode across the section edge.
        VideoModel fromC = new VideoModel();
        fromC.setTitle("current");
        fromC.setCid(1003);
        check(PreviousEpisode.select(0, 0, fromC, null, series, pages) == PreviousEpisode.EPISODE);
        check(fromC.getCid() == 1002 && fromC.getBvid().equals("BVB") && fromC.getAid() == 12
                && fromC.getTitle().equals("B") && fromC.getEpid() == 0);

        VideoModel fromD = new VideoModel();
        fromD.setCid(1004);
        check(PreviousEpisode.select(0, 0, fromD, null, series, pages) == PreviousEpisode.EPISODE);
        check(fromD.getCid() == 1003 && fromD.getTitle().equals("C"));

        // Same CID at the very start of the collection: no previous episode.
        VideoModel firstEpisode = new VideoModel();
        firstEpisode.setTitle("keep");
        firstEpisode.setCid(1001);
        check(PreviousEpisode.select(0, 3, firstEpisode, null, series, pages) == PreviousEpisode.NONE);
        check(firstEpisode.getCid() == 1001 && firstEpisode.getTitle().equals("keep"));

        // Unknown CID: the caller's flat index is the fallback.
        VideoModel unstamped = new VideoModel();
        unstamped.setTitle("keep");
        check(PreviousEpisode.select(0, 2, unstamped, null, series, pages) == PreviousEpisode.EPISODE);
        check(unstamped.getCid() == 1002 && unstamped.getTitle().equals("B"));

        // Detached playing model still reports the selection.
        check(PreviousEpisode.select(0, 2, null, null, series, pages) == PreviousEpisode.EPISODE);
        check(PreviousEpisode.select(0, 0, null, null, series, pages) == PreviousEpisode.NONE);

        // No UGC season (or only empty sections) falls back to multipart pages.
        VideoModel multipart = new VideoModel();
        check(PreviousEpisode.select(0, 2, multipart, null, null, pages) == PreviousEpisode.PAGE);
        check(multipart.getCid() == 302);
        UgcSeriesModel emptySeason = new UgcSeriesModel();
        emptySeason.setSections(Arrays.asList(blank, empty));
        VideoModel emptyUgc = new VideoModel();
        check(PreviousEpisode.select(0, 2, emptyUgc, null, emptySeason, pages) == PreviousEpisode.PAGE);
        check(emptyUgc.getCid() == 302);
        // No CID and index 0 keeps the shipped "nothing before the first page".
        VideoModel emptyFirst = new VideoModel();
        check(PreviousEpisode.select(0, 0, emptyFirst, null, emptySeason, pages) == PreviousEpisode.NONE);
        // The CID that is page 3 wins over the stale index 0.
        check(PreviousEpisode.select(0, 0, emptyUgc, null, emptySeason, pages) == PreviousEpisode.PAGE);
        check(emptyUgc.getCid() == 301);
        check(PreviousEpisode.select(0, 3, emptyUgc, null, null, pages) == PreviousEpisode.NONE);
        check(PreviousEpisode.select(0, 1, null, null, null, Collections.singletonList(p1))
                == PreviousEpisode.PAGE);

        // A multipart page CID walks the pages even when the caller's index
        // points into the season: P2 (cid 12, index 1) goes back to P1 (cid 11)
        // instead of the first season episode.
        UgcEpisodeModel s11 = ugc(11, "BV11", 11, "season page 1");
        UgcSeriesModel pageSeason = new UgcSeriesModel();
        pageSeason.setSections(Arrays.asList(
                ugcSection(s11), ugcSection(ugc(21, "BV21", 21, "season 2"),
                        ugc(22, "BV22", 22, "season 3"))));
        VideoPvModel m1 = new VideoPvModel(); m1.setCid(11); m1.setPart("P1");
        VideoPvModel m2 = new VideoPvModel(); m2.setCid(12); m2.setPart("P2");
        VideoPvModel m3 = new VideoPvModel(); m3.setCid(13); m3.setPart("P3");
        List<VideoPvModel> pageList = Arrays.asList(m1, m2, m3);

        VideoModel onP2 = new VideoModel();
        onP2.setCid(12);
        check(PreviousEpisode.select(0, 1, onP2, null, pageSeason, pageList)
                == PreviousEpisode.PAGE);
        check(onP2.getCid() == 11);

        VideoModel onP3 = new VideoModel();
        onP3.setCid(13);
        check(PreviousEpisode.select(0, 1, onP3, null, pageSeason, pageList)
                == PreviousEpisode.PAGE);
        check(onP3.getCid() == 12);

        // CID in both collections keeps the season first: the first season
        // episode has no previous, even though page 11 has index 1 there.
        VideoModel onBoth = new VideoModel();
        onBoth.setCid(11);
        check(PreviousEpisode.select(0, 1, onBoth, null, pageSeason, pageList)
                == PreviousEpisode.NONE);
        check(onBoth.getCid() == 11);

        // Unknown CID keeps the shipped season-index fallback.
        VideoModel unknownCid = new VideoModel();
        unknownCid.setCid(999);
        check(PreviousEpisode.select(0, 1, unknownCid, null, pageSeason, pageList)
                == PreviousEpisode.EPISODE);
        check(unknownCid.getCid() == 11);

        // Reverse mix: the CID is the season's last episode and the first page.
        // Previous still follows the season (cid 11); the page index is not used
        // against the season list.
        UgcSeriesModel reverse = new UgcSeriesModel();
        reverse.setSections(Arrays.asList(
                ugcSection(ugc(11, "BV11", 11, "season 1")),
                ugcSection(ugc(21, "BV21", 21, "season 2"))));
        VideoPvModel r1 = new VideoPvModel(); r1.setCid(21); r1.setPart("P1");
        VideoPvModel r2 = new VideoPvModel(); r2.setCid(22); r2.setPart("P2");
        VideoPvModel r3 = new VideoPvModel(); r3.setCid(23); r3.setPart("P3");
        List<VideoPvModel> reversePages = Arrays.asList(r1, r2, r3);

        VideoModel onSeasonEnd = new VideoModel();
        onSeasonEnd.setCid(21);
        check(PreviousEpisode.select(0, 1, onSeasonEnd, null, reverse, reversePages)
                == PreviousEpisode.EPISODE);
        check(onSeasonEnd.getCid() == 11);

        // A page-only CID in the same lists steps back through the pages.
        VideoModel onReverseP2 = new VideoModel();
        onReverseP2.setCid(22);
        check(PreviousEpisode.select(0, 1, onReverseP2, null, reverse, reversePages)
                == PreviousEpisode.PAGE);
        check(onReverseP2.getCid() == 21);

        // Unknown modes stay inert.
        VideoModel untouched = new VideoModel();
        untouched.setCid(7);
        check(PreviousEpisode.select(2, 1, untouched, null, series, pages) == PreviousEpisode.NONE);
        check(untouched.getCid() == 7);

        System.out.println("PreviousEpisodeCheck OK (PGC, multi-section UGC, empty first "
                + "group, cross-group previous, same-CID restore, multipart, page ownership, "
                + "reverse page/season mix, invalid mode)");
    }

    private static UgcEpisodeModel ugc(long cid, String bvid, long aid, String title) {
        UgcEpisodeModel episode = new UgcEpisodeModel();
        episode.setCid(cid);
        episode.setBvid(bvid);
        episode.setAid(aid);
        episode.setTitle(title);
        return episode;
    }

    private static UgcSectionModel ugcSection(UgcEpisodeModel... episodes) {
        UgcSectionModel section = new UgcSectionModel();
        section.setEpisodes(Arrays.asList(episodes));
        return section;
    }

    private static void check(boolean condition) { if (!condition) throw new AssertionError(); }
}
