package com.xx.blbl.player.pbp;

import android.os.Handler;
import com.kuaishou.akdanmaku.data.DanmakuItemData;
import com.xx.blbl.model.proto.Dm;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.playback.pbp.DanmakuDensityCurve;
import com.xx.blbl.playback.pbp.PbpCurve;
import java.util.List;

/**
 * Low-priority, post-playback loader that builds a smooth local high-energy
 * curve from full-video danmaku density when Bilibili's server PBP endpoint
 * returns empty.
 *
 * <p>Playback always has priority:
 * <ul>
 *     <li>Never starts until official {@link PbpClient#fetch} has settled with
 *         {@code null}, and waits {@link #DEFAULT_START_DELAY_MS} afterwards so
 *         initial buffering, first frame decode and segment-1 danmaku complete
 *         uncontended.</li>
 *     <li>Reuses danmaku segments already loaded by normal playback (starting
 *         from segment 2 before ever checking segment 1) so videos &le; 6 min
 *         require zero extra network requests.</li>
 *     <li>Fetches remaining 6-minute segments strictly sequentially with
 *         {@link #DEFAULT_STEP_DELAY_MS} pacing and cancels immediately on
 *         source change, live switch or fragment exit.</li>
 * </ul>
 * </p>
 */
public final class DanmakuPbpFallbackLoader {

    public interface SegmentFetcher {
        void fetchSegment(long cid, long aid, int segmentIndex,
                NetResultCallback<Dm.DmSegMobileReply> callback);
    }

    public interface CurveListener {
        void onFallbackCurve(PbpCurve curve);
    }

    public static final long DEFAULT_START_DELAY_MS = 1_500L;
    public static final long DEFAULT_STEP_DELAY_MS = 250L;

    private final Handler mainHandler;
    private final long aid;
    private final long cid;
    private final SegmentFetcher segmentFetcher;
    private final CurveListener listener;
    private final long stepDelayMs;

    private long durationMs;
    private int totalSegments;
    private DanmakuDensityCurve.Accumulator accumulator;
    private boolean[] segmentRecorded;

    private boolean xmlComplete;
    private DanmakuDensityCurve.Accumulator xmlAccumulator;

    private boolean started;
    private boolean inFlight;
    private boolean cancelled;
    private boolean finished;

    private final Runnable stepRunnable = this::step;

    public DanmakuPbpFallbackLoader(Handler mainHandler, long aid, long cid,
            long durationMs, SegmentFetcher segmentFetcher, CurveListener listener) {
        this(mainHandler, aid, cid, durationMs, DEFAULT_STEP_DELAY_MS, segmentFetcher, listener);
    }

    public DanmakuPbpFallbackLoader(Handler mainHandler, long aid, long cid,
            long durationMs, long stepDelayMs,
            SegmentFetcher segmentFetcher, CurveListener listener) {
        this.mainHandler = mainHandler;
        this.aid = aid;
        this.cid = cid;
        this.stepDelayMs = Math.max(0L, stepDelayMs);
        this.segmentFetcher = segmentFetcher;
        this.listener = listener;
        initDuration(durationMs);
    }

    /** Updates duration if it only became known after player preparation. */
    public void updateDurationMs(long newDurationMs) {
        if (this.cancelled || this.finished || this.accumulator != null) {
            return;
        }
        initDuration(newDurationMs);
    }

    private void initDuration(long durMs) {
        if (durMs < DanmakuDensityCurve.MIN_DURATION_MS) {
            return;
        }
        int segs = DanmakuDensityCurve.segmentCountForDuration(durMs);
        if (segs <= 0 || segs > DanmakuDensityCurve.MAX_SEGMENTS) {
            this.durationMs = durMs;
            this.totalSegments = segs;
            return;
        }
        this.durationMs = durMs;
        this.totalSegments = segs;
        this.accumulator = new DanmakuDensityCurve.Accumulator(durMs);
        this.segmentRecorded = new boolean[segs + 1];
    }

    /** Schedules the background fallback after {@code delayMs}. */
    public void startAfterDelay(long delayMs) {
        if (this.cancelled || this.finished || this.started) {
            return;
        }
        this.started = true;
        if (this.mainHandler == null) {
            step();
            return;
        }
        this.mainHandler.removeCallbacks(this.stepRunnable);
        long safeDelay = Math.max(0L, delayMs);
        if (safeDelay == 0L) {
            this.mainHandler.post(this.stepRunnable);
        } else {
            this.mainHandler.postDelayed(this.stepRunnable, safeDelay);
        }
    }

    /** Absorbs a protobuf danmaku segment already loaded by normal playback. */
    public void recordSegment(long targetCid, int segmentIndex, List<Dm.DanmakuElem> elems) {
        if (this.cancelled || this.finished || targetCid != this.cid
                || this.accumulator == null || this.segmentRecorded == null) {
            return;
        }
        if (segmentIndex < 1 || segmentIndex > this.totalSegments
                || this.segmentRecorded[segmentIndex]) {
            return;
        }
        recordSegmentInternal(segmentIndex, elems);
        if (this.started && !this.inFlight && allSegmentsRecorded()) {
            if (this.mainHandler != null) {
                this.mainHandler.removeCallbacks(this.stepRunnable);
            }
            finish(this.accumulator.buildCurve());
        }
    }

