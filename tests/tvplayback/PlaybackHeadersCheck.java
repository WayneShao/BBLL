package com.xx.blbl.playback;

import com.xx.blbl.model.video.VideoModel;
import java.util.Map;
import java.util.Objects;

public final class PlaybackHeadersCheck {
    private static void equal(Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError("Expected " + expected + ", got " + actual);
        }
    }

    public static void main(String[] args) {
        Map<String, String> video = PlaybackHeaders.video(null);
        equal("https://www.bilibili.com/", video.get("origin"));
        equal(2, video.size());
        equal("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/116.0.0.0 Safari/537.36", video.get("User-Agent"));

        VideoModel model = new VideoModel();
        model.setBvid("123");
        equal("https://www.bilibili.com/video/BV123", PlaybackHeaders.video(model).get("Referer"));
        model.setBvid("BV123");
        equal("https://www.bilibili.com/video/BVBV123", PlaybackHeaders.video(model).get("Referer"));

        Map<String, String> live = PlaybackHeaders.live(null);
        equal(2, live.size());
        equal("https://live.bilibili.com/", live.get("origin"));
        equal(video.get("User-Agent"), live.get("User-Agent"));
        equal("https://live.bilibili.com", PlaybackHeaders.live(model).get("referer"));
        model.setRedirect_url("");
        equal("https://live.bilibili.com", PlaybackHeaders.live(model).get("referer"));
        model.setRedirect_url("https://live.bilibili.com/42");
        equal("https://live.bilibili.com/42", PlaybackHeaders.live(model).get("referer"));
        System.out.println("PlaybackHeadersCheck OK");
    }
}
