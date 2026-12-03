package com.xx.blbl.playback;

import com.xx.blbl.model.player.DashInfoModel;
import com.xx.blbl.model.player.DashMediaModel;
import com.xx.blbl.model.player.DolbyModel;
import com.xx.blbl.model.player.FlacInfoModel;
import com.xx.blbl.model.player.PlayInfoModel;
import com.xx.blbl.model.player.VideoCodecEnum;
import com.xx.blbl.model.video.quality.AudioQuality;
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
 * <p>Within a track the first entry of {@link DashMediaModel#playableURLs()} wins;
 * that list already puts the base URL first except when it points at a throttled
 * {@code szbdyd.com} / {@code mcdn.bilivideo.} host, in which case the sort moves
 * the normal backups ahead of it.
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
        List<DashMediaModel> audio = dash.getAudio();
        if (audio != null) {
            tracks.addAll(audio);
        }
        DolbyModel dolby = dash.getDolby();
        if (dolby != null) {
            List<DashMediaModel> dolbyAudio = dolby.getAudio();
            if (dolbyAudio != null) {
                tracks.addAll(dolbyAudio);
            }
        }
        FlacInfoModel flac = dash.getFlac();
        if (flac != null) {
            DashMediaModel flacAudio = flac.getAudio();
            if (flacAudio != null) {
                tracks.add(flacAudio);
            }
        }
        return tracks;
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
     * @return the selection, or {@code null} when {@code tracks} is null/empty
     */
    public static Selection select(List<DashMediaModel> tracks, VideoCodecEnum codec, AudioQuality preferred) {
        if (tracks == null || tracks.isEmpty()) {
            return null;
        }
        if (supportsDolby(codec)) {
            for (DashMediaModel track : tracks) {
                if (track.getId() == AudioQuality.DolbyAtoms.getCode()) {
                    ArrayList<String> urls = track.playableURLs();
                    if (!urls.isEmpty()) {
                        return new Selection(urls.get(0), AudioQuality.DolbyAtoms, Source.DOLBY);
                    }
                }
            }
        }
        if (preferred != null) {
            for (DashMediaModel track : tracks) {
                if (track.getId() == preferred.getCode()) {
                    ArrayList<String> urls = track.playableURLs();
                    if (!urls.isEmpty()) {
                        return new Selection(urls.get(0), preferred, Source.PREFERRED);
                    }
                }
            }
        }
        DashMediaModel highest = null;
        for (DashMediaModel track : tracks) {
            if (highest == null || highest.getId() < track.getId()) {
                highest = track;
            }
        }
        return new Selection(highest.playableURLs().get(0), qualityFor(highest.getId()), Source.HIGHEST_ID);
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
