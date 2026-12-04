package com.xx.blbl.playback;

/**
 * User-selectable playback buffer thresholds.
 *
 * <p>Only the two Media3 load-control thresholds that change the perceived
 * start-up/resume behaviour are preset here. The buffer window bounds stay at
 * {@link #BUFFER_MIN_MS}/{@link #BUFFER_MAX_MS} for every preset: shrinking the
 * window itself would trade one kind of stall for another, and the title
 * recovery logic assumes the same 50s window it always had.</p>
 */
public enum BufferPreset {

    FAST(0, 500, 1_500),
    BALANCED(1, 1_000, 2_000),
    STABLE(2, 2_500, 5_000);

    /** Buffered position at which playback may start, identical for all presets. */
    public static final int BUFFER_MIN_MS = 50_000;
    /** Maximum buffered position, identical for all presets. */
    public static final int BUFFER_MAX_MS = 50_000;

    private final int code;
    private final int bufferForPlaybackMs;
    private final int bufferForPlaybackAfterRebufferMs;

    BufferPreset(int code, int bufferForPlaybackMs, int bufferForPlaybackAfterRebufferMs) {
        this.code = code;
        this.bufferForPlaybackMs = bufferForPlaybackMs;
        this.bufferForPlaybackAfterRebufferMs = bufferForPlaybackAfterRebufferMs;
    }

    public int getCode() {
        return this.code;
    }

    public int getBufferForPlaybackMs() {
        return this.bufferForPlaybackMs;
    }

    public int getBufferForPlaybackAfterRebufferMs() {
        return this.bufferForPlaybackAfterRebufferMs;
    }

    /** Unknown, corrupt or legacy codes fall back to {@link #BALANCED}. */
    public static BufferPreset fromCode(int code) {
        for (BufferPreset preset : values()) {
            if (preset.code == code) {
                return preset;
            }
        }
        return BALANCED;
    }
}
