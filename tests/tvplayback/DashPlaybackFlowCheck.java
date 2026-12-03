package com.xx.blbl.playback;

import com.xx.blbl.playback.DashPlaybackFlow.Plan;
import com.xx.blbl.playback.DashPlaybackFlow.Source;

/**
 * Behaviour checks for {@link DashPlaybackFlow}, the normalized playback decision of
 * {@code ui.fragment.u.Y}.
 *
 * <p>Exhausts every combination of the seven inputs and asserts the release policy: at most one
 * player item is started, the merged branch suppresses both the video-only and the segment
 * fallback, a started branch always suppresses the segment fallback, and the common
 * UI/danmaku/debug finalization (a single post) runs exactly once unless an empty segment list
 * ends {@code Y} early. The resume assertions preserve the bytecode asymmetry between the merged
 * branch ({@code d0 != 0 && !t0}), the video-only and segment branches ({@code d0 != 0}), and the
 * unconditional reset of {@code d0} even when no player is available to seek.
 *
 * <p>Run with {@code java -cp <classes> com.xx.blbl.playback.DashPlaybackFlowCheck}; it prints
 * {@code OK <n> checks} on success and exits non-zero with one {@code FAIL} line per broken check.
 */
public final class DashPlaybackFlowCheck {

    private static int checks;
    private static int failures;

    private DashPlaybackFlowCheck() {
    }

    public static void main(String[] args) {
        for (int mask = 0; mask < 128; mask++) {
            boolean hasVideo = (mask & 1) != 0;
            boolean hasAudio = (mask & 2) != 0;
            boolean hasSegments = (mask & 4) != 0;
            boolean segmentsEmpty = (mask & 8) != 0;
            boolean hasPlayer = (mask & 16) != 0;
            boolean resumeSet = (mask & 32) != 0;
            boolean resumeBlocked = (mask & 64) != 0;
            verifyEveryCombination(
                    hasVideo, hasAudio, hasSegments, segmentsEmpty, hasPlayer, resumeSet, resumeBlocked);
        }
        namedCases();
        if (failures != 0) {
            System.out.println("FAILED " + failures + " of " + checks + " checks");
            System.exit(1);
        }
        System.out.println("OK " + checks + " checks");
    }

