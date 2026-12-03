package com.xx.blbl.playback;

import com.xx.blbl.model.player.DashMediaModel;
import com.xx.blbl.model.player.VideoCodecEnum;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Behaviour checks for {@link DashVideoSelector}, the restored DASH track selection of
 * {@code ui.fragment.u.Y}.
 *
 * <p>Compiled together with the real {@code tv-models} classes and the real selector, so an
 * unresolved model reference or a drifted codec name fails the build before any assertion runs.
 * Ordinary cases go through the production {@code select} method, which reads
 * {@code playableURLs()} itself. Only the empty-playlist branch uses the package-visible
 * {@link DashVideoSelector.Playable} seam, because a real {@link DashMediaModel} always reports at
 * least its {@code base_url} and cannot produce that branch.
 *
 * <p>Run with {@code java -cp <classes>:<gson> com.xx.blbl.playback.DashVideoCheck}; it prints
 * {@code OK <n> checks} on success and exits non-zero with one {@code FAIL} line per broken check.
 */
public final class DashVideoCheck {

    private static int checks;
    private static int failures;

    private DashVideoCheck() {
    }

    public static void main(String[] args) {
        dolbyQualityPrefersDolbyVisionAndRemembersIt();
        dolbyQualityFallsBackToHvc1();
        dolbyQualityWithoutDolbyOrHvc1UsesPreferredCodec();
        matchingIsCaseSensitivePrefixOnly();
        nonDolbyQualityIgnoresDolbyTrack();
        preferredCodecIsPlayedWithoutBeingRewritten();
        fallbackCodecIsPlayedWithoutBeingRewritten();
        firstTrackIsUsedWhenNoCodecMatches();
        noTracksYieldsNoSelection();
        unplayableDolbyMatchIsNotRemembered();
        unplayableHvc1MatchIsNotRemembered();
        unplayablePreferredMatchDoesNotFallThrough();
        unplayableFirstTrackYieldsNoSelection();
        if (failures != 0) {
            System.out.println("FAILED " + failures + " of " + checks + " checks");
            System.exit(1);
        }
        System.out.println("OK " + checks + " checks");
    }

