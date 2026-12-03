package com.xx.blbl.playback;

/**
 * Which player item {@code ui.fragment.u.Y} starts after the DASH track is chosen.
 *
 * <p>Mirrors the release bytecode of the pinned APK. The merged branch is the only one that skips
 * the video-only branch, and either started video branch skips the {@code durl} segment list.
 * Without a DASH video the list is entered directly, and with a video it is only reached when no
 * player exists, so segment playback needs the video model to be missing. An entered empty list
 * ends {@code Y} before the common UI/danmaku/debug finalization; every other outcome runs that
 * finalization exactly once.
 *
 * <p>Resume handling follows the bytecode, not the flattened source: the merged branch resets the
 * saved position only when it is set and {@code t0} does not suppress it, while the video-only and
 * segment branches reset it whenever it is set. The video branch resets it even when the player is
 * missing, because the bytecode only guards the seek call on the player, not the reset. The caller
 * seeks to the saved position before setting it back to {@code 1}.
 */
public final class DashPlaybackFlow {

    /** The single item handed to the player, if any. */
    public enum Source {
        /** Video and audio as one merged media item. */
        MERGED,
        /** The chosen video track without audio. */
        VIDEO_ONLY,
        /** The {@code durl} segment playlist. */
        SEGMENTS,
        /** Nothing is started; go straight to the finalization. */
        NONE
    }

    /** The decision for one {@code Y} invocation. */
    public static final class Plan {

        public final Source source;

        /** Whether the saved position is reset to {@code 1} (after an optional seek). */
        public final boolean resume;

        /** Whether the multi-window time bar is enabled (only the segment branch does this). */
        public final boolean showMultiWindowTimeBar;

        /** Whether {@code Y} returns before the common finalization. */
        public final boolean earlyReturn;

        Plan(Source source, boolean resume, boolean showMultiWindowTimeBar, boolean earlyReturn) {
            this.source = source;
            this.resume = resume;
            this.showMultiWindowTimeBar = showMultiWindowTimeBar;
            this.earlyReturn = earlyReturn;
        }

        /** Whether the common UI/danmaku/debug finalization runs (exactly once). */
        public boolean finishesPlayer() {
            return !earlyReturn;
        }
    }

    private DashPlaybackFlow() {
    }

    /**
     * @param hasVideo       a DASH video track was selected
     * @param hasAudio       {@code e()} returned an audio URL
     * @param hasSegments    {@code eVar.p} is not null
     * @param segmentsEmpty  {@code eVar.p} is empty (only meaningful with {@code hasSegments})
     * @param hasPlayer      the ExoPlayer instance exists
     * @param resumeSet      the saved position {@code eVar.d0} is non-zero
     * @param resumeBlocked  {@code eVar.t0} suppresses the merged-branch resume
     */
    public static Plan plan(boolean hasVideo, boolean hasAudio, boolean hasSegments,
            boolean segmentsEmpty, boolean hasPlayer, boolean resumeSet, boolean resumeBlocked) {
        boolean merged = hasVideo && hasAudio && hasPlayer;
        boolean videoOnly = hasVideo && !merged && hasPlayer;
        boolean videoBranch = hasVideo && !merged;
        boolean segmentsEntered = hasSegments && !(hasVideo && hasPlayer);
        boolean segments = segmentsEntered && !segmentsEmpty;
        boolean earlyReturn = segmentsEntered && segmentsEmpty;
        boolean resume = resumeSet && ((merged && !resumeBlocked) || videoBranch || segments);
        Source source;
        if (merged) {
            source = Source.MERGED;
        } else if (videoOnly) {
            source = Source.VIDEO_ONLY;
        } else if (segments) {
            source = Source.SEGMENTS;
        } else {
            source = Source.NONE;
        }
        return new Plan(source, resume, segments, earlyReturn);
    }
}
