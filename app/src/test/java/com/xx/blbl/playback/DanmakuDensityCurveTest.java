package com.xx.blbl.playback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;
import com.kuaishou.akdanmaku.data.DanmakuItemData;
import com.xx.blbl.danmaku.DanmakuItems;
import com.xx.blbl.model.proto.Dm;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.playback.pbp.DanmakuDensityCurve;
import com.xx.blbl.playback.pbp.PbpCurve;
import com.xx.blbl.player.pbp.DanmakuPbpFallbackLoader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

/** Offline unit tests for local danmaku-density fallback curve & lazy loader. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class DanmakuDensityCurveTest {

    @Test
    public void smoothedCurveMapsPeakToMaxHeightAndSmoothsSpikes() {
        long durationMs = 600_000L; // 10 min -> 40 buckets
        DanmakuDensityCurve.Accumulator acc = new DanmakuDensityCurve.Accumulator(durationMs);
        assertTrue(acc.isUsable());
        assertEquals(40, acc.getBucketCount());

        // Dense burst around 5:00 (300_000ms = bucket 20) + mild chatter at 1:30
        for (int i = 0; i < 60; i++) {
            acc.addTimestampMs(300_000L + (i % 10) * 500L);
        }
        for (int i = 0; i < 15; i++) {
            acc.addTimestampMs(90_000L + (i % 5) * 1000L);
        }
        // Out-of-range timestamps must be ignored cleanly
        acc.addTimestampMs(-100L);
        acc.addTimestampMs(durationMs + 50_000L);

        PbpCurve curve = acc.buildCurve();
        assertNotNull(curve);
        assertEquals(40, curve.size());
        assertEquals(durationMs, curve.getDurationMs());

        float[] values = curve.getValues();
        float max = 0f;
        int peakIdx = -1;
        for (int i = 0; i < values.length; i++) {
            assertTrue("in [0,1]: " + values[i], values[i] >= 0f && values[i] <= 1f);
            if (values[i] > max) {
                max = values[i];
                peakIdx = i;
            }
        }
        // Peak smoothed danmaku density must hit the track's full max height (1.0f).
        assertEquals(1.0f, max, 1e-5f);
        assertEquals(20, peakIdx);
        // Gaussian smoothing turns a single-bucket spike into a smooth shoulder.
        assertTrue("left shoulder smoothed", values[19] > 0.5f && values[19] < 1.0f);
        assertTrue("right shoulder smoothed", values[21] > 0.5f && values[21] < 1.0f);
        // Distant silent tail rests at 0.0f.
        assertEquals(0.0f, values[39], 1e-5f);
    }

    @Test
    public void rejectsSparseShortFlatAndInvalidNormalizedSamples() {
        // Too short (< 10s)
        DanmakuDensityCurve.Accumulator shortAcc = new DanmakuDensityCurve.Accumulator(5_000L);
        assertFalse(shortAcc.isUsable());
        assertNull(shortAcc.buildCurve());

        // Sparse (< 20 danmaku) -> no fake mountain
        DanmakuDensityCurve.Accumulator sparse = new DanmakuDensityCurve.Accumulator(300_000L);
        for (int i = 0; i < 19; i++) {
            sparse.addTimestampMs(120_000L);
        }
        assertNull(sparse.buildCurve());

        // Completely flat -> no peaks to draw
        int[] uniform = new int[24];
        Arrays.fill(uniform, 5);
        assertNull(DanmakuDensityCurve.buildFromCounts(uniform, 360_000L, 120));

        // PbpCurve.fromNormalizedSamples guards
        assertNull(PbpCurve.fromNormalizedSamples(null, 60_000L, 1.0, 20));
        assertNull(PbpCurve.fromNormalizedSamples(new float[]{0.5f}, 60_000L, 1.0, 20));
        assertNull(PbpCurve.fromNormalizedSamples(new float[]{0.5f, 0.5f}, 60_000L, 1.0, 20));
        assertNull(PbpCurve.fromNormalizedSamples(new float[]{-0.1f, 1.0f}, 60_000L, 1.0, 20));
        assertNull(PbpCurve.fromNormalizedSamples(new float[]{0.0f, 1.1f}, 60_000L, 1.0, 20));
        assertNull(PbpCurve.fromNormalizedSamples(new float[]{0.0f, Float.NaN}, 60_000L, 1.0, 20));
    }

    @Test
    public void shortVideoReusesPlaybackSegmentOneWithZeroExtraRequests() {
        Handler handler = new Handler(Looper.getMainLooper());
        AtomicInteger fetchCalls = new AtomicInteger();
        AtomicReference<PbpCurve> result = new AtomicReference<>();

        DanmakuPbpFallbackLoader loader = new DanmakuPbpFallbackLoader(
                handler, 100L, 200L, 240_000L, 0L,
                (cid, aid, seg, cb) -> fetchCalls.incrementAndGet(),
                result::set);

        // Playback delivers segment 1 before official PBP returns null.
        loader.recordSegment(200L, 1, elemsAt(60_000, 30));
        loader.startAfterDelay(0L);
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertEquals(0, fetchCalls.get());
        assertNotNull(result.get());
        assertEquals(1.0f, maxOf(result.get().getValues()), 1e-5f);
    }

    @Test
    public void multiSegmentVideoFetchesRemainingSegmentsSequentiallyAndSkipsRecorded() {
        Handler handler = new Handler(Looper.getMainLooper());
        List<Integer> requestedSegments = new ArrayList<>();
        Map<Integer, List<Dm.DanmakuElem>> replies = new HashMap<>();
        replies.put(2, elemsAt(420_000, 20));
        replies.put(3, elemsAt(800_000, 80)); // highest peak in segment 3
        replies.put(4, elemsAt(1_200_000, 15));

        AtomicReference<PbpCurve> result = new AtomicReference<>();
        DanmakuPbpFallbackLoader loader = new DanmakuPbpFallbackLoader(
                handler, 100L, 200L, 1_300_000L, 0L,
                (cid, aid, seg, cb) -> {
                    requestedSegments.add(seg);
                    cb.onResponse(replyOf(replies.get(seg)));
                },
                result::set);

        // Segment 1 already arrived from normal playback.
        loader.recordSegment(200L, 1, elemsAt(120_000, 25));
        // Duplicate delivery of segment 1 must be ignored.
        loader.recordSegment(200L, 1, elemsAt(120_000, 25));

        loader.startAfterDelay(0L);
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertEquals(Arrays.asList(2, 3, 4), requestedSegments);
        assertNotNull(result.get());
        float[] vals = result.get().getValues();
        assertEquals(1.0f, maxOf(vals), 1e-5f);
        // Peak should lie around 800s / 1300s (~61% across the timeline).
        int peakIdx = argMax(vals);
        float peakRatio = (float) peakIdx / (float) (vals.length - 1);
        assertTrue("peak ratio near 0.61, got " + peakRatio,
                peakRatio > 0.50f && peakRatio < 0.72f);
    }

    @Test
    public void cancelStopsPendingFetchesAndSuppressesLateReplies() {
        Handler handler = new Handler(Looper.getMainLooper());
        List<NetResultCallback<Dm.DmSegMobileReply>> pendingCallbacks = new ArrayList<>();
        AtomicInteger deliveries = new AtomicInteger();

        DanmakuPbpFallbackLoader loader = new DanmakuPbpFallbackLoader(
                handler, 100L, 200L, 900_000L, 0L,
                (cid, aid, seg, cb) -> pendingCallbacks.add(cb),
                curve -> deliveries.incrementAndGet());

        loader.recordSegment(200L, 1, elemsAt(100_000, 25));
        loader.startAfterDelay(0L);
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertEquals(1, pendingCallbacks.size());
        loader.cancel();
        // Late response after source switch/exit must not trigger next fetch or callback.
        pendingCallbacks.get(0).onResponse(replyOf(elemsAt(400_000, 40)));
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertEquals(1, pendingCallbacks.size());
        assertEquals(0, deliveries.get());
    }

    @Test
    public void xmlFallbackAcceptsCompleteDataAndRejectsTruncatedHighVolumeXml() {
        // Complete XML across 10-min video -> accepted
        Handler handler = new Handler(Looper.getMainLooper());
        AtomicReference<PbpCurve> okResult = new AtomicReference<>();
        DanmakuPbpFallbackLoader okLoader = new DanmakuPbpFallbackLoader(
                handler, 100L, 200L, 600_000L, 0L, null, okResult::set);
        List<DanmakuItemData> completeXml = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            completeXml.add(DanmakuItems.create(i + 1L, 120_000L + i * 500L, "ha", 1, 25, 0xFFFFFF, 0));
        }
        for (int i = 0; i < 10; i++) {
            completeXml.add(DanmakuItems.create(100L + i, 540_000L + i * 1000L, "end", 1, 25, 0xFFFFFF, 0));
        }
        okLoader.recordXmlFallback(200L, completeXml);
        okLoader.startAfterDelay(0L);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertNotNull(okResult.get());

        // Truncated XML (1200 items stopping at 311s of a 1273s video) -> rejected
        assertTrue(DanmakuDensityCurve.isXmlLikelyTruncated(1_273_000L, 1_200, 311_300L));
        assertFalse(DanmakuDensityCurve.isXmlLikelyTruncated(1_454_000L, 2_516, 1_454_000L));

        AtomicReference<PbpCurve> truncResult = new AtomicReference<>(
                PbpCurve.fromEvents(new double[]{0, 1}, 1.0, 2_000L, 10));
        DanmakuPbpFallbackLoader truncLoader = new DanmakuPbpFallbackLoader(
                handler, 100L, 201L, 1_273_000L, 0L, null, truncResult::set);
        List<DanmakuItemData> truncatedXml = new ArrayList<>(1_200);
        for (int i = 0; i < 1_200; i++) {
            truncatedXml.add(DanmakuItems.create(i + 1L, (i * 250L), "dm", 1, 25, 0xFFFFFF, 0));
        }
        truncLoader.recordXmlFallback(201L, truncatedXml);
        truncLoader.startAfterDelay(0L);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertNull(truncResult.get());
    }

    @Test
    public void ultraLongVideoAboveSegmentCapSkipsFallbackPolitely() {
        Handler handler = new Handler(Looper.getMainLooper());
        AtomicInteger fetchCalls = new AtomicInteger();
        AtomicReference<PbpCurve> result = new AtomicReference<>(
                PbpCurve.fromEvents(new double[]{0, 1}, 1.0, 2_000L, 10));
        // 4 hours = 40 segments > MAX_SEGMENTS (30)
        DanmakuPbpFallbackLoader loader = new DanmakuPbpFallbackLoader(
                handler, 100L, 200L, 4L * 3_600_000L, 0L,
                (cid, aid, seg, cb) -> fetchCalls.incrementAndGet(),
                result::set);
        loader.startAfterDelay(0L);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals(0, fetchCalls.get());
        assertNull(result.get());
    }

    private static List<Dm.DanmakuElem> elemsAt(int progressMs, int count) {
        List<Dm.DanmakuElem> list = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            list.add(Dm.DanmakuElem.newBuilder()
                    .setId(progressMs + i + 1L)
                    .setProgress(progressMs + (i % 10) * 300)
                    .setContent("hi")
                    .build());
        }
        return list;
    }

    private static Dm.DmSegMobileReply replyOf(List<Dm.DanmakuElem> elems) {
        Dm.DmSegMobileReply.Builder b = Dm.DmSegMobileReply.newBuilder();
        if (elems != null) {
            b.addAllElems(elems);
        }
        return b.build();
    }

    private static float maxOf(float[] values) {
        float m = -1f;
        for (float v : values) {
            if (v > m) {
                m = v;
            }
        }
        return m;
    }

    private static int argMax(float[] values) {
        int idx = 0;
        for (int i = 1; i < values.length; i++) {
            if (values[i] > values[idx]) {
                idx = i;
            }
        }
        return idx;
    }
}
