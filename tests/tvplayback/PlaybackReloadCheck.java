package com.xx.blbl.playback.reload;

import com.xx.blbl.model.player.DashInfoModel;
import com.xx.blbl.model.player.DashMediaModel;
import com.xx.blbl.model.player.PlayInfoModel;
import com.xx.blbl.model.player.VideoCodecEnum;
import com.xx.blbl.model.player.VideoSegmentModel;
import com.xx.blbl.model.video.quality.AudioQuality;
import com.xx.blbl.model.video.quality.VideoQuality;
import com.xx.blbl.playback.DashAudioSelector;
import com.xx.blbl.playback.DashPlaybackFlow;
import com.xx.blbl.playback.QualitySelection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Executable regression check for the manual in-place play URL reload.
 *
 * <p>The menu reload is a same-title refresh: it may only apply while the
 * {@code VideoModel} still describes the same aid/cid/epid it was captured for,
 * and it must hand the old position, speed and play/pause intent back to
 * {@code ui.fragment.u.Y}. These assertions pin that contract; the Gradle build
 * runs them through {@code :tv-playback:verifyPlaybackReloadCheck}.
 */
public final class PlaybackReloadCheck {

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static PlaybackReloadSnapshot snapshot(int kind, long aid, long cid, long epid,
            long positionMs, float speed, boolean playWhenReady) {
        return new PlaybackReloadSnapshot(kind, aid, cid, epid, 0L, 0, positionMs,
                VideoQuality.Q1080P, VideoCodecEnum.HEVC, AudioQuality.Q192K,
                speed, playWhenReady, true);
    }

    private static PlaybackReloadSnapshot nonDashSnapshot(long aid, long cid, int windowIndex,
            long positionMs) {
        return new PlaybackReloadSnapshot(PlaybackReloadSnapshot.KIND_UGC, aid, cid, 0L, 0L,
                windowIndex, positionMs, null, null, null, 1.0f, true, false);
    }

    public static void main(String[] args) {
        captureMatchesOnlyTheSameTitle();
        livePlaybackHasNoReload();
        episodeSwitchMakesTheSessionStale();
        newerRequestSupersedesAnOlderInFlightOne();
        completedSessionCannotBeAppliedTwice();
        cancelClearsThePendingSession();
        policyRestoresPositionSpeedAndIntent();
        policyKeepsOnlyTracksTheNewStreamStillHas();
        requestQualityPrefersTheServedTier();
        nonDashReloadKeepsThePositionToo();
        multiWindowReloadKeepsTheWindowAndPosition();
        wholeTitlePositionSurvivesLayoutChange();
        deadReloadAnswersAreDroppedBeforeStateChanges();
        blankUrlsAreNotPlayable();
        callbackWiringUsesTheReloadSession();
        System.out.println("PlaybackReloadCheck OK");
    }

    private static void captureMatchesOnlyTheSameTitle() {
        PlaybackReloadSnapshot snapshot = snapshot(PlaybackReloadSnapshot.KIND_PGC,
                100L, 200L, 300L, 4000L, 1.25f, true);
        check(snapshot.matches(100L, 200L, 300L), "same title must match");
        check(!snapshot.matches(100L, 201L, 300L), "a different cid must not match");
        check(!snapshot.matches(101L, 200L, 300L), "a different aid must not match");
        check(!snapshot.matches(100L, 200L, 301L), "a different epid must not match");
        check(!snapshot.isLive(), "PGC is not live");
    }

    private static void livePlaybackHasNoReload() {
        PlaybackReloadSnapshot live = snapshot(PlaybackReloadSnapshot.KIND_LIVE,
                1L, 2L, 0L, 0L, 1.0f, true);
        check(live.isLive(), "live snapshot must be recognised");
        check(PlaybackReloadSession.begin(live) == null, "live playback cannot open a reload session");

        PlaybackReloadSlot slot = new PlaybackReloadSlot();
        PlaybackReloadSession session = slot.begin(snapshot(PlaybackReloadSnapshot.KIND_UGC,
                1L, 2L, 0L, 0L, 1.0f, true));
        check(session != null, "ordinary playback opens a session");
        check(slot.begin(live) == null, "a live request is rejected");
        check(slot.isCurrent(session), "a rejected live request must not cancel the pending reload");
    }

