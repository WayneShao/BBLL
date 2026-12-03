package com.xx.blbl.ui.view.seekpreview;

/**
 * Timeline of a Bilibili video-shot sprite sheet.
 *
 * <p>The binary behind {@code pvdata} stores one big-endian {@code uint16}
 * per tile, in seconds. Its first entry is a duplicated origin (the first two
 * samples of every inspected response are {@code 0, 0}); dropping it makes
 * tile {@code i} line up with entry {@code i}, which is the layout the sprite
 * pages use.</p>
 *
 * <p>This class is deliberately free of Android types so the parsing and
 * selection rules can be verified offline with plain JUnit.</p>
 */
public final class VideoShotTimeline {

    private static final VideoShotTimeline EMPTY = new VideoShotTimeline(new int[0]);

    private final int[] seconds;

    private VideoShotTimeline(int[] seconds) {
        this.seconds = seconds;
    }

    public static VideoShotTimeline empty() {
        return EMPTY;
    }

    /**
     * Parses the raw {@code pvdata} payload.
     *
     * <p>A trailing odd byte is ignored. The leading duplicate origin sample is
     * dropped, so the returned timeline is indexed exactly like the sprite
     * tiles.</p>
     */
    public static VideoShotTimeline parse(byte[] raw) {
        if (raw == null) {
            return EMPTY;
        }
        int count = raw.length / 2;
        if (count <= 1) {
            // Zero samples, or a payload that only carries the origin sample.
            return EMPTY;
        }
        int[] values = new int[count];
        for (int i = 0; i < count; i++) {
            values[i] = ((raw[i * 2] & 0xFF) << 8) | (raw[i * 2 + 1] & 0xFF);
        }
        int[] tiles = new int[count - 1];
        System.arraycopy(values, 1, tiles, 0, tiles.length);
        return new VideoShotTimeline(tiles);
    }

    public int size() {
        return this.seconds.length;
    }

    public boolean isEmpty() {
        return this.seconds.length == 0;
    }

    /** Timestamp in seconds for a tile, or {@code -1} when out of range. */
    public int secondsAt(int index) {
        if (index < 0 || index >= this.seconds.length) {
            return -1;
        }
        return this.seconds[index];
    }

    /**
     * Returns the tile whose timestamp is closest to {@code targetSeconds}.
     *
     * <p>Ties prefer the earlier tile so a target exactly between two samples
     * keeps the frame the user already passed. Negative targets and an empty
     * timeline return {@code -1}: there is nothing meaningful to preview.</p>
     */
    public int indexAt(double targetSeconds) {
        if (targetSeconds < 0 || this.seconds.length == 0) {
            return -1;
        }
        int low = 0;
        int high = this.seconds.length - 1;
        while (low < high) {
            int mid = low + ((high - low) >>> 1);
            if (this.seconds[mid] < targetSeconds) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }
        int right = low;
        if (right == 0) {
            return 0;
        }
        int left = right - 1;
        double leftDistance = targetSeconds - this.seconds[left];
        double rightDistance = this.seconds[right] - targetSeconds;
        return leftDistance <= rightDistance ? left : right;
    }
}
