package com.xx.blbl.playback.reload;

import com.xx.blbl.model.player.DashInfoModel;
import com.xx.blbl.model.player.DashMediaModel;
import com.xx.blbl.model.player.PlayInfoModel;
import com.xx.blbl.model.player.VideoSegmentModel;
import com.xx.blbl.playback.QualitySelection;
import java.util.List;

/**
 * Whether a reload answer can install a source at all.
 *
 * <p>A manual reload must be all-or-nothing. The play-info response is only
 * useful when it carries something the player can actually open: a DASH video
 * track with a base or backup URL, or a complete {@code durl} list whose every
 * element has a URL and a positive length. Anything else has to be dropped
 * <em>before</em> {@code o5.e#applyReload} replaces {@code x0}/{@code v}/{@code w}/{@code p}
 * and before {@code u.Y} rebuilds the quality/codec/audio menus from it;
 * otherwise a dead answer would erase the tracks that are playing, and a
 * {@code durl} null element would additionally throw while the segment playlist
 * is built. The contract of a failed reload is to keep the current stream
 * untouched.
 *
 * <p>The DASH check delegates to {@link QualitySelection#firstPlayableUrl}
 * because it already tolerates null base URLs and null/empty backup entries, and
 * matches the URL the selector will later hand to the player.
 */
public final class PlaybackReloadSources {

    private PlaybackReloadSources() {
    }

    /** @return whether the response carries a stream that can be installed as-is */
    public static boolean installable(PlayInfoModel info) {
        if (info == null) {
            return false;
        }
        DashInfoModel dash = info.getDash();
        if (hasPlayableDashVideo(dash != null ? dash.getVideo() : null)) {
            return true;
        }
        return hasPlayableSegments(info.getDurl());
    }

    /** At least one DASH video track resolves to a URL the player can open. */
    static boolean hasPlayableDashVideo(List<DashMediaModel> videos) {
        if (videos == null) {
            return false;
        }
        for (DashMediaModel video : videos) {
            if (QualitySelection.firstPlayableUrl(video) != null) {
                return true;
            }
        }
        return false;
    }

    /**
     * Every segment is present, has a URL and can be clipped to a real duration.
     *
     * <p>{@code u.Y} builds one media item per element from {@code getUrl()} and
     * ignores the segment backup URLs, so an empty or null element is not a
     * partial playlist: the whole answer is unusable. The element's {@code length}
     * is not optional either: {@code Y} wraps it in
     * {@code BbllMediaSources#clipSegment}, which multiplies by 1000 and uses it as
     * the clip end. A missing (Gson leaves the field at 0) or negative length
     * would therefore install a zero/impossible duration for that segment — the
     * stream would replace the playing one and show nothing. Unlike a segment
     * list, a DASH answer does not depend on these lengths.
     */
    static boolean hasPlayableSegments(List<VideoSegmentModel> segments) {
        if (segments == null || segments.isEmpty()) {
            return false;
        }
        for (VideoSegmentModel segment : segments) {
            if (segment == null) {
                return false;
            }
            if (!QualitySelection.hasText(segment.getUrl())) {
                return false;
            }
            if (segment.getLength() <= 0L) {
                return false;
            }
        }
        return true;
    }
}