    private static void episodeSwitchMakesTheSessionStale() {
        PlaybackReloadSlot slot = new PlaybackReloadSlot();
        PlaybackReloadSession session = slot.begin(snapshot(PlaybackReloadSnapshot.KIND_UGC,
                7L, 8L, 0L, 9000L, 1.0f, true));
        check(slot.isCurrent(session), "session is pending before the response");
        check(!session.snapshot().matches(7L, 9L, 0L), "a switched episode must not consume the reload");
        check(slot.fail(session), "a stale response is failed");
        check(!slot.isCurrent(session), "a failed session is no longer pending");
        check(session.state() == PlaybackReloadSession.State.FAILED, "stale response must be marked failed");
    }

    private static void newerRequestSupersedesAnOlderInFlightOne() {
        PlaybackReloadSlot slot = new PlaybackReloadSlot();
        PlaybackReloadSession first = slot.begin(snapshot(PlaybackReloadSnapshot.KIND_UGC,
                5L, 6L, 0L, 1000L, 1.0f, true));
        PlaybackReloadSession second = slot.begin(snapshot(PlaybackReloadSnapshot.KIND_UGC,
                5L, 6L, 0L, 1000L, 1.0f, true));
        check(first != null && second != null && first.id() != second.id(), "each request has an id");
        check(!slot.isCurrent(first), "the first in-flight response is stale once a second starts");
        check(first.state() == PlaybackReloadSession.State.CANCELLED, "the superseded session is cancelled");
        check(slot.isCurrent(second), "the newest request is still pending");
        check(!slot.complete(first), "a superseded response cannot complete the reload");
        check(slot.complete(second), "the newest response completes the reload");
    }

    private static void completedSessionCannotBeAppliedTwice() {
        PlaybackReloadSlot slot = new PlaybackReloadSlot();
        PlaybackReloadSession session = slot.begin(snapshot(PlaybackReloadSnapshot.KIND_UGC,
                3L, 4L, 0L, 500L, 1.0f, false));
        check(slot.complete(session), "the pending session completes");
        check(session.state() == PlaybackReloadSession.State.APPLIED, "completed state");
        check(!slot.isCurrent(session), "a completed session is not current");
        check(!slot.complete(session), "completing twice is a no-op");
        check(slot.begin(null) == null, "a null snapshot cannot start a reload");
    }

    private static void cancelClearsThePendingSession() {
        PlaybackReloadSlot slot = new PlaybackReloadSlot();
        PlaybackReloadSession session = slot.begin(snapshot(PlaybackReloadSnapshot.KIND_UGC,
                11L, 12L, 0L, 0L, 1.0f, true));
        check(slot.cancel(), "cancelling a pending reload succeeds");
        check(session.state() == PlaybackReloadSession.State.CANCELLED, "cancelled state");
        check(slot.current() == null, "leaving the page drops the pending session");
        check(!slot.cancel(), "cancelling again is a no-op");
    }

    private static void policyRestoresPositionSpeedAndIntent() {
        PlaybackReloadSnapshot snapshot = snapshot(PlaybackReloadSnapshot.KIND_UGC,
                1L, 2L, 0L, 12345L, 1.5f, false);
        check(PlaybackReloadPolicy.resumePosition(snapshot) == 12345L, "position is preserved");
        check(PlaybackReloadPolicy.speed(snapshot) == 1.5f, "speed is preserved");
        check(!PlaybackReloadPolicy.playWhenReady(snapshot), "pause intent is preserved");

        PlaybackReloadSnapshot pausedAtZero = snapshot(PlaybackReloadSnapshot.KIND_UGC,
                1L, 2L, 0L, 0L, 0.0f, true);
        check(PlaybackReloadPolicy.resumePosition(pausedAtZero) == 0L, "zero position needs no seek");
        check(PlaybackReloadPolicy.speed(pausedAtZero) == 1.0f, "invalid speed falls back to 1x");
        check(PlaybackReloadPolicy.playWhenReady(pausedAtZero), "play intent is preserved");
    }

