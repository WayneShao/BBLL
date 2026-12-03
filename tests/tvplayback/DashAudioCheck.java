import com.xx.blbl.model.player.DashInfoModel;
import com.xx.blbl.model.player.DashMediaModel;
import com.xx.blbl.model.player.DolbyModel;
import com.xx.blbl.model.player.FlacInfoModel;
import com.xx.blbl.model.player.PlayInfoModel;
import com.xx.blbl.model.player.VideoCodecEnum;
import com.xx.blbl.model.video.quality.AudioQuality;
import com.xx.blbl.playback.DashAudioSelector;
import com.xx.blbl.playback.DashAudioSelector.Selection;
import com.xx.blbl.playback.DashAudioSelector.Source;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Executable regression check for {@link DashAudioSelector}, the audio half of the
 * pinned {@code o5.e} DASH handling. The Gradle build runs it through the
 * {@code :tv-playback:verifyDashAudioCheck} task; it is a plain {@code main} so it
 * also runs without a test framework:
 *
 * <pre>javac -encoding UTF-8 -cp tv-models/build/classes/java/main -d &lt;out&gt; \
 *     src/tvcore/java/com/xx/blbl/playback/DashAudioSelector.java tests/tvplayback/DashAudioCheck.java
 * java -cp "&lt;out&gt;;tv-models/build/classes/java/main" DashAudioCheck</pre>
 *
 * <p>Every assertion below is taken from the production precedence, not invented:
 * Dolby only for DVH/HVC1, then the preferred track, then the largest id; within a
 * track the first usable base/backup URL wins, and a track without one is skipped.
 */
public final class DashAudioCheck {

    private static int checks;

