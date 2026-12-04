package com.xx.blbl.playback;

import com.google.gson.Gson;
import com.xx.blbl.model.live.LiveRoomItem;
import com.xx.blbl.network.response.LiveFollowingItem;
import com.xx.blbl.network.response.LiveFollowingResponse;
import com.xx.blbl.network.response.LiveRoomPlayInfoV2Response;
import com.xx.blbl.playback.live.LiveReconnectBackoff;
import com.xx.blbl.playback.live.LiveStreamPlan;
import com.xx.blbl.playback.live.LiveStreamPlan.LineOption;
import com.xx.blbl.playback.live.LiveStreamPlan.QualityOption;
import com.xx.blbl.player.live.LivePlayInfoParser;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class LiveV2AndReconnectTest {

    private static final Gson GSON = new Gson();

    @Test
    public void parsesV2FlvQualityAndEveryLine() {
        String json = "{"
                + "\"room_id\":2233,\"short_id\":0,\"uid\":672328094,\"live_status\":1,"
                + "\"playurl_info\":{\"playurl\":{"
                + "\"g_qn_desc\":[{\"qn\":10000,\"desc\":\"原画\"},"
                + "{\"qn\":400,\"desc\":\"蓝光\"},{\"qn\":250,\"desc\":\"超清\"}],"
                + "\"stream\":[{\"protocol_name\":\"http_stream\",\"format\":[{"
                + "\"format_name\":\"flv\",\"codec\":[{"
                + "\"codec_name\":\"avc\",\"current_qn\":10000,"
                + "\"accept_qn\":[10000,400,250],"
                + "\"base_url\":\"/live-bvc/abc/live_2233.flv\","
                + "\"url_info\":["
                + "{\"host\":\"https://cn-a.example.com\",\"extra\":\"?token=a\"},"
                + "{\"host\":\"https://cn-b.example.com\",\"extra\":\"?token=b\"}"
                + "]}]}]}]}}}";

        LiveRoomPlayInfoV2Response response =
                GSON.fromJson(json, LiveRoomPlayInfoV2Response.class);
        LiveStreamPlan plan = LivePlayInfoParser.parse(response, 10000);

        assertTrue(plan.isLive());
        assertEquals(2233L, plan.getCanonicalRoomId());
        assertEquals(10000, plan.getCurrentQn());
        assertEquals(3, plan.getQualities().size());
        assertEquals("原画", plan.getQualities().get(0).getLabel());
        assertEquals(400, plan.getQualities().get(1).getQn());
        assertEquals("蓝光", plan.getQualities().get(1).getLabel());

        assertEquals(2, plan.getLines().size());
        assertEquals("主线", plan.getLines().get(0).getLabel());
        assertEquals("线路 2", plan.getLines().get(1).getLabel());
        assertEquals("https://cn-a.example.com/live-bvc/abc/live_2233.flv?token=a",
                plan.getLines().get(0).getUrl());
        assertEquals("https://cn-a.example.com", plan.getLines().get(0).getHost());
        assertEquals(0, plan.getSelectedLineIndex());
        assertEquals(plan.getLines().get(0), plan.getSelectedLine());
    }

    @Test
    public void requestedQualityPrefersMatchingAvcCodec() {
        String json = "{"
                + "\"room_id\":9,\"live_status\":1,"
                + "\"playurl_info\":{\"playurl\":{\"stream\":[{"
                + "\"protocol_name\":\"http_stream\",\"format\":[{\"format_name\":\"flv\","
                + "\"codec\":["
                + "{\"codec_name\":\"hevc\",\"current_qn\":400,"
                + "\"accept_qn\":[400,250],\"base_url\":\"/hevc.flv\","
                + "\"url_info\":[{\"host\":\"https://hevc.example.com\",\"extra\":\"\"}]},"
                + "{\"codec_name\":\"avc\",\"current_qn\":10000,"
                + "\"accept_qn\":[10000,400,250],\"base_url\":\"/avc.flv\","
                + "\"url_info\":[{\"host\":\"https://avc.example.com\",\"extra\":\"\"}]}"
                + "]}]}]}}}";

        LiveRoomPlayInfoV2Response response =
                GSON.fromJson(json, LiveRoomPlayInfoV2Response.class);
        LiveStreamPlan plan = LivePlayInfoParser.parse(response, 10000);
        assertEquals(10000, plan.getCurrentQn());
        assertEquals(1, plan.getLines().size());
        assertEquals("https://avc.example.com/avc.flv", plan.getLines().get(0).getUrl());

        LiveStreamPlan lower = LivePlayInfoParser.parse(response, 400);
        assertEquals(400, lower.getCurrentQn());
        assertEquals("https://hevc.example.com/hevc.flv", lower.getLines().get(0).getUrl());
    }

    @Test
    public void qualityLabelsFallBackWhenDescriptionsAreMissing() {
        String json = "{"
                + "\"room_id\":10,\"live_status\":1,"
                + "\"playurl_info\":{\"playurl\":{\"stream\":[{"
                + "\"protocol_name\":\"http_stream\",\"format\":[{\"format_name\":\"flv\","
                + "\"codec\":[{\"codec_name\":\"avc\",\"current_qn\":250,"
                + "\"accept_qn\":[10000,400,250,150,80],\"base_url\":\"/live.flv\","
                + "\"url_info\":[{\"host\":\"https://h.example.com\",\"extra\":\"\"}]}]}]}]}}}";

        LiveRoomPlayInfoV2Response response =
                GSON.fromJson(json, LiveRoomPlayInfoV2Response.class);
        LiveStreamPlan plan = LivePlayInfoParser.parse(response, 250);
        List<QualityOption> qualities = plan.getQualities();
        assertEquals(5, qualities.size());
        assertEquals("原画", qualities.get(0).getLabel());
        assertEquals("蓝光", qualities.get(1).getLabel());
        assertEquals("超清", qualities.get(2).getLabel());
        assertEquals("高清", qualities.get(3).getLabel());
        assertEquals("流畅", qualities.get(4).getLabel());
    }

    @Test
    public void duplicateUrlInfosProduceOneLine() {
        String json = "{"
                + "\"room_id\":11,\"live_status\":1,"
                + "\"playurl_info\":{\"playurl\":{\"stream\":[{"
                + "\"protocol_name\":\"http_stream\",\"format\":[{\"format_name\":\"flv\","
                + "\"codec\":[{\"codec_name\":\"avc\",\"current_qn\":10000,"
                + "\"accept_qn\":[10000],\"base_url\":\"/same.flv\","
                + "\"url_info\":["
                + "{\"host\":\"https://same.example.com\",\"extra\":\"?token=x\"},"
                + "{\"host\":\"https://same.example.com\",\"extra\":\"?token=x\"}"
                + "]}]}]}]}}}";

        LiveStreamPlan plan = LivePlayInfoParser.parse(
                GSON.fromJson(json, LiveRoomPlayInfoV2Response.class), 10000);
        assertEquals(1, plan.getLines().size());
    }

    @Test
    public void hlsOnlyFormatIsIgnored() {
        String json = "{"
                + "\"room_id\":12,\"live_status\":1,"
                + "\"playurl_info\":{\"playurl\":{\"stream\":["
                + "{\"protocol_name\":\"http_hls\",\"format\":[{\"format_name\":\"ts\","
                + "\"codec\":[{\"codec_name\":\"avc\",\"current_qn\":10000,"
                + "\"accept_qn\":[10000],\"base_url\":\"/live.m3u8\","
                + "\"url_info\":[{\"host\":\"https://hls.example.com\",\"extra\":\"\"}]}]}]}"
                + "]}}}";

        LiveStreamPlan plan = LivePlayInfoParser.parse(
                GSON.fromJson(json, LiveRoomPlayInfoV2Response.class), 10000);
        assertTrue(plan.isLive());
        assertTrue(plan.getLines().isEmpty());
        assertNull(plan.nextUntriedLine(Collections.<String>emptySet()));
    }

    @Test
    public void missingEmptyAndOfflineRoomsAreSafe() {
        LiveStreamPlan missing = LivePlayInfoParser.parse(null, 10000);
        assertFalse(missing.isLive());
        assertEquals(0L, missing.getCanonicalRoomId());
        assertTrue(missing.getLines().isEmpty());

        LiveRoomPlayInfoV2Response empty =
                GSON.fromJson("{}", LiveRoomPlayInfoV2Response.class);
        LiveStreamPlan emptyPlan = LivePlayInfoParser.parse(empty, 0);
        assertFalse(emptyPlan.isLive());
        assertTrue(emptyPlan.getQualities().isEmpty());
        assertTrue(emptyPlan.getLines().isEmpty());
        assertNull(emptyPlan.getSelectedLine());
        assertFalse(emptyPlan.hasPlayableLine());

        String offline = "{"
                + "\"room_id\":77,\"short_id\":88,\"live_status\":0,"
                + "\"playurl_info\":{\"playurl\":{\"g_qn_desc\":["
                + "{\"qn\":10000,\"desc\":\"原画\"}],\"stream\":[]}}}";
        LiveStreamPlan offlinePlan = LivePlayInfoParser.parse(
                GSON.fromJson(offline, LiveRoomPlayInfoV2Response.class), 10000);
        assertFalse(offlinePlan.isLive());
        assertEquals(77L, offlinePlan.getCanonicalRoomId());
        assertEquals(1, offlinePlan.getQualities().size());
        assertTrue(offlinePlan.getLines().isEmpty());

        String shortIdOnly = "{\"room_id\":0,\"short_id\":88,\"live_status\":0}";
        LiveStreamPlan shortPlan = LivePlayInfoParser.parse(
                GSON.fromJson(shortIdOnly, LiveRoomPlayInfoV2Response.class), 0);
        assertEquals(88L, shortPlan.getCanonicalRoomId());
    }

    @Test
    public void lineSwitchingAndUntriedSelection() {
        LiveStreamPlan plan = new LiveStreamPlan(5L, 1, 10000,
                Arrays.asList(new QualityOption(10000, "原画")),
                Arrays.asList(
                        new LineOption("主线", "a.example.com", "https://a.example.com/live.flv"),
                        new LineOption("线路 2", "b.example.com", "https://b.example.com/live.flv")),
                0);

        assertEquals(0, plan.getSelectedLineIndex());
        LiveStreamPlan switched = plan.withLine(1);
        assertEquals(1, switched.getSelectedLineIndex());
        assertEquals("https://b.example.com/live.flv", switched.getSelectedLine().getUrl());
        assertEquals(0, plan.withLine(9).getSelectedLineIndex());

        assertEquals("https://a.example.com/live.flv", plan.nextUntriedLine(null).getUrl());
        assertEquals("https://b.example.com/live.flv",
                plan.nextUntriedLine(Collections.singleton("https://a.example.com/live.flv"))
                        .getUrl());
        Set<String> all = new HashSet<String>(Arrays.asList(
                "https://a.example.com/live.flv", "https://b.example.com/live.flv"));
        assertNull(plan.nextUntriedLine(all));
        assertEquals("https://a.example.com/live.flv",
                switched.nextUntriedLine(Collections.singleton("https://b.example.com/live.flv"))
                        .getUrl());
    }

    @Test
    public void followingPagesKeepOnlyLiveRoomsAndMapCover() {
        String page1 = "{\"title\":\"关注\",\"pageSize\":30,\"totalPage\":2,"
                + "\"count\":3,\"live_count\":2,\"list\":["
                + "{\"roomid\":2233,\"uid\":672328094,\"uname\":\"主播A\","
                + "\"title\":\"标题A\",\"room_cover\":\"https://i0.example.com/a.jpg\","
                + "\"face\":\"https://i0.example.com/face.jpg\",\"area_name\":\"旧分区\","
                + "\"area_name_v2\":\"新分区\",\"text_small\":\"直播中\","
                + "\"live_status\":1,\"online\":12345},"
                + "{\"roomid\":4455,\"uid\":99,\"uname\":\"主播B\",\"title\":\"标题B\","
                + "\"room_cover\":\"https://i0.example.com/b.jpg\",\"face\":\"\","
                + "\"area_name\":\"分区B\",\"area_name_v2\":\"\",\"text_small\":\"\","
                + "\"live_status\":0,\"online\":0}]}";
        String page2 = "{\"list\":["
                + "{\"roomid\":2233,\"uid\":672328094,\"uname\":\"主播A\","
                + "\"title\":\"标题A\",\"room_cover\":\"https://i0.example.com/a.jpg\","
                + "\"live_status\":1},"
                + "{\"roomid\":7788,\"uid\":123,\"uname\":\"主播C\",\"title\":\"标题C\","
                + "\"room_cover\":\"https://i0.example.com/c.jpg\",\"live_status\":1}"
                + "]}";

        LiveFollowingResponse first =
                GSON.fromJson(page1, LiveFollowingResponse.class);
        assertEquals(2, first.getTotalPage());
        assertEquals(2, first.getLiveCount());
        LiveFollowingResponse second =
                GSON.fromJson(page2, LiveFollowingResponse.class);

        Set<Long> seen = new HashSet<Long>();
        List<LiveRoomItem> rooms =
                LivePlayInfoParser.toFollowingLiveRooms(first.getList(), seen);
        assertEquals(1, rooms.size());
        LiveRoomItem room = rooms.get(0);
        assertEquals(2233L, room.getRoomid());
        assertEquals("672328094", room.getUid());
        assertEquals("主播A", room.getUname());
        assertEquals("标题A", room.getTitle());
        assertEquals("https://i0.example.com/a.jpg", room.getCover());
        assertEquals("新分区", room.getArea_v2_name());
        assertEquals(12345L, room.getOnline());

        List<LiveRoomItem> next =
                LivePlayInfoParser.toFollowingLiveRooms(second.getList(), seen);
        assertEquals(1, next.size());
        assertEquals(7788L, next.get(0).getRoomid());
        assertEquals("https://i0.example.com/c.jpg", next.get(0).getCover());

        assertTrue(LivePlayInfoParser.toFollowingLiveRooms(null, seen).isEmpty());
        assertTrue(LivePlayInfoParser.toFollowingLiveRooms(
                Collections.<LiveFollowingItem>singletonList(null), seen).isEmpty());
    }

    @Test
    public void reconnectBackoffDoublesCapsAndResets() {
        LiveReconnectBackoff backoff = new LiveReconnectBackoff();
        long[] expected = {2000L, 4000L, 8000L, 16000L, 30000L, 30000L, 30000L, 30000L};
        for (int i = 0; i < expected.length; i++) {
            assertTrue(backoff.canRetry());
            assertEquals(expected[i], backoff.nextDelayMs());
            assertEquals(i + 1, backoff.getAttempts());
        }
        assertFalse(backoff.canRetry());
        assertEquals(-1L, backoff.nextDelayMs());
        assertEquals(8, backoff.getAttempts());

        backoff.reset();
        assertTrue(backoff.canRetry());
        assertEquals(0, backoff.getAttempts());
        assertEquals(2000L, backoff.nextDelayMs());
    }

    @Test
    public void emptyPlanExposesNothingPlayable() {
        LiveStreamPlan plan = LiveStreamPlan.empty(123L, 0);
        assertNotNull(plan.getQualities());
        assertNotNull(plan.getLines());
        assertEquals(0, plan.getSelectedLineIndex());
        assertNull(plan.getSelectedLine());
        assertNull(plan.nextUntriedLine(null));
        assertFalse(plan.hasPlayableLine());
    }
}
