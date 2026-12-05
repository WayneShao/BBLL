package com.xx.blbl.playback.media3;

import androidx.media3.common.C;
import androidx.media3.common.util.UnstableApi;
import java.util.Iterator;
import java.util.Map;
import java.util.TreeMap;

/**
 * Tracks presentation timestamps of compressed video samples queued into {@code MediaCodec}
 * that have not yet produced an output buffer (rendered, skipped, or dropped).
 *
 * <p>Comparing the earliest unprocessed queued sample's presentation time against the video
 * renderer's live playback position cleanly distinguishes two cases that look identical in
 * aggregate frame-count deltas:
 * <ul>
 *   <li>A <strong>healthy held VFR slide</strong> where Media3 reads ahead and queues the next
 *       slide tens of seconds in the future: {@code lastRenderPositionUs < earliestPendingPtsUs},
 *       so no sample is overdue.</li>
 *   <li>A <strong>stuck hardware decoder</strong> (whether its input queue filled in the same
 *       window as the last rendered frame or froze at cold start with unknown declared FPS):
 *       {@code lastRenderPositionUs - earliestPendingPtsUs >= overdueThresholdUs}, proving a
 *       queued video sample's presentation time has already passed without output.</li>
 * </ul>
 *
 * <p>Pending samples are stored as strictly disjoint closed intervals {@code [startUs, endUs]}
 * capped at {@link #MAX_PENDING_SAMPLES} entries, where both endpoints are always real queued
 * timestamps (never fabricated). Under capacity pressure, the adjacent pair with the smallest
 * resulting merged span {@code end2 - start1} is coalesced, keeping dense ranges tightly bounded
 * without merging across large inter-frame gaps (such as a future VFR slide).
 */
@UnstableApi
public final class VideoFreezeProbe {

    /** Require a queued sample's PTS to be at least 1s behind playback before calling it overdue. */
    public static final long DEFAULT_OVERDUE_THRESHOLD_US = 1_000_000L;
    static final int MAX_PENDING_SAMPLES = 256;

    /** Disjoint closed intervals {@code startUs -> endUs} of real queued unprocessed PTS values. */
    private final TreeMap<Long, Long> pendingIntervals = new TreeMap<>();
    private long minTrackPtsUs = Long.MIN_VALUE;
    private volatile long earliestPendingPtsUs = C.TIME_UNSET;
    private volatile long lastRenderPositionUs = C.TIME_UNSET;

    public synchronized void onPositionReset(long positionUs) {
        this.pendingIntervals.clear();
        this.minTrackPtsUs = positionUs;
        this.earliestPendingPtsUs = C.TIME_UNSET;
        this.lastRenderPositionUs = positionUs;
    }

    public synchronized void clear() {
        this.pendingIntervals.clear();
        this.minTrackPtsUs = Long.MIN_VALUE;
        this.earliestPendingPtsUs = C.TIME_UNSET;
        this.lastRenderPositionUs = C.TIME_UNSET;
    }

    public synchronized void onQueueInputBuffer(long presentationTimeUs, boolean endOfStream) {
        if (endOfStream || presentationTimeUs == C.TIME_UNSET || presentationTimeUs < this.minTrackPtsUs) {
            return;
        }
        Map.Entry<Long, Long> floor = this.pendingIntervals.floorEntry(presentationTimeUs);
        if (floor != null && floor.getValue() >= presentationTimeUs) {
            return;
        }
        this.pendingIntervals.put(presentationTimeUs, presentationTimeUs);
        while (this.pendingIntervals.size() > MAX_PENDING_SAMPLES) {
            mergeTightestAdjacentPair();
        }
        updateEarliestPendingPts();
    }

    public synchronized void onProcessedOutputBuffer(long presentationTimeUs) {
        if (presentationTimeUs == C.TIME_UNSET) {
            return;
        }
        while (!this.pendingIntervals.isEmpty()) {
            Map.Entry<Long, Long> first = this.pendingIntervals.firstEntry();
            long start = first.getKey();
            long end = first.getValue();
            if (start > presentationTimeUs) {
                break;
            }
            this.pendingIntervals.pollFirstEntry();
            if (end > presentationTimeUs) {
                // `end` is a real queued PTS strictly after the processed output; keep it exact.
                this.pendingIntervals.put(end, end);
                break;
            }
        }
        updateEarliestPendingPts();
    }

    private void mergeTightestAdjacentPair() {
        Iterator<Map.Entry<Long, Long>> it = this.pendingIntervals.entrySet().iterator();
        if (!it.hasNext()) {
            return;
        }
        Map.Entry<Long, Long> prev = it.next();
        long bestStart1 = prev.getKey();
        long bestStart2 = prev.getKey();
        long bestEnd2 = prev.getValue();
        long bestSpan = Long.MAX_VALUE;
        boolean found = false;
        while (it.hasNext()) {
            Map.Entry<Long, Long> curr = it.next();
            long s1 = prev.getKey();
            long s2 = curr.getKey();
            long e2 = curr.getValue();
            long span = safeSpan(s1, e2);
            if (!found || span < bestSpan) {
                found = true;
                bestSpan = span;
                bestStart1 = s1;
                bestStart2 = s2;
                bestEnd2 = e2;
            }
            prev = curr;
        }
        if (found) {
            this.pendingIntervals.remove(bestStart2);
            this.pendingIntervals.put(bestStart1, bestEnd2);
        }
    }

    private static long safeSpan(long start, long end) {
        if (start < 0L && end > Long.MAX_VALUE + start) {
            return Long.MAX_VALUE;
        }
        long diff = end - start;
        return diff < 0L ? Long.MAX_VALUE : diff;
    }

    private void updateEarliestPendingPts() {
        this.earliestPendingPtsUs = this.pendingIntervals.isEmpty()
                ? C.TIME_UNSET
                : this.pendingIntervals.firstKey();
    }

    /** Called on the ExoPlayer playback thread during {@code render(positionUs, ...)}; lock-free. */
    public void onRenderPosition(long positionUs) {
        if (positionUs != C.TIME_UNSET) {
            this.lastRenderPositionUs = positionUs;
        }
    }

    /** Lock-free read from the main thread during periodic watchdog ticks. */
    public boolean hasOverdueSample(long overdueThresholdUs) {
        long earliest = this.earliestPendingPtsUs;
        long pos = this.lastRenderPositionUs;
        return earliest != C.TIME_UNSET
                && pos != C.TIME_UNSET
                && (pos - earliest) >= Math.max(0L, overdueThresholdUs);
    }

    public long getEarliestPendingPtsUs() {
        return this.earliestPendingPtsUs;
    }

    synchronized int pendingSizeForTesting() {
        return this.pendingIntervals.size();
    }
}