    private static void policyKeepsOnlyTracksTheNewStreamStillHas() {
        PlaybackReloadSnapshot snapshot = snapshot(PlaybackReloadSnapshot.KIND_UGC,
                1L, 2L, 0L, 1L, 1.0f, true);
        List<VideoQuality> qualities = Arrays.asList(VideoQuality.Q480P, VideoQuality.Q1080P);
        check(PlaybackReloadPolicy.quality(qualities, snapshot) == VideoQuality.Q1080P,
                "an available quality is kept");
        check(PlaybackReloadPolicy.quality(Collections.singletonList(VideoQuality.Q480P), snapshot) == null,
                "a quality the refresh dropped is not forced");
        check(PlaybackReloadPolicy.codec(Collections.singletonList(VideoCodecEnum.HEVC), snapshot)
                == VideoCodecEnum.HEVC, "an available codec is kept");
        check(PlaybackReloadPolicy.codec(Collections.singletonList(VideoCodecEnum.AVC), snapshot) == null,
                "a dropped codec is not forced");
        check(PlaybackReloadPolicy.audio(Collections.singletonList(AudioQuality.Q192K), snapshot)
                == AudioQuality.Q192K, "an available audio track is kept");
        check(PlaybackReloadPolicy.audio(Collections.singletonList(AudioQuality.Q64K), snapshot) == null,
                "a dropped audio track is not forced");
    }

    private static void nonDashReloadKeepsThePositionToo() {
        PlaybackReloadSnapshot snapshot = nonDashSnapshot(9L, 10L, 0, 600000L);
        check(!snapshot.dash(), "the snapshot remembers the non-DASH source");
        check(snapshot.matches(9L, 10L, 0L), "non-DASH matching is the same as DASH");
        check(PlaybackReloadPolicy.resumePosition(snapshot) == 600000L,
                "durl segment playback resumes at the captured position");
        check(PlaybackReloadPolicy.resumeWindow(snapshot) == 0, "a single segment resumes in window 0");
    }

    /**
     * DURL playback is one media item per segment. A reload while the third
     * segment is playing must seek into that window, not into the first one at
     * the same offset: that would restart the title near its beginning.
     */
    private static void multiWindowReloadKeepsTheWindowAndPosition() {
        PlaybackReloadSnapshot thirdSegment = nonDashSnapshot(11L, 12L, 2, 34567L);
        check(PlaybackReloadPolicy.resumeWindow(thirdSegment) == 2,
                "a non-zero segment window is preserved");
        check(PlaybackReloadPolicy.resumePosition(thirdSegment) == 34567L,
                "the position inside that window is preserved");
        check(thirdSegment.absolutePositionMs() == PlaybackReloadSnapshot.UNKNOWN_POSITION,
                "a snapshot without a captured timeline has no whole-title position");

        PlaybackReloadSnapshot absolute = new PlaybackReloadSnapshot(
                PlaybackReloadSnapshot.KIND_UGC, 11L, 12L, 0L, 0L, 1, 5_000L, 65_000L,
                null, null, null, 1.0f, true, false);
        check(absolute.positionMs() == 5_000L, "the raw segment offset is still available");
        check(absolute.absolutePositionMs() == 65_000L,
                "the whole-title position is captured alongside the segment offset");

        PlaybackReloadSnapshot negative = new PlaybackReloadSnapshot(
                PlaybackReloadSnapshot.KIND_UGC, 11L, 12L, 0L, 0L, -1, 100L,
                null, null, null, 1.0f, true, false);
        check(PlaybackReloadPolicy.resumeWindow(negative) == 0,
                "a defensive negative window falls back to the first item");
        check(PlaybackReloadPolicy.resumePosition(negative) == 100L,
                "clamping the window does not move the position");
    }

