package com.xx.blbl.playback;

import com.xx.blbl.model.player.DashMediaModel;
import com.xx.blbl.model.player.VideoCodecEnum;
import com.xx.blbl.model.video.quality.VideoQuality;
import java.util.ArrayList;
import java.util.List;

/**
 * Quality-level helpers shared by the DASH video selector and the player menus.
 *
 * <p>Quality selection follows the player's visible preference: an available target quality is
 * kept, otherwise the closest available quality below it wins, and when every available quality
 * is above the target the lowest one wins. Codes are compared numerically, so the rules apply to
 * 480P/720P/1080P as well as Dolby (126) and intermediate codes such as 720P60.
 */
public final class QualitySelection {

    /** Codec menu order used by {@code MyPlayerSettingView}. */
    private static final VideoCodecEnum[] MENU_CODECS = {
        VideoCodecEnum.AVC,
        VideoCodecEnum.HEVC,
        VideoCodecEnum.HVC1,
        VideoCodecEnum.AV1,
        VideoCodecEnum.HEVCDolbyVision,
        VideoCodecEnum.VP9
    };

    private QualitySelection() {
    }

    /**
     * Picks the quality to play for {@code targetCode}: the target itself when present, otherwise
     * the highest quality below it, otherwise the lowest quality in the list.
     *
     * @return the chosen quality, or {@code null} when {@code available} is null/empty
     */
    public static VideoQuality select(List<VideoQuality> available, int targetCode) {
        if (available == null || available.isEmpty()) {
            return null;
        }
        VideoQuality exact = null;
        VideoQuality closestBelow = null;
        VideoQuality lowest = null;
        for (VideoQuality quality : available) {
            if (quality == null) {
                continue;
            }
            int code = quality.getCode();
            if (code == targetCode && exact == null) {
                exact = quality;
            }
            if (code < targetCode && (closestBelow == null || code > closestBelow.getCode())) {
                closestBelow = quality;
            }
            if (lowest == null || code < lowest.getCode()) {
                lowest = quality;
            }
        }
        if (exact != null) {
            return exact;
        }
        return closestBelow != null ? closestBelow : lowest;
    }

    /**
     * The quality menu for one play-info response, rebuilt from that response only.
     *
     * <p>The menu never keeps entries from an earlier episode: the previous code only replaced
     * it when the new accept list was longer, so a new episode with the same number of tiers
     * kept offering tiers it no longer serves.
     *
     * <p>{@code accept_quality} is the server's list of tiers the title supports, not the list
     * of tracks this response happens to contain. A response fetched for 720P can still serve
     * 1080P when the next request asks for it, so the accepted tiers are the menu even when only
     * a lower DASH track is present right now — intersecting with the current tracks would hide
     * the higher tier and break switching to it.
     *
     * <p>The playable track tiers are only a fallback for a response that carries no usable
     * {@code accept_quality} (missing, empty, or only null/unknown codes); then they are offered
     * highest first. With neither accepted tiers nor playable tracks the menu is empty, which is
     * how a response without any tier information replaces the previous episode's menu instead
     * of leaving it on screen.
     *
     * @param acceptQuality {@code accept_quality} of the response; may be null or contain nulls
     * @param tracks        {@code dash.video} of the response; may be null or contain nulls
     * @return the tiers in menu order; empty when this response offers none
     */
    public static ArrayList<VideoQuality> menu(List<Integer> acceptQuality,
            List<DashMediaModel> tracks) {
        ArrayList<VideoQuality> accepted = new ArrayList<>();
        if (acceptQuality != null) {
            for (Integer code : acceptQuality) {
                if (code == null) {
                    continue;
                }
                VideoQuality quality = qualityFor(code.intValue());
                if (quality != null && !accepted.contains(quality)) {
                    accepted.add(quality);
                }
            }
        }
        if (!accepted.isEmpty()) {
            return accepted;
        }
        ArrayList<VideoQuality> playable = new ArrayList<>();
        if (tracks != null) {
            for (DashMediaModel media : tracks) {
                if (media == null || firstPlayableUrl(media) == null) {
                    continue;
                }
                VideoQuality quality = qualityFor(media.getId());
                if (quality != null && !playable.contains(quality)) {
                    playable.add(quality);
                }
            }
        }
        // No usable accept_quality: offer the tiers this response can actually play.
        for (int i = 1; i < playable.size(); i++) {
            VideoQuality current = playable.get(i);
            int j = i - 1;
            while (j >= 0 && playable.get(j).getCode() < current.getCode()) {
                playable.set(j + 1, playable.get(j));
                j--;
            }
            playable.set(j + 1, current);
        }
        return playable;
    }

