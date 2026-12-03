package com.xx.blbl.ui.adapter.dynamic;

import com.xx.blbl.model.video.VideoModel;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class DynamicVideoPageTest {
    private static List<VideoModel> videos(long... aids) {
        List<VideoModel> result = new ArrayList<>();
        for (long aid : aids) {
            VideoModel video = new VideoModel();
            video.setAid(aid);
            result.add(video);
        }
        return result;
    }

    @Test public void sixExistingItemsDoNotTriggerFiltering() {
        List<VideoModel> incoming = videos(6, 6, 2);
        assertEquals(incoming, DynamicVideoPage.newItems(videos(1, 2, 3, 4, 5, 6), incoming));
    }

    @Test public void onlyLastFiveExistingAidsAreCompared() {
        List<VideoModel> existing = videos(1, 2, 3, 4, 5, 6, 7);
        List<VideoModel> incoming = videos(2, 3, 7, 8, 8);
        List<VideoModel> accepted = DynamicVideoPage.newItems(existing, incoming);
        assertEquals(java.util.Arrays.asList(incoming.get(0), incoming.get(3), incoming.get(4)), accepted);
        assertEquals(7, existing.size());
        assertEquals(5, incoming.size());
    }
}
