package com.xx.blbl.playback;

import com.xx.blbl.model.player.DashInfoModel;
import com.xx.blbl.model.player.DashMediaModel;
import com.xx.blbl.model.player.PlayInfoModel;
import com.xx.blbl.model.player.VideoSegmentModel;
import java.util.ArrayList;
import java.util.List;

/** The repaired TV client's DASH and segmented-video URL normalization. */
public final class PlaybackCdn {
    private static final String MIRROR = "upos-sz-mirrorhw.bilivideo.com";
    private PlaybackCdn() {}

    public static void apply(PlayInfoModel info) {
        if (info == null) return;
        DashInfoModel dash = info.getDash();
        if (dash != null) {
            updateTracks(dash.getVideo());
            updateTracks(dash.getAudio());
        }
        if (info.getDurl() != null) {
            for (VideoSegmentModel segment : info.getDurl()) {
                segment.setUrl(rewrite(segment.getUrl()));
                segment.setBackup_url(rewriteBackups(segment.getBackup_url()));
            }
        }
    }

    private static void updateTracks(List<DashMediaModel> tracks) {
        if (tracks == null) return;
        for (DashMediaModel track : tracks) {
            String primary = rewrite(track.getBase_url());
            List<String> backups = track.getBackup_url();
            if (backups != null) {
                for (String backup : backups) {
                    if (backup.contains("bilivideo.com")) {
                        int path = backup.indexOf("/upgcxcode/");
                        if (path >= 0) primary = "https://" + MIRROR + backup.substring(path);
                        break;
                    }
                }
            }
            track.setBase_url(primary);
            track.setBackup_url(rewriteBackups(backups));
        }
    }

    private static ArrayList<String> rewriteBackups(List<String> urls) {
        if (urls == null) return null;
        ArrayList<String> result = new ArrayList<>(urls.size());
        for (String url : urls) result.add(rewrite(url));
        return result;
    }

    private static String rewrite(String url) {
        if (url == null || url.contains("bilivideo.com") || !url.contains("bilivideo")) return url;
        int scheme = url.indexOf("://");
        if (scheme < 0) return url;
        int firstSlash = url.indexOf('/', scheme + 3);
        if (firstSlash < 0) return url;
        int path = url.indexOf("/upgcxcode/");
        if (path < 0) path = url.indexOf("/v1/resource/");
        return url.substring(0, scheme + 3) + MIRROR + url.substring(path < 0 ? firstSlash : path);
    }
}
