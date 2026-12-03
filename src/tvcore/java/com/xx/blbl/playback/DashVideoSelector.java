package com.xx.blbl.playback;

import com.xx.blbl.model.player.DashMediaModel;
import com.xx.blbl.model.player.VideoCodecEnum;
import com.xx.blbl.model.video.quality.VideoQuality;
import java.util.List;

/**
 * Chooses the DASH video track that {@code ui.fragment.u.Y} and {@code o5.e.i()} hand to the
 * player.
 *
 * <p>Selection is quality first, then codec:
 *
 * <ol>
 *   <li>the requested quality ({@code eVar.K}); within it the user's preferred codec when it is
 *       playable, otherwise the fallback codec, otherwise any playable track at that quality;</li>
 *   <li>when the requested quality is missing, the closest playable quality below it;</li>
 *   <li>when every playable quality is above the request, the lowest playable quality.</li>
 * </ol>
 *
 * <p>Dolby behaviour is decided by the quality that is actually chosen, not by the caller's
 * request: only when the chosen quality is {@link VideoQuality#Dolby} does the selector prefer
 * Dolby Vision and then HVC1 inside that tier. Because the Dolby tier is the only tier that
 * carries Dolby Vision tracks, a fallback to 4K/1080P keeps the normal user-codec preference
 * instead of forcing a codec that is not part of the requested quality. A Dolby Vision/HVC1
 * choice made inside the Dolby tier is reported for {@code b0}; every other choice leaves the
 * codec preference alone.
 *
 * <p>A track is only a candidate when it has a usable URL, so an empty {@code base_url} with no
 * usable backup is skipped regardless of list position, while a track whose URLs live only in
 * {@code backup_url} is still playable. A list that contains {@code null} entries is tolerated,
 * and so is a backup list with {@code null}/empty entries.
 *
 * <p>The application runs on API 21 without library desugaring, so the selection keeps to plain
 * {@code java.util} collections and does not depend on platform functional interfaces.
 */
public final class DashVideoSelector {

    /** The track to play plus the state the player menus should display. */
    public static final class Selection {

        /** The chosen track, or {@code null} when nothing in the list is playable. */
        public final DashMediaModel media;

        /** The URL of {@link #media} that playback should use, or {@code null}. */
        public final String url;

        /** The chosen quality, or {@code null} for an id with no {@link VideoQuality}. */
        public final VideoQuality quality;

        /** The codec of the chosen track, for matching the codec menu to playback. */
        public final VideoCodecEnum actualCodec;

        /** The codec to store in {@code b0}, or {@code null} to keep the current one. */
        public final VideoCodecEnum codec;

        Selection(DashMediaModel media, String url, VideoQuality quality,
                VideoCodecEnum actualCodec, VideoCodecEnum codec) {
            this.media = media;
            this.url = url;
            this.quality = quality;
            this.actualCodec = actualCodec;
            this.codec = codec;
        }
    }

    private static final Selection EMPTY =
            new Selection(null, null, null, null, null);

    private DashVideoSelector() {
    }

    /**
     * @param medias   DASH video tracks from {@code dash.video}; {@code null} entries are ignored
     * @param targetQn quality requested in the play-info call ({@code eVar.K.getCode()})
     * @param preferred user codec ({@code eVar.b0})
     * @param fallback  secondary codec ({@code eVar.M})
     */
    public static Selection select(List<DashMediaModel> medias, int targetQn,
            VideoCodecEnum preferred, VideoCodecEnum fallback) {
        if (medias == null || medias.isEmpty()) {
            return EMPTY;
        }

        boolean exact = false;
        boolean playable = false;
        int closestBelow = Integer.MIN_VALUE;
        int lowest = Integer.MAX_VALUE;
        for (DashMediaModel media : medias) {
            if (media == null || QualitySelection.firstPlayableUrl(media) == null) {
                continue;
            }
            playable = true;
            int quality = media.getId();
            if (quality == targetQn) {
                exact = true;
            }
            if (quality < targetQn && quality > closestBelow) {
                closestBelow = quality;
            }
            if (quality < lowest) {
                lowest = quality;
            }
        }
        if (!playable) {
            return EMPTY;
        }
        int chosenQn = exact ? targetQn : (closestBelow != Integer.MIN_VALUE ? closestBelow : lowest);
        // Dolby handling follows the tier that is actually chosen, not the request.
        VideoQuality chosenQuality = QualitySelection.qualityFor(chosenQn);
        boolean dolbyTier = chosenQuality == VideoQuality.Dolby;

        DashMediaModel chosen = null;
        if (dolbyTier) {
            chosen = atQuality(medias, chosenQn, VideoCodecEnum.HEVCDolbyVision);
            if (chosen == null) {
                chosen = atQuality(medias, chosenQn, VideoCodecEnum.HVC1);
            }
        }
        if (chosen == null) {
            chosen = atQuality(medias, chosenQn, preferred);
        }
        if (chosen == null) {
            chosen = atQuality(medias, chosenQn, fallback);
        }
        if (chosen == null) {
            chosen = firstAtQuality(medias, chosenQn);
        }
        if (chosen == null) {
            return EMPTY;
        }

        VideoCodecEnum actualCodec = QualitySelection.codecFor(chosen.getCodecs());
        VideoCodecEnum remembered = null;
        if (dolbyTier && (actualCodec == VideoCodecEnum.HEVCDolbyVision
                || actualCodec == VideoCodecEnum.HVC1)) {
            remembered = actualCodec;
        }
        return new Selection(chosen, QualitySelection.firstPlayableUrl(chosen),
                chosenQuality, actualCodec, remembered);
    }

    /** First playable, non-null track at {@code quality} whose codecs start with {@code codec}. */
    private static DashMediaModel atQuality(List<DashMediaModel> medias, int quality,
            VideoCodecEnum codec) {
        if (codec == null) {
            return null;
        }
        for (DashMediaModel media : medias) {
            if (media != null && media.getId() == quality
                    && QualitySelection.matches(codec, media.getCodecs())
                    && QualitySelection.firstPlayableUrl(media) != null) {
                return media;
            }
        }
        return null;
    }

    /** First playable, non-null track at {@code quality}, whatever its codec. */
    private static DashMediaModel firstAtQuality(List<DashMediaModel> medias, int quality) {
        for (DashMediaModel media : medias) {
            if (media != null && media.getId() == quality
                    && QualitySelection.firstPlayableUrl(media) != null) {
                return media;
            }
        }
        return null;
    }
}