    /**
     * A reload may change how the same title is split into windows. The raw
     * window index plus offset is only meaningful for the old layout: a 60s+10s
     * durl list at 5s of its second segment is 65s into the title, and a DASH
     * answer with one 70s window must seek to 65s, not back to 5s.
     */
    private static void wholeTitlePositionSurvivesLayoutChange() {
        long[] durl = {60_000L, 10_000L};
        long absolute = PlaybackReloadPolicy.absolutePosition(durl, 1, 5_000L);
        check(absolute == 65_000L, "durl 60s+10s at 5s of the second segment is 65s");

        PlaybackReloadPolicy.Position dash = PlaybackReloadPolicy.position(
                absolute, new long[]{70_000L});
        check(dash != null && dash.window() == 0 && dash.positionMs() == 65_000L,
                "a one-window 70s DASH answer seeks to 65s, not to the raw 5s");

        PlaybackReloadPolicy.Position split = PlaybackReloadPolicy.position(
                absolute, new long[]{20_000L, 20_000L, 30_000L});
        check(split != null && split.window() == 2 && split.positionMs() == 25_000L,
                "a re-segmented durl maps 65s into the third 30s segment at 25s");

        PlaybackReloadPolicy.Position dashToDurl = PlaybackReloadPolicy.position(65_000L, durl);
        check(dashToDurl != null && dashToDurl.window() == 1
                        && dashToDurl.positionMs() == 5_000L,
                "DASH 65s maps back into the second durl segment");

        PlaybackReloadPolicy.Position boundary = PlaybackReloadPolicy.position(60_000L, durl);
        check(boundary != null && boundary.window() == 1 && boundary.positionMs() == 0L,
                "an exact segment boundary starts the next segment at 0");

        PlaybackReloadPolicy.Position pastEnd = PlaybackReloadPolicy.position(100_000L, durl);
        check(pastEnd != null && pastEnd.window() == 1 && pastEnd.positionMs() == 10_000L,
                "a position past the title clamps to the last segment end");

        check(PlaybackReloadPolicy.absolutePosition(durl, 1, 0L) == 60_000L,
                "zero offset keeps the preceding segment length");
        check(PlaybackReloadPolicy.absolutePosition(
                        new long[]{PlaybackReloadPolicy.UNKNOWN_DURATION, 10_000L}, 1, 5_000L)
                        == PlaybackReloadSnapshot.UNKNOWN_POSITION,
                "an unknown preceding length cannot be guessed");
        check(PlaybackReloadPolicy.absolutePosition(
                        new long[]{60_000L, PlaybackReloadPolicy.UNKNOWN_DURATION}, 1, 5_000L)
                        == 65_000L,
                "an unknown current length still leaves a known whole-title position");

        PlaybackReloadPolicy.Position unknownSingle = PlaybackReloadPolicy.position(
                65_000L, new long[]{PlaybackReloadPolicy.UNKNOWN_DURATION});
        check(unknownSingle != null && unknownSingle.window() == 0
                        && unknownSingle.positionMs() == 65_000L,
                "an unresolved DASH duration keeps 65s instead of compressing it to a segment");

        PlaybackReloadPolicy.Position unknownFirst = PlaybackReloadPolicy.position(
                65_000L, new long[]{PlaybackReloadPolicy.UNKNOWN_DURATION, 10_000L});
        check(unknownFirst != null && unknownFirst.window() == 0
                        && unknownFirst.positionMs() == 65_000L,
                "an unresolved leading segment keeps the whole-title offset");

        check(PlaybackReloadPolicy.position(PlaybackReloadSnapshot.UNKNOWN_POSITION, durl) == null,
                "an unknown captured position is not guessed");
        check(PlaybackReloadPolicy.position(0L, new long[0]) == null,
                "an empty installed layout has nothing to seek in");
    }

