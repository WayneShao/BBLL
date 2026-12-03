package com.xx.blbl.playback;

import com.xx.blbl.model.player.DashInfoModel;
import com.xx.blbl.model.player.DashMediaModel;
import com.xx.blbl.model.player.DolbyModel;
import com.xx.blbl.model.player.FlacInfoModel;
import com.xx.blbl.model.player.PlayInfoModel;
import com.xx.blbl.model.player.VideoCodecEnum;
import com.xx.blbl.model.video.quality.AudioQuality;
import com.xx.blbl.playback.QualitySelection;
import java.util.ArrayList;
import java.util.List;

/**
 * The TV playback controller's DASH audio track assembly and URL selection.
 *
 * <p>This mirrors the pinned {@code o5.e} bytecode: {@code c(PlayInfoModel)} merges
 * {@code dash.audio}, then {@code dash.dolby.audio}, then {@code dash.flac.audio};
 * {@code e()} picks the first usable URL with this precedence:
 *
 * <ol>
 *   <li>Dolby Atmos ({@code 30250}), only when the selected video codec is
 *       {@link VideoCodecEnum#HEVCDolbyVision} or {@link VideoCodecEnum#HVC1};</li>
 *   <li>the user's preferred track ({@code c0});</li>
 *   <li>the track with the largest id; its id is mapped back to an
 *       {@link AudioQuality} when one exists.</li>
 * </ol>
 *
 * <p>A track is only a candidate when it resolves to a real URL: null list
 * entries, a blank base and blank backups are skipped. Within a track
 * {@link QualitySelection#firstPlayableUrl} wins, which keeps the direct CDN
 * preference while tolerating a missing base or backup entry.
 */
public final class DashAudioSelector {

    /** Which rule of the production precedence chose the track. */
    public enum Source {
        /** Dolby Atmos was available and the video codec can decode it. */
        DOLBY,
        /** The preferred track ({@code c0}) was present. */
        PREFERRED,
        /** Nothing matched, so the largest track id was used. */
        HIGHEST_ID
    }

    /** The chosen URL together with the state the caller has to apply. */
    public static final class Selection {
        private final String url;
        private final AudioQuality quality;
        private final Source source;

        Selection(String url, AudioQuality quality, Source source) {
            this.url = url;
            this.quality = quality;
            this.source = source;
        }

        public String getUrl() {
            return this.url;
        }

        /**
         * The quality to report to the player, or {@code null} when the fallback
         * track's id has no {@link AudioQuality} counterpart. In that case the
         * production controller neither changes {@code c0}/{@code L} nor notifies
         * the view.
         */
        public AudioQuality getQuality() {
            return this.quality;
        }

        public Source getSource() {
            return this.source;
        }
    }

    private DashAudioSelector() {}

    /**
     * Builds the controller's {@code w} list in the pinned order: normal audio,
     * then Dolby audio, then the single FLAC track. Missing sections are skipped.
     */
    public static ArrayList<DashMediaModel> collectTracks(PlayInfoModel info) {
        ArrayList<DashMediaModel> tracks = new ArrayList<>();
        DashInfoModel dash = info != null ? info.getDash() : null;
        if (dash == null) {
            return tracks;
        }
        addTracks(tracks, dash.getAudio());
        DolbyModel dolby = dash.getDolby();
        if (dolby != null) {
            addTracks(tracks, dolby.getAudio());
        }
        FlacInfoModel flac = dash.getFlac();
        if (flac != null) {
            DashMediaModel flacAudio = flac.getAudio();
            if (QualitySelection.firstPlayableUrl(flacAudio) != null) {
                tracks.add(flacAudio);
            }
        }
        return tracks;
    }

    /**
     * Appends the entries of one response section that resolve to a real URL,
     * keeping order and duplicates.
     *
     * <p>A null entry or one whose base and backups are all missing/blank cannot
     * produce a source; letting it into the merged list would only make later
     * selection decide again what is already known here.
     */
    private static void addTracks(List<DashMediaModel> target, List<DashMediaModel> source) {
        if (source == null) {
            return;
        }
        for (DashMediaModel track : source) {
            if (QualitySelection.firstPlayableUrl(track) != null) {
                target.add(track);
            }
        }
    }

    /** Whether any entry of {@code tracks} resolves to a usable URL. */
    public static boolean hasPlayableTrack(List<DashMediaModel> tracks) {
        if (tracks == null) {
            return false;
        }
        for (DashMediaModel track : tracks) {
            if (QualitySelection.firstPlayableUrl(track) != null) {
                return true;
            }
        }
        return false;
    }

    /** Whether the pinned controller offers the Dolby Atmos track for this codec. */
    public static boolean supportsDolby(VideoCodecEnum codec) {
        return codec == VideoCodecEnum.HEVCDolbyVision || codec == VideoCodecEnum.HVC1;
    }

    /**
     * Applies the pinned {@code e()} precedence to {@code tracks}.
     *
     * @param tracks    the merged list from {@link #collectTracks(PlayInfoModel)}
     * @param codec     the currently selected video codec ({@code b0})
     * @param preferred the user's preferred audio quality ({@code c0}); {@code null}
     *                  means no preference and is treated as "not found"
     * @return the selection, or {@code null} when no track resolves to a usable URL
     */
    public static Selection select(List<DashMediaModel> tracks, VideoCodecEnum codec, AudioQuality preferred) {
        if (tracks == null || tracks.isEmpty()) {
            return null;
        }
        if (supportsDolby(codec)) {
            for (DashMediaModel track : tracks) {
                if (track == null || track.getId() != AudioQuality.DolbyAtoms.getCode()) {
                    continue;
                }
                String url = QualitySelection.firstPlayableUrl(track);
                if (url != null) {
                    return new Selection(url, AudioQuality.DolbyAtoms, Source.DOLBY);
                }
            }
        }
        if (preferred != null) {
            for (DashMediaModel track : tracks) {
                if (track == null || track.getId() != preferred.getCode()) {
                    continue;
                }
                String url = QualitySelection.firstPlayableUrl(track);
                if (url != null) {
                    return new Selection(url, preferred, Source.PREFERRED);
                }
            }
        }
        DashMediaModel highest = null;
        String highestUrl = null;
        for (DashMediaModel track : tracks) {
            if (track == null) {
                continue;
            }
            String url = QualitySelection.firstPlayableUrl(track);
            if (url == null) {
                continue;
            }
            if (highest == null || highest.getId() < track.getId()) {
                highest = track;
                highestUrl = url;
            }
        }
        if (highest == null) {
            return null;
        }
        return new Selection(highestUrl, qualityFor(highest.getId()), Source.HIGHEST_ID);
    }

    /** Maps a DASH audio id to its enum, or {@code null} for an unknown id. */
    public static AudioQuality qualityFor(int id) {
        for (AudioQuality quality : AudioQuality.values()) {
            if (quality.getCode() == id) {
                return quality;
            }
        }
        return null;
    }
}
