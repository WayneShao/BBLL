package com.xx.blbl.player.live;

import com.xx.blbl.model.live.LiveRoomItem;
import com.xx.blbl.network.response.LiveFollowingItem;
import com.xx.blbl.network.response.LiveRoomPlayInfoV2Response;
import com.xx.blbl.network.response.LiveRoomPlayInfoV2Response.Codec;
import com.xx.blbl.network.response.LiveRoomPlayInfoV2Response.Format;
import com.xx.blbl.network.response.LiveRoomPlayInfoV2Response.Playurl;
import com.xx.blbl.network.response.LiveRoomPlayInfoV2Response.QualityDescription;
import com.xx.blbl.network.response.LiveRoomPlayInfoV2Response.Stream;
import com.xx.blbl.network.response.LiveRoomPlayInfoV2Response.UrlInfo;
import com.xx.blbl.playback.live.LiveStreamPlan;
import com.xx.blbl.playback.live.LiveStreamPlan.LineOption;
import com.xx.blbl.playback.live.LiveStreamPlan.QualityOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Turns the v2 live play-info JSON into a {@link LiveStreamPlan}.
 *
 * <p>The client ships Media3 without {@code media3-exoplayer-hls}, and Bilibili
 * serves FLV over {@code http_stream}; only that protocol/format combination is
 * extracted. Every {@code url_info} entry becomes a switchable CDN line built
 * from {@code host + base_url + extra}.</p>
 */
public final class LivePlayInfoParser {

    private static final String PROTOCOL_HTTP_STREAM = "http_stream";
    private static final String FORMAT_FLV = "flv";
    private static final String CODEC_AVC = "avc";
    private static final String CODEC_HEVC = "hevc";

    private static final int QN_ORIGINAL = 10000;
    private static final int QN_BLU_RAY = 400;
    private static final int QN_ULTRA_HD = 250;
    private static final int QN_HD = 150;
    private static final int QN_SMOOTH = 80;

    private LivePlayInfoParser() {
    }

    /**
     * Parses a play-info payload.
     *
     * @param response    v2 play-info {@code data}; {@code null} is tolerated
     * @param requestedQn quality requested from the API, or {@code <= 0} to use
     *                    whatever quality the server marked current
     * @return an immutable plan; never {@code null}, with no lines when the
     *         room is offline or the answer is malformed
     */
    public static LiveStreamPlan parse(LiveRoomPlayInfoV2Response response, int requestedQn) {
        if (response == null) {
            return LiveStreamPlan.empty(0L, 0);
        }
        long roomId = response.getRoomId() > 0 ? response.getRoomId() : response.getShortId();
        int liveStatus = response.getLiveStatus();
        Playurl playurl = response.getPlayurlInfo().getPlayurl();
        List<QualityDescription> descriptions = playurl.getQualityDescriptions();
        List<Stream> streams = playurl.getStreams();

        List<Integer> availableQns = collectAcceptQns(streams);
        List<QualityOption> qualities = buildQualities(descriptions, availableQns);

        if (liveStatus != LiveStreamPlan.LIVE_STATUS_LIVE) {
            // Offline rooms still expose a quality list, but nothing to play.
            return new LiveStreamPlan(roomId, liveStatus, requestedQn,
                    qualities, Collections.<LineOption>emptyList(), 0);
        }

        List<Codec> candidates = collectFlvCodecs(streams);
        sortCandidates(candidates, requestedQn);

        Codec chosen = null;
        List<LineOption> lines = Collections.emptyList();
        for (Codec candidate : candidates) {
            List<LineOption> candidateLines = buildLines(candidate);
            if (!candidateLines.isEmpty()) {
                chosen = candidate;
                lines = candidateLines;
                break;
            }
        }

        int currentQn = 0;
        if (chosen != null && chosen.getCurrentQn() > 0) {
            currentQn = chosen.getCurrentQn();
        } else if (requestedQn > 0) {
            currentQn = requestedQn;
        } else if (!qualities.isEmpty()) {
            currentQn = qualities.get(0).getQn();
        }

        return new LiveStreamPlan(roomId, liveStatus, currentQn, qualities, lines, 0);
    }

