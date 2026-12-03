package com.xx.blbl.playback;

import com.xx.blbl.model.player.VideoCodecEnum;
import com.xx.blbl.model.video.quality.VideoQuality;

/**
 * What one player instance is actually playing right now, kept apart from the user's preference.
 *
 * <p>{@code ui.fragment.u.Y} resolves each play-info response into a DASH track. The track's
 * tier can be lower than the requested one (the requested tier is absent, unplayable, or the
 * response only serves a lower bucket), so {@code eVar.K}/{@code eVar.b0} — the requested tier
 * and the stored codec preference — must not be read as "what is playing". The in-place reload
 * needs the latter: a snapshot built from the request would report and re-apply a tier that was
 * never on screen.
 *
 * <p>Every {@code o5.e} owns its own instance ({@code public final PlaybackVideoState
 * playbackVideo = new PlaybackVideoState()}), so a new player or fragment never inherits the
 * track of a previous one. The state is in-memory only: the persisted
 * {@code defaultResolution}/{@code videoCodec} preferences are never written here, and the URL is
 * not kept because playback reads it from the resolved track.
 */
public final class PlaybackVideoState {

    /** The track that {@code setMediaSource} actually installed. */
    public static final class State {

        private final VideoQuality quality;
        private final VideoCodecEnum codec;
        private final boolean dash;

        State(VideoQuality quality, VideoCodecEnum codec, boolean dash) {
            this.quality = quality;
            this.codec = codec;
            this.dash = dash;
        }

        /** The tier actually playing, or {@code null} when no tier is known. */
        public VideoQuality quality() {
            return this.quality;
        }

        /** The codec actually playing; {@code null} for DURL/segments or unknown codecs. */
        public VideoCodecEnum codec() {
            return this.codec;
        }

        /** Whether the installed source is a DASH video track. */
        public boolean dash() {
            return this.dash;
        }
    }

    private volatile State current;

    public PlaybackVideoState() {
    }

    /** The state of the last installed source, or {@code null} before the first one. */
    public State current() {
        return this.current;
    }

    /**
     * Records the source handed to {@code setMediaSource}.
     *
     * @param selection the chosen DASH track, or {@code null} when the response has none
     * @param served    the tier the response says it serves ({@code PlayInfoModel.getQuality()},
     *                  or {@code null} when the response does not name one); only used without a
     *                  DASH track, because a DURL has no per-track tier to report
     * @param dash      whether the installed source is a DASH video track
     */
    public void record(DashVideoSelector.Selection selection, VideoQuality served, boolean dash) {
        VideoQuality quality;
        VideoCodecEnum codec;
        if (!dash) {
            // DURL/segments have no per-track tier: report the served quality, no codec.
            // An unknown served tier stays unknown instead of reusing the previous install.
            quality = served;
            codec = null;
        } else if (selection != null && selection.quality != null) {
            quality = selection.quality;
            codec = selection.actualCodec;
        } else {
            // A DASH response whose tracks are all unplayable installs no video track.
            quality = null;
            codec = null;
        }
        this.current = new State(quality, codec, dash);
    }

    /** Forgets the recorded source; used when the player or fragment goes away. */
    public void clear() {
        this.current = null;
    }
}
