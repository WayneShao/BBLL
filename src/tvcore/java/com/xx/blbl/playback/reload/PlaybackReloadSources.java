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

    /** Whether {@code info} will install a DASH single-window source rather than DURL segments. */
    public static boolean isDashDestination(PlayInfoModel info) {
        if (info == null) {
            return false;
        }
        DashInfoModel dash = info.getDash();
        return hasPlayableDashVideo(dash != null ? dash.getVideo() : null);
    }

    /** Number of ExoPlayer windows {@code info} will install, or {@code 0} if not installable. */
    public static int windowCount(PlayInfoModel info) {
        if (info == null) {
            return 0;
        }
        if (isDashDestination(info)) {
            return 1;
        }
        List<VideoSegmentModel> durl = info.getDurl();
        return hasPlayableSegments(durl) ? durl.size() : 0;
    }

    /**
     * Known total duration (ms) advertised by {@code info}, or
     * {@link PlaybackReloadPolicy#UNKNOWN_DURATION} when the duration is missing/unbounded.
     *
     * <p>When both a rounded second-level DASH duration and a millisecond {@code timelength}
     * are present, the conservative minimum is returned so a reload target past the exact
     * millisecond end (e.g. {@code timelength=40200} with rounded {@code dash.duration=41})
     * cannot slip past the EOF guard.
     */
    public static long knownTotalDurationMs(PlayInfoModel info) {
        if (info == null) {
            return PlaybackReloadPolicy.UNKNOWN_DURATION;
        }
        long timelength = info.getTimelength();
        if (isDashDestination(info)) {
            DashInfoModel dash = info.getDash();
            long dashDurationSec = dash != null ? dash.getDuration() : 0L;
            long dashDurationMs = dashDurationSec > 0L
                    ? (dashDurationSec > Long.MAX_VALUE / 1000L ? Long.MAX_VALUE : dashDurationSec * 1000L)
                    : PlaybackReloadPolicy.UNKNOWN_DURATION;
            if (dashDurationMs > 0L && timelength > 0L) {
                return Math.min(dashDurationMs, timelength);
            }
            if (dashDurationMs > 0L) {
                return dashDurationMs;
            }
            return timelength > 0L ? timelength : PlaybackReloadPolicy.UNKNOWN_DURATION;
        }
        List<VideoSegmentModel> durl = info.getDurl();
        if (!hasPlayableSegments(durl)) {
            return PlaybackReloadPolicy.UNKNOWN_DURATION;
        }
        long sum = 0L;
        for (VideoSegmentModel segment : durl) {
            long length = segment.getLength();
            if (length <= 0L) {
                return timelength > 0L ? timelength : PlaybackReloadPolicy.UNKNOWN_DURATION;
            }
            sum += length;
        }
        if (sum > 0L && timelength > 0L) {
            return Math.min(sum, timelength);
        }
        return sum > 0L ? sum : PlaybackReloadPolicy.UNKNOWN_DURATION;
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
     * Every segment is present, has a URL, and has a valid duration.
     *
     * <p>{@code u.Y} builds one media item per element from {@code getUrl()}, so an empty or
     * null element is not a partial playlist: the whole answer is unusable. For a multi-segment
     * DURL list every segment still needs a positive {@code length} so segment boundaries are
     * known; for a single-segment DURL, a missing length ({@code 0}) is allowed because
     * {@code BbllMediaSources#clipSegment} leaves non-positive lengths unclipped and window 0
     * requires no preceding segment duration. Negative lengths remain rejected.
     */
    static boolean hasPlayableSegments(List<VideoSegmentModel> segments) {
        if (segments == null || segments.isEmpty()) {
            return false;
        }
        boolean singleSegment = segments.size() == 1;
        for (VideoSegmentModel segment : segments) {
            if (segment == null) {
                return false;
            }
            if (!QualitySelection.hasText(segment.getUrl())) {
                return false;
            }
            long length = segment.getLength();
            if (length < 0L || (length == 0L && !singleSegment)) {
                return false;
            }
        }
        return true;
    }
}
