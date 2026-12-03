package com.xx.blbl.playback.diagnostics;

/**
 * One immutable playback sample.
 *
 * <p>Values that are not available yet (for example decoder counters before a
 * renderer exists, or native heap on a platform without that reading) are set to
 * {@link #UNKNOWN}. A genuine measured zero stays {@code 0}; the two cases are
 * deliberately not collapsed.</p>
 */
public final class SessionSample {

    /** Marker for "no data", distinct from a real zero. */
    public static final long UNKNOWN = Long.MIN_VALUE;

    /** Stable sample index inside this session, starting at 1. */
    public final long sequence;

    /** Milliseconds since the first player bind. */
    public final long elapsedMs;

    /** {@code Player.STATE_*} value read at sampling time. */
    public final int playbackState;

    public final boolean playing;

    /** Media position in milliseconds. */
    public final long positionMs;

    /** Buffered media position in milliseconds. */
    public final long bufferedPositionMs;

    /** {@code bufferedPositionMs - positionMs}, or {@link #UNKNOWN}. */
    public final long bufferedAheadMs;

    /** Dropped video frames observed in this sampling window. */
    public final long droppedFramesInWindow;

    /** Rendered video frames observed in this sampling window. */
    public final long renderedFramesInWindow;

    /** Audio underruns observed in this sampling window. */
    public final long audioUnderrunsInWindow;

    /** Dropped video frames accumulated over the whole session. */
    public final long droppedFramesTotal;

    /** Rendered video frames accumulated over the whole session. */
    public final long renderedFramesTotal;

    /** Audio underruns accumulated over the whole session. */
    public final long audioUnderrunsTotal;

    public final long javaHeapUsedBytes;

    public final long javaHeapMaxBytes;

    public final long nativeHeapBytes;

    public SessionSample(
            long sequence,
            long elapsedMs,
            int playbackState,
            boolean playing,
            long positionMs,
            long bufferedPositionMs,
            long bufferedAheadMs,
            long droppedFramesInWindow,
            long renderedFramesInWindow,
            long audioUnderrunsInWindow,
            long droppedFramesTotal,
            long renderedFramesTotal,
            long audioUnderrunsTotal,
            long javaHeapUsedBytes,
            long javaHeapMaxBytes,
            long nativeHeapBytes) {
        this.sequence = sequence;
        this.elapsedMs = elapsedMs;
        this.playbackState = playbackState;
        this.playing = playing;
        this.positionMs = positionMs;
        this.bufferedPositionMs = bufferedPositionMs;
        this.bufferedAheadMs = bufferedAheadMs;
        this.droppedFramesInWindow = droppedFramesInWindow;
        this.renderedFramesInWindow = renderedFramesInWindow;
        this.audioUnderrunsInWindow = audioUnderrunsInWindow;
        this.droppedFramesTotal = droppedFramesTotal;
        this.renderedFramesTotal = renderedFramesTotal;
        this.audioUnderrunsTotal = audioUnderrunsTotal;
        this.javaHeapUsedBytes = javaHeapUsedBytes;
        this.javaHeapMaxBytes = javaHeapMaxBytes;
        this.nativeHeapBytes = nativeHeapBytes;
    }
}
