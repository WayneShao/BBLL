package com.xx.blbl.playback;

import com.xx.blbl.model.episode.EpisodeModel;
import com.xx.blbl.model.series.UgcEpisodeModel;
import com.xx.blbl.model.series.UgcSectionModel;
import com.xx.blbl.model.series.UgcSeriesModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.model.video.VideoPvModel;
import java.util.List;

/** Updates the playing model in place; only a multipart page also refreshes the page selector. */
public enum PreviousEpisode {
    NONE, EPISODE, PAGE;

    public static PreviousEpisode select(int mode, int currentIndex, VideoModel playing,
            List<EpisodeModel> season, UgcSeriesModel series, List<VideoPvModel> pages) {
        if (currentIndex <= 0) return NONE;
        int previous = currentIndex - 1;
        if (mode == 1) {
            if (season == null || previous >= season.size()) return NONE;
            if (playing != null) {
                EpisodeModel item = season.get(previous);
                playing.setCid(item.getCid());
                playing.setBvid(item.getBvid());
                playing.setAid(item.getAid());
                playing.setEpid(item.getId());
            }
            return EPISODE;
        }
        if (mode != 0) return NONE;

        List<UgcSectionModel> sections = series == null ? null : series.getSections();
        if (sections != null && !sections.isEmpty()) {
            List<UgcEpisodeModel> episodes = sections.get(0).getEpisodes();
            if (episodes != null && previous < episodes.size()) {
                if (playing != null) {
                    UgcEpisodeModel item = episodes.get(previous);
                    playing.setCid(item.getCid());
                    playing.setBvid(item.getBvid());
                    playing.setAid(item.getAid());
                    playing.setTitle(item.getTitle());
                }
                return EPISODE;
            }
        }
        if (pages == null || previous >= pages.size()) return NONE;
        if (playing != null) playing.setCid(pages.get(previous).getCid());
        return PAGE;
    }
}
