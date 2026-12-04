package com.xx.blbl.playback.pbp;

/**
 * Builds a smooth local high-energy {@link PbpCurve} from danmaku timestamps
 * when Bilibili's server-side PBP endpoint has not yet generated a curve
 * (common for videos published within the last ~24 hours).
 *
 * <p>Buckets are smoothed with two passes of a 5-tap Gaussian kernel and then
 * scaled so the peak smoothed danmaku density reaches {@code 1.0f} (the
 * overlay's maximum permitted curve height) while zero-danmaku stretches rest
 * at {@code 0.0f}. Pure JVM math with no Android dependencies.</p>
 */
public final class DanmakuDensityCurve {

    /** Bilibili's protobuf danmaku segment window: 6 minutes per segment. */
    public static final long SEGMENT_DURATION_MS = 360_000L;

    /** Minimum video duration eligible for a fallback curve. */
    public static final long MIN_DURATION_MS = 10_000L;

    /** Minimum valid danmaku count required to avoid misleading sparse peaks. */
    public static final int MIN_DANMAKU_COUNT = 20;

    /** Upper bound on 6-minute segments fetched in the background (3 hours). */
    public static final int MAX_SEGMENTS = 30;

    public static final int MIN_BUCKETS = 24;
    public static final int MAX_BUCKETS = 72;
    private static final long TARGET_BUCKET_MS = 15_000L;
    private static final long MAX_TIMESTAMP_SLACK_MS = 5_000L;

    /** Single-pass 5-tap Gaussian kernel (sigma ~1.0 bucket) paired with Bezier rendering. */
    private static final double[] GAUSSIAN_KERNEL = {0.06, 0.24, 0.40, 0.24, 0.06};
    private static final int SMOOTH_PASSES = 1;

    private DanmakuDensityCurve() {
    }

    /** Chooses a smooth bucket resolution proportional to video duration. */
    public static int chooseBucketCount(long durationMs) {
        if (durationMs < MIN_DURATION_MS) {
            return 0;
        }
        int target = (int) Math.round((double) durationMs / (double) TARGET_BUCKET_MS);
        return Math.max(MIN_BUCKETS, Math.min(MAX_BUCKETS, target));
    }

    /** Number of 6-minute protobuf danmaku segments covering {@code durationMs}. */
    public static int segmentCountForDuration(long durationMs) {
        if (durationMs < MIN_DURATION_MS) {
            return 0;
        }
        long segments = (durationMs + SEGMENT_DURATION_MS - 1L) / SEGMENT_DURATION_MS;
        return (int) Math.min((long) Integer.MAX_VALUE, Math.max(1L, segments));
    }

    /**
     * Detects when Bilibili's legacy XML {@code list.so} fallback was truncated
     * by its ~1200-entry cap well before the end of a long high-danmaku video.
     */
    public static boolean isXmlLikelyTruncated(long durationMs, int itemCount,
            long maxTimestampMs) {
        return durationMs >= 120_000L
                && itemCount >= 1_000
                && maxTimestampMs < (long) (durationMs * 0.65);
    }

    /**
     * Smooths raw per-bucket danmaku counts and normalises the peak density to
     * {@code 1.0f} (maximum curve height). Returns {@code null} when the input
     * is too sparse, too short or completely flat.
     */
    public static PbpCurve buildFromCounts(int[] rawCounts, long durationMs,
            int totalDanmakuCount) {
        if (rawCounts == null || rawCounts.length < 2
                || durationMs < MIN_DURATION_MS
                || totalDanmakuCount < MIN_DANMAKU_COUNT) {
            return null;
        }
        int n = rawCounts.length;
        int rawMin = Integer.MAX_VALUE;
        int rawMax = Integer.MIN_VALUE;
        double[] smoothed = new double[n];
        for (int i = 0; i < n; i++) {
            int c = Math.max(0, rawCounts[i]);
            if (c < rawMin) {
                rawMin = c;
            }
            if (c > rawMax) {
                rawMax = c;
            }
            smoothed[i] = c;
        }
        if (!(rawMax > rawMin)) {
            return null;
        }
        for (int pass = 0; pass < SMOOTH_PASSES; pass++) {
            smoothed = convolveZeroPadded(smoothed, GAUSSIAN_KERNEL);
        }

        double maxVal = 0.0;
        for (double v : smoothed) {
            if (v > maxVal) {
                maxVal = v;
            }
        }
        if (!(maxVal > 0.0)) {
            return null;
        }

        float[] normalized = new float[n];
        for (int i = 0; i < n; i++) {
            float scaled = (float) (smoothed[i] / maxVal);
            if (scaled < 0f) {
                scaled = 0f;
            } else if (scaled > 1f) {
                scaled = 1f;
            }
            normalized[i] = scaled;
        }
        double stepSec = ((double) durationMs / 1000.0) / (double) n;
        return PbpCurve.fromNormalizedSamples(normalized, durationMs, stepSec, totalDanmakuCount);
    }

    /**
     * Zero-padded convolution reflects that no danmaku exist before {@code t=0}
     * or after the video ends, avoiding artificial inflation of opening spikes.
     */
    private static double[] convolveZeroPadded(double[] src, double[] kernel) {
        int n = src.length;
        int half = kernel.length / 2;
        double[] dst = new double[n];
        for (int i = 0; i < n; i++) {
            double acc = 0.0;
            for (int k = -half; k <= half; k++) {
                int idx = i + k;
                if (idx >= 0 && idx < n) {
                    acc += src[idx] * kernel[k + half];
                }
            }
            dst[i] = acc;
        }
        return dst;
    }

    /**
     * Fixed-size O(buckets) histogram accumulator so tens of thousands of
     * danmaku timestamps can be folded in microseconds without retaining lists.
     */
    public static final class Accumulator {

        private final long durationMs;
        private final int[] counts;
        private int totalCount;
        private long maxTimestampMs;

        public Accumulator(long durationMs) {
            this.durationMs = durationMs;
            int buckets = chooseBucketCount(durationMs);
            this.counts = buckets >= 2 ? new int[buckets] : null;
        }

        public boolean isUsable() {
            return this.counts != null;
        }

        public void addTimestampMs(long progressMs) {
            if (this.counts == null || progressMs < 0L
                    || progressMs > this.durationMs + MAX_TIMESTAMP_SLACK_MS) {
                return;
            }
            int n = this.counts.length;
            long clamped = Math.min(progressMs, this.durationMs);
            int bucket = (int) ((clamped * n) / this.durationMs);
            if (bucket >= n) {
                bucket = n - 1;
            }
            this.counts[bucket]++;
            this.totalCount++;
            if (clamped > this.maxTimestampMs) {
                this.maxTimestampMs = clamped;
            }
        }

        public int getTotalCount() {
            return this.totalCount;
        }

        public long getMaxTimestampMs() {
            return this.maxTimestampMs;
        }

        public long getDurationMs() {
            return this.durationMs;
        }

        public int getBucketCount() {
            return this.counts == null ? 0 : this.counts.length;
        }

        public PbpCurve buildCurve() {
            return buildFromCounts(this.counts, this.durationMs, this.totalCount);
        }
    }
}