    /**
     * The reload endpoint is asked for the tier that is actually playing. The
     * configured preference is only a fallback for the no-source-yet case, where
     * {@link PlaybackVideoState} has not recorded anything.
     */
    /**
     * A reload answer that cannot be installed must be rejected while the old
     * play-info state is still untouched.
     *
     * <p>{@code o5.e#applyReload} replaces {@code x0}/{@code v}/{@code w}/{@code p}
     * before {@code u.Y} runs, and {@code Y} rebuilds the quality, codec and audio
     * menus from the new answer. If that answer has no playable track, the reload
     * would erase the tracks that are playing and then fail; a {@code durl} null
     * element would even throw while the segment playlist is built. These cases
     * therefore have to be filtered by {@link PlaybackReloadSources} first.
     *
     * <p>A {@code durl} element also needs a positive {@code length}:
     * {@code u.Y} clips every segment to it, so a missing (0) or negative value
     * would replace the working stream with a zero-length one. A playable DASH
     * track is unaffected by such a list because the DASH branch never enters the
     * segment playlist.
     */
    private static void deadReloadAnswersAreDroppedBeforeStateChanges() {
        check(!PlaybackReloadSources.installable(null), "a missing answer is not installable");

        PlayInfoModel empty = new PlayInfoModel();
        check(!PlaybackReloadSources.installable(empty), "an answer with no stream is not installable");

        PlayInfoModel dashWithoutUrls = new PlayInfoModel();
        DashInfoModel dash = new DashInfoModel();
        DashMediaModel deadTrack = new DashMediaModel();
        deadTrack.setBase_url("");
        deadTrack.setBackup_url(new ArrayList<>(Arrays.asList("", "")));
        dash.setVideo(Collections.singletonList(deadTrack));
        dashWithoutUrls.setDash(dash);
        check(!PlaybackReloadSources.installable(dashWithoutUrls),
                "a DASH list whose tracks have no URL must not replace the playing stream");

        PlayInfoModel backupOnly = new PlayInfoModel();
        DashInfoModel backupDash = new DashInfoModel();
        DashMediaModel backupTrack = new DashMediaModel();
        backupTrack.setBackup_url(new ArrayList<>(Arrays.asList("", "https://cdn.example/v.m4s")));
        backupDash.setVideo(Collections.singletonList(backupTrack));
        backupOnly.setDash(backupDash);
        check(PlaybackReloadSources.installable(backupOnly),
                "a track reachable through a backup URL is installable");

        PlayInfoModel dashWithNullEntry = new PlayInfoModel();
        DashInfoModel nullDash = new DashInfoModel();
        nullDash.setVideo(Arrays.asList(new DashMediaModel(), null));
        dashWithNullEntry.setDash(nullDash);
        check(!PlaybackReloadSources.installable(dashWithNullEntry),
                "a DASH list with only a dead and a null track is not installable");

        PlayInfoModel nullSegment = new PlayInfoModel();
        ArrayList<VideoSegmentModel> broken = new ArrayList<>();
        broken.add(segment("https://cdn.example/1.m4s"));
        broken.add(null);
        nullSegment.setDurl(broken);
        check(!PlaybackReloadSources.installable(nullSegment),
                "a durl null element must be rejected before Y builds the playlist");

        PlayInfoModel urlLessSegment = new PlayInfoModel();
        urlLessSegment.setDurl(new ArrayList<>(Arrays.asList(segment(""), segment("https://cdn.example/2.m4s"))));
        check(!PlaybackReloadSources.installable(urlLessSegment),
                "one durl segment without a URL makes the whole list unusable");

        PlayInfoModel segments = new PlayInfoModel();
        segments.setDurl(new ArrayList<>(Arrays.asList(
                segment("https://cdn.example/1.m4s"), segment("https://cdn.example/2.m4s"))));
        check(PlaybackReloadSources.installable(segments), "a complete durl list is installable");

        PlayInfoModel zeroLengthOnly = new PlayInfoModel();
        zeroLengthOnly.setDurl(new ArrayList<>(Collections.singletonList(
                segment("https://cdn.example/1.m4s", 0L))));
        check(PlaybackReloadSources.installable(zeroLengthOnly),
                "a single-segment durl with missing length (0) is opened unclipped and needs no preceding boundary");

        PlayInfoModel negativeLengthOnly = new PlayInfoModel();
        negativeLengthOnly.setDurl(new ArrayList<>(Collections.singletonList(
                segment("https://cdn.example/1.m4s", -1L))));
        check(!PlaybackReloadSources.installable(negativeLengthOnly),
                "a negative durl length cannot be clipped and must be rejected");

        PlayInfoModel zeroLengthAmongGood = new PlayInfoModel();
        zeroLengthAmongGood.setDurl(new ArrayList<>(Arrays.asList(
                segment("https://cdn.example/1.m4s", 60_000L),
                segment("https://cdn.example/2.m4s", 0L))));
        check(!PlaybackReloadSources.installable(zeroLengthAmongGood),
                "one zero-length segment makes the whole durl playlist unusable");

        PlayInfoModel negativeLengthAmongGood = new PlayInfoModel();
        negativeLengthAmongGood.setDurl(new ArrayList<>(Arrays.asList(
                segment("https://cdn.example/1.m4s", 60_000L),
                segment("https://cdn.example/2.m4s", -2_000L))));
        check(!PlaybackReloadSources.installable(negativeLengthAmongGood),
                "one negative-length segment makes the whole durl playlist unusable");

        PlayInfoModel dashAndBrokenDurl = new PlayInfoModel();
        DashInfoModel goodDash = new DashInfoModel();
        DashMediaModel goodTrack = new DashMediaModel();
        goodTrack.setBase_url("https://cdn.example/v.m4s");
        goodDash.setVideo(Collections.singletonList(goodTrack));
        dashAndBrokenDurl.setDash(goodDash);
        dashAndBrokenDurl.setDurl(broken);
        check(PlaybackReloadSources.installable(dashAndBrokenDurl),
                "a playable DASH track is enough even when durl is broken; Y uses the DASH branch");

        PlayInfoModel dashAndZeroLengthDurl = new PlayInfoModel();
        dashAndZeroLengthDurl.setDash(goodDash);
        dashAndZeroLengthDurl.setDurl(new ArrayList<>(Collections.singletonList(
                segment("https://cdn.example/1.m4s", 0L))));
        check(PlaybackReloadSources.installable(dashAndZeroLengthDurl),
                "a zero-length durl must not make a playable DASH answer unusable");
        // With video, audio and a player the merged branch runs and the durl list
        // is never entered, so its bad lengths cannot clip the installed stream.
        check(DashPlaybackFlow.plan(true, true, true, false, true, false, false).source
                        == DashPlaybackFlow.Source.MERGED,
                "a DASH answer with a broken durl still installs the merged DASH source");
        check(DashPlaybackFlow.plan(true, false, true, false, true, false, false).source
                        == DashPlaybackFlow.Source.VIDEO_ONLY,
                "a video-only DASH answer ignores the durl list too");

        PlayInfoModel nullAudio = new PlayInfoModel();
        DashInfoModel nullAudioDash = new DashInfoModel();
        nullAudioDash.setVideo(Collections.singletonList(goodTrack));
        nullAudioDash.setAudio(Collections.singletonList((DashMediaModel) null));
        nullAudio.setDash(nullAudioDash);
        check(PlaybackReloadSources.installable(nullAudio),
                "a null audio entry must not make a playable video answer unusable");
        check(DashAudioSelector.collectTracks(nullAudio).isEmpty(),
                "a null-only audio section installs no audio track");
        check(DashAudioSelector.select(DashAudioSelector.collectTracks(nullAudio),
                        VideoCodecEnum.AVC, AudioQuality.Q192K) == null,
                "no usable audio URL selects no track instead of throwing");
        check(DashPlaybackFlow.plan(true, false, false, false, true, false, false).source
                        == DashPlaybackFlow.Source.VIDEO_ONLY,
                "a video without usable audio stays on the VIDEO_ONLY branch");
    }

