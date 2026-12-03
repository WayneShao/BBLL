package com.xx.blbl.playback.diagnostics;

import androidx.annotation.Nullable;

/**
 * Read-only view over one bound player. Scalar reads return
 * {@link SessionSample#UNKNOWN} when the value cannot be read;
 * {@link #videoCounters()} returns {@code null} when no video decoder
 * counters exist.
 */
public interface SessionProbe {

    int playbackState();

    boolean isPlaying();

    long positionMs();

    long bufferedPositionMs();

    /**
     * One consistent read of the video decoder counters, or {@code null} when
     * no video decoder counters are available.
     *
     * <p>Dropped and rendered values must come from the same {@code
     * DecoderCounters} instance and the same read: reading them through
     * separate player calls can mix two decoder generations after a renderer
     * swap. {@link VideoCounters#generation} identifies that instance; a new
     * generation means the values are baselines only, not a delta from the
     * previous generation.</p>
     */
    @Nullable
    VideoCounters videoCounters();

    /** Cumulative audio underruns, or {@link SessionSample#UNKNOWN}. */
    long audioUnderruns();

    long javaHeapUsedBytes();

    long javaHeapMaxBytes();

    long nativeHeapBytes();

    /** Removes every listener this probe registered. Must be idempotent. */
    void close();

    /**
     * Immutable snapshot of both video counter values from one decoder
     * generation.
     */
    final class VideoCounters {
        /** Monotonic token; changes whenever the underlying counters object changes. */
        public final long generation;
        public final long droppedFrames;
        public final long renderedFrames;

        public VideoCounters(long generation, long droppedFrames, long renderedFrames) {
            this.generation = generation;
            this.droppedFrames = droppedFrames;
            this.renderedFrames = renderedFrames;
        }
    }
}