    /** Human readable fallback for a quality id when {@code g_qn_desc} is absent. */
    public static String qualityLabel(int qn) {
        switch (qn) {
            case QN_ORIGINAL:
                return "原画";
            case QN_BLU_RAY:
                return "蓝光";
            case QN_ULTRA_HD:
                return "超清";
            case QN_HD:
                return "高清";
            case QN_SMOOTH:
                return "流畅";
            default:
                return "清晰度 " + qn;
        }
    }

    /**
     * Maps following-live entries to {@link LiveRoomItem}, keeping only rooms
     * that are actually broadcasting ({@code live_status == 1}).
     *
     * <p>Duplicate room ids are dropped across pages through
     * {@code seenRoomIds}, which is updated in place. A {@code null} set is
     * accepted and only de-duplicates within this call.</p>
     */
    public static List<LiveRoomItem> toFollowingLiveRooms(List<LiveFollowingItem> items,
                                                          Set<Long> seenRoomIds) {
        if (items == null || items.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> seen = seenRoomIds == null ? new HashSet<Long>() : seenRoomIds;
        List<LiveRoomItem> rooms = new ArrayList<LiveRoomItem>(items.size());
        for (LiveFollowingItem item : items) {
            if (item == null || item.getLiveStatus() != LiveStreamPlan.LIVE_STATUS_LIVE) {
                continue;
            }
            long roomId = item.getRoomid();
            if (roomId <= 0 || !seen.add(roomId)) {
                continue;
            }
            LiveRoomItem room = new LiveRoomItem();
            room.setRoomid(roomId);
            room.setUid(String.valueOf(item.getUid()));
            room.setUname(item.getUname());
            room.setTitle(item.getTitle());
            room.setCover(item.getRoomCover());
            room.setFace(item.getFace());
            String areaName = item.getAreaNameV2();
            if (areaName.isEmpty()) {
                areaName = item.getAreaName();
            }
            room.setArea_v2_name(areaName);
            long online = item.getOnline();
            if (online <= 0L) {
                online = parseViewerText(item.getTextSmall());
            }
            room.setOnline(online);
            rooms.add(room);
        }
        return rooms;
    }

    private static long parseViewerText(String text) {
        if (text == null) {
            return 0L;
        }
        String trimmed = text.trim();
        if (trimmed.isEmpty()) {
            return 0L;
        }
        try {
            boolean wan = trimmed.endsWith("万");
            String num = wan ? trimmed.substring(0, trimmed.length() - 1).trim() : trimmed;
            double parsed = Double.parseDouble(num);
            if (parsed <= 0.0 || Double.isNaN(parsed) || Double.isInfinite(parsed)) {
                return 0L;
            }
            return wan ? Math.round(parsed * 10000.0) : Math.round(parsed);
        } catch (NumberFormatException ignored) {
            return 0L;
        }
    }

    private static List<Integer> collectAcceptQns(List<Stream> streams) {
        Set<Integer> qns = new LinkedHashSet<Integer>();
        for (Codec codec : collectFlvCodecs(streams)) {
            for (Integer qn : codec.getAcceptQn()) {
                if (qn != null && qn > 0) {
                    qns.add(qn);
                }
            }
        }
        return new ArrayList<Integer>(qns);
    }

    private static List<QualityOption> buildQualities(List<QualityDescription> descriptions,
                                                       List<Integer> availableQns) {
        Map<Integer, String> labels = new LinkedHashMap<Integer, String>();
        for (QualityDescription description : descriptions) {
            if (description == null || description.getQn() <= 0) {
                continue;
            }
            String label = description.getDesc();
            labels.put(description.getQn(), label.isEmpty()
                    ? qualityLabel(description.getQn()) : label);
        }

        List<Integer> order = new ArrayList<Integer>();
        if (!availableQns.isEmpty()) {
            order.addAll(availableQns);
        } else {
            order.addAll(labels.keySet());
        }

        List<QualityOption> qualities = new ArrayList<QualityOption>(order.size());
        Set<Integer> emitted = new HashSet<Integer>();
        for (Integer qn : order) {
            if (qn == null || qn <= 0 || !emitted.add(qn)) {
                continue;
            }
            String label = labels.get(qn);
            qualities.add(new QualityOption(qn, label == null || label.isEmpty()
                    ? qualityLabel(qn) : label));
        }
        return qualities;
    }

    private static List<Codec> collectFlvCodecs(List<Stream> streams) {
        List<Codec> codecs = new ArrayList<Codec>();
        for (Stream stream : streams) {
            if (stream == null
                    || !PROTOCOL_HTTP_STREAM.equalsIgnoreCase(stream.getProtocolName())) {
                continue;
            }
            for (Format format : stream.getFormats()) {
                if (format == null || !FORMAT_FLV.equalsIgnoreCase(format.getFormatName())) {
                    continue;
                }
                for (Codec codec : format.getCodecs()) {
                    if (codec != null) {
                        codecs.add(codec);
                    }
                }
            }
        }
        return codecs;
    }

    /** Sorts in place: requested quality first, then AVC, then HEVC, then order. */
    private static void sortCandidates(List<Codec> candidates, final int requestedQn) {
        final Map<Codec, Integer> originalIndex = new LinkedHashMap<Codec, Integer>();
        for (int i = 0; i < candidates.size(); i++) {
            originalIndex.put(candidates.get(i), i);
        }
        Collections.sort(candidates, new java.util.Comparator<Codec>() {
            @Override
            public int compare(Codec left, Codec right) {
                int scoreDelta = score(right, requestedQn) - score(left, requestedQn);
                if (scoreDelta != 0) {
                    return scoreDelta;
                }
                return originalIndex.get(left) - originalIndex.get(right);
            }
        });
    }

    private static int score(Codec codec, int requestedQn) {
        int score = 0;
        if (requestedQn > 0 && codec.getAcceptQn().contains(requestedQn)) {
            score += 100;
        }
        if (requestedQn > 0 && codec.getCurrentQn() == requestedQn) {
            score += 40;
        }
        String name = codec.getCodecName();
        if (CODEC_AVC.equalsIgnoreCase(name)) {
            score += 20;
        } else if (CODEC_HEVC.equalsIgnoreCase(name)) {
            score += 10;
        }
        return score;
    }

    private static List<LineOption> buildLines(Codec codec) {
        List<LineOption> lines = new ArrayList<LineOption>();
        Set<String> seenUrls = new HashSet<String>();
        for (UrlInfo info : codec.getUrlInfo()) {
            if (info == null) {
                continue;
            }
            String host = info.getHost().trim();
            String url = joinUrl(host, codec.getBaseUrl().trim(), info.getExtra().trim());
            if (url.isEmpty() || !seenUrls.add(url)) {
                continue;
            }
            int index = lines.size();
            String label = index == 0 ? "主线" : "线路 " + (index + 1);
            lines.add(new LineOption(label, host, url));
        }
        return lines;
    }

    private static String joinUrl(String host, String baseUrl, String extra) {
        if (baseUrl.isEmpty()) {
            return "";
        }
        String url;
        if (isAbsolute(baseUrl)) {
            url = baseUrl.startsWith("//") ? "https:" + baseUrl : baseUrl;
        } else {
            if (host.isEmpty()) {
                return "";
            }
            String normalizedHost = host.endsWith("/")
                    ? host.substring(0, host.length() - 1) : host;
            String path = baseUrl.startsWith("/") ? baseUrl : "/" + baseUrl;
            url = normalizedHost + path;
        }
        if (!extra.isEmpty()) {
            if (extra.startsWith("?") || extra.startsWith("&")) {
                url = url + extra;
            } else if (url.indexOf('?') >= 0) {
                url = url + "&" + extra;
            } else {
                url = url + "?" + extra;
            }
        }
        return url;
    }

    private static boolean isAbsolute(String url) {
        return url.regionMatches(true, 0, "http://", 0, 7)
                || url.regionMatches(true, 0, "https://", 0, 8)
                || url.startsWith("//");
    }
}
