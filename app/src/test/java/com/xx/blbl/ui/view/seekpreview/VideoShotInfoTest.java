package com.xx.blbl.ui.view.seekpreview;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.ArrayList;
import java.util.Arrays;
import org.junit.Test;

public class VideoShotInfoTest {

    @Test
    public void normalizesProtocolRelativeAndPlainHttpUrls() {
        assertEquals("https://i0.hdslb.com/a.jpg", VideoShotInfo.httpsUrl("//i0.hdslb.com/a.jpg"));
        assertEquals("https://i0.hdslb.com/a.jpg", VideoShotInfo.httpsUrl("http://i0.hdslb.com/a.jpg"));
        assertEquals("https://i0.hdslb.com/a.jpg", VideoShotInfo.httpsUrl("https://i0.hdslb.com/a.jpg"));
        assertEquals("https://i0.hdslb.com/a.jpg", VideoShotInfo.httpsUrl("  //i0.hdslb.com/a.jpg  "));
    }

    @Test
    public void rejectsNonHttpsAndEmptyUrls() {
        assertNull(VideoShotInfo.httpsUrl(null));
        assertNull(VideoShotInfo.httpsUrl(""));
        assertNull(VideoShotInfo.httpsUrl("   "));
        assertNull(VideoShotInfo.httpsUrl("ftp://i0.hdslb.com/a.jpg"));
        assertNull(VideoShotInfo.httpsUrl("javascript:alert(1)"));
        assertNull(VideoShotInfo.httpsUrl("https://"));
    }

    @Test
    public void buildsTimelineAndGridFromSyntheticPayload() {
        com.xx.blbl.network.response.VideoShotResponse response =
                new com.xx.blbl.network.response.VideoShotResponse();
        response.setPvdata("//i0.hdslb.com/bfs/videoshot/1.bin");
        response.setImg_x_len(10);
        response.setImg_y_len(5);
        response.setImg_x_size(160);
        response.setImg_y_size(90);
        response.setImage(new ArrayList<>(Arrays.asList(
                "//i0.hdslb.com/bfs/videoshot/1.jpg",
                "//i0.hdslb.com/bfs/videoshot/2.jpg")));

        byte[] pvdata = new byte[]{
                0x00, 0x00,
                0x00, 0x05,
                0x00, 0x0A,
        };
        VideoShotInfo info = VideoShotInfo.from(response, pvdata);
        assertEquals(2, info.timeline().size());
        assertEquals(5, info.timeline().secondsAt(0));
        assertEquals(50, info.grid().tilesPerPage());
        assertEquals(2, info.pageCount());
        assertEquals("https://i0.hdslb.com/bfs/videoshot/1.jpg", info.pageUrl(0));
        assertEquals("https://i0.hdslb.com/bfs/videoshot/2.jpg", info.pageUrl(1));
        assertNull(info.pageUrl(2));
        assertNull(info.pageUrl(-1));
    }

    @Test
    public void keepsPageIndicesWhenTheFirstPageIsMissing() {
        com.xx.blbl.network.response.VideoShotResponse response = response(
                10, 10, null, "//i0.hdslb.com/bfs/videoshot/second.jpg");

        VideoShotInfo info = VideoShotInfo.from(response, timelineOf(10, 20));

        assertEquals(2, info.pageCount());
        assertNull(info.pageUrl(0));
        assertEquals("https://i0.hdslb.com/bfs/videoshot/second.jpg", info.pageUrl(1));
    }

    @Test
    public void keepsPageIndicesWhenAMiddlePageIsMissing() {
        com.xx.blbl.network.response.VideoShotResponse response = response(
                10, 10,
                "//i0.hdslb.com/bfs/videoshot/first.jpg",
                null,
                "//i0.hdslb.com/bfs/videoshot/third.jpg");

        VideoShotInfo info = VideoShotInfo.from(response, timelineOf(10, 20, 30));

        assertEquals(3, info.pageCount());
        assertEquals("https://i0.hdslb.com/bfs/videoshot/first.jpg", info.pageUrl(0));
        assertNull(info.pageUrl(1));
        assertEquals("https://i0.hdslb.com/bfs/videoshot/third.jpg", info.pageUrl(2));
    }

    @Test
    public void rejectsPayloadWhenNoPageIsUsable() {
        com.xx.blbl.network.response.VideoShotResponse response = response(
                10, 10, null, "ftp://i0.hdslb.com/bfs/videoshot/a.jpg", "https://");

        assertNull(VideoShotInfo.from(response, timelineOf(10, 20)));
    }

    /**
     * Proves the upstream Gson mapping keeps the {@code null} entry instead of
     * compacting the list: the preview must see the hole, not a shifted page.
     */
    @Test
    public void gsonParsingKeepsNullPageEntries() {
        com.xx.blbl.network.response.VideoShotResponse response =
                new com.google.gson.Gson().fromJson(
                        "{\"img_x_len\":10,\"img_y_len\":10,\"image\":[null,\"//i0.hdslb.com/b.jpg\"]}",
                        com.xx.blbl.network.response.VideoShotResponse.class);

        assertEquals(2, response.getImage().size());
        assertNull(response.getImage().get(0));
        assertEquals("//i0.hdslb.com/b.jpg", response.getImage().get(1));
    }

    @Test
    public void rejectsPayloadsWithoutTimelineGridOrPages() {
        com.xx.blbl.network.response.VideoShotResponse response =
                new com.xx.blbl.network.response.VideoShotResponse();
        response.setImg_x_len(10);
        response.setImg_y_len(10);
        response.setImage(new ArrayList<>(Arrays.asList("//i0.hdslb.com/a.jpg")));
        assertNull(VideoShotInfo.from(response, new byte[0]));

        response.setImg_x_len(0);
        assertNull(VideoShotInfo.from(response,
                new byte[]{0x00, 0x00, 0x00, 0x04}));

        response.setImg_x_len(10);
        response.setImage(new ArrayList<String>());
        assertNull(VideoShotInfo.from(response,
                new byte[]{0x00, 0x00, 0x00, 0x04}));

        assertNull(VideoShotInfo.from(null, new byte[]{0x00, 0x00, 0x00, 0x04}));
    }

    private static com.xx.blbl.network.response.VideoShotResponse response(
            int xLen, int yLen, String... images) {
        com.xx.blbl.network.response.VideoShotResponse response =
                new com.xx.blbl.network.response.VideoShotResponse();
        response.setImg_x_len(xLen);
        response.setImg_y_len(yLen);
        response.setImage(new ArrayList<>(Arrays.asList(images)));
        return response;
    }

    /** Big-endian uint16 samples with the duplicated origin the API sends. */
    private static byte[] timelineOf(int... seconds) {
        byte[] bytes = new byte[(seconds.length + 1) * 2];
        for (int i = 0; i < seconds.length; i++) {
            bytes[(i + 1) * 2] = (byte) (seconds[i] >> 8);
            bytes[(i + 1) * 2 + 1] = (byte) seconds[i];
        }
        return bytes;
    }
}

