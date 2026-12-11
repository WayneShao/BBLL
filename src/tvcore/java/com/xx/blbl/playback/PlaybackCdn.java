package com.xx.blbl.playback;

import com.xx.blbl.model.player.DashInfoModel;
import com.xx.blbl.model.player.DashMediaModel;
import com.xx.blbl.model.player.PlayInfoModel;
import com.xx.blbl.model.player.VideoSegmentModel;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

/** DASH and segmented-video CDN URL normalization and mirror ranking. */
public final class PlaybackCdn {
    private static final String MIRROR = "upos-sz-mirrorhw.bilivideo.com";
    private PlaybackCdn() {}

    /**
     * Ranks Bilibili's returned base/backup URLs without rewriting hosts:
     * healthy official {@code upos-} / {@code bilivideo.com} mirrors first,
     * demoting {@code upos-sz-mirrorhw}, non-official {@code bilivideo.cn},
     * Akamai ({@code .akamaized.net}, which rejects open range requests), and
     * PCDN ({@code mcdn}, {@code szbdyd}, {@code edge.mountaintoys.cn},
     * {@code .pcdn.}, raw IPv4) to backup positions.
     */
    public static void apply(PlayInfoModel info) {
        applySmartOrder(info);
    }

    /** Legacy BBLL normalization that forces all bilivideo tracks onto mirrorhw (for A/B profiling). */
    public static void applyLegacyMirrorHw(PlayInfoModel info) {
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

    public static void applySmartOrder(PlayInfoModel info) {
        if (info == null) return;
        DashInfoModel dash = info.getDash();
        if (dash != null) {
            rankTracks(dash.getVideo());
            rankTracks(dash.getAudio());
            if (dash.getDolby() != null) {
                rankTracks(dash.getDolby().getAudio());
            }
            if (dash.getFlac() != null && dash.getFlac().getAudio() != null) {
                rankTrack(dash.getFlac().getAudio());
            }
        }
        if (info.getDurl() != null) {
            for (VideoSegmentModel segment : info.getDurl()) {
                if (segment == null) continue;
                List<String> ranked = rankUrls(segment.getUrl(), segment.getBackup_url());
                if (!ranked.isEmpty()) {
                    segment.setUrl(ranked.get(0));
                    segment.setBackup_url(new ArrayList<>(ranked.subList(1, ranked.size())));
                }
            }
        }
    }

    /** Returns all non-blank candidate URLs for a DASH track in priority order. */
    public static List<String> candidateUrls(DashMediaModel track) {
        if (track == null) return new ArrayList<>();
        return collectUnique(track.getBase_url(), track.getBackup_url());
    }

    /** Returns all non-blank candidate URLs for a DURL segment in priority order. */
    public static List<String> candidateUrls(VideoSegmentModel segment) {
        if (segment == null) return new ArrayList<>();
        return collectUnique(segment.getUrl(), segment.getBackup_url());
    }

    public static List<String> rankUrls(String primary, List<String> backups) {
        List<String> all = collectUnique(primary, backups);
        if (all.size() <= 1) {
            return all;
        }
        ArrayList<String> tier0 = new ArrayList<>();
        ArrayList<String> tier1 = new ArrayList<>();
        ArrayList<String> tier2 = new ArrayList<>();
        ArrayList<String> tierAkamai = new ArrayList<>();
        ArrayList<String> tierBackup = new ArrayList<>();
        for (String url : all) {
            switch (hostTier(url)) {
                case 0: tier0.add(url); break;
                case 1: tier1.add(url); break;
                case 2: tier2.add(url); break;
                case 3: tierAkamai.add(url); break;
                default: tierBackup.add(url); break;
            }
        }
        ArrayList<String> result = new ArrayList<>(all.size());
        result.addAll(tier0);
        result.addAll(tier1);
        result.addAll(tier2);
        result.addAll(tierAkamai);
        result.addAll(tierBackup);
        return result;
    }

    private static void rankTracks(List<DashMediaModel> tracks) {
        if (tracks == null) return;
        for (DashMediaModel track : tracks) {
            rankTrack(track);
        }
    }

    private static void rankTrack(DashMediaModel track) {
        if (track == null) return;
        List<String> ranked = rankUrls(track.getBase_url(), track.getBackup_url());
        if (!ranked.isEmpty()) {
            track.setBase_url(ranked.get(0));
            track.setBackup_url(new ArrayList<>(ranked.subList(1, ranked.size())));
        }
    }

    private static List<String> collectUnique(String primary, List<String> backups) {
        LinkedHashSet<String> set = new LinkedHashSet<>();
        if (QualitySelection.hasText(primary)) {
            set.add(primary.trim());
        }
        if (backups != null) {
            for (String url : backups) {
                if (QualitySelection.hasText(url)) {
                    set.add(url.trim());
                }
            }
        }
        return new ArrayList<>(set);
    }

    static int hostTier(String url) {
        String host = extractHost(url);
        if (host.isEmpty() || isIpv4(host)
                || host.contains("mcdn.bilivideo.")
                || host.contains("szbdyd.com")
                || host.contains("edge.mountaintoys.cn")
                || host.contains(".pcdn.")) {
            return 4;
        }
        // Akamai nodes only accept a closed byte range and answer open-range or
        // range-less requests with HTTP 403. Keep them behind every regular
        // route (including the mirrorhw demotion) but before PCDN backups, so a
        // single Akamai candidate still remains playable.
        if (isAkamaiHost(host)) {
            return 3;
        }
        if (host.equals(MIRROR)) {
            return 1;
        }
        if (host.contains("bilivideo.com")) {
            return 0;
        }
        return 2;
    }

    static boolean isAkamaiHost(String host) {
        if (host == null || host.isEmpty()) {
            return false;
        }
        String lower = host.toLowerCase(Locale.US);
        return lower.equals("akamaized.net") || lower.endsWith(".akamaized.net");
    }

    static String extractHost(String url) {
        if (url == null) return "";
        int scheme = url.indexOf("://");
        int start = scheme >= 0 ? scheme + 3 : 0;
        int end = url.length();
        int slash = url.indexOf('/', start);
        if (slash >= 0 && slash < end) end = slash;
        int q = url.indexOf('?', start);
        if (q >= 0 && q < end) end = q;
        int colon = url.indexOf(':', start);
        if (colon >= 0 && colon < end) end = colon;
        return url.substring(start, end).toLowerCase(Locale.US);
    }

    private static boolean isIpv4(String host) {
        int dots = 0;
        int partLen = 0;
        for (int i = 0; i < host.length(); i++) {
            char c = host.charAt(i);
            if (c == '.') {
                if (partLen == 0) return false;
                dots++;
                partLen = 0;
            } else if (c >= '0' && c <= '9') {
                partLen++;
                if (partLen > 3) return false;
            } else {
                return false;
            }
        }
        return dots == 3 && partLen > 0;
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
