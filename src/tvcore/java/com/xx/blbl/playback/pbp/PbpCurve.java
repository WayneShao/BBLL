package com.xx.blbl.playback.pbp;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Normalised "high energy" (PBP) curve plus the chapter helpers shared by the
 * overlay and the chapters/AI dialog.
 *
 * <p>This type is deliberately free of Android, OkHttp and Gson imports: the
 * network client hands it raw samples and the UI only reads the resulting
 * {@code 0f..1f} values. Keeping the maths here makes the behaviour testable on
 * a plain JVM and keeps a malformed payload from ever reaching the renderer.</p>
 */
public final class PbpCurve {

    /** Default budget for drawn buckets; enough detail at TV width. */
    public static final int DEFAULT_MAX_BUCKETS = 120;

    /** Smallest accepted sample spacing, guarding against division by zero. */
    private static final double MIN_STEP_SEC = 1.0e-3;

    private final float[] values;
    private final long durationMs;
    private final double stepSec;
    private final int rawSampleCount;

    private PbpCurve(float[] values, long durationMs, double stepSec, int rawSampleCount) {
        this.values = values;
        this.durationMs = durationMs;
        this.stepSec = stepSec;
        this.rawSampleCount = rawSampleCount;
    }

    /**
     * Builds a normalised curve from the endpoint's raw samples.
     *
     * @param rawEvents  per-step energy samples, at least two entries
     * @param stepSec    seconds represented by one sample
     * @param durationMs video duration in milliseconds; {@code <= 0} means unknown
     * @param maxBuckets upper bound for the returned sample count
     * @return the curve, or {@code null} when the payload cannot be trusted
     */
    public static PbpCurve fromEvents(double[] rawEvents, double stepSec,
            long durationMs, int maxBuckets) {
        if (rawEvents == null || rawEvents.length < 2) {
            return null;
        }
        if (Double.isNaN(stepSec) || Double.isInfinite(stepSec) || stepSec < MIN_STEP_SEC) {
            return null;
        }
        if (maxBuckets < 1) {
            return null;
        }

        // A PBP payload covers exactly the requested part. If its span is far
        // away from the duration we know, the response belongs to another part
        // (multi-P videos reuse the same aid) and must not be drawn.
        double spanMs = rawEvents.length * stepSec * 1000.0;
        if (durationMs > 0L) {
            double toleranceMs = Math.max(stepSec * 2000.0, 2000.0);
            if (Math.abs(spanMs - (double) durationMs) > toleranceMs) {
                return null;
            }
        }

        double min = Double.MAX_VALUE;
        double max = -Double.MAX_VALUE;
        for (double value : rawEvents) {
            if (Double.isNaN(value) || Double.isInfinite(value)) {
                return null;
            }
            if (value < min) {
                min = value;
            }
            if (value > max) {
                max = value;
            }
        }
        // All-zero (or otherwise constant) curves carry no shape to draw.
        if (!(max > min)) {
            return null;
        }

        int bucketCount = Math.min(rawEvents.length, maxBuckets);
        float[] normalised = new float[bucketCount];
        double range = max - min;
        for (int i = 0; i < bucketCount; i++) {
            int start = (int) ((long) i * rawEvents.length / bucketCount);
            int end = (int) ((long) (i + 1) * rawEvents.length / bucketCount);
            if (end <= start) {
                end = Math.min(rawEvents.length, start + 1);
            }
            double bucketPeak = rawEvents[start];
            for (int j = start + 1; j < end; j++) {
                if (rawEvents[j] > bucketPeak) {
                    bucketPeak = rawEvents[j];
                }
            }
            float value = (float) ((bucketPeak - min) / range);
            if (value < 0f) {
                value = 0f;
            } else if (value > 1f) {
                value = 1f;
            }
            normalised[i] = value;
        }
        return new PbpCurve(normalised, durationMs, stepSec, rawEvents.length);
    }

    /**
     * Wraps pre-normalised {@code 0f..1f} samples (such as a smoothed local
     * danmaku-density fallback curve) after validating finiteness, bounds and
     * non-flat shape.
     */
    public static PbpCurve fromNormalizedSamples(float[] normalizedValues,
            long durationMs, double stepSec, int rawSampleCount) {
        if (normalizedValues == null || normalizedValues.length < 2) {
            return null;
        }
        if (Double.isNaN(stepSec) || Double.isInfinite(stepSec) || stepSec < MIN_STEP_SEC) {
            return null;
        }
        float[] copy = new float[normalizedValues.length];
        float min = Float.MAX_VALUE;
        float max = -Float.MAX_VALUE;
        for (int i = 0; i < normalizedValues.length; i++) {
            float v = normalizedValues[i];
            if (Float.isNaN(v) || Float.isInfinite(v) || v < 0f || v > 1f) {
                return null;
            }
            copy[i] = v;
            if (v < min) {
                min = v;
            }
            if (v > max) {
                max = v;
            }
        }
        if (!(max > min)) {
            return null;
        }
        return new PbpCurve(copy, Math.max(0L, durationMs), stepSec, Math.max(0, rawSampleCount));
    }

    /**
     * Keeps only chapters that can be drawn and jumped to: a positive range, a
     * non-blank title, and a start inside the known duration.
     *
     * <p>{@code durationMs <= 0} means the duration is unknown; the upper bound
     * is then not enforced instead of silently dropping every chapter.</p>
     */
    public static List<Chapter> filterChapters(List<Chapter> chapters, long durationMs) {
        if (chapters == null || chapters.isEmpty()) {
            return Collections.emptyList();
        }
        List<Chapter> kept = new ArrayList<>(chapters.size());
        for (Chapter chapter : chapters) {
            if (chapter == null) {
                continue;
            }
            if (chapter.getFromMs() < 0L || chapter.getToMs() <= chapter.getFromMs()) {
                continue;
            }
            if (chapter.getTitle().trim().isEmpty()) {
                continue;
            }
            if (durationMs > 0L && chapter.getFromMs() >= durationMs) {
                continue;
            }
            kept.add(chapter);
        }
        return kept;
    }

    /** Normalised samples in {@code 0f..1f}, spread evenly over the duration. */
    public float[] getValues() {
        return this.values.clone();
    }

    public int size() {
        return this.values.length;
    }

    public long getDurationMs() {
        return this.durationMs;
    }

    public double getStepSec() {
        return this.stepSec;
    }

    /** Number of samples in the endpoint payload before downsampling. */
    public int getRawSampleCount() {
        return this.rawSampleCount;
    }

    /**
     * A chapter range in milliseconds. Immutable so the same instance can be
     * handed to the overlay, the dialog and the jump callback.
     */
    public static final class Chapter {

        private final long fromMs;
        private final long toMs;
        private final String title;

        public Chapter(long fromMs, long toMs, String title) {
            this.fromMs = fromMs;
            this.toMs = toMs;
            this.title = title == null ? "" : title;
        }

        public long getFromMs() {
            return this.fromMs;
        }

        public long getToMs() {
            return this.toMs;
        }

        public String getTitle() {
            return this.title;
        }

        @Override
        public String toString() {
            return "Chapter(" + this.fromMs + ".." + this.toMs + ", " + this.title + ')';
        }
    }
}
