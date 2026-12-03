package com.xx.blbl.playback;

import com.xx.blbl.model.player.DashMediaModel;
import com.xx.blbl.model.player.VideoCodecEnum;
import java.util.List;

/**
 * Chooses the DASH video track that {@code ui.fragment.u.Y(PlayInfoModel)} hands to the player.
 *
 * <p>Restored from the 1.5.2 APK ({@code classes.dex}, {@code u.Y}): the JADX export had the
 * empty-playlist guard inverted and flattened the codec fallback chain, which left playback with
 * no track at all. The order the APK really uses is:
 *
 * <ol>
 *   <li>when Dolby quality is selected, a track whose codecs start with
 *       {@link VideoCodecEnum#HEVCDolbyVision}, then one starting with {@link VideoCodecEnum#HVC1};
 *       such a match is remembered as the preferred codec ({@code b0});</li>
 *   <li>a track whose codecs start with the preferred codec;</li>
 *   <li>a track whose codecs start with the fallback codec ({@code M});</li>
 *   <li>the first track of the list.</li>
 * </ol>
 *
 * <p>Matching is Kotlin's case-sensitive {@code startsWith} ({@code kotlin.text.x.u(codecs, value,
 * false)}), not a substring test. Once a track matches, an empty {@code playableURLs()} ends the
 * search with no track, and that track is never recorded as the preferred codec.
 *
 * <p>The application runs on API 21 without library desugaring, so the selection keeps to plain
 * {@code java.util} collections and does not depend on platform functional interfaces.
 */
public final class DashVideoSelector {

    /** The track to play and the codec preference the decision implies. */
    public static final class Selection {

        /** The chosen track, or {@code null} when nothing in the list is playable. */
        public final DashMediaModel media;

        /** The codec to store in {@code b0}, or {@code null} to keep the current one. */
        public final VideoCodecEnum codec;

        Selection(DashMediaModel media, VideoCodecEnum codec) {
            this.media = media;
            this.codec = codec;
        }
    }

    /**
     * Playability of one track. Production uses {@link #PLAYABLE}, which asks the model's
     * {@code playableURLs()}; the check exists because a real {@link DashMediaModel} always
     * reports at least its {@code base_url}, so the empty-playlist branch cannot be built from a
     * model alone.
     */
    interface Playable {
        boolean isPlayable(DashMediaModel media);
    }

    private static final Playable PLAYABLE = new Playable() {
        @Override
        public boolean isPlayable(DashMediaModel media) {
            return !media.playableURLs().isEmpty();
        }
    };

    private DashVideoSelector() {
    }

    public static Selection select(List<DashMediaModel> medias, boolean dolbyQuality, VideoCodecEnum preferred,
            VideoCodecEnum fallback) {
        return select(medias, dolbyQuality, preferred, fallback, PLAYABLE);
    }

    /**
     * Same selection with playability supplied by the caller. Package-visible for the isolated
     * behaviour check only.
     */
    static Selection select(List<DashMediaModel> medias, boolean dolbyQuality, VideoCodecEnum preferred,
            VideoCodecEnum fallback, Playable playable) {
        if (medias == null || medias.isEmpty()) {
            return new Selection(null, null);
        }
        if (dolbyQuality) {
            Selection dolby = first(medias, VideoCodecEnum.HEVCDolbyVision, playable);
            if (dolby != null) {
                return dolby;
            }
            Selection hvc1 = first(medias, VideoCodecEnum.HVC1, playable);
            if (hvc1 != null) {
                return hvc1;
            }
        }
        Selection preferredMatch = first(medias, preferred, playable);
        if (preferredMatch != null) {
            // The preferred codec is already b0; the APK does not write it back.
            return new Selection(preferredMatch.media, null);
        }
        Selection fallbackMatch = first(medias, fallback, playable);
        if (fallbackMatch != null) {
            // A fallback-codec hit is played but never stored as the preferred codec.
            return new Selection(fallbackMatch.media, null);
        }
        DashMediaModel head = medias.get(0);
        return new Selection(playable.isPlayable(head) ? head : null, null);
    }

    /**
     * First track whose codecs start with {@code codec}, or {@code null} when none does. A match
     * with no playable URL is terminal: it yields no track and no codec to remember.
     */
    private static Selection first(List<DashMediaModel> medias, VideoCodecEnum codec, Playable playable) {
        if (codec == null) {
            return null;
        }
        for (DashMediaModel media : medias) {
            if (media.getCodecs().startsWith(codec.getValue())) {
                return playable.isPlayable(media) ? new Selection(media, codec) : new Selection(null, null);
            }
        }
        return null;
    }
}
