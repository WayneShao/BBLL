package com.xx.blbl.playback;

import com.xx.blbl.model.episode.EpisodeModel;
import com.xx.blbl.model.series.UgcEpisodeModel;
import com.xx.blbl.model.series.UgcSectionModel;
import com.xx.blbl.model.series.UgcSeriesModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.model.video.VideoPvModel;
import java.util.Arrays;
import java.util.Collections;

public final class PreviousEpisodeCheck {
    public static void main(String[] args) {
        EpisodeModel season = new EpisodeModel();
        season.setCid(101); season.setBvid("season"); season.setAid(102); season.setId(103);
        UgcEpisodeModel episode = new UgcEpisodeModel();
        episode.setCid(201); episode.setBvid("series"); episode.setAid(202); episode.setTitle("previous title");
        UgcSectionModel section = new UgcSectionModel();
        section.setEpisodes(Collections.singletonList(episode));
        UgcSeriesModel series = new UgcSeriesModel();
        series.setSections(Arrays.asList(section, section));
        VideoPvModel p1 = new VideoPvModel(); p1.setCid(301);
        VideoPvModel p2 = new VideoPvModel(); p2.setCid(302);
        VideoModel playing = new VideoModel(); playing.setTitle("current");

        check(PreviousEpisode.select(1, 1, playing, Collections.singletonList(season), series,
                Arrays.asList(p1,p2)) == PreviousEpisode.EPISODE);
        check(playing.getCid()==101 && playing.getBvid().equals("season") && playing.getAid()==102
                && playing.getEpid()==103 && playing.getTitle().equals("current"));
        check(PreviousEpisode.select(0, 1, playing, null, series, Arrays.asList(p1,p2)) == PreviousEpisode.EPISODE);
        check(playing.getCid()==201 && playing.getBvid().equals("series") && playing.getAid()==202
                && playing.getEpid()==103 && playing.getTitle().equals("previous title"));
        // The index is outside section zero; fall back to multipart, not the next section.
        check(PreviousEpisode.select(0, 2, playing, null, series, Arrays.asList(p1,p2)) == PreviousEpisode.PAGE);
        check(playing.getCid()==302 && playing.getAid()==202 && playing.getEpid()==103
                && playing.getBvid().equals("series") && playing.getTitle().equals("previous title"));
        check(PreviousEpisode.select(0, 1, playing, null, null, Arrays.asList(p1,p2)) == PreviousEpisode.PAGE);
        check(playing.getCid()==301);
        check(PreviousEpisode.select(0, 0, playing, null, series, Arrays.asList(p1,p2)) == PreviousEpisode.NONE);
        check(PreviousEpisode.select(1, 2, playing, Collections.singletonList(season), series,
                Arrays.asList(p1,p2)) == PreviousEpisode.NONE);
        check(PreviousEpisode.select(2, 1, playing, null, series, Arrays.asList(p1,p2)) == PreviousEpisode.NONE);
        check(playing.getCid()==301);
        check(PreviousEpisode.select(1, 1, null, Collections.singletonList(season), null, null) == PreviousEpisode.EPISODE);
        check(PreviousEpisode.select(0, 1, null, null, null, Collections.singletonList(p1)) == PreviousEpisode.PAGE);
        System.out.println("PreviousEpisodeCheck OK (season, collection, multipart, invalid and detached model)");
    }

    private static void check(boolean condition) { if (!condition) throw new AssertionError(); }
}
