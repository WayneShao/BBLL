package com.xx.blbl.ui.view.seekpreview;

/**
 * One preview demand: a target second, tagged with the media generation and a
 * monotonic sequence so late results can be discarded.
 */
public final class SeekPreviewRequest {

    private final long generation;
    private final long sequence;
    private final int seconds;

    public SeekPreviewRequest(long generation, long sequence, int seconds) {
        this.generation = generation;
        this.sequence = sequence;
        this.seconds = seconds;
    }

    public long generation() {
        return this.generation;
    }

    public long sequence() {
        return this.sequence;
    }

    public int seconds() {
        return this.seconds;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof SeekPreviewRequest)) {
            return false;
        }
        SeekPreviewRequest that = (SeekPreviewRequest) other;
        return this.generation == that.generation
                && this.sequence == that.sequence
                && this.seconds == that.seconds;
    }

    @Override
    public int hashCode() {
        int result = Long.valueOf(this.generation).hashCode();
        result = 31 * result + Long.valueOf(this.sequence).hashCode();
        result = 31 * result + this.seconds;
        return result;
    }

    @Override
    public String toString() {
        return "SeekPreviewRequest(generation=" + this.generation
                + ", sequence=" + this.sequence
                + ", seconds=" + this.seconds + ')';
    }
}