    private static void eq(String name, Object expected, Object actual) {
        checks++;
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(name + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }

    private static void isTrue(String name, boolean condition) {
        checks++;
        if (!condition) {
            throw new AssertionError(name + ": expected true");
        }
    }

    private static DashMediaModel track(int id, String base, String... backups) {
        DashMediaModel media = new DashMediaModel();
        media.setId(id);
        if (base != null) {
            // Gson can leave base_url null when the field is absent.
            media.setBase_url(base);
        }
        if (backups.length > 0) {
            media.setBackup_url(new ArrayList<>(Arrays.asList(backups)));
        }
        return media;
    }

    private static List<Integer> ids(List<DashMediaModel> tracks) {
        List<Integer> ids = new ArrayList<>();
        for (DashMediaModel track : tracks) {
            ids.add(track.getId());
        }
        return ids;
    }

    private static DashInfoModel dash(List<DashMediaModel> audio, List<DashMediaModel> dolby, DashMediaModel flac) {
        DashInfoModel dash = new DashInfoModel();
        dash.setAudio(audio);
        if (dolby != null) {
            DolbyModel dolbyModel = new DolbyModel();
            dolbyModel.setAudio(dolby);
            dash.setDolby(dolbyModel);
        }
        if (flac != null) {
            FlacInfoModel flacInfo = new FlacInfoModel();
            flacInfo.setAudio(flac);
            dash.setFlac(flacInfo);
        }
        return dash;
    }

    private static PlayInfoModel info(DashInfoModel dash) {
        PlayInfoModel info = new PlayInfoModel();
        info.setDash(dash);
        return info;
    }

    private static void collectTracks() {
        DashMediaModel normal = track(AudioQuality.Q64K.getCode(), "https://a/64.m4s");
        DashMediaModel dolby = track(AudioQuality.DolbyAtoms.getCode(), "https://a/dolby.m4s");
        DashMediaModel flac = track(AudioQuality.Lossless.getCode(), "https://a/flac.m4s");
        PlayInfoModel info = info(dash(
                Collections.singletonList(normal),
                Collections.singletonList(dolby),
                flac));

        ArrayList<DashMediaModel> merged = DashAudioSelector.collectTracks(info);
        eq("merge keeps production order", Arrays.asList(30216, 30250, 30251), ids(merged));
        isTrue("merge returns the controller's ArrayList", merged instanceof ArrayList);
        eq("merge does not drop duplicates",
                Arrays.asList(30280, 30280),
                ids(DashAudioSelector.collectTracks(info(dash(
                        Arrays.asList(track(30280, "https://a/1"), track(30280, "https://a/2")),
                        null, null)))));

        eq("null model yields no tracks", 0, DashAudioSelector.collectTracks(null).size());
        eq("null dash yields no tracks", 0, DashAudioSelector.collectTracks(info(null)).size());

        DashInfoModel empty = new DashInfoModel();
        empty.setAudio(null);
        DolbyModel emptyDolby = new DolbyModel();
        emptyDolby.setAudio(null);
        empty.setDolby(emptyDolby);
        FlacInfoModel emptyFlac = new FlacInfoModel();
        emptyFlac.setAudio(null);
        empty.setFlac(emptyFlac);
        eq("null sections are skipped", 0, DashAudioSelector.collectTracks(info(empty)).size());

        DashInfoModel dolbyWithoutAudio = new DashInfoModel();
        dolbyWithoutAudio.setAudio(Collections.singletonList(track(30216, "https://a/64")));
        dolbyWithoutAudio.setDolby(new DolbyModel());
        eq("dolby without audio is skipped",
                Arrays.asList(30216),
                ids(DashAudioSelector.collectTracks(info(dolbyWithoutAudio))));

        DashInfoModel nullEntries = new DashInfoModel();
        nullEntries.setAudio(Arrays.asList(track(30216, "https://a/64"), null));
        DolbyModel nullDolby = new DolbyModel();
        nullDolby.setAudio(Arrays.asList(null, track(30250, "https://a/dolby")));
        nullEntries.setDolby(nullDolby);
        FlacInfoModel nullFlac = new FlacInfoModel();
        nullFlac.setAudio(null);
        nullEntries.setFlac(nullFlac);
        eq("null section entries are skipped",
                Arrays.asList(30216, 30250),
                ids(DashAudioSelector.collectTracks(info(nullEntries))));

        DashInfoModel deadAddresses = new DashInfoModel();
        deadAddresses.setAudio(Arrays.asList(
                track(30216, " "), track(30280, null), track(30232, "https://a/132")));
        DolbyModel deadDolby = new DolbyModel();
        deadDolby.setAudio(Collections.singletonList(track(30250, "")));
        deadAddresses.setDolby(deadDolby);
        FlacInfoModel deadFlac = new FlacInfoModel();
        deadFlac.setAudio(track(30251, " "));
        deadAddresses.setFlac(deadFlac);
        eq("tracks without a usable address are not collected",
                Collections.singletonList(30232),
                ids(DashAudioSelector.collectTracks(info(deadAddresses))));

        DashInfoModel backupOnly = new DashInfoModel();
        backupOnly.setAudio(Collections.singletonList(track(30280, null, "https://a/b.m4s")));
        eq("a backup-only track is still collected",
                Collections.singletonList(30280),
                ids(DashAudioSelector.collectTracks(info(backupOnly))));
    }

    private static void preferredSelection() {
        DashMediaModel low = track(30216, "https://a/64.m4s");
        DashMediaModel preferred = track(30280, "https://a/192.m4s");
        DashMediaModel mid = track(30232, "https://a/132.m4s");
        List<DashMediaModel> tracks = Arrays.asList(low, preferred, mid);

        Selection selection = DashAudioSelector.select(tracks, VideoCodecEnum.AVC, AudioQuality.Q192K);
        eq("preferred quality", AudioQuality.Q192K, selection.getQuality());
        eq("preferred source", Source.PREFERRED, selection.getSource());
        eq("preferred url", "https://a/192.m4s", selection.getUrl());
        eq("select does not reorder", Arrays.asList(30216, 30280, 30232), ids(tracks));

        Selection nullPreference = DashAudioSelector.select(tracks, VideoCodecEnum.AVC, null);
        eq("null preference falls through to highest id", Source.HIGHEST_ID, nullPreference.getSource());
        eq("null preference keeps highest quality", AudioQuality.Q192K, nullPreference.getQuality());
    }

    private static void playableUrlOrder() {
        DashMediaModel shuffled = track(30280,
                "https://a/base.m4s",
                "https://szbdyd.com/limited.m4s",
                "https://mirror.bilivideo.com/backup.m4s");
        Selection selection = DashAudioSelector.select(
                Collections.singletonList(shuffled), VideoCodecEnum.AVC, AudioQuality.Q192K);
        eq("base url is first", "https://a/base.m4s", selection.getUrl());

        DashMediaModel throttledBase = track(30280,
                "https://szbdyd.com/base.m4s",
                "https://mirror.bilivideo.com/backup.m4s");
        Selection reordered = DashAudioSelector.select(
                Collections.singletonList(throttledBase), VideoCodecEnum.AVC, AudioQuality.Q192K);
        eq("throttled base moves behind normal backup",
                "https://mirror.bilivideo.com/backup.m4s",
                reordered.getUrl());

        DashMediaModel emptyBase = track(30280, "");
        Selection empty = DashAudioSelector.select(
                Collections.singletonList(emptyBase), VideoCodecEnum.AVC, AudioQuality.Q192K);
        eq("a track with no usable address is not selectable", null, empty);

        DashMediaModel blankBaseWithBackup = track(30280, " \t ", "https://a/backup.m4s");
        Selection fromBackup = DashAudioSelector.select(
                Collections.singletonList(blankBaseWithBackup), VideoCodecEnum.AVC, AudioQuality.Q192K);
        eq("a blank base does not shadow a working backup",
                "https://a/backup.m4s", fromBackup.getUrl());
    }

    /** Null entries and tracks without a base/backup URL are never candidates. */
    private static void missingAddresses() {
        DashMediaModel live = track(30280, "https://a/192.m4s");
        DashMediaModel deadHighest = track(30251, "");
        List<DashMediaModel> tracks = Arrays.asList(null, deadHighest, live);

        Selection selection = DashAudioSelector.select(tracks, VideoCodecEnum.AVC, AudioQuality.Q192K);
        eq("a null entry is skipped", Source.PREFERRED, selection.getSource());
        eq("the playable preferred track wins", "https://a/192.m4s", selection.getUrl());

        Selection fallback = DashAudioSelector.select(tracks, VideoCodecEnum.AVC, AudioQuality.Q64K);
        eq("a dead higher id is not the fallback", AudioQuality.Q192K, fallback.getQuality());
        eq("the fallback uses the playable track", "https://a/192.m4s", fallback.getUrl());

        eq("a list of only null entries yields null", null,
                DashAudioSelector.select(Arrays.asList((DashMediaModel) null), VideoCodecEnum.AVC,
                        AudioQuality.Q192K));
        eq("a list of only dead tracks yields null", null,
                DashAudioSelector.select(Collections.singletonList(track(30280, " ")),
                        VideoCodecEnum.AVC, AudioQuality.Q192K));
    }

    /** Dolby and FLAC follow the same address rule and still use backup URLs. */
    private static void dolbyAndFlacAddresses() {
        DashMediaModel deadDolby = track(30250, "");
        DashMediaModel normal = track(30280, "https://a/192.m4s");
        Selection skippedDolby = DashAudioSelector.select(
                Arrays.asList(deadDolby, normal), VideoCodecEnum.HVC1, AudioQuality.Q192K);
        eq("a dead Dolby track does not win", Source.PREFERRED, skippedDolby.getSource());
        eq("the playable normal track is used", "https://a/192.m4s", skippedDolby.getUrl());

        DashMediaModel backupDolby = track(30250, null, "https://a/dolby-backup.m4s");
        Selection dolby = DashAudioSelector.select(
                Arrays.asList(backupDolby, normal), VideoCodecEnum.HVC1, AudioQuality.Q192K);
        eq("Dolby can be reached through its backup", Source.DOLBY, dolby.getSource());
        eq("Dolby backup url", "https://a/dolby-backup.m4s", dolby.getUrl());

        DashMediaModel deadFlac = track(30251, " ");
        Selection skippedFlac = DashAudioSelector.select(
                Arrays.asList(deadFlac, normal), VideoCodecEnum.AVC, AudioQuality.Q192K);
        eq("a dead FLAC track is not the highest id", AudioQuality.Q192K, skippedFlac.getQuality());
        eq("fallback stays on the playable track", Source.PREFERRED, skippedFlac.getSource());

        DashMediaModel backupFlac = track(30251, null, "https://a/flac-backup.m4s");
        DashMediaModel low = track(30216, "https://a/64.m4s");
        Selection flac = DashAudioSelector.select(
                Arrays.asList(low, backupFlac), VideoCodecEnum.AVC, AudioQuality.Q132K);
        eq("FLAC backup wins the id fallback", Source.HIGHEST_ID, flac.getSource());
        eq("FLAC backup quality", AudioQuality.Lossless, flac.getQuality());
        eq("FLAC backup url", "https://a/flac-backup.m4s", flac.getUrl());

        isTrue("a null list has no playable track",
                !DashAudioSelector.hasPlayableTrack(null));
        isTrue("a list of dead tracks has no playable track",
                !DashAudioSelector.hasPlayableTrack(Arrays.asList(null, track(30280, " "))));
        isTrue("a backup-only track counts as playable",
                DashAudioSelector.hasPlayableTrack(Collections.singletonList(backupDolby)));
    }

    private static void dolbySelection() {
        DashMediaModel audio = track(30280, "https://a/192.m4s");
        DashMediaModel dolby = track(30250, "https://a/dolby.m4s");
        List<DashMediaModel> tracks = Arrays.asList(audio, dolby);

        for (VideoCodecEnum codec : Arrays.asList(VideoCodecEnum.HEVCDolbyVision, VideoCodecEnum.HVC1)) {
            Selection selection = DashAudioSelector.select(tracks, codec, AudioQuality.Q192K);
            eq("dolby source for " + codec, Source.DOLBY, selection.getSource());
            eq("dolby quality for " + codec, AudioQuality.DolbyAtoms, selection.getQuality());
            eq("dolby url for " + codec, "https://a/dolby.m4s", selection.getUrl());
        }

        for (VideoCodecEnum codec : Arrays.asList(VideoCodecEnum.AVC, VideoCodecEnum.HEVC, VideoCodecEnum.AV1, VideoCodecEnum.VP9)) {
            Selection selection = DashAudioSelector.select(tracks, codec, AudioQuality.Q192K);
            eq("dolby is ignored for " + codec, Source.PREFERRED, selection.getSource());
            eq("preferred url for " + codec, "https://a/192.m4s", selection.getUrl());
        }

        Selection missingDolby = DashAudioSelector.select(
                Collections.singletonList(audio), VideoCodecEnum.HVC1, AudioQuality.Q192K);
        eq("hvc1 without a Dolby track uses the preference", Source.PREFERRED, missingDolby.getSource());

        DashMediaModel dolbyFromNormalSection = track(30250, "https://a/dolby-normal.m4s");
        Selection flatMerge = DashAudioSelector.select(
                Collections.singletonList(dolbyFromNormalSection), VideoCodecEnum.HVC1, AudioQuality.Q192K);
        eq("merged tracks keep no section identity", Source.DOLBY, flatMerge.getSource());

        isTrue("dvh supports dolby", DashAudioSelector.supportsDolby(VideoCodecEnum.HEVCDolbyVision));
        isTrue("hvc1 supports dolby", DashAudioSelector.supportsDolby(VideoCodecEnum.HVC1));
        isTrue("hevc does not advertise dolby", !DashAudioSelector.supportsDolby(VideoCodecEnum.HEVC));
        isTrue("avc does not advertise dolby", !DashAudioSelector.supportsDolby(VideoCodecEnum.AVC));
    }

    private static void fallbackSelection() {
        DashMediaModel normal = track(30216, "https://a/64.m4s");
        DashMediaModel flac = track(30251, "https://a/flac.m4s");
        Selection selection = DashAudioSelector.select(
                Arrays.asList(normal, flac), VideoCodecEnum.AVC, AudioQuality.Q192K);
        eq("flac wins the id fallback", Source.HIGHEST_ID, selection.getSource());
        eq("flac quality", AudioQuality.Lossless, selection.getQuality());
        eq("flac url", "https://a/flac.m4s", selection.getUrl());

        Selection flacPreferred = DashAudioSelector.select(
                Arrays.asList(normal, flac), VideoCodecEnum.AVC, AudioQuality.Lossless);
        eq("flac can be the explicit preference", Source.PREFERRED, flacPreferred.getSource());
        eq("flac preference quality", AudioQuality.Lossless, flacPreferred.getQuality());
        eq("flac preference url", "https://a/flac.m4s", flacPreferred.getUrl());

        DashMediaModel unknown = track(999, "https://a/unknown.m4s");
        Selection unknownSelection = DashAudioSelector.select(
                Collections.singletonList(unknown), VideoCodecEnum.AVC, AudioQuality.Q192K);
        eq("unknown id keeps no quality", null, unknownSelection.getQuality());
        eq("unknown id still returns a url", "https://a/unknown.m4s", unknownSelection.getUrl());
        eq("unknown id has no enum", null, DashAudioSelector.qualityFor(999));

        DashMediaModel slowButHighId = track(30280, "https://a/192.m4s");
        slowButHighId.setBandwidth(1);
        DashMediaModel fastButLowId = track(30232, "https://a/132.m4s");
        fastButLowId.setBandwidth(9_999_999);
        Selection byId = DashAudioSelector.select(
                Arrays.asList(fastButLowId, slowButHighId), VideoCodecEnum.AVC, AudioQuality.Q64K);
        eq("fallback uses id, not bandwidth", AudioQuality.Q192K, byId.getQuality());

        DashMediaModel first = track(30280, "https://a/first.m4s");
        DashMediaModel second = track(30280, "https://a/second.m4s");
        Selection tie = DashAudioSelector.select(
                Arrays.asList(first, second), VideoCodecEnum.AVC, AudioQuality.Q64K);
        eq("equal ids keep the first track", "https://a/first.m4s", tie.getUrl());
    }

    private static void emptyInput() {
        eq("null tracks yield null", null, DashAudioSelector.select(null, VideoCodecEnum.AVC, AudioQuality.Q192K));
        eq("empty tracks yield null", null,
                DashAudioSelector.select(Collections.<DashMediaModel>emptyList(), VideoCodecEnum.AVC, AudioQuality.Q192K));
    }

    public static void main(String[] args) {
        collectTracks();
        preferredSelection();
        playableUrlOrder();
        dolbySelection();
        fallbackSelection();
        missingAddresses();
        dolbyAndFlacAddresses();
        emptyInput();
        System.out.println("DashAudioCheck OK: " + checks + " assertions");
    }
}