    private static VideoSegmentModel segment(String url) {
        // A real durl entry carries its duration; a test that only breaks the URL
        // must not also trip the length rule.
        return segment(url, 60_000L);
    }

    private static VideoSegmentModel segment(String url, long length) {
        VideoSegmentModel segment = new VideoSegmentModel();
        segment.setUrl(url);
        segment.setLength(length);
        return segment;
    }

    /**
     * A URL made only of spaces/tabs is not a URL.
     *
     * <p>The play-info endpoint can answer with a blank base URL while a working backup URL is
     * present. {@link QualitySelection#firstPlayableUrl} is shared with the DASH selector, so a
     * whitespace-only base has to be skipped there: otherwise it would both be reported as
     * playable and shadow the backup. The same rule applies to {@code durl}: a blank segment URL
     * cannot open, so the whole answer must be dropped instead of replacing the current stream.
     */
    private static void blankUrlsAreNotPlayable() {
        DashMediaModel blankBase = new DashMediaModel();
        blankBase.setBase_url(" \t ");
        check(QualitySelection.firstPlayableUrl(blankBase) == null,
                "a whitespace-only base URL is not playable");
        check(!PlaybackReloadSources.installable(infoWithTrack(blankBase)),
                "a DASH track with only a blank base URL must not replace the current stream");

        DashMediaModel blankBaseWithBackup = new DashMediaModel();
        blankBaseWithBackup.setBase_url(" \t ");
        blankBaseWithBackup.setBackup_url(new ArrayList<>(Arrays.asList("  ", "https://cdn.example/v.m4s")));
        check("https://cdn.example/v.m4s".equals(QualitySelection.firstPlayableUrl(blankBaseWithBackup)),
                "a blank base must not shadow the working backup URL");
        check(PlaybackReloadSources.installable(infoWithTrack(blankBaseWithBackup)),
                "a blank base plus a working backup URL is still installable");

        DashMediaModel blankOnly = new DashMediaModel();
        blankOnly.setBase_url(" \t ");
        blankOnly.setBackup_url(new ArrayList<>(Arrays.asList(" ", "\t", "")));
        check(QualitySelection.firstPlayableUrl(blankOnly) == null,
                "whitespace-only backup URLs are not playable");
        check(!PlaybackReloadSources.installable(infoWithTrack(blankOnly)),
                "a track whose every URL is blank is not installable");

        PlayInfoModel blankSegment = new PlayInfoModel();
        blankSegment.setDurl(new ArrayList<>(Arrays.asList(segment(" \t "))));
        check(!PlaybackReloadSources.installable(blankSegment),
                "a whitespace-only durl URL must be rejected before Y builds the playlist");

        PlayInfoModel blankThenGood = new PlayInfoModel();
        blankThenGood.setDurl(new ArrayList<>(Arrays.asList(segment(" \t "),
                segment("https://cdn.example/2.m4s"))));
        check(!PlaybackReloadSources.installable(blankThenGood),
                "one blank durl segment makes the whole list unusable");

        check(QualitySelection.hasText("https://cdn.example/v.m4s"), "a real URL has text");
        check(!QualitySelection.hasText(""), "an empty string has no text");
        check(!QualitySelection.hasText(" \t\r\n"), "whitespace has no text");
        check(!QualitySelection.hasText(null), "a null URL has no text");
    }

