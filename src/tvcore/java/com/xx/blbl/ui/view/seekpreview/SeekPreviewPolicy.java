package com.xx.blbl.ui.view.seekpreview;

/**
 * Generation/sequence bookkeeping for seek previews.
 *
 * <p>Only the newest request of the newest generation may reach the overlay:
 * a late page download or decode is dropped when the user kept scrubbing, and
 * every request is dropped when the media changed (episode, quality switch or
 * live playback). The loader and the UI thread both consult it, so the methods
 * are synchronized.</p>
 */
public final class SeekPreviewPolicy {

    private long generation;
    private long sequence;

    /** Invalidates every outstanding request for the previous media. */
    public synchronized long newGeneration() {
        this.generation++;
        this.sequence = 0L;
        return this.generation;
    }

    public synchronized long generation() {
        return this.generation;
    }

    public synchronized SeekPreviewRequest request(int seconds) {
        this.sequence++;
        return new SeekPreviewRequest(this.generation, this.sequence, seconds);
    }

    public synchronized boolean isCurrent(SeekPreviewRequest request) {
        return request != null
                && request.generation() == this.generation
                && request.sequence() == this.sequence;
    }
}
