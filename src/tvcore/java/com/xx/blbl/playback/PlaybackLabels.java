package com.xx.blbl.playback;

import com.xx.blbl.model.player.VideoCodecEnum;
import com.xx.blbl.model.video.quality.VideoQuality;

/**
 * Row text for the settings menu when the installed source names its tier or codec.
 *
 * <p>A response can install a source without naming its tier (DURL, or a track id with no
 * {@link VideoQuality}) or its codec (DURL, or a DASH track whose codec string has no
 * {@link VideoCodecEnum}). The previous episode's row must not stay on screen then: both rows
 * are cleared through the same {@code null} value that also drops the menu highlight, and the
 * view resolves the neutral text from its own resources.
 */
public final class PlaybackLabels {

    private PlaybackLabels() {
    }

    /** The tier's display name, or {@code unknownText} when the installed tier is unknown. */
    public static String quality(VideoQuality quality, String unknownText) {
        return quality != null ? quality.getShowName() : unknownText;
    }

    /** The codec's display name, or {@code unknownText} when the installed codec is unknown. */
    public static String codec(VideoCodecEnum codec, String unknownText) {
        return codec != null ? codec.getShowName() : unknownText;
    }

    /**
     * Whether the quality menu highlights {@code item}: only a known applied tier selects an
     * entry, so a cleared row leaves the whole menu unselected.
     */
    public static boolean highlights(VideoQuality applied, VideoQuality item) {
        return applied != null && item != null && applied.getCode() == item.getCode();
    }

    /**
     * Whether the codec menu highlights {@code item}: only a known applied codec selects an
     * entry, so a cleared row leaves the whole menu unselected.
     */
    public static boolean highlights(VideoCodecEnum applied, VideoCodecEnum item) {
        return applied != null && item != null && applied.getCode() == item.getCode();
    }
}
