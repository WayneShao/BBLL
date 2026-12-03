package com.xx.blbl.playback;

import com.xx.blbl.model.player.DashMediaModel;
import com.xx.blbl.model.player.VideoCodecEnum;
import com.xx.blbl.model.video.quality.VideoQuality;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Behaviour checks for {@link DashVideoSelector} and {@link QualitySelection}.
 *
 * <p>The target quality is the quality the user asked for ({@code eVar.K}). Selection is quality
 * first, then codec: the target tier with the preferred codec (else the fallback, else any
 * playable codec there); a missing target falls to the closest playable tier below; a target
 * below every available tier falls to the lowest tier.
 *
 * <p>Dolby handling is decided by the tier that is actually chosen, not by the requested tier:
 * Dolby Vision and then HVC1 are preferred only inside the Dolby tier. An empty base URL with no
 * usable backup is not playable, a backup-only track is, and null tracks/null URLs/null backup
 * lists must not throw. List order must not change the result.
 */
public final class DashVideoCheck {

    private static int checks;
    private static int failures;

    private DashVideoCheck() {
    }

    public static void main(String[] args) {
        targetQualityWinsOverHigherQuality();
        explicitLowTargetIsNotOverriddenByHighDefault();
        sameQualityPrefersRequestedCodec();
        sameQualityAcceptsAnotherCodecWhenPreferredMissing();
        missingQualityPicksClosestBelow();
        allAboveTargetPicksLowest();
        listOrderDoesNotChangeSelection();
        emptyUrlIsNotPlayable();
        emptyUrlAtTargetFallsToLowerQuality();
        emptyUrlPreferredCodecUsesAnotherCodecAtSameQuality();
        backupOnlyTrackIsPlayable();
        backupListWithNullEntriesIsUsable();
        nullBackupListIsHandled();
        proxyBasePrefersDirectBackup();
        nullTrackEntriesAreIgnored();
        allUrlsEmptyYieldsNoSelection();
        noTracksYieldsNoSelection();
        dolbyTierPrefersDolbyVisionOverUserCodec();
        dolbyTierFallsBackToHvc1();
        dolbyTierFallbackBelowUsesUserCodec();
        dolbyTierAvcDoesNotRewriteCodec();
        dolbyTargetMissingPicksClosestPlayable();
        nonDolbyTierPrefersUserCodecOverDolby();
        switchingAudioRepeatsTheSameVideoChoice();
        selectionReportsActualQualityAndCodecForTheUi();
        qualityListSelectsDefaultAndManualTargets();
        qualityListHandlesMissingAndEmptyValues();
        codecMenuUsesCodecPrefixes();
        codecMenuSkipsNullAndDeadTracks();
        qualityMenuFollowsTheAcceptedOrder();
        qualityMenuFollowsSameLengthTierSwitch();
        qualityMenuKeepsRequestableTiers();
        qualityMenuFallsBackToTrackTiers();
        qualityMenuHandlesNullsAndUnknownCodes();
        playbackVideoStateIsPerPlayerAndCleared();
        playbackVideoStateReportsTheAppliedTier();
        playbackVideoStateReportsDurlServedQuality();
        playbackVideoStateReportsNoTrackWhenDashIsUnplayable();
        qualityDisplayReportsWhatTheSourceServes();
        uiClearsStaleTierAndCodecAcrossTwoInstalls();
        if (failures != 0) {
            System.out.println("FAILED " + failures + " of " + checks + " checks");
            System.exit(1);
        }
        System.out.println("OK " + checks + " checks");
    }

