package com.xx.blbl.playback;

import com.xx.blbl.model.video.VideoModel;
import java.util.HashMap;
import java.util.Map;

/** Per-request headers for the VOD and live media sources, not the JSON API. */
public final class PlaybackHeaders {
    private static final String UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/116.0.0.0 Safari/537.36";

    private PlaybackHeaders() {}

    private static Map<String, String> base(String origin) {
        Map<String, String> headers = new HashMap<>();
        headers.put("User-Agent", UA);
        headers.put("origin", origin);
        return headers;
    }

    public static Map<String, String> video(VideoModel video) {
        Map<String, String> headers = base("https://www.bilibili.com/");
        // 1.5.2 appends the BVID literally, even when it already starts with BV.
        if (video != null) headers.put("Referer", "https://www.bilibili.com/video/BV" + video.getBvid());
        return headers;
    }

    public static Map<String, String> live(VideoModel room) {
        Map<String, String> headers = base("https://live.bilibili.com/");
        if (room != null) {
            String redirect = room.getRedirect_url();
            headers.put("referer", redirect == null || redirect.isEmpty() ? "https://live.bilibili.com" : redirect);
        }
        return headers;
    }
}