    /** Absorbs full-video XML fallback danmaku loaded when protobuf WBI failed. */
    public void recordXmlFallback(long targetCid, List<DanmakuItemData> items) {
        if (this.cancelled || this.finished || targetCid != this.cid
                || this.durationMs < DanmakuDensityCurve.MIN_DURATION_MS || items == null) {
            return;
        }
        DanmakuDensityCurve.Accumulator xmlAcc =
                new DanmakuDensityCurve.Accumulator(this.durationMs);
        if (!xmlAcc.isUsable()) {
            return;
        }
        for (DanmakuItemData item : items) {
            if (item != null) {
                xmlAcc.addTimestampMs(item.getPosition());
            }
        }
        this.xmlAccumulator = xmlAcc;
        this.xmlComplete = true;
        if (this.started && !this.inFlight) {
            if (this.mainHandler != null) {
                this.mainHandler.removeCallbacks(this.stepRunnable);
            }
            finish(buildXmlCurveIfComplete());
        }
    }

    /** Cancels all pending work; no listener callback fires after cancellation. */
    public void cancel() {
        this.cancelled = true;
        this.finished = true;
        if (this.mainHandler != null) {
            this.mainHandler.removeCallbacks(this.stepRunnable);
        }
    }

    private void step() {
        if (this.cancelled || this.finished || this.inFlight) {
            return;
        }
        if (this.xmlComplete) {
            finish(buildXmlCurveIfComplete());
            return;
        }
        if (this.accumulator == null || this.segmentRecorded == null
                || this.totalSegments <= 0
                || this.totalSegments > DanmakuDensityCurve.MAX_SEGMENTS) {
            finish(null);
            return;
        }
        int nextSeg = findNextMissingSegment();
        if (nextSeg <= 0) {
            finish(this.accumulator.buildCurve());
            return;
        }
        if (this.segmentFetcher == null || this.cid <= 0L) {
            finish(null);
            return;
        }
        this.inFlight = true;
        final int requestedSegment = nextSeg;
        this.segmentFetcher.fetchSegment(this.cid, this.aid, requestedSegment,
                new NetResultCallback<Dm.DmSegMobileReply>() {
                    @Override
                    public void onResponse(Dm.DmSegMobileReply reply) {
                        inFlight = false;
                        if (cancelled || finished) {
                            return;
                        }
                        if (reply == null) {
                            finish(xmlComplete ? buildXmlCurveIfComplete() : null);
                            return;
                        }
                        recordSegmentInternal(requestedSegment, reply.getElemsList());
                        if (allSegmentsRecorded()) {
                            finish(accumulator.buildCurve());
                        } else if (mainHandler != null) {
                            mainHandler.removeCallbacks(stepRunnable);
                            if (stepDelayMs == 0L) {
                                mainHandler.post(stepRunnable);
                            } else {
                                mainHandler.postDelayed(stepRunnable, stepDelayMs);
                            }
                        } else {
                            step();
                        }
                    }

                    @Override
                    public void onFailure(Throwable th) {
                        inFlight = false;
                        if (cancelled || finished) {
                            return;
                        }
                        finish(xmlComplete ? buildXmlCurveIfComplete() : null);
                    }
                });
    }

    private void recordSegmentInternal(int segmentIndex, List<Dm.DanmakuElem> elems) {
        if (this.segmentRecorded == null || this.accumulator == null
                || segmentIndex < 1 || segmentIndex > this.totalSegments
                || this.segmentRecorded[segmentIndex]) {
            return;
        }
        this.segmentRecorded[segmentIndex] = true;
        if (elems != null) {
            for (Dm.DanmakuElem elem : elems) {
                if (elem != null) {
                    this.accumulator.addTimestampMs(elem.getProgress());
                }
            }
        }
    }

    /**
     * Scans segments {@code 2..N} before checking segment {@code 1}, giving
     * normal playback's in-flight segment-1 request maximum time to arrive and
     * be reused without duplication.
     */
    private int findNextMissingSegment() {
        for (int s = 2; s <= this.totalSegments; s++) {
            if (!this.segmentRecorded[s]) {
                return s;
            }
        }
        return !this.segmentRecorded[1] ? 1 : 0;
    }

    private boolean allSegmentsRecorded() {
        if (this.segmentRecorded == null || this.totalSegments <= 0) {
            return false;
        }
        for (int s = 1; s <= this.totalSegments; s++) {
            if (!this.segmentRecorded[s]) {
                return false;
            }
        }
        return true;
    }

    private PbpCurve buildXmlCurveIfComplete() {
        if (!this.xmlComplete || this.xmlAccumulator == null) {
            return null;
        }
        if (DanmakuDensityCurve.isXmlLikelyTruncated(
                this.durationMs,
                this.xmlAccumulator.getTotalCount(),
                this.xmlAccumulator.getMaxTimestampMs())) {
            return null;
        }
        return this.xmlAccumulator.buildCurve();
    }

    private void finish(PbpCurve curve) {
        if (this.cancelled || this.finished) {
            return;
        }
        this.finished = true;
        if (this.mainHandler != null) {
            this.mainHandler.removeCallbacks(this.stepRunnable);
        }
        if (this.listener != null) {
            this.listener.onFallbackCurve(curve);
        }
    }
}