    private static void targetQualityWinsOverHigherQuality() {
        DashMediaModel q4k = track(120, "avc1.640033", "https://cdn/4k.m4s");
        DashMediaModel q1080 = track(80, "avc1.640028", "https://cdn/1080.m4s");
        DashVideoSelector.Selection selection = select(
                Arrays.asList(q4k, q1080), 80, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        same(q1080, selection.media, "target 1080P chosen over 4K");
        same(VideoQuality.Q1080P, selection.quality, "reported quality is 1080P");
        same("https://cdn/1080.m4s", selection.url, "reported url belongs to the chosen track");
    }

    private static void explicitLowTargetIsNotOverriddenByHighDefault() {
        DashMediaModel q1080 = track(80, "avc1.640028", "https://cdn/1080.m4s");
        DashMediaModel q720 = track(64, "avc1.64001f", "https://cdn/720.m4s");
        DashMediaModel q480 = track(32, "avc1.4d401f", "https://cdn/480.m4s");
        DashVideoSelector.Selection selection = select(
                Arrays.asList(q1080, q720, q480), 32, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        same(q480, selection.media, "explicit 480P target not replaced by 720P/1080P");
    }

    private static void sameQualityPrefersRequestedCodec() {
        DashMediaModel avc = track(80, "avc1.640028", "https://cdn/1080-avc.m4s");
        DashMediaModel hevc = track(80, "hev1.1.6.L120.90", "https://cdn/1080-hevc.m4s");
        DashVideoSelector.Selection selection = select(
                Arrays.asList(avc, hevc), 80, VideoCodecEnum.HEVC, VideoCodecEnum.AVC);
        same(hevc, selection.media, "HEVC chosen at 1080P");
        same(VideoCodecEnum.HEVC, selection.actualCodec, "actual codec is HEVC");
        same(VideoQuality.Q1080P, selection.quality, "quality stays 1080P");
    }

    private static void sameQualityAcceptsAnotherCodecWhenPreferredMissing() {
        DashMediaModel av1 = track(64, "av01.0.08M.08", "https://cdn/720-av1.m4s");
        DashMediaModel avc480 = track(32, "avc1.4d401f", "https://cdn/480-avc.m4s");
        DashVideoSelector.Selection selection = select(
                Arrays.asList(av1, avc480), 64, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        same(av1, selection.media, "720P AV1 kept instead of dropping to 480P AVC");
        same(VideoCodecEnum.AV1, selection.actualCodec, "actual codec is AV1");
    }

    private static void missingQualityPicksClosestBelow() {
        DashMediaModel q720 = track(64, "avc1.64001f", "https://cdn/720.m4s");
        DashMediaModel q480 = track(32, "avc1.4d401f", "https://cdn/480.m4s");
        DashVideoSelector.Selection selection = select(
                Arrays.asList(q720, q480), 80, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        same(q720, selection.media, "1080P missing, closest lower 720P chosen");
        same(VideoQuality.Q720P, selection.quality, "reported quality is 720P");
    }

    private static void allAboveTargetPicksLowest() {
        DashMediaModel q1080 = track(80, "avc1.640028", "https://cdn/1080.m4s");
        DashMediaModel q720 = track(64, "avc1.64001f", "https://cdn/720.m4s");
        DashVideoSelector.Selection selection = select(
                Arrays.asList(q1080, q720), 32, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        same(q720, selection.media, "all tracks above 480P, lowest (720P) chosen");
    }

    private static void listOrderDoesNotChangeSelection() {
        List<DashMediaModel> descending = Arrays.asList(
                track(80, "avc1.640028", "https://cdn/1080.m4s"),
                track(64, "avc1.64001f", "https://cdn/720.m4s"),
                track(32, "avc1.4d401f", "https://cdn/480.m4s"));
        List<DashMediaModel> ascending = Arrays.asList(
                track(32, "avc1.4d401f", "https://cdn/480.m4s"),
                track(64, "avc1.64001f", "https://cdn/720.m4s"),
                track(80, "avc1.640028", "https://cdn/1080.m4s"));
        DashVideoSelector.Selection down = select(descending, 64, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        DashVideoSelector.Selection up = select(ascending, 64, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        same(down.media != null ? down.media.getId() : -1, 64, "[80,64,32] chose 720P");
        same(up.media != null ? up.media.getId() : -1, 64, "[32,64,80] chose 720P");
        same(down.url, up.url, "both orders resolve to the same url");
    }

    private static void emptyUrlIsNotPlayable() {
        DashMediaModel empty = track(80, "avc1.640028", "");
        DashMediaModel playable = track(64, "avc1.64001f", "https://cdn/720.m4s");
        DashVideoSelector.Selection selection = select(
                Arrays.asList(empty, playable), 80, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        same(playable, selection.media, "empty 1080P url skipped, playable 720P used");
        same("https://cdn/720.m4s", selection.url, "url is the playable one");
    }

    private static void emptyUrlAtTargetFallsToLowerQuality() {
        DashMediaModel empty = track(64, "avc1.64001f", "");
        DashMediaModel playable = track(32, "avc1.4d401f", "https://cdn/480.m4s");
        DashVideoSelector.Selection selection = select(
                Arrays.asList(empty, playable), 64, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        same(playable, selection.media, "empty 720P url falls to playable 480P");
        same(VideoQuality.Q480P, selection.quality, "reported quality is 480P");
    }

    private static void emptyUrlPreferredCodecUsesAnotherCodecAtSameQuality() {
        DashMediaModel emptyHevc = track(64, "hev1.1.6.L120.90", "");
        DashMediaModel avc = track(64, "avc1.64001f", "https://cdn/720-avc.m4s");
        DashVideoSelector.Selection selection = select(
                Arrays.asList(emptyHevc, avc), 64, VideoCodecEnum.HEVC, VideoCodecEnum.AVC);
        same(avc, selection.media, "dead preferred codec falls to another codec at 720P");
        same(VideoQuality.Q720P, selection.quality, "quality remains 720P");
        same(VideoCodecEnum.AVC, selection.actualCodec, "actual codec is AVC");
    }

    private static void backupOnlyTrackIsPlayable() {
        DashMediaModel media = new DashMediaModel();
        media.setId(80);
        media.setCodecs("avc1.640028");
        media.setBase_url("");
        media.setBackup_url(new ArrayList<>(Collections.singletonList("https://backup/1080.m4s")));
        DashVideoSelector.Selection selection = select(
                Collections.singletonList(media), 80, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        same(media, selection.media, "track kept when only a backup url exists");
        same("https://backup/1080.m4s", selection.url, "backup url is used");
    }

    private static void backupListWithNullEntriesIsUsable() {
        DashMediaModel media = new DashMediaModel();
        media.setId(64);
        media.setCodecs("hev1.1.6.L120.90");
        media.setBase_url("");
        media.setBackup_url(new ArrayList<>(Arrays.asList(null, "", "https://backup/720.m4s")));
        DashVideoSelector.Selection selection = select(
                Collections.singletonList(media), 64, VideoCodecEnum.HEVC, VideoCodecEnum.AVC);
        same(media, selection.media, "null/empty backup entries do not hide the usable one");
        same("https://backup/720.m4s", selection.url, "first non-empty backup url used");
        same(VideoCodecEnum.HEVC, selection.actualCodec, "codec still read from the track");
    }

    private static void nullBackupListIsHandled() {
        DashMediaModel dead = new DashMediaModel();
        dead.setId(80);
        dead.setCodecs("avc1.640028");
        dead.setBase_url("");
        dead.setBackup_url(null);
        same(null, select(Collections.singletonList(dead), 80, VideoCodecEnum.AVC,
                VideoCodecEnum.HEVC).media, "null backup list with empty base is not playable");

        DashMediaModel live = new DashMediaModel();
        live.setId(80);
        live.setCodecs("avc1.640028");
        live.setBase_url("https://cdn/1080.m4s");
        live.setBackup_url(null);
        same("https://cdn/1080.m4s", select(Collections.singletonList(live), 80,
                VideoCodecEnum.AVC, VideoCodecEnum.HEVC).url, "null backup list keeps the base url");
    }

    private static void proxyBasePrefersDirectBackup() {
        DashMediaModel media = new DashMediaModel();
        media.setId(80);
        media.setCodecs("avc1.640028");
        media.setBase_url("https://szbdyd.com/1080.m4s");
        media.setBackup_url(new ArrayList<>(Arrays.asList(null, "https://cdn/1080.m4s")));
        same("https://cdn/1080.m4s", select(Collections.singletonList(media), 80,
                VideoCodecEnum.AVC, VideoCodecEnum.HEVC).url,
                "direct backup preferred over proxy base");
        DashMediaModel direct = track(80, "avc1.640028", "https://cdn/1080.m4s");
        direct.setBackup_url(new ArrayList<>(Collections.singletonList("https://szbdyd.com/x.m4s")));
        same("https://cdn/1080.m4s", select(Collections.singletonList(direct), 80,
                VideoCodecEnum.AVC, VideoCodecEnum.HEVC).url, "direct base kept over proxy backup");
    }

    private static void nullTrackEntriesAreIgnored() {
        DashMediaModel q720 = track(64, "avc1.64001f", "https://cdn/720.m4s");
        DashMediaModel q480 = track(32, "avc1.4d401f", "https://cdn/480.m4s");
        DashVideoSelector.Selection selection = select(
                Arrays.asList(null, q720, null, q480), 80, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        same(q720, selection.media, "null track entries skipped, 720P chosen");
    }

    private static void allUrlsEmptyYieldsNoSelection() {
        DashVideoSelector.Selection selection = select(
                Arrays.asList(track(80, "avc1.640028", ""), track(64, "avc1.64001f", "")),
                64, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        same(null, selection.media, "no playable track yields no media");
        same(null, selection.url, "no playable track yields no url");
        same(null, selection.quality, "no playable track yields no quality");
        same(null, selection.actualCodec, "no playable track yields no codec");
    }

    private static void noTracksYieldsNoSelection() {
        same(null, select(null, 80, VideoCodecEnum.AVC, VideoCodecEnum.HEVC).media,
                "null list yields no track");
        same(null, select(Collections.<DashMediaModel>emptyList(), 80,
                VideoCodecEnum.AVC, VideoCodecEnum.HEVC).media, "empty list yields no track");
        same(null, select(Arrays.asList(null, null), 80, VideoCodecEnum.AVC,
                VideoCodecEnum.HEVC).media, "null-only list yields no track");
    }

    private static void dolbyTierPrefersDolbyVisionOverUserCodec() {
        DashMediaModel avc = track(126, "avc1.640033", "https://cdn/dolby-avc.m4s");
        DashMediaModel dolby = track(126, "dvh1.05.06", "https://cdn/dolby.m4s");
        DashVideoSelector.Selection selection = select(
                Arrays.asList(avc, dolby), 126, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        same(dolby, selection.media, "Dolby Vision wins inside the chosen Dolby tier");
        same(VideoQuality.Dolby, selection.quality, "reported quality is Dolby");
        same(VideoCodecEnum.HEVCDolbyVision, selection.actualCodec, "actual codec is Dolby Vision");
        same(VideoCodecEnum.HEVCDolbyVision, selection.codec, "Dolby Vision remembered in b0");
    }

    private static void dolbyTierFallsBackToHvc1() {
        DashMediaModel avc = track(126, "avc1.640033", "https://cdn/dolby-avc.m4s");
        DashMediaModel hvc1 = track(126, "hvc1.1.6.L150.90", "https://cdn/hvc1.m4s");
        DashVideoSelector.Selection selection = select(
                Arrays.asList(avc, hvc1), 126, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        same(hvc1, selection.media, "HVC1 used when Dolby Vision is absent in the Dolby tier");
        same(VideoCodecEnum.HVC1, selection.codec, "HVC1 remembered in b0");
    }

    private static void dolbyTierFallbackBelowUsesUserCodec() {
        DashMediaModel dolby = track(120, "dvh1.05.06", "https://cdn/4k-dolby.m4s");
        DashMediaModel avc = track(120, "avc1.640033", "https://cdn/4k-avc.m4s");
        DashVideoSelector.Selection selection = select(
                Arrays.asList(dolby, avc), 126, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        same(avc, selection.media, "below the Dolby tier the user codec wins over DVH");
        same(VideoQuality.Q4K, selection.quality, "reported quality is the chosen 4K tier");
        same(null, selection.codec, "non-Dolby tier does not rewrite b0");
    }

    private static void dolbyTierAvcDoesNotRewriteCodec() {
        DashMediaModel avc = track(126, "avc1.640033", "https://cdn/dolby-avc.m4s");
        DashMediaModel av1 = track(126, "av01.0.08M.08", "https://cdn/dolby-av1.m4s");
        DashVideoSelector.Selection selection = select(
                Arrays.asList(av1, avc), 126, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        same(avc, selection.media, "user codec still used inside the Dolby tier when no DVH/HVC1");
        same(VideoCodecEnum.AVC, selection.actualCodec, "actual codec is AVC");
        same(null, selection.codec, "AVC inside the Dolby tier does not rewrite b0");
    }

    private static void dolbyTargetMissingPicksClosestPlayable() {
        DashMediaModel q120Dolby = track(120, "dvh1.05.06", "https://cdn/4k-dolby.m4s");
        DashMediaModel q64Hvc1 = track(64, "hvc1.1.6.L120.90", "https://cdn/720-hvc1.m4s");
        DashVideoSelector.Selection selection = select(
                Arrays.asList(q64Hvc1, q120Dolby), 126, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        same(q120Dolby, selection.media, "Dolby target missing, closest lower track used");
        same(VideoQuality.Q4K, selection.quality, "reported quality is 4K");
    }

    private static void nonDolbyTierPrefersUserCodecOverDolby() {
        DashMediaModel dolby = track(120, "dvh1.05.06", "https://cdn/4k-dolby.m4s");
        DashMediaModel avc = track(120, "avc1.640033", "https://cdn/4k-avc.m4s");
        DashVideoSelector.Selection selection = select(
                Arrays.asList(dolby, avc), 120, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        same(avc, selection.media, "outside the Dolby tier the user codec wins");
        same(null, selection.codec, "non-Dolby selection does not rewrite b0");
    }

    private static void switchingAudioRepeatsTheSameVideoChoice() {
        List<DashMediaModel> tracks = Arrays.asList(
                track(80, "avc1.640028", "https://cdn/1080-avc.m4s"),
                track(80, "hev1.1.6.L120.90", "https://cdn/1080-hevc.m4s"),
                track(64, "avc1.64001f", "https://cdn/720.m4s"));
        DashVideoSelector.Selection first = select(tracks, 80, VideoCodecEnum.HEVC, VideoCodecEnum.AVC);
        DashVideoSelector.Selection second = select(tracks, 80, VideoCodecEnum.HEVC, VideoCodecEnum.AVC);
        same(first.media, second.media, "audio switch keeps the same media");
        same(first.url, second.url, "audio switch keeps the same video url");
        same(first.actualCodec, second.actualCodec, "audio switch keeps the same codec");
        same(3, tracks.size(), "selector does not remove input tracks");
    }

    private static void selectionReportsActualQualityAndCodecForTheUi() {
        DashMediaModel hevc = track(80, "hev1.1.6.L120.90", "https://cdn/1080-hevc.m4s");
        DashVideoSelector.Selection selection = select(
                Collections.singletonList(hevc), 80, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        same(VideoQuality.Q1080P, selection.quality, "UI can show the played quality");
        same(VideoCodecEnum.HEVC, selection.actualCodec, "UI can show the played codec");
        same("https://cdn/1080-hevc.m4s", selection.url, "UI/playback use the same url");
    }

    private static void qualityListSelectsDefaultAndManualTargets() {
        List<VideoQuality> qualities = Arrays.asList(
                VideoQuality.Q1080P, VideoQuality.Q720P, VideoQuality.Q480P);
        same(VideoQuality.Q1080P, QualitySelection.select(qualities, 80), "default 1080P stays 1080P");
        same(VideoQuality.Q720P, QualitySelection.select(qualities, 64), "manual 720P stays 720P");
        same(VideoQuality.Q480P, QualitySelection.select(qualities, 32), "manual 480P stays 480P");
        same(VideoQuality.Q1080P, QualitySelection.select(qualities, 120), "missing 4K uses 1080P");
        same(VideoQuality.Q480P, QualitySelection.select(qualities, 16), "all above 360P uses lowest");
    }

    private static void qualityListHandlesMissingAndEmptyValues() {
        same(null, QualitySelection.select((List<VideoQuality>) null, 80), "null list yields null");
        same(null, QualitySelection.select(Collections.<VideoQuality>emptyList(), 80),
                "empty list yields null");
        same(VideoQuality.Q720P,
                QualitySelection.select(Arrays.asList(null, VideoQuality.Q720P), 80),
                "null list entries are skipped");
        same(null, QualitySelection.select(Collections.singletonList(null), 80),
                "null-only list yields null");
        same(VideoQuality.Dolby, QualitySelection.qualityFor(126), "126 maps to Dolby");
        same(null, QualitySelection.qualityFor(999), "unknown code maps to null");
    }

    private static void codecMenuUsesCodecPrefixes() {
        List<DashMediaModel> tracks = Arrays.asList(
                track(80, "avc1.640028", "https://cdn/a.m4s"),
                track(80, "hev1.1.6.L120.90", "https://cdn/b.m4s"),
                track(80, "hvc1.1.6.L120.90", "https://cdn/b2.m4s"),
                track(80, "av01.0.08M.08", "https://cdn/c.m4s"),
                track(126, "dvh1.05.06", "https://cdn/d.m4s"),
                track(80, "vp09.00.10.08", "https://cdn/e.m4s"),
                track(64, "avc1.64001f", "https://cdn/f.m4s"));
        ArrayList<VideoCodecEnum> codecs = QualitySelection.availableCodecs(tracks);
        same(Arrays.asList(VideoCodecEnum.AVC, VideoCodecEnum.HEVC, VideoCodecEnum.HVC1,
                        VideoCodecEnum.AV1, VideoCodecEnum.HEVCDolbyVision, VideoCodecEnum.VP9),
                codecs, "codec menu lists each playable codec once");
    }

    private static void codecMenuSkipsNullAndDeadTracks() {
        List<DashMediaModel> tracks = Arrays.asList(
                null,
                track(80, "avc1.640028", ""),
                track(80, "hev1.1.6.L120.90", "https://cdn/b.m4s"));
        ArrayList<VideoCodecEnum> codecs = QualitySelection.availableCodecs(tracks);
        same(Collections.singletonList(VideoCodecEnum.HEVC), codecs,
                "codec menu ignores null tracks and tracks without a url");
        same(Collections.<VideoCodecEnum>emptyList(), QualitySelection.availableCodecs(null),
                "null track list offers no codecs");
    }

    private static void qualityMenuFollowsTheAcceptedOrder() {
        List<Integer> accepted = Arrays.asList(80, 64, 32);
        List<DashMediaModel> tracks = Arrays.asList(
                track(32, "avc1.4d401f", "https://cdn/480.m4s"),
                track(80, "avc1.640028", "https://cdn/1080.m4s"));
        same(Arrays.asList(VideoQuality.Q1080P, VideoQuality.Q720P, VideoQuality.Q480P),
                QualitySelection.menu(accepted, tracks),
                "menu is the full accepted list in its order, not the present tracks");
        same(Collections.singletonList(VideoQuality.Q720P),
                QualitySelection.menu(Collections.<Integer>emptyList(),
                        Collections.singletonList(track(64, "avc1.64001f", "https://cdn/720.m4s"))),
                "only a playable tier makes the menu when accept_quality is empty");
    }

    private static void qualityMenuFollowsSameLengthTierSwitch() {
        List<DashMediaModel> first = Arrays.asList(
                track(80, "avc1.640028", "https://cdn/1080.m4s"),
                track(64, "avc1.64001f", "https://cdn/720.m4s"));
        List<DashMediaModel> second = Arrays.asList(
                track(120, "avc1.640033", "https://cdn/4k.m4s"),
                track(80, "avc1.640028", "https://cdn/1080.m4s"));
        ArrayList<VideoQuality> before = QualitySelection.menu(Arrays.asList(80, 64), first);
        ArrayList<VideoQuality> after = QualitySelection.menu(Arrays.asList(120, 80), second);
        same(Arrays.asList(VideoQuality.Q1080P, VideoQuality.Q720P), before,
                "first episode offers 1080P and 720P");
        same(Arrays.asList(VideoQuality.Q4K, VideoQuality.Q1080P), after,
                "same-length switch offers the new tiers, old 720P is gone");
        same(false, after.contains(VideoQuality.Q720P), "old tier cannot be selected any more");
    }

    private static void qualityMenuKeepsRequestableTiers() {
        // The response was fetched for 720P (or only carries a lower track), but the server says
        // the title supports 1080P: switching to 1080P re-fetches the stream and can serve it.
        // The menu must keep the requestable tier even though this response has no 1080P track.
        List<Integer> accepted = Arrays.asList(80, 64);
        List<DashMediaModel> onlyLowerTrack = Collections.singletonList(
                track(64, "avc1.64001f", "https://cdn/720.m4s"));
        ArrayList<VideoQuality> menu = QualitySelection.menu(accepted, onlyLowerTrack);
        same(Arrays.asList(VideoQuality.Q1080P, VideoQuality.Q720P), menu,
                "accept_quality is the requestable menu even when only 720P is present");
        same(VideoQuality.Q1080P, QualitySelection.select(menu, 80),
                "the requestable 1080P can still be selected");
        same(VideoQuality.Q720P, QualitySelection.qualityFor(64),
                "the applied track tier stays a separate fact from the menu");
        List<DashMediaModel> brokenHigher = Arrays.asList(
                track(80, "avc1.640028", ""),
                track(64, "avc1.64001f", "https://cdn/720.m4s"));
        same(Arrays.asList(VideoQuality.Q1080P, VideoQuality.Q720P),
                QualitySelection.menu(accepted, brokenHigher),
                "an unplayable higher track does not remove the requestable tier");
        same(Arrays.asList(VideoQuality.Q1080P, VideoQuality.Q720P),
                QualitySelection.menu(accepted, null),
                "no DASH tracks keeps the accepted tiers (DURL)");
        same(Arrays.asList(VideoQuality.Q1080P, VideoQuality.Q720P),
                QualitySelection.menu(accepted, Collections.<DashMediaModel>emptyList()),
                "empty DASH track list keeps the accepted tiers");
    }

    private static void qualityMenuFallsBackToTrackTiers() {
        List<DashMediaModel> tracks = Arrays.asList(
                track(32, "avc1.4d401f", "https://cdn/480.m4s"),
                track(80, "avc1.640028", "https://cdn/1080.m4s"),
                track(64, "avc1.64001f", "https://cdn/720.m4s"));
        same(Arrays.asList(VideoQuality.Q1080P, VideoQuality.Q720P, VideoQuality.Q480P),
                QualitySelection.menu(null, tracks),
                "missing accept_quality uses the playable tracks, highest first");
        same(Collections.singletonList(VideoQuality.Q4K),
                QualitySelection.menu(Arrays.asList(120), tracks),
                "accept_quality stays the menu even when this response carries other tiers");
        same(false, QualitySelection.menu(Arrays.asList(120), tracks).contains(VideoQuality.Q1080P),
                "the present but unaccepted tier is not added to the requestable menu");
        same(Collections.<VideoQuality>emptyList(), QualitySelection.menu(null, null),
                "no accepted tiers and no tracks offers nothing");
    }

    private static void qualityMenuHandlesNullsAndUnknownCodes() {
        List<Integer> accepted = Arrays.asList(null, 999, 80, 80);
        same(Collections.singletonList(VideoQuality.Q1080P),
                QualitySelection.menu(accepted,
                        Collections.singletonList(track(80, "avc1.640028",
                                "https://cdn/1080.m4s"))),
                "null and unknown accepted codes are skipped and known ones deduplicated");
        same(Collections.singletonList(VideoQuality.Q1080P),
                QualitySelection.menu(accepted, null),
                "unknown codes drop out even without DASH tracks");
        same(Collections.<VideoQuality>emptyList(),
                QualitySelection.menu(Collections.singletonList(null), null),
                "null-only accept_quality offers nothing");
    }

    private static void playbackVideoStateIsPerPlayerAndCleared() {
        PlaybackVideoState first = new PlaybackVideoState();
        PlaybackVideoState second = new PlaybackVideoState();
        same(null, first.current(), "a new player has no recorded source");
        same(null, second.current(), "each player starts empty");
        DashVideoSelector.Selection selection = select(
                Collections.singletonList(track(80, "avc1.640028",
                        "https://cdn/1080.m4s")), 80, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        first.record(selection, VideoQuality.Q1080P, true);
        same(VideoQuality.Q1080P, first.current().quality(), "first player records its tier");
        same(VideoCodecEnum.AVC, first.current().codec(), "first player records its codec");
        same(true, first.current().dash(), "first player records DASH");
        same(null, second.current(), "a second player/fragment does not inherit the state");
        first.clear();
        same(null, first.current(), "clear forgets the recorded source");
    }

    private static void playbackVideoStateReportsTheAppliedTier() {
        PlaybackVideoState state = new PlaybackVideoState();
        DashVideoSelector.Selection lower = select(
                Collections.singletonList(track(64, "avc1.64001f", "https://cdn/720.m4s")),
                80, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        state.record(lower, VideoQuality.Q1080P, true);
        same(VideoQuality.Q720P, state.current().quality(),
                "reports the played tier, not the requested 1080P");
        same(true, state.current().dash(), "still reports DASH");
        DashVideoSelector.Selection next = select(
                Collections.singletonList(track(32, "avc1.4d401f", "https://cdn/480.m4s")),
                80, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        state.record(next, VideoQuality.Q1080P, true);
        same(VideoQuality.Q480P, state.current().quality(),
                "a later same-length response replaces the applied tier");
        same(VideoCodecEnum.AVC, state.current().codec(), "applied codec follows the new track");
    }

    private static void playbackVideoStateReportsDurlServedQuality() {
        PlaybackVideoState state = new PlaybackVideoState();
        state.record(null, VideoQuality.Q720P, false);
        same(VideoQuality.Q720P, state.current().quality(),
                "DURL reports the quality the response actually serves");
        same(null, state.current().codec(), "DURL has no video codec");
        same(false, state.current().dash(), "DURL is not reported as DASH");
        DashVideoSelector.Selection playable = select(
                Collections.singletonList(track(80, "avc1.640028",
                        "https://cdn/1080.m4s")), 80, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        state.record(playable, VideoQuality.Q1080P, true);
        same(VideoQuality.Q1080P, state.current().quality(), "a DASH response replaces the DURL");
        state.record(null, null, false);
        same(null, state.current().quality(), "unknown served quality is reported as unknown");
    }

    private static void playbackVideoStateReportsNoTrackWhenDashIsUnplayable() {
        PlaybackVideoState state = new PlaybackVideoState();
        DashVideoSelector.Selection playable = select(
                Collections.singletonList(track(80, "avc1.640028",
                        "https://cdn/1080.m4s")), 80, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        state.record(playable, VideoQuality.Q1080P, true);
        DashVideoSelector.Selection dead = select(
                Collections.singletonList(track(80, "avc1.640028", "")),
                80, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        same(null, dead.media, "precondition: no playable DASH track");
        state.record(dead, VideoQuality.Q1080P, true);
        same(null, state.current().quality(), "unplayable DASH installs no tier");
        same(null, state.current().codec(), "unplayable DASH installs no codec");
        same(true, state.current().dash(), "the response is still a DASH response");
    }

    private static void qualityDisplayReportsWhatTheSourceServes() {
        // A DURL request for 1080P whose answer serves 720P must show 720P: the request (or a
        // stale menu entry) is not evidence of the tier on screen.
        same(VideoQuality.Q720P, QualitySelection.displayedQuality(
                DashPlaybackFlow.Source.SEGMENTS, null, VideoQuality.Q720P),
                "DURL shows the served 720P, not the requested tier");
        same(VideoQuality.Q720P, QualitySelection.displayedQuality(
                DashPlaybackFlow.Source.SEGMENTS, VideoQuality.Q1080P, VideoQuality.Q720P),
                "a stale 1080P menu click cannot claim the DURL tier that served 720P");
        same(VideoQuality.Q720P, QualitySelection.displayedQuality(
                DashPlaybackFlow.Source.MERGED, VideoQuality.Q720P, null),
                "a DASH track fallback from 1080P to 720P shows the installed 720P");
        same(VideoQuality.Q1080P, QualitySelection.displayedQuality(
                DashPlaybackFlow.Source.MERGED, VideoQuality.Q1080P, VideoQuality.Q720P),
                "DASH shows the chosen track, not the response-level tier");
        same(VideoQuality.Q480P, QualitySelection.displayedQuality(
                DashPlaybackFlow.Source.VIDEO_ONLY, VideoQuality.Q480P, null),
                "video-only DASH shows the chosen track");
        same(null, QualitySelection.displayedQuality(
                DashPlaybackFlow.Source.SEGMENTS, null, null),
                "a DURL without a usable served tier claims no tier");
        same(null, QualitySelection.displayedQuality(
                DashPlaybackFlow.Source.MERGED, null, VideoQuality.Q1080P),
                "a DASH track with an unknown id claims no tier");
        same(null, QualitySelection.displayedQuality(
                DashPlaybackFlow.Source.NONE, VideoQuality.Q1080P, VideoQuality.Q1080P),
                "nothing installed reports no tier even when a request exists");
    }

    private static void uiClearsStaleTierAndCodecAcrossTwoInstalls() {
        // Two episodes in the same player/fragment: the first names a tier and codec, the second
        // installs a source that names neither. The rows and menu highlights must follow the
        // installed source, so the second install clears the first one instead of leaving it on
        // screen. Then a failed install must not erase what is already on screen.
        PlaybackVideoState state = new PlaybackVideoState();
        RowScreen screen = new RowScreen();
        String unknown = "UNKNOWN";

        DashVideoSelector.Selection hd = select(
                Collections.singletonList(track(80, "hev1.1.6.L120.90", "https://cdn/1080.m4s")),
                80, VideoCodecEnum.HEVC, VideoCodecEnum.AVC);
        screen.install(DashPlaybackFlow.Source.MERGED, hd, null, state, unknown);
        same(VideoQuality.Q1080P, screen.quality, "step 1: row shows the installed 1080P");
        same(VideoCodecEnum.HEVC, screen.codec, "step 1: row shows the installed HEVC");
        same("1080P", screen.qualityText, "step 1: tier text names 1080P");
        same("HEVC", screen.codecText, "step 1: codec text names HEVC");
        check(screen.checksQuality(VideoQuality.Q1080P), "step 1: 1080P is highlighted");
        check(!screen.checksQuality(VideoQuality.Q720P), "step 1: 720P is not highlighted");
        check(screen.checksCodec(VideoCodecEnum.HEVC), "step 1: HEVC is highlighted");
        check(!screen.checksCodec(VideoCodecEnum.AVC), "step 1: AVC is not highlighted");

        // A DURL response with no served tier and no video codec.
        screen.install(DashPlaybackFlow.Source.SEGMENTS, null, null, state, unknown);
        same(null, screen.quality, "step 2: an unknown tier clears the previous tier");
        same(null, screen.codec, "step 2: an unknown codec clears the previous codec");
        same(unknown, screen.qualityText, "step 2: tier row shows the neutral text");
        same(unknown, screen.codecText, "step 2: codec row shows the neutral text");
        check(!screen.checksQuality(VideoQuality.Q1080P), "step 2: stale 1080P is not highlighted");
        check(!screen.checksQuality(VideoQuality.Q720P), "step 2: no tier is highlighted");
        check(!screen.checksCodec(VideoCodecEnum.HEVC), "step 2: stale HEVC is not highlighted");
        check(!screen.checksCodec(VideoCodecEnum.AVC), "step 2: no codec is highlighted");

        // A known tier whose track codec string maps to no VideoCodecEnum: only the codec row is
        // cleared, the tier stays. The two rows are independent.
        DashVideoSelector.Selection unknownCodec = select(
                Collections.singletonList(track(64, "mystery-codec", "https://cdn/720.m4s")),
                64, VideoCodecEnum.HEVC, VideoCodecEnum.AVC);
        screen.install(DashPlaybackFlow.Source.VIDEO_ONLY, unknownCodec, null, state, unknown);
        same(VideoQuality.Q720P, screen.quality, "step 3: a known tier survives an unknown codec");
        same(null, screen.codec, "step 3: the unknown codec clears the codec row");
        same("720P", screen.qualityText, "step 3: tier text names 720P");
        same(unknown, screen.codecText, "step 3: codec text is neutral");
        check(screen.checksQuality(VideoQuality.Q720P), "step 3: 720P is highlighted");
        check(!screen.checksCodec(VideoCodecEnum.HEVC), "step 3: no codec is highlighted");

        // Nothing installed (failed install): the rows keep the last applied source.
        screen.install(DashPlaybackFlow.Source.NONE, null, null, state, unknown);
        same(VideoQuality.Q720P, screen.quality, "a failed install keeps the previous tier");
        same(null, screen.codec, "a failed install keeps the previous codec");
        same("720P", screen.qualityText, "a failed install keeps the tier text");
        check(screen.checksQuality(VideoQuality.Q720P),
                "a failed install keeps the tier highlight");

        DashVideoSelector.Selection avc = select(
                Collections.singletonList(track(32, "avc1.4d401f", "https://cdn/480.m4s")),
                32, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        screen.install(DashPlaybackFlow.Source.VIDEO_ONLY, avc, null, state, unknown);
        screen.install(DashPlaybackFlow.Source.NONE, null, null, state, unknown);
        same(VideoQuality.Q480P, screen.quality,
                "a later failed install keeps the newly installed tier");
        same(VideoCodecEnum.AVC, screen.codec,
                "a later failed install keeps the newly installed codec");
        check(screen.checksCodec(VideoCodecEnum.AVC), "the kept codec stays highlighted");
    }

    /** The two setting rows plus their menu highlights, driven as {@code u.Y} drives them. */
    private static final class RowScreen {

        VideoQuality quality;
        VideoCodecEnum codec;
        String qualityText;
        String codecText;

        void install(DashPlaybackFlow.Source source, DashVideoSelector.Selection selection,
                VideoQuality served, PlaybackVideoState state, String unknown) {
            if (source == DashPlaybackFlow.Source.NONE) {
                // u.Y only writes the rows when a source was actually installed.
                return;
            }
            boolean dash = source != DashPlaybackFlow.Source.SEGMENTS;
            state.record(selection, served, dash);
            VideoQuality selected = selection != null ? selection.quality : null;
            VideoCodecEnum actual = dash && selection != null ? selection.actualCodec : null;
            VideoQuality displayed =
                    QualitySelection.displayedQuality(source, selected, served);
            same(state.current().quality(), displayed,
                    "the shown tier matches the reload's applied state");
            this.quality = displayed;
            this.codec = actual;
            this.qualityText = PlaybackLabels.quality(displayed, unknown);
            this.codecText = PlaybackLabels.codec(actual, unknown);
        }

        boolean checksQuality(VideoQuality item) {
            return PlaybackLabels.highlights(this.quality, item);
        }

        boolean checksCodec(VideoCodecEnum item) {
            return PlaybackLabels.highlights(this.codec, item);
        }
    }

    private static DashMediaModel track(int qn, String codecs, String url) {
        DashMediaModel media = new DashMediaModel();
        media.setId(qn);
        media.setCodecs(codecs);
        media.setBase_url(url);
        media.setBackup_url(new ArrayList<String>());
        return media;
    }

    private static DashVideoSelector.Selection select(List<DashMediaModel> medias, int targetQn,
            VideoCodecEnum preferred, VideoCodecEnum fallback) {
        return DashVideoSelector.select(medias, targetQn, preferred, fallback);
    }

    private static void same(Object expected, Object actual, String label) {
        checks++;
        if (expected == null ? actual != null : !expected.equals(actual)) {
            failures++;
            System.out.println("FAIL " + label + ": expected " + expected + ", got " + actual);
        }
    }

    private static void check(boolean condition, String label) {
        checks++;
        if (!condition) {
            failures++;
            System.out.println("FAIL " + label);
        }
    }
}