    private static PlayInfoModel infoWithTrack(DashMediaModel track) {
        PlayInfoModel info = new PlayInfoModel();
        DashInfoModel dash = new DashInfoModel();
        dash.setVideo(Collections.singletonList(track));
        info.setDash(dash);
        return info;
    }

    private static void requestQualityPrefersTheServedTier() {
        PlaybackReloadSnapshot served = snapshot(PlaybackReloadSnapshot.KIND_UGC,
                1L, 2L, 0L, 0L, 1.0f, true);
        check(PlaybackReloadPolicy.requestQuality(served, VideoQuality.Q480P) == VideoQuality.Q1080P,
                "the served tier is requested instead of the preference");
        PlaybackReloadSnapshot unknown = nonDashSnapshot(1L, 2L, 0, 0L);
        check(PlaybackReloadPolicy.requestQuality(unknown, VideoQuality.Q480P) == VideoQuality.Q480P,
                "an unknown served tier falls back to the preference");
    }

    /**
     * Compiles the four wiring points that the value tests cannot see: the
     * response callbacks must carry the session, the reload response must not
     * reuse a stale durl list, and the fragment must restore the intent on the
     * freshly installed source. Source text is found relative to the checkout so
     * the check also runs from the module directory.
     */
    private static void callbackWiringUsesTheReloadSession() {
        String b = readSource("src/tvcore/java/com/xx/blbl/player/PlayInfoResponseCallback.java");
        check(b.contains("case 6:") && b.contains("case 7:"),
                "PlayInfoResponseCallback must dispatch the WBI/PGC reload responses");
        check(b.contains("onReloadWbi") && b.contains("reloadOrdinary"),
                "a WBI answer without DASH video falls back to the plain endpoint");
        check(b.contains("failReloadSession(this.reloadSession"),
                "PlayInfoResponseCallback must fail the reload session instead of playing a broken answer");

        String c = readSource("src/tvcore/java/com/xx/blbl/player/StreamAndSubtitleCallback.java");
        check(c.contains("case 8:") && c.contains("applyReloadResponse"),
                "StreamAndSubtitleCallback must apply the plain-endpoint reload answer through the session");
        check(c.contains("failReloadSession(this.reloadSession"),
                "StreamAndSubtitleCallback must fail the reload session cleanly");

        String e = readSource("src/tvcore/java/com/xx/blbl/player/PlaybackController.java");
        check(e.contains("this.reloadSlot.fail(session)"),
                "PlaybackController.failReloadSession must fail the slot before notifying the fragment");
        check(countOf(e, "PlaybackReloadPolicy.requestQuality") >= 3,
                "all three reload protocols request the snapshot's served tier");
        check(e.contains("this.durlSegments = playInfoModel.getDurl()"),
                "a reload replaces durl instead of keeping the previous response's segments");
        check(e.contains("this.reloadSlot.cancel();"),
                "a normal quality/episode load must cancel the pending reload");
        check(e.contains("PlaybackReloadSources.installable(playInfoModel)"),
                "a reload answer is screened for an installable source");
        check(e.indexOf("PlaybackReloadSources.installable(playInfoModel)")
                        < e.indexOf("applyReload(session, playInfoModel)"),
                "a dead answer is rejected before installed tracks are replaced and applyPlayInfo rebuilds the menus");
        check(e.contains("uVar.applyPlayInfo(playInfoModel, session)"),
                "applyPlayInfo is told which reload request produced this exact answer");

        String u = readSource("src/tvcore/java/com/xx/blbl/ui/fragment/VideoPlayerFragment.java");
        check(u.contains("controller.playbackVideo.current()"),
                "the snapshot reads the served track, not the requested one");
        check(u.contains("PlaybackReloadPolicy.absolutePosition("),
                "the snapshot records the position in the whole title, not only the segment");
        check(u.contains("windowDurations(player.getCurrentTimeline())"),
                "the whole-title position is computed from the timeline that is installed");
        check(u.contains("PlaybackReloadPolicy.position(")
                        && u.contains("seekTo(target.window(), target.positionMs())"),
                "the reload maps the whole-title position onto the layout it installs");
        check(u.contains("installedLayout(plan.source, eVar.durlSegments)"),
                "the mapper receives the layout this answer installs, not the old one");
        check(u.contains("Math.min(PlaybackReloadPolicy.resumeWindow(snapshot)"),
                "when the old layout is unknown the raw window is still clamped defensively");
        check(u.contains("seekTo(window, PlaybackReloadPolicy.resumePosition(snapshot))"),
                "the fallback keeps the captured offset inside the clamped window");
        check(u.contains("QualitySelection.firstPlayableUrl(audioTrack)"),
                "the audio menu skips null and URL-less tracks");
        check(u.contains("DashAudioSelector.hasPlayableTrack(dash2.getDolby().getAudio())"),
                "Dolby is only offered when that section has a playable track");
        check(u.contains("startedPlayer.setPlayWhenReady(false)")
                || u.contains("player.setPlayWhenReady(false)"),
                "a paused reload only clears the play flag; it never starts playback");
        check(u.contains("eVar.reloadSlot.cancel();"),
                "leaving the page cancels the pending reload");
        check(countOf(u, "reloadSlot.cancel();") >= 4,
                "stopping, destroying and manual audio/codec switches all drop the pending reload");
        check(u.contains("public final void applyPlayInfo(PlayInfoModel info, PlaybackReloadSession reloadSession)"),
                "applyPlayInfo takes the reload request explicitly so a normal answer cannot complete it");
        check(!u.contains("reloadSlot.current()"),
                "applyPlayInfo must not adopt whatever reload happens to be open");
        check(u.contains("if (reload == null && plan.resume)"),
                "a manual reload does not seek or rewrite the old saved position first");
    }

    private static int countOf(String text, String needle) {
        int count = 0;
        int from = 0;
        while ((from = text.indexOf(needle, from)) >= 0) {
            count++;
            from += needle.length();
        }
        return count;
    }

    private static String readSource(String relative) {
        java.io.File directory = new java.io.File(System.getProperty("user.dir"));
        for (int depth = 0; depth < 6 && directory != null; depth++) {
            java.io.File candidate = new java.io.File(directory, relative);
            if (candidate.isFile()) {
                try {
                    return new String(java.nio.file.Files.readAllBytes(candidate.toPath()),
                            java.nio.charset.StandardCharsets.UTF_8);
                } catch (java.io.IOException e) {
                    throw new AssertionError("cannot read " + candidate, e);
                }
            }
            directory = directory.getParentFile();
        }
        throw new AssertionError("cannot locate " + relative + " from " + System.getProperty("user.dir"));
    }
}
