package com.xx.blbl.ui.view.seekpreview;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class VideoShotTimelineTest {

    @Test
    public void parsesBigEndianSamplesAndDropsDuplicateOrigin() {
        byte[] raw = {
                0x00, 0x00,
                0x00, 0x08,
                0x00, 0x0E,
                0x01, 0x00,
        };
        VideoShotTimeline timeline = VideoShotTimeline.parse(raw);
        assertEquals(3, timeline.size());
        assertEquals(8, timeline.secondsAt(0));
        assertEquals(14, timeline.secondsAt(1));
        assertEquals(256, timeline.secondsAt(2));
    }

    @Test
    public void treatsHighBytesAsUnsigned() {
        byte[] raw = {0x00, 0x00, (byte) 0xFF, (byte) 0xFF};
        VideoShotTimeline timeline = VideoShotTimeline.parse(raw);
        assertEquals(65535, timeline.secondsAt(0));
    }

    @Test
    public void ignoresTrailingOddByte() {
        byte[] raw = {0x00, 0x00, 0x00, 0x08, 0x7F};
        VideoShotTimeline timeline = VideoShotTimeline.parse(raw);
        assertEquals(1, timeline.size());
        assertEquals(8, timeline.secondsAt(0));
    }

    @Test
    public void emptyPayloadsProduceEmptyTimeline() {
        assertTrue(VideoShotTimeline.parse(null).isEmpty());
        assertTrue(VideoShotTimeline.parse(new byte[0]).isEmpty());
        assertTrue(VideoShotTimeline.parse(new byte[]{0x00}).isEmpty());
        assertTrue(VideoShotTimeline.parse(new byte[]{0x00, 0x00}).isEmpty());
        assertEquals(-1, VideoShotTimeline.parse(new byte[]{0x00, 0x00}).indexAt(3));
    }

    @Test
    public void secondsAtRejectsOutOfRange() {
        VideoShotTimeline timeline = VideoShotTimeline.parse(
                new byte[]{0x00, 0x00, 0x00, 0x05});
        assertEquals(5, timeline.secondsAt(0));
        assertEquals(-1, timeline.secondsAt(-1));
        assertEquals(-1, timeline.secondsAt(1));
    }

    @Test
    public void indexAtChoosesNearestAndPrefersEarlierOnTie() {
        // Raw after the duplicate origin: 0, 10, 20.
        VideoShotTimeline timeline = VideoShotTimeline.parse(new byte[]{
                0x00, 0x00, 0x00, 0x00, 0x00, 0x0A, 0x00, 0x14});
        assertEquals(-1, timeline.indexAt(-0.1));
        assertEquals(0, timeline.indexAt(0));
        assertEquals(0, timeline.indexAt(4.9));
        assertEquals(0, timeline.indexAt(5.0));
        assertEquals(1, timeline.indexAt(5.1));
        assertEquals(1, timeline.indexAt(15.0));
        assertEquals(2, timeline.indexAt(15.1));
        assertEquals(2, timeline.indexAt(20));
        assertEquals(2, timeline.indexAt(10000));
    }

    @Test
    public void singleTileTimelineAlwaysSelectsIt() {
        VideoShotTimeline timeline = VideoShotTimeline.parse(
                new byte[]{0x00, 0x00, 0x00, 0x07});
        assertFalse(timeline.isEmpty());
        assertEquals(0, timeline.indexAt(0));
        assertEquals(0, timeline.indexAt(7));
        assertEquals(0, timeline.indexAt(999));
    }
}