    private static void verifyEveryCombination(boolean hasVideo, boolean hasAudio, boolean hasSegments,
            boolean segmentsEmpty, boolean hasPlayer, boolean resumeSet, boolean resumeBlocked) {
        String context = describe(
                hasVideo, hasAudio, hasSegments, segmentsEmpty, hasPlayer, resumeSet, resumeBlocked);
        Plan plan = DashPlaybackFlow.plan(
                hasVideo, hasAudio, hasSegments, segmentsEmpty, hasPlayer, resumeSet, resumeBlocked);

        check(plan != null, context + ": plan exists");
        if (plan == null) {
            return;
        }

        // The branch preconditions, derived from the bytecode.
        boolean merged = hasVideo && hasAudio && hasPlayer;
        boolean videoOnly = hasVideo && !merged && hasPlayer;
        boolean segmentsEntered = hasSegments && !(hasVideo && hasPlayer);
        boolean segments = segmentsEntered && !segmentsEmpty;
        boolean earlyReturn = segmentsEntered && segmentsEmpty;

        same(merged ? Source.MERGED : videoOnly ? Source.VIDEO_ONLY : segments ? Source.SEGMENTS
                : Source.NONE, plan.source, context + ": branch selection");
        check(plan.earlyReturn == earlyReturn, context + ": early return only on an empty segment list");

        // At most one playback start, and the segment fallback never follows a started branch.
        int plays = 0;
        if (plan.source == Source.MERGED || plan.source == Source.VIDEO_ONLY) {
            plays++;
        }
        if (plan.source == Source.SEGMENTS && hasPlayer) {
            plays++;
        }
        check(plays <= 1, context + ": no double play");
        check(plan.source != Source.SEGMENTS || (!merged && !videoOnly),
                context + ": segment fallback does not follow a started branch");
        check(plan.source != Source.VIDEO_ONLY || !merged, context + ": merged never replays video-only");
        check(plan.source != Source.VIDEO_ONLY || !hasAudio,
                context + ": video-only only when there is no audio track");
        check(plan.source != Source.MERGED || (hasVideo && hasAudio && hasPlayer),
                context + ": merged needs video, audio and a player");

        // Exactly one common finalization/post unless the empty segment list aborts Y.
        check(plan.finishesPlayer() == !plan.earlyReturn, context + ": finalization matches early return");
        int posts = plan.finishesPlayer() ? 1 : 0;
        same(plan.earlyReturn ? 0 : 1, posts, context + ": a single postDelayed");
        check(!plan.earlyReturn || !(plan.source == Source.MERGED || plan.source == Source.VIDEO_ONLY),
                context + ": nothing played before an early return");
        check(!plan.earlyReturn || (hasSegments && segmentsEmpty),
                context + ": early return needs a present empty segment list");

        // Time bar follows the branch that actually ran.
        check(plan.showMultiWindowTimeBar == (plan.source == Source.SEGMENTS),
                context + ": multi-window time bar only for segments");

        // Resume policy: the merged branch honours t0, the others only need d0 != 0, and the reset
        // happens even when the player is missing (the seek call is what needs the player).
        boolean expectedResume =
                resumeSet && ((merged && !resumeBlocked) || (hasVideo && !merged) || segments);
        same(expectedResume, plan.resume, context + ": resume reset matches the branch");
        check(!plan.resume || resumeSet, context + ": reset needs a saved position");
        if (merged && resumeSet && resumeBlocked) {
            check(!plan.resume, context + ": merged respects the t0 guard");
        }
        if (videoOnly && resumeSet) {
            check(plan.resume, context + ": video-only resets without the t0 guard");
        }
        if (plan.source == Source.SEGMENTS && resumeSet) {
            check(plan.resume, context + ": segments reset without the t0 guard");
        }
        int seeks = plan.resume && hasPlayer ? 1 : 0;
        int resets = plan.resume ? 1 : 0;
        check(seeks <= resets, context + ": reset happens even without a seek");
        check(!plan.resume || hasVideo || plan.source == Source.SEGMENTS,
                context + ": only the video branch and an entered segment list touch the saved position");
        check(plan.source != Source.SEGMENTS || !(hasVideo && hasPlayer),
                context + ": segments are unreachable while a video branch can start");
    }

