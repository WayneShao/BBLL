package com.xx.blbl.playback;

import com.xx.blbl.model.episode.EpisodeModel;
import com.xx.blbl.model.series.UgcEpisodeModel;
import com.xx.blbl.model.series.UgcSeriesModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.model.video.VideoPvModel;
import java.util.List;

/** Updates the playing model in place; only a multipart page also refreshes the page selector. */
public enum PreviousEpisode {
    NONE, EPISODE, PAGE;

    public static PreviousEpisode select(int mode, int currentIndex, VideoModel playing,
            List<EpisodeModel> season, UgcSeriesModel series,
            List<VideoPvModel> pages) {
        if (mode == 1) {
            if (currentIndex <= 0) return NONE;
            int previous = currentIndex - 1;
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

        // Every non-empty section contributes, so the previous episode may live
        // in an earlier section. The playing CID locates the current episode
        // even when the caller's index still belongs to another section.
        List<UgcEpisodeModel> episodes = UgcEpisodes.flatten(series);
        // A CID that is one of the video's pages and not a season episode walks
        // the pages: the caller's index is a page index there, not a season
        // index, so it must not pull the previous season episode instead.
        if (UgcEpisodes.owner(episodes, pages, playing) == UgcEpisodes.OWNER_PAGES) {
            int pageIndex = UgcEpisodes.indexOfPageCid(pages, playing.getCid());
            if (pageIndex <= 0) return NONE;
            if (playing != null) playing.setCid(pages.get(pageIndex - 1).getCid());
            return PAGE;
        }
        if (!episodes.isEmpty()) {
            int current = UgcEpisodes.currentIndex(episodes, currentIndex, playing);
            if (current >= 0) {
                int previous = current - 1;
                if (previous < 0) return NONE;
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

        if (currentIndex <= 0) return NONE;
        int previous = currentIndex - 1;
        if (pages == null || previous >= pages.size()) return NONE;
        if (playing != null) playing.setCid(pages.get(previous).getCid());
        return PAGE;
    }
}
