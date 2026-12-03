package com.xx.blbl.ui.adapter.detail.series;

import com.xx.blbl.model.episode.EpisodeModel;
import com.xx.blbl.model.episode.EpisodeStatModel;
import com.xx.blbl.model.episode.NewEpisodeInfoModel;
import com.xx.blbl.model.series.EpisodeProgressModel;
import com.xx.blbl.model.series.EpisodesDetailModel;
import com.xx.blbl.model.series.EpisodesRatingModel;
import com.xx.blbl.model.series.SeriesUserState;
import com.xx.blbl.ui.adapter.video.VideoTextFormat;
import java.util.List;

/**
 * Pure text/selection rules of the series header.
 *
 * <p>Direct port of the shipped header branch of {@code p031e5.j} (mode 2).
 * The shipped code built the subtitle from {@code new_ep.desc}, the rating and
 * the view/danmaku counters, and picked the "continue" episode from the
 * progress episode id. Keeping that logic here makes it testable without an
 * Android view tree; {@link SeriesHeaderHolder} only applies the results.</p>
 */
final class SeriesHeaderText {

    private SeriesHeaderText() {
    }

    /**
     * Shipped subtitle composition: new-episode description, then rating,
     * views and danmaku, each prefixed by {@code " | "}.
     */
    static String subtitle(EpisodesDetailModel detail) {
        NewEpisodeInfoModel newEpisode = detail.getNew_ep();
        String text = newEpisode != null ? "" + newEpisode.getDesc() : "";
        EpisodesRatingModel rating = detail.getRating();
        if (rating != null && rating.getScore() != null) {
            text = text + " | " + rating.getScore() + "\u5206";
        }
        EpisodeStatModel stat = detail.getStat();
        if (stat != null) {
            text = text + " | " + VideoTextFormat.playCount(stat.getViews())
                    + "\u6b21\u89c2\u770b | " + VideoTextFormat.playCount(stat.getDanmakus())
                    + "\u5f39\u5e55";
        }
        return text;
    }

    /**
     * Shipped {@code last_watch_} duration: whole minutes and seconds, both
     * zero-padded to two digits. Unlike a clock formatter this does not roll
     * minutes over into hours; the shipped header keeps {@code mm:ss}.
     */
    static String watchTime(long seconds) {
        long minutes = seconds / 60;
        long remainder = seconds % 60;
        String minuteText = minutes < 10 ? "0" + minutes : String.valueOf(minutes);
        String secondText = remainder < 10 ? "0" + remainder : String.valueOf(remainder);
        return minuteText + ":" + secondText;
    }

    /** Progress of the model, or {@code null} when the series has none. */
    static EpisodeProgressModel progress(EpisodesDetailModel detail) {
        SeriesUserState state = detail.getUser_status();
        return state != null ? state.getProgress() : null;
    }

    /**
     * Shipped continue-episode selection.
     *
     * <p>The shipped code picks with {@code kotlin.collections.l.M}, which is
     * {@code list.get(0)} (the <em>first</em> element); {@code l.Q} is the
     * last-element helper and is not used here. So without progress the header
     * starts at the first episode of the raw API list, and with progress it
     * uses the first episode whose id matches {@code last_ep_id}. The shipped
     * holder never clears its episode field at bind start, so a missing match
     * (and an empty/absent list) keeps {@code previous}; that stale retention
     * is reproduced here.</p>
     *
     * <p>Note the raw API order, not the reversed horizontal rail: the rail
     * binds {@code l.S(episodes)} (a reversed copy), while the header reads
     * {@code getEpisodes()} directly.</p>
     */
    static EpisodeModel lastEpisode(
            EpisodesDetailModel detail, EpisodeProgressModel progress, EpisodeModel previous) {
        List<EpisodeModel> episodes = detail.getEpisodes();
        if (progress == null) {
            return episodes == null || episodes.isEmpty()
                    ? previous : episodes.get(0);
        }
        if (episodes == null) {
            return previous;
        }
        for (EpisodeModel episode : episodes) {
            if (episode.getId() == progress.getLast_ep_id()) {
                return episode;
            }
        }
        return previous;
    }
}