    private static void namedCases() {
        // DASH video + audio: one merged item, never a second video-only start.
        Plan merged = DashPlaybackFlow.plan(true, true, false, false, true, true, false);
        same(Source.MERGED, merged.source, "merged track first");
        same(true, merged.resume, "merged resets a saved position");
        same(false, merged.earlyReturn, "merged finalizes once");

        // The same data with t0 set keeps the saved position untouched for the merged branch.
        Plan mergedGuarded = DashPlaybackFlow.plan(true, true, false, false, true, true, true);
        same(Source.MERGED, mergedGuarded.source, "t0 does not change the merged branch");
        same(false, mergedGuarded.resume, "t0 suppresses the merged resume");

        // A video-only stream resumes even when t0 is set (no merged attempt happened).
        Plan videoOnly = DashPlaybackFlow.plan(true, false, false, false, true, true, true);
        same(Source.VIDEO_ONLY, videoOnly.source, "video-only without audio");
        same(true, videoOnly.resume, "video-only has no t0 guard");

        // Merged success must beat a present durl playlist.
        Plan mergedBeatsSegments = DashPlaybackFlow.plan(true, true, true, false, true, false, false);
        same(Source.MERGED, mergedBeatsSegments.source, "merged skips the segment fallback");
        same(false, mergedBeatsSegments.showMultiWindowTimeBar, "merged does not enable the time bar");

        // Merged cannot start without a player, so durl becomes the fallback and still resets d0.
        Plan durlFallback = DashPlaybackFlow.plan(true, true, true, false, false, true, false);
        same(Source.SEGMENTS, durlFallback.source, "durl used when no player exists");
        same(true, durlFallback.showMultiWindowTimeBar, "segment fallback enables the time bar");
        same(true, durlFallback.resume, "segment fallback resets the saved position without seeking");
        same(false, durlFallback.earlyReturn, "segment fallback still finalizes");

        // Video-only success skips the segments entirely, even an empty list.
        Plan videoOnlySkipsEmptySegments = DashPlaybackFlow.plan(true, false, true, true, true, false, false);
        same(Source.VIDEO_ONLY, videoOnlySkipsEmptySegments.source, "video-only skips empty segments");
        same(false, videoOnlySkipsEmptySegments.earlyReturn, "played video does not return early");

        // Without a DASH video the durl list is entered directly, even when a player exists.
        Plan segmentsOnly = DashPlaybackFlow.plan(false, false, true, false, true, true, false);
        same(Source.SEGMENTS, segmentsOnly.source, "segments play when no DASH video exists");
        same(true, segmentsOnly.showMultiWindowTimeBar, "segments-only enables the time bar");
        same(true, segmentsOnly.resume, "segments-only resets the saved position");
        same(true, segmentsOnly.finishesPlayer(), "segments-only finalizes once");

        // With video and a player a video branch always starts, so the durl list is skipped.
        Plan videoSkipsSegments = DashPlaybackFlow.plan(true, false, true, false, true, false, false);
        same(Source.VIDEO_ONLY, videoSkipsSegments.source, "video-only beats a durl list");
        same(false, videoSkipsSegments.showMultiWindowTimeBar, "no time bar after a started video");

        // With video but no player the durl list is reached after the failed video branch.
        Plan noPlayerSegments = DashPlaybackFlow.plan(true, true, true, false, false, true, false);
        same(Source.SEGMENTS, noPlayerSegments.source, "durl reached when the video branch cannot start");
        same(true, noPlayerSegments.resume, "durl resets the saved position without a seek");

        // Missing data: no video and no segments still reaches the common finalization once.
        Plan nothing = DashPlaybackFlow.plan(false, true, false, false, true, true, false);
        same(Source.NONE, nothing.source, "no source when video and segments are missing");
        same(false, nothing.earlyReturn, "missing data still finalizes");
        same(true, nothing.finishesPlayer(), "missing data posts once");
        same(false, nothing.resume, "nothing to reset when no branch ran");

        // A present but empty durl playlist with nothing started aborts Y before finalization.
        Plan emptySegments = DashPlaybackFlow.plan(false, false, true, true, true, true, false);
        same(Source.NONE, emptySegments.source, "empty segment list has no source");
        same(true, emptySegments.earlyReturn, "empty segment list returns early");
        same(false, emptySegments.finishesPlayer(), "empty segment list skips the finalization post");
        same(false, emptySegments.resume, "empty segment list with no video does not touch d0");

        // The video-only branch ran first (no player), so the empty segment list still resets d0
        // before Y returns; this is the bytecode order, not a double finalization.
        Plan emptySegmentsAfterVideo = DashPlaybackFlow.plan(true, false, true, true, false, true, false);
        same(Source.NONE, emptySegmentsAfterVideo.source, "no start without a player");
        same(true, emptySegmentsAfterVideo.earlyReturn, "empty segment list still returns early");
        same(true, emptySegmentsAfterVideo.resume, "video branch resets d0 before the early return");
        same(false, emptySegmentsAfterVideo.finishesPlayer(), "early return skips the finalization post");

        // Video present but no player and no segments: nothing plays, the finalization still runs.
        Plan unplayableVideo = DashPlaybackFlow.plan(true, false, false, false, false, true, false);
        same(Source.NONE, unplayableVideo.source, "no start without a player");
        same(true, unplayableVideo.resume, "video branch resets d0 without a player");
        same(true, unplayableVideo.finishesPlayer(), "still a single finalization");
    }

    private static String describe(boolean hasVideo, boolean hasAudio, boolean hasSegments,
            boolean segmentsEmpty, boolean hasPlayer, boolean resumeSet, boolean resumeBlocked) {
        return "video=" + hasVideo + " audio=" + hasAudio + " segments=" + hasSegments
                + " segmentsEmpty=" + segmentsEmpty + " player=" + hasPlayer
                + " resume=" + resumeSet + " t0=" + resumeBlocked;
    }

    private static void same(Object expected, Object actual, String label) {
        check(expected.equals(actual), label + ": expected " + expected + ", got " + actual);
    }

    private static void check(boolean condition, String label) {
        checks++;
        if (!condition) {
            failures++;
            System.out.println("FAIL " + label);
        }
    }
}