    /** Dolby quality: HEVCDolbyVision wins over HVC1 and is stored as the preferred codec. */
    private static void dolbyQualityPrefersDolbyVisionAndRemembersIt() {
        DashMediaModel avc = track("avc1.640028", "https://cdn/avc.m4s");
        DashMediaModel hvc1 = track("hvc1.1.6.L120.90", "https://cdn/hvc1.m4s");
        DashMediaModel dolby = track("dvh1.05.06", "https://cdn/dolby.m4s");
        DashVideoSelector.Selection selection = select(Arrays.asList(avc, hvc1, dolby), true, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        same(dolby, selection.media, "dolby track chosen");
        same(VideoCodecEnum.HEVCDolbyVision, selection.codec, "dolby codec remembered");
    }

    /** Dolby Vision trailers are also tagged dvhe.*; both spellings start with dvh. */
    private static void dolbyQualityFallsBackToHvc1() {
        DashMediaModel avc = track("avc1.640028", "https://cdn/avc.m4s");
        DashMediaModel hvc1 = track("hvc1.1.6.L120.90", "https://cdn/hvc1.m4s");
        DashMediaModel dvhe = track("dvhe.05.06", "https://cdn/dvhe.m4s");
        DashVideoSelector.Selection selection = select(Arrays.asList(avc, hvc1, dvhe), true, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        same(dvhe, selection.media, "dvhe track chosen");
        same(VideoCodecEnum.HEVCDolbyVision, selection.codec, "dvhe counted as Dolby Vision");

        DashVideoSelector.Selection noDolby =
                select(Arrays.asList(avc, hvc1), true, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        same(hvc1, noDolby.media, "hvc1 used when Dolby Vision is absent");
        same(VideoCodecEnum.HVC1, noDolby.codec, "hvc1 remembered");
    }

    /** Dolby quality with neither Dolby Vision nor HVC1 present continues with the user codec. */
    private static void dolbyQualityWithoutDolbyOrHvc1UsesPreferredCodec() {
        DashMediaModel avc = track("avc1.640028", "https://cdn/avc.m4s");
        DashMediaModel hevc = track("hev1.1.6.L120.90", "https://cdn/hevc.m4s");
        DashVideoSelector.Selection selection = select(Arrays.asList(avc, hevc), true, VideoCodecEnum.HEVC, VideoCodecEnum.AVC);
        same(hevc, selection.media, "preferred codec used after Dolby lookups");
        same(null, selection.codec, "preferred-codec hit leaves the preference alone");
    }

    /**
     * The predicate is Kotlin startWith, case-sensitive: a Dolby string inside another codec and an
     * upper-case HVC1 must not match.
     */
    private static void matchingIsCaseSensitivePrefixOnly() {
        DashMediaModel embeddedDolby = track("xxdvh1.05.06", "https://cdn/embedded.m4s");
        DashMediaModel upperHvc1 = track("HVC1.1.6.L120.90", "https://cdn/upper.m4s");
        DashMediaModel hvc1 = track("hvc1.1.6.L120.90", "https://cdn/hvc1.m4s");
        DashVideoSelector.Selection selection = select(
                Arrays.asList(embeddedDolby, upperHvc1, hvc1), true, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        same(hvc1, selection.media, "only a real hvc1 prefix matches");
        same(VideoCodecEnum.HVC1, selection.codec, "case-sensitive hvc1 remembered");
    }

    /** Without Dolby quality the Dolby track is just another entry. */
    private static void nonDolbyQualityIgnoresDolbyTrack() {
        DashMediaModel dolby = track("dvh1.05.06", "https://cdn/dolby.m4s");
        DashMediaModel hvc1 = track("hvc1.1.6.L120.90", "https://cdn/hvc1.m4s");
        DashVideoSelector.Selection selection = select(Arrays.asList(dolby, hvc1), false, VideoCodecEnum.HVC1, VideoCodecEnum.HEVC);
        same(hvc1, selection.media, "preferred hvc1 chosen over the Dolby entry");
        same(null, selection.codec, "no codec rewrite outside Dolby quality");
    }

    private static void preferredCodecIsPlayedWithoutBeingRewritten() {
        DashMediaModel hevc = track("hev1.1.6.L120.90", "https://cdn/hevc.m4s");
        DashMediaModel avc = track("avc1.640028", "https://cdn/avc.m4s");
        DashVideoSelector.Selection selection = select(Arrays.asList(avc, hevc), false, VideoCodecEnum.HEVC, VideoCodecEnum.AVC);
        same(hevc, selection.media, "preferred codec track chosen");
        same(null, selection.codec, "b0 not written for the preferred codec");
    }

    private static void fallbackCodecIsPlayedWithoutBeingRewritten() {
        DashMediaModel vp9 = track("vp09.00.10.08", "https://cdn/vp9.m4s");
        DashMediaModel hevc = track("hev1.1.6.L120.90", "https://cdn/hevc.m4s");
        DashVideoSelector.Selection selection = select(Arrays.asList(vp9, hevc), false, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        same(hevc, selection.media, "fallback codec track chosen");
        same(null, selection.codec, "M is used but never stored as the preference");
    }

    private static void firstTrackIsUsedWhenNoCodecMatches() {
        DashMediaModel vp9 = track("vp09.00.10.08", "https://cdn/vp9.m4s");
        DashMediaModel av1 = track("av01.0.08M.08", "https://cdn/av1.m4s");
        DashVideoSelector.Selection selection = select(Arrays.asList(vp9, av1), false, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        same(vp9, selection.media, "first track used as the last resort");
        same(null, selection.codec, "last resort keeps the preference");
    }

    private static void noTracksYieldsNoSelection() {
        DashVideoSelector.Selection nullList = select(null, true, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        same(null, nullList.media, "null list yields no track");
        same(null, nullList.codec, "null list keeps the preference");
        DashVideoSelector.Selection emptyList = select(Collections.emptyList(), true, VideoCodecEnum.AVC, VideoCodecEnum.HEVC);
        same(null, emptyList.media, "empty list yields no track");
        same(null, emptyList.codec, "empty list keeps the preference");
    }

    /**
     * The decompiled code wrote b0 before checking the playlist. A Dolby Vision match with no
     * playable URL must end the search without becoming the preferred codec, and without falling
     * back to the HVC1 entry behind it.
     */
    private static void unplayableDolbyMatchIsNotRemembered() {
        DashMediaModel dolby = track("dvh1.05.06", "https://cdn/dolby.m4s");
        DashMediaModel hvc1 = track("hvc1.1.6.L120.90", "https://cdn/hvc1.m4s");
        DashVideoSelector.Selection selection = DashVideoSelector.select(
                Arrays.asList(dolby, hvc1), true, VideoCodecEnum.AVC, VideoCodecEnum.HEVC, unplayable(dolby));
        same(null, selection.media, "unplayable Dolby Vision yields no track");
        same(null, selection.codec, "unplayable Dolby Vision does not become b0");
    }

    private static void unplayableHvc1MatchIsNotRemembered() {
        DashMediaModel hvc1 = track("hvc1.1.6.L120.90", "https://cdn/hvc1.m4s");
        DashMediaModel avc = track("avc1.640028", "https://cdn/avc.m4s");
        DashVideoSelector.Selection selection = DashVideoSelector.select(
                Arrays.asList(hvc1, avc), true, VideoCodecEnum.AVC, VideoCodecEnum.HEVC, unplayable(hvc1));
        same(null, selection.media, "unplayable hvc1 yields no track");
        same(null, selection.codec, "unplayable hvc1 does not become b0");
    }

    private static void unplayablePreferredMatchDoesNotFallThrough() {
        DashMediaModel hvc1 = track("hvc1.1.6.L120.90", "https://cdn/hvc1.m4s");
        DashMediaModel hevc = track("hev1.1.6.L120.90", "https://cdn/hevc.m4s");
        DashVideoSelector.Selection selection = DashVideoSelector.select(
                Arrays.asList(hvc1, hevc), false, VideoCodecEnum.HVC1, VideoCodecEnum.HEVC, unplayable(hvc1));
        same(null, selection.media, "unplayable preferred match ends the search");
        same(null, selection.codec, "unplayable preferred match keeps the preference");
    }

    private static void unplayableFirstTrackYieldsNoSelection() {
        DashMediaModel avc = track("avc1.640028", "https://cdn/avc.m4s");
        DashMediaModel hevc = track("hev1.1.6.L120.90", "https://cdn/hevc.m4s");
        DashVideoSelector.Selection selection = DashVideoSelector.select(
                Arrays.asList(avc, hevc), false, VideoCodecEnum.VP9, VideoCodecEnum.AV1, unplayable(avc));
        same(null, selection.media, "unplayable first track is not replaced by the next one");
    }

    private static DashMediaModel track(String codecs, String url) {
        DashMediaModel media = new DashMediaModel();
        media.setCodecs(codecs);
        media.setBase_url(url);
        media.setBackup_url(new ArrayList<>());
        return media;
    }

    private static DashVideoSelector.Selection select(List<DashMediaModel> medias, boolean dolbyQuality,
            VideoCodecEnum preferred, VideoCodecEnum fallback) {
        return DashVideoSelector.select(medias, dolbyQuality, preferred, fallback);
    }

    /** Tracks behave normally except {@code excluded}, whose playlist is empty. */
    private static DashVideoSelector.Playable unplayable(DashMediaModel excluded) {
        return new DashVideoSelector.Playable() {
            @Override
            public boolean isPlayable(DashMediaModel media) {
                return media != excluded;
            }
        };
    }

    private static void same(Object expected, Object actual, String label) {
        checks++;
        if (expected != actual) {
            failures++;
            System.out.println("FAIL " + label + ": expected " + expected + ", got " + actual);
        }
    }
}
