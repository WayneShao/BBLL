package com.xx.blbl.playback.media3;

import android.net.Uri;
import androidx.media3.datasource.DataSpec;
import androidx.media3.exoplayer.source.ClippingMediaSource;
import androidx.media3.exoplayer.source.ConcatenatingMediaSource;
import androidx.media3.exoplayer.source.MediaSource;
import androidx.media3.exoplayer.source.MergingMediaSource;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE)
public class BbllMediaSourcesTest {
    @Test public void resolutionReplacesHeadersAndPreservesByteRange() {
        Map<String, String> headers = Collections.singletonMap("Referer", "https://example.invalid/video/");
        DataSpec requested = new DataSpec.Builder().setUri("https://example.invalid/1.m4s")
                .setPosition(256).setLength(128).setKey("segment")
                .setHttpRequestHeaders(Collections.singletonMap("X-Old", "old")).build();
        DataSpec resolved = BbllMediaSources.resolve(requested, headers);
        assertEquals(headers, resolved.httpRequestHeaders);
        assertEquals(requested.uri, resolved.uri);
        assertEquals(256, resolved.position);
        assertEquals(128, resolved.length);
        assertEquals("segment", resolved.key);
    }

    @Test public void constructsOneMergedItemAndKeepsSegmentOrder() {
        Map<String, String> headers = Collections.emptyMap();
        String url = "https://example.invalid/1.m4s";
        MediaSource video = BbllMediaSources.source(headers, url);
        MediaSource audio = BbllMediaSources.source(headers, "https://example.invalid/2.m4s");
        assertEquals(Uri.parse(url), video.getMediaItem().localConfiguration.uri);
        assertTrue(BbllMediaSources.merge(video, audio) instanceof MergingMediaSource);
        MediaSource first = BbllMediaSources.clipSegment(video, 1500L);
        assertTrue(first instanceof ClippingMediaSource);
        assertEquals(video, BbllMediaSources.clipSegment(video, 0L));
        assertEquals(video, BbllMediaSources.clipSegment(video, -1L));
        ConcatenatingMediaSource list = (ConcatenatingMediaSource) BbllMediaSources.concatenate(Arrays.asList(first, audio));
        assertEquals(2, list.getSize());
        // Media3 exposes a MaskingMediaSource per entry; compare the public media items.
        assertEquals(first.getMediaItem(), list.getMediaSource(0).getMediaItem());
        assertEquals(audio.getMediaItem(), list.getMediaSource(1).getMediaItem());
    }

    @Test public void videoFreezeProbeDistinguishesFutureHeldSlideFromFullQueueFreeze() {
        VideoFreezeProbe probe = new VideoFreezeProbe();
        probe.onPositionReset(0L);

        // Held VFR slide: slide 1 (0s) rendered, slide 2 (30s ahead) queued early -> NEVER overdue!
        probe.onQueueInputBuffer(0L, false);
        probe.onProcessedOutputBuffer(0L);
        probe.onQueueInputBuffer(30_000_000L, false);
        probe.onRenderPosition(5_000_000L);
        assertFalse(probe.hasOverdueSample(VideoFreezeProbe.DEFAULT_OVERDUE_THRESHOLD_US));
        probe.onRenderPosition(25_000_000L);
        assertFalse(probe.hasOverdueSample(VideoFreezeProbe.DEFAULT_OVERDUE_THRESHOLD_US));
        probe.onProcessedOutputBuffer(30_000_000L);
        probe.onRenderPosition(35_000_000L);
        assertFalse(probe.hasOverdueSample(VideoFreezeProbe.DEFAULT_OVERDUE_THRESHOLD_US));

        // Full-queue freeze in the same window as the last rendered frame:
        // frame 35.0s renders while 35.033s..35.266s fill the input queue, then nothing else happens.
        probe.onQueueInputBuffer(35_000_000L, false);
        probe.onProcessedOutputBuffer(35_000_000L);
        probe.onQueueInputBuffer(35_100_000L, false);
        probe.onQueueInputBuffer(35_033_000L, false); // B-frame out of decode order
        probe.onQueueInputBuffer(35_066_000L, false);
        assertEquals(35_033_000L, probe.getEarliestPendingPtsUs());
        probe.onRenderPosition(35_500_000L); // < 1s past earliest queued PTS
        assertFalse(probe.hasOverdueSample(VideoFreezeProbe.DEFAULT_OVERDUE_THRESHOLD_US));
        probe.onRenderPosition(36_100_000L); // >= 1s past 35.033s -> overdue!
        assertTrue(probe.hasOverdueSample(VideoFreezeProbe.DEFAULT_OVERDUE_THRESHOLD_US));

        // Position reset ignores preroll frames before the seek target and clears old pending samples
        probe.onPositionReset(60_000_000L);
        probe.onQueueInputBuffer(58_000_000L, false);
        probe.onRenderPosition(65_000_000L);
        assertFalse(probe.hasOverdueSample(VideoFreezeProbe.DEFAULT_OVERDUE_THRESHOLD_US));
        probe.clear();
        assertFalse(probe.hasOverdueSample(VideoFreezeProbe.DEFAULT_OVERDUE_THRESHOLD_US));
    }

