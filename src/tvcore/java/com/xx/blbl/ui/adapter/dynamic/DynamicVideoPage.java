package com.xx.blbl.ui.adapter.dynamic;

import com.xx.blbl.model.video.VideoModel;
import java.util.ArrayList;
import java.util.List;

final class DynamicVideoPage {
    private static final int OVERLAP = 5;

    private DynamicVideoPage() {}

    static List<VideoModel> newItems(List<VideoModel> existing, List<VideoModel> incoming) {
        if (existing.size() <= OVERLAP + 1) {
            return incoming;
        }
        List<VideoModel> tail = existing.subList(existing.size() - OVERLAP, existing.size());
        List<VideoModel> accepted = new ArrayList<>(incoming.size());
        for (VideoModel video : incoming) {
            if (!containsAid(tail, video.getAid())) {
                accepted.add(video);
            }
        }
        return accepted;
    }

    private static boolean containsAid(List<VideoModel> videos, long aid) {
        for (VideoModel video : videos) {
            if (video.getAid() == aid) {
                return true;
            }
        }
        return false;
    }
}