    /**
     * The tier the player UI may report after {@code Y} installed a source.
     *
     * <p>The menu lets the user request a tier the response does not carry yet, and a DURL
     * response can serve a lower tier than the one requested. Reporting the request would then
     * claim a tier that is not on screen, so the reported tier comes from the installed source:
     * a DASH item reports the chosen track, a DURL item reports the quality the play info names.
     *
     * <p>When the source is not installed ({@code NONE}) or the response names no usable tier
     * ({@code served} is null), the result is null: the caller must keep quiet instead of
     * presenting the request as the actual tier.
     *
     * @param source   what {@code DashPlaybackFlow.plan} installed
     * @param selected the tier of the chosen DASH track; may be null for an unknown id
     * @param served   the tier the play info reports for a DURL response; may be null
     * @return the tier to display, or null when there is nothing honest to display
     */
    public static VideoQuality displayedQuality(DashPlaybackFlow.Source source,
            VideoQuality selected, VideoQuality served) {
        if (source == DashPlaybackFlow.Source.MERGED
                || source == DashPlaybackFlow.Source.VIDEO_ONLY) {
            return selected;
        }
        if (source == DashPlaybackFlow.Source.SEGMENTS) {
            return served;
        }
        return null;
    }

    /** Maps a DASH video id to its enum, or {@code null} when the id has no counterpart. */
    public static VideoQuality qualityFor(int code) {
        for (VideoQuality quality : VideoQuality.values()) {
            if (quality.getCode() == code) {
                return quality;
            }
        }
        return null;
    }

    /** Maps a codec string ({@code avc1.640028}, {@code hvc1...}) to its enum. */
    public static VideoCodecEnum codecFor(String codecs) {
        if (codecs == null) {
            return null;
        }
        for (VideoCodecEnum codec : MENU_CODECS) {
            if (codecs.startsWith(codec.getValue())) {
                return codec;
            }
        }
        return null;
    }

    /** True when the codec string belongs to {@code codec}, using the same prefix rule. */
    public static boolean matches(VideoCodecEnum codec, String codecs) {
        return codec != null && codecs != null && codecs.startsWith(codec.getValue());
    }

    /**
     * The codecs actually offered by these tracks, in menu order and without duplicates.
     * Tracks with no usable URL are ignored, so the menu never offers a dead stream.
     */
    public static ArrayList<VideoCodecEnum> availableCodecs(List<DashMediaModel> medias) {
        ArrayList<VideoCodecEnum> result = new ArrayList<>();
        if (medias == null) {
            return result;
        }
        for (VideoCodecEnum codec : MENU_CODECS) {
            for (DashMediaModel media : medias) {
                if (media != null && firstPlayableUrl(media) != null
                        && matches(codec, media.getCodecs())) {
                    result.add(codec);
                    break;
                }
            }
        }
        return result;
    }

    /**
     * The URL playback should use, or {@code null} when the track has no URL at all.
     *
     * <p>This reads {@link DashMediaModel#getBase_url()} and
     * {@link DashMediaModel#getBackup_url()} directly instead of calling
     * {@link DashMediaModel#playableURLs()}: that method fills a list with the base URL (which
     * may be {@code null} after Gson parsing) and every backup entry (which may be {@code null}),
     * then sorts it with a comparator that calls {@code contains} on each element. Either case
     * throws, which would abort playback selection for the whole video.
     *
     * <p>The chosen URL keeps the model's preference for a direct CDN over the
     * {@code szbdyd.com}/{@code mcdn.bilivideo.} mirrors: the first non-empty direct URL wins,
     * otherwise the first non-empty URL. A base URL that is empty, null or whitespace-only is
     * skipped, so a track that only has backup URLs is still playable and a blank base cannot
     * shadow a working backup.
     */
    public static String firstPlayableUrl(DashMediaModel media) {
        if (media == null) {
            return null;
        }
        String firstAny = null;
        String firstDirect = null;
        String base = media.getBase_url();
        if (hasText(base)) {
            firstAny = base;
            if (!isProxyUrl(base)) {
                firstDirect = base;
            }
        }
        ArrayList<String> backups = media.getBackup_url();
        if (backups != null) {
            for (String url : backups) {
                if (!hasText(url)) {
                    continue;
                }
                if (firstAny == null) {
                    firstAny = url;
                }
                if (firstDirect == null && !isProxyUrl(url)) {
                    firstDirect = url;
                    break;
                }
            }
        }
        return firstDirect != null ? firstDirect : firstAny;
    }

    /**
     * Whether a URL can actually be requested.
     *
     * <p>A string of spaces or tabs is not a URL: the server sometimes answers with a blank
     * base URL, and the player would fail on it while a valid backup URL sits next to it.
     */
    public static boolean hasText(String url) {
        if (url == null) {
            return false;
        }
        for (int i = 0; i < url.length(); i++) {
            if (!Character.isWhitespace(url.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    /** Mirrors the host check {@code DashMediaModel#playableURLs()} used for sorting. */
    private static boolean isProxyUrl(String url) {
        return url.contains("szbdyd.com") || url.contains("mcdn.bilivideo.");
    }
}