    @Test public void videoFreezeProbePreservesEvidenceAtCapacityAndRespectsBound() {
        // Ascending overflow: queue 257 increasing PTS values, process outputs through 256,
        // then advance 2s past 257 -> 257th sample is still outstanding and MUST report overdue!
        VideoFreezeProbe asc = new VideoFreezeProbe();
        asc.onPositionReset(0L);
        for (int i = 1; i <= 257; i++) {
            asc.onQueueInputBuffer(i * 10_000L, false);
        }
        assertTrue("pending set must respect MAX_PENDING_SAMPLES cap",
                asc.pendingSizeForTesting() <= VideoFreezeProbe.MAX_PENDING_SAMPLES);
        for (int i = 1; i <= 256; i++) {
            asc.onProcessedOutputBuffer(i * 10_000L);
        }
        assertEquals(257 * 10_000L, asc.getEarliestPendingPtsUs());
        asc.onRenderPosition(257 * 10_000L + 2_000_000L);
        assertTrue("257th sample must still be detected as overdue after 1..256 complete",
                asc.hasOverdueSample(VideoFreezeProbe.DEFAULT_OVERDUE_THRESHOLD_US));
        asc.onProcessedOutputBuffer(257 * 10_000L);
        assertFalse("processing 257th sample clears overdue",
                asc.hasOverdueSample(VideoFreezeProbe.DEFAULT_OVERDUE_THRESHOLD_US));

        // Bimodal overflow with far future VFR slide: queue 0.01s..2.58s (258 samples) + 45.0s,
        // process through 2.57s and freeze -> 2.58s MUST NOT be lost behind 45.0s!
        VideoFreezeProbe bimodal = new VideoFreezeProbe();
        bimodal.onPositionReset(0L);
        for (int i = 1; i <= 258; i++) {
            bimodal.onQueueInputBuffer(i * 10_000L, false);
            assertTrue("bimodal feed must never exceed MAX_PENDING_SAMPLES",
                    bimodal.pendingSizeForTesting() <= VideoFreezeProbe.MAX_PENDING_SAMPLES);
        }
        bimodal.onQueueInputBuffer(45_000_000L, false);
        assertTrue("bimodal feed must still respect MAX_PENDING_SAMPLES after 45s sample",
                bimodal.pendingSizeForTesting() <= VideoFreezeProbe.MAX_PENDING_SAMPLES);
        for (int i = 1; i <= 257; i++) {
            bimodal.onProcessedOutputBuffer(i * 10_000L);
        }
        assertEquals("2.58s sample must remain earliest pending instead of jumping to 45s",
                2_580_000L, bimodal.getEarliestPendingPtsUs());
        bimodal.onRenderPosition(10_000_000L);
        assertTrue("2.58s sample must be overdue at 10s",
                bimodal.hasOverdueSample(VideoFreezeProbe.DEFAULT_OVERDUE_THRESHOLD_US));
        bimodal.onRenderPosition(25_000_000L);
        assertTrue("2.58s sample must be overdue at 25s",
                bimodal.hasOverdueSample(VideoFreezeProbe.DEFAULT_OVERDUE_THRESHOLD_US));
        bimodal.onProcessedOutputBuffer(2_580_000L);
        assertEquals("once 2.58s completes, earliest pending advances to real 45s sample",
                45_000_000L, bimodal.getEarliestPendingPtsUs());
        bimodal.onRenderPosition(10_000_000L);
        assertFalse("45s future slide must NOT be overdue at 10s",
                bimodal.hasOverdueSample(VideoFreezeProbe.DEFAULT_OVERDUE_THRESHOLD_US));
        bimodal.onRenderPosition(25_000_000L);
        assertFalse("45s future slide must NOT be overdue at 25s",
                bimodal.hasOverdueSample(VideoFreezeProbe.DEFAULT_OVERDUE_THRESHOLD_US));

        // Descending overflow: feed 512 descending PTS values -> bound MUST stay <= 256
        // while preserving earliest PTS (0.01s) and tight intermediate samples (2.57s, 2.58s, 5.12s)!
        VideoFreezeProbe desc = new VideoFreezeProbe();
        desc.onPositionReset(0L);
        for (int i = 512; i >= 1; i--) {
            desc.onQueueInputBuffer(i * 10_000L, false);
            assertTrue("descending feed must never exceed MAX_PENDING_SAMPLES",
                    desc.pendingSizeForTesting() <= VideoFreezeProbe.MAX_PENDING_SAMPLES);
        }
        assertEquals(10_000L, desc.getEarliestPendingPtsUs());
        desc.onProcessedOutputBuffer(256 * 10_000L);
        assertEquals(257 * 10_000L, desc.getEarliestPendingPtsUs());
        desc.onProcessedOutputBuffer(257 * 10_000L);
        assertEquals(258 * 10_000L, desc.getEarliestPendingPtsUs());
        desc.onRenderPosition(258 * 10_000L + 2_000_000L);
        assertTrue(desc.hasOverdueSample(VideoFreezeProbe.DEFAULT_OVERDUE_THRESHOLD_US));
        desc.onProcessedOutputBuffer(512 * 10_000L);
        assertFalse(desc.hasOverdueSample(VideoFreezeProbe.DEFAULT_OVERDUE_THRESHOLD_US));
    }
}
