package com.xx.blbl.danmaku;

import com.kuaishou.akdanmaku.data.DanmakuItemData;
import org.junit.Test;
import static org.junit.Assert.*;

public class DanmakuItemsTest {

    @Test
    public void standardModesMapToRollingTopAndBottom() {
        for (int mode : new int[] {1, 2, 3, 6}) {
            DanmakuItemData item = DanmakuItems.create(1L, 1200L, "hello", mode, 25, 0xFFFFFF, 0);
            assertNotNull("mode " + mode + " should be kept", item);
            assertEquals(DanmakuItemData.DANMAKU_MODE_ROLLING, item.getMode());
            assertEquals("hello", item.getContent());
        }
        DanmakuItemData bottom = DanmakuItems.create(2L, 1200L, "bottom", 4, 25, 0xFFFFFF, 0);
        assertNotNull(bottom);
        assertEquals(DanmakuItemData.DANMAKU_MODE_CENTER_BOTTOM, bottom.getMode());

        DanmakuItemData top = DanmakuItems.create(3L, 1200L, "top", 5, 25, 0xFFFFFF, 1);
        assertNotNull(top);
        assertEquals(DanmakuItemData.DANMAKU_MODE_CENTER_TOP, top.getMode());
        assertEquals(1, top.getRank());
    }

    @Test
    public void advancedMode7ExtractsReadableTextAndMapsPosition() {
        String topJson = "[0.5,0.1,\"1-1\",4.5,\"歌词/n翻译\",0,0,0.5,0.1,500,0,true,\"SimHei\",1]";
        DanmakuItemData top = DanmakuItems.create(10L, 5000L, topJson, 7, 0, 0xFFEEDD, 0);
        assertNotNull(top);
        assertEquals("歌词 翻译", top.getContent());
        assertEquals(DanmakuItemData.DANMAKU_MODE_CENTER_TOP, top.getMode());
        assertEquals(25, top.getTextSize());

        String bottomJson = "[\"0.5\",\"0.85\",\"1-1\",3.0,\"字幕注释\\n第二行\",0,0,\"0.5\",\"0.85\"]";
        DanmakuItemData bottom = DanmakuItems.create(11L, 6000L, bottomJson, 7, 22, 0xFFFFFF, 0);
        assertNotNull(bottom);
        assertEquals("字幕注释 第二行", bottom.getContent());
        assertEquals(DanmakuItemData.DANMAKU_MODE_CENTER_BOTTOM, bottom.getMode());

        String movingTopJson = "[0.9,0.1,\"1-1\",4.0,\"横移字幕\",0,0,0.1,0.1,3000,0]";
        DanmakuItemData moving = DanmakuItems.create(12L, 7000L, movingTopJson, 7, 25, 0xFFFFFF, 0);
        assertNotNull(moving);
        assertEquals("横移字幕", moving.getContent());
        assertEquals(DanmakuItemData.DANMAKU_MODE_ROLLING, moving.getMode());

        String pixelCoordJson = "[320,120,\"1-1\",4.0,\"像素定位弹幕\"]";
        DanmakuItemData pixel = DanmakuItems.create(13L, 8000L, pixelCoordJson, 7, 25, 0xFFFFFF, 0);
        assertNotNull(pixel);
        assertEquals("像素定位弹幕", pixel.getContent());
        assertEquals(DanmakuItemData.DANMAKU_MODE_ROLLING, pixel.getMode());
    }

    @Test
    public void advancedMode7DropsPureGraphicArtAndBrokenJson() {
        assertNull(DanmakuItems.create(20L, 1000L, "[0.5,0.5,\"1-1\",4,\"██████/n██████\"]", 7, 25, 0xFFFFFF, 0));
        assertNull(DanmakuItems.create(21L, 1000L, "[0.5,0.5,\"1-1\",4,\"●▲■★◆\"]", 7, 25, 0xFFFFFF, 0));
        assertNull(DanmakuItems.create(22L, 1000L, "[0.5,0.5,\"1-1\",4,\"   \"]", 7, 25, 0xFFFFFF, 0));
        assertNull(DanmakuItems.create(23L, 1000L, "[0.5,0.5,\"1-1\"]", 7, 25, 0xFFFFFF, 0));
        assertNull(DanmakuItems.create(24L, 1000L, "not json at all", 7, 25, 0xFFFFFF, 0));
    }

    @Test
    public void scriptBasAndUnknownModesAreDropped() {
        assertNull(DanmakuItems.create(30L, 1000L, "$.createComment('hi');", 8, 25, 0xFFFFFF, 0));
        assertNull(DanmakuItems.create(31L, 1000L, "def text t { content = \"点击跳转\" }", 9, 25, 0xFFFFFF, 0));
        assertNull(DanmakuItems.create(32L, 1000L, "unknown", 0, 25, 0xFFFFFF, 0));
        assertNull(DanmakuItems.create(33L, 1000L, "unknown", 10, 25, 0xFFFFFF, 0));
        assertNull(DanmakuItems.create(34L, 1000L, "   ", 1, 25, 0xFFFFFF, 0));
        assertNull(DanmakuItems.create(35L, 1000L, null, 1, 25, 0xFFFFFF, 0));
    }
}
