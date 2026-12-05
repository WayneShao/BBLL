package com.xx.blbl.playback;

/**
 * Adaptive, low-overhead video decoder frame-rate watchdog for long VOD playback.
 *
 * <p>Hardware decoders on some TV SoCs (for example MT9655 {@code c2.mtk.avc.decoder})
 * can degrade monotonically after ~1 hour of continuous playback: playback stays
 * {@code STATE_READY} and audio continues, while video output drops from 25–30 fps
 * down to ~8 fps until the MediaCodec instance is recreated. This watchdog stays
 * device-agnostic so any SoC (MediaTek, Qualcomm, etc.) benefits if its decoder
 * slows down over time.</p>
 *
 * <p>Sampling overhead stays negligible by reading only two in-memory
 * {@code DecoderCounters} integers every {@code 10s -> 15s} during healthy playback
 * (instead of backing off to 2 minutes, which both blinds detection and dilutes
 * sudden drops across a long window):
 * <ul>
 *   <li>Healthy playback samples at {@code 10s -> 15s} max interval.</li>
 *   <li>Early slowdown tightens the delay to {@code 8s} without disturbing playback.</li>
 *   <li>Perceptible frame-rate drop or severe frame dropping tightens to {@code 5s}
 *       and requires two consecutive degraded windows before requesting a seamless
 *       decoder rebuild (typically triggering within 12–20 seconds).</li>
 * </ul>
 * A healthy baseline observed on the current stream (or declared container FPS when
 * active frame dropping exceeds {@link #DEGRADED_DROP_RATIO}) is required before any
 * rebuild is allowed, and post-rebuild recovery is verified so low-FPS videos or
 * hardware ceilings never enter a rebuild loop.</p>
 */
public final class DecoderHealthWatchdog {

    public enum Action {
        NONE,
        REBUILD_DECODER
    }

    public enum Health {
        CALIBRATING,
        HEALTHY,
        MILD_SLOWDOWN,
        DEGRADED
    }

    public static final class Decision {
        public final Action action;
        public final Health health;
        public final float renderedFps;
        public final float baselineFps;
        public final float dropRatio;
        public final long nextProbeDelayMs;

        public Decision(Action action, Health health, float renderedFps, float baselineFps,
                float dropRatio, long nextProbeDelayMs) {
            this.action = action;
            this.health = health;
            this.renderedFps = renderedFps;
            this.baselineFps = baselineFps;
            this.dropRatio = dropRatio;
            this.nextProbeDelayMs = nextProbeDelayMs;
        }

        public boolean shouldRebuild() {
            return this.action == Action.REBUILD_DECODER;
        }
    }

    /** First probe delay after a new title or rebuild settles. */
    public static final long INITIAL_PROBE_DELAY_MS = 10_000L;
    /** Healthy adaptive backoff ladder: 10s -> 15s cap (avoids 2-min blind windows). */
    public static final long HEALTHY_STEP_1_MS = 10_000L;
    public static final long MAX_HEALTHY_INTERVAL_MS = 15_000L;
    /** Tighter probe interval when mild slowdown is detected. */
    public static final long WARNING_INTERVAL_MS = 8_000L;
    /** Confirmation probe interval once perceptible frame drop is observed. */
    public static final long CONFIRM_INTERVAL_MS = 5_000L;
    /** Minimum valid measurement window to ignore brief UI/GC jitters. */
    public static final long MIN_WINDOW_MS = 5_000L;

    /** Minimum healthy baseline FPS required before degradation checks arm. */
    public static final float MIN_BASELINE_FPS = 18.0f;
    /** Rendered FPS ratio below which degradation is perceptible when decoder falls behind. */
    public static final float DEGRADED_FPS_RATIO = 0.65f;
    /** Rendered FPS ratio below which sampling tightens to watch closely. */
    public static final float WARNING_FPS_RATIO = 0.85f;
    /** Drop ratio indicating severe frame loss when accompanied by sub-target FPS. */
    public static final float DEGRADED_DROP_RATIO = 0.25f;
    /** Unmistakable drop ratio used only for unknown-FPS cold-start baseline estimation. */
    public static final float SEVERE_DROP_RATIO = 0.35f;
    public static final float WARNING_DROP_RATIO = 0.08f;
    /**
     * Average frame processing offset (Media3 {@code earlyUs}) at or below which decoded
     * frames are arriving late (matches {@code MediaCodecVideoRenderer}'s -30ms drop threshold).
     * Distinguishes a genuinely wedged decoder from a healthy VFR/low-FPS scene whose frames
     * arrive on time ({@code earlyUs >= 0}).
     */
    public static final long LATE_FRAME_OFFSET_US = -30_000L;
    /** Recovery threshold checked on the first valid window after an auto-rebuild. */
    public static final float RECOVERED_FPS_RATIO = 0.80f;
    public static final float RECOVERED_DROP_RATIO = 0.12f;

    public static final int CONFIRM_STREAK_REQUIRED = 2;
    public static final long BASE_COOLDOWN_MS = 2 * 60_000L;
    public static final int MAX_INEFFECTIVE_REBUILDS = 2;
    /** Maximum consecutive aborted/rejected rebuild requests before disabling for the title. */
    public static final int MAX_FAILED_REBUILD_REQUESTS = 3;

    private static final float MIN_PROGRESS_RATIO = 0.70f;
    private static final float MAX_PROGRESS_RATIO = 1.35f;

    private static final Decision NO_OP =
            new Decision(Action.NONE, Health.CALIBRATING, 0f, 0f, 0f, INITIAL_PROBE_DELAY_MS);

    private boolean live;
    private boolean disabledForTitle;
    private boolean rebuildInFlight;
    private boolean manualReloadInFlight;
    private boolean awaitingRecoveryCheck;
    private boolean hasAnchor;

    private long anchorTimeMs;
    private long anchorPositionMs;
    private long anchorRendered;
    private long anchorDropped;
    private long anchorProcessingOffsetUs;
    private long anchorProcessingOffsetCount;
    private float anchorSpeed = 1.0f;

    private float baselineFps;
    private int degradedStreak;
    private int healthyStreak;
    private int fullRateHealthyStreak;
    private int ineffectiveRebuilds;
    private int failedRebuildRequests;
    private long lastRebuildMs = Long.MIN_VALUE;
    private long cooldownMs = BASE_COOLDOWN_MS;
    private long nextProbeAtMs;
    private long currentIntervalMs = INITIAL_PROBE_DELAY_MS;

    public void onNewTitleInstalled(long nowMs, boolean isLive) {
        this.live = isLive;
        this.disabledForTitle = false;
        this.rebuildInFlight = false;
        this.manualReloadInFlight = false;
        this.awaitingRecoveryCheck = false;
        this.hasAnchor = false;
        this.anchorProcessingOffsetUs = 0L;
        this.anchorProcessingOffsetCount = 0L;
        this.baselineFps = 0f;
        this.degradedStreak = 0;
        this.healthyStreak = 0;
        this.fullRateHealthyStreak = 0;
        this.ineffectiveRebuilds = 0;
        this.failedRebuildRequests = 0;
        this.lastRebuildMs = Long.MIN_VALUE;
        this.cooldownMs = BASE_COOLDOWN_MS;
        this.currentIntervalMs = INITIAL_PROBE_DELAY_MS;
        this.nextProbeAtMs = nowMs + INITIAL_PROBE_DELAY_MS;
    }

    /** Called when playback pauses, seeks, buffers, or switches tracks. */
    public void onDiscontinuity(long nowMs) {
        this.hasAnchor = false;
        this.degradedStreak = 0;
        this.fullRateHealthyStreak = 0;
        if (this.nextProbeAtMs < nowMs + CONFIRM_INTERVAL_MS) {
            this.nextProbeAtMs = nowMs + CONFIRM_INTERVAL_MS;
        }
    }

    /** Called when an auto-rebuild finishes installing its fresh MediaSource. */
    public void onRebuildInstalled(long nowMs) {
        this.rebuildInFlight = false;
        this.manualReloadInFlight = false;
        this.awaitingRecoveryCheck = true;
        this.hasAnchor = false;
        this.degradedStreak = 0;
        this.healthyStreak = 0;
        this.fullRateHealthyStreak = 0;
        this.lastRebuildMs = nowMs;
        this.currentIntervalMs = INITIAL_PROBE_DELAY_MS;
        this.nextProbeAtMs = nowMs + INITIAL_PROBE_DELAY_MS;
    }

    /**
     * Called if an auto-rebuild request fails or is cancelled. Applies the same
     * cooldown/backoff and per-title retry budget as ineffective rebuilds so persistent
     * play-URL rejections cannot spam requests throughout playback.
     */
    public void onRebuildAborted(long nowMs) {
        if (!this.rebuildInFlight) {
            return;
        }
        this.rebuildInFlight = false;
        this.hasAnchor = false;
        this.degradedStreak = 0;
        this.fullRateHealthyStreak = 0;
        this.failedRebuildRequests++;
        this.lastRebuildMs = nowMs;
        if (this.failedRebuildRequests >= MAX_FAILED_REBUILD_REQUESTS) {
            this.disabledForTitle = true;
            this.currentIntervalMs = MAX_HEALTHY_INTERVAL_MS;
            this.nextProbeAtMs = nowMs + MAX_HEALTHY_INTERVAL_MS;
            return;
        }
        if (this.failedRebuildRequests > 1) {
            this.cooldownMs = Math.min(10 * 60_000L, this.cooldownMs * 2L);
        }
        this.currentIntervalMs = WARNING_INTERVAL_MS;
        this.nextProbeAtMs = nowMs + WARNING_INTERVAL_MS;
    }

    /** Called when the user triggers a manual reload; suppresses auto-rebuild until settled. */
    public void onManualReloadStarted(long nowMs) {
        this.disabledForTitle = false;
        this.rebuildInFlight = false;
        this.manualReloadInFlight = true;
        this.awaitingRecoveryCheck = false;
        this.hasAnchor = false;
        this.degradedStreak = 0;
        this.fullRateHealthyStreak = 0;
        this.ineffectiveRebuilds = 0;
        this.failedRebuildRequests = 0;
        this.lastRebuildMs = Long.MIN_VALUE;
        this.cooldownMs = BASE_COOLDOWN_MS;
        this.currentIntervalMs = INITIAL_PROBE_DELAY_MS;
        this.nextProbeAtMs = nowMs + INITIAL_PROBE_DELAY_MS;
    }

    /** Called when a pending manual reload settles without installing a replacement title. */
    public void onManualReloadFinished(long nowMs) {
        if (!this.manualReloadInFlight) {
            return;
        }
        this.manualReloadInFlight = false;
        this.hasAnchor = false;
        this.degradedStreak = 0;
        this.fullRateHealthyStreak = 0;
        this.currentIntervalMs = INITIAL_PROBE_DELAY_MS;
        this.nextProbeAtMs = nowMs + INITIAL_PROBE_DELAY_MS;
    }

    /** O(1) gate so the progress loop avoids reading ExoPlayer counters between probes. */
    public boolean shouldSample(long nowMs) {
        return !this.live && !this.disabledForTitle && !this.rebuildInFlight
                && !this.manualReloadInFlight
                && nowMs >= this.nextProbeAtMs;
    }

    public long getNextProbeAtMs() {
        return this.nextProbeAtMs;
    }

    public long getCurrentIntervalMs() {
        return this.currentIntervalMs;
    }

    public float getBaselineFps() {
        return this.baselineFps;
    }

    public boolean isDisabledForTitle() {
        return this.disabledForTitle;
    }

    /**
     * Evaluates one decoder counter observation.
     *
     * @param nowMs monotonic elapsed time in ms
     * @param playingSteady true only when {@code STATE_READY && playWhenReady && isPlaying()}
     * @param suppressed true when paused, audio-only, temp-speed active, or fragment not resumed
     * @param contentPositionMs current media position in ms
     * @param speed current playback speed
     * @param declaredFps container/format frame rate, or {@code <= 0} if unknown
     * @param renderedFrames cumulative {@code DecoderCounters.renderedOutputBufferCount}
     * @param droppedFrames cumulative {@code DecoderCounters.droppedBufferCount}
     */
    public Decision observe(long nowMs, boolean playingSteady, boolean suppressed,
            long contentPositionMs, float speed, float declaredFps,
            long renderedFrames, long droppedFrames) {
        return observe(nowMs, playingSteady, suppressed, contentPositionMs, speed, declaredFps,
                renderedFrames, droppedFrames, 0L, 0L, false);
    }

    /**
     * Evaluates one decoder counter observation, including Media3 frame processing
     * offset totals ({@code totalVideoFrameProcessingOffsetUs / videoFrameProcessingOffsetCount},
     * i.e. average {@code earlyUs}: positive/near-zero when frames arrive on time,
     * negative when the decoder falls behind playback).
     */
    public Decision observe(long nowMs, boolean playingSteady, boolean suppressed,
            long contentPositionMs, float speed, float declaredFps,
            long renderedFrames, long droppedFrames,
            long totalProcessingOffsetUs, long processingOffsetCount) {
        return observe(nowMs, playingSteady, suppressed, contentPositionMs, speed, declaredFps,
                renderedFrames, droppedFrames, totalProcessingOffsetUs, processingOffsetCount, false);
    }

    /**
     * Evaluates one decoder counter observation together with renderer-level overdue sample
     * evidence ({@code overdueVideoSample == true} when a compressed video sample queued into
     * {@code MediaCodec} has a presentation time that has already passed without producing an
     * output buffer).
     */
    public Decision observe(long nowMs, boolean playingSteady, boolean suppressed,
            long contentPositionMs, float speed, float declaredFps,
            long renderedFrames, long droppedFrames,
            long totalProcessingOffsetUs, long processingOffsetCount,
            boolean overdueVideoSample) {
        if (this.live || this.disabledForTitle || this.rebuildInFlight || this.manualReloadInFlight) {
            return NO_OP;
        }
        float safeSpeed = (Float.isNaN(speed) || Float.isInfinite(speed) || speed <= 0.1f) ? 1.0f : speed;
        if (!playingSteady || suppressed || renderedFrames < 0L || droppedFrames < 0L
                || processingOffsetCount < 0L) {
            this.hasAnchor = false;
            this.degradedStreak = 0;
            this.fullRateHealthyStreak = 0;
            this.nextProbeAtMs = nowMs + WARNING_INTERVAL_MS;
            return new Decision(Action.NONE, Health.CALIBRATING, 0f, this.baselineFps, 0f, WARNING_INTERVAL_MS);
        }

        if (!this.hasAnchor) {
            setAnchor(nowMs, contentPositionMs, renderedFrames, droppedFrames,
                    totalProcessingOffsetUs, processingOffsetCount, safeSpeed);
            long delay = this.baselineFps > 0f ? this.currentIntervalMs : CONFIRM_INTERVAL_MS;
            this.nextProbeAtMs = nowMs + delay;
            return new Decision(Action.NONE, Health.CALIBRATING, 0f, this.baselineFps, 0f, delay);
        }

        long dtMs = nowMs - this.anchorTimeMs;
        if (dtMs < MIN_WINDOW_MS) {
            long remain = MIN_WINDOW_MS - dtMs;
            this.nextProbeAtMs = nowMs + remain;
            return new Decision(Action.NONE, Health.CALIBRATING, 0f, this.baselineFps, 0f, remain);
        }

        long dRendered = renderedFrames - this.anchorRendered;
        long dDropped = droppedFrames - this.anchorDropped;
        long dOffsetUs = totalProcessingOffsetUs - this.anchorProcessingOffsetUs;
        long dOffsetCount = processingOffsetCount - this.anchorProcessingOffsetCount;
        long dPosMs = contentPositionMs - this.anchorPositionMs;
        float prevSpeed = this.anchorSpeed;

        // Always advance the anchor to now so the next window is clean and non-overlapping.
        setAnchor(nowMs, contentPositionMs, renderedFrames, droppedFrames,
                totalProcessingOffsetUs, processingOffsetCount, safeSpeed);

        // Counter reset, speed change, seek, or buffering pause inside the window -> discard.
        double expectedPosMs = dtMs * (double) safeSpeed;
        boolean speedChanged = Math.abs(safeSpeed - prevSpeed) > 0.05f;
        boolean progressSteady = dPosMs >= expectedPosMs * MIN_PROGRESS_RATIO
                && dPosMs <= expectedPosMs * MAX_PROGRESS_RATIO;
        if (dRendered < 0L || dDropped < 0L || dOffsetCount < 0L
                || speedChanged || !progressSteady) {
            this.degradedStreak = 0;
            this.fullRateHealthyStreak = 0;
            long delay = this.baselineFps > 0f ? this.currentIntervalMs : CONFIRM_INTERVAL_MS;
            this.nextProbeAtMs = nowMs + delay;
            return new Decision(Action.NONE, Health.CALIBRATING, 0f, this.baselineFps, 0f, delay);
        }

        float renderedFps = (float) (dRendered * 1000.0 / dtMs);
        long totalFrames = dRendered + dDropped;
        float dropRatio = totalFrames > 0L ? (float) dDropped / (float) totalFrames : 0f;
        long avgEarlyUs = dOffsetCount > 0L ? (dOffsetUs / dOffsetCount) : 0L;
        boolean framesArrivingLate = dOffsetCount > 0L && avgEarlyUs <= LATE_FRAME_OFFSET_US;
        boolean videoFrozen = dRendered == 0L && dDropped == 0L && overdueVideoSample;
        boolean noNewSamplesDue = !videoFrozen && dRendered == 0L && dDropped == 0L;

        // Learn healthy baseline FPS normalized to 1.0x media time (works at 0.5x, 1.0x, 2.0x).
        float mediaRenderedFps = renderedFps / safeSpeed;
        if (mediaRenderedFps >= MIN_BASELINE_FPS && dropRatio < WARNING_DROP_RATIO && !framesArrivingLate) {
            float candidate = Math.min(mediaRenderedFps, 60.0f);
            if (declaredFps >= MIN_BASELINE_FPS && candidate > declaredFps) {
                candidate = declaredFps;
            }
            if (candidate >= MIN_BASELINE_FPS) {
                if (this.baselineFps <= 0f) {
                    this.baselineFps = candidate;
                } else if (candidate > this.baselineFps) {
                    this.baselineFps = this.baselineFps * 0.5f + candidate * 0.5f;
                }
            }
        }

        float effectiveBaseline = this.baselineFps;
        if (effectiveBaseline < MIN_BASELINE_FPS) {
            // Playback started on an already-degraded decoder before any healthy calibration
            // window could complete. Arm fallback baseline when an overdue queued sample proves
            // a complete video freeze (even when declaredFps is unknown), or when genuine late
            // drops / late arrivals (<= -30ms) prove the decoder is falling behind.
            if (videoFrozen) {
                effectiveBaseline = declaredFps >= MIN_BASELINE_FPS
                        ? Math.min(declaredFps, 60.0f)
                        : MIN_BASELINE_FPS;
            } else if (declaredFps >= MIN_BASELINE_FPS
                    && (dropRatio >= DEGRADED_DROP_RATIO || framesArrivingLate)) {
                effectiveBaseline = Math.min(declaredFps, 60.0f);
            } else if (dropRatio >= SEVERE_DROP_RATIO) {
                float totalFps = (float) (totalFrames * 1000.0 / dtMs);
                float normalizedTotalFps = totalFps / safeSpeed;
                if (normalizedTotalFps >= MIN_BASELINE_FPS) {
                    effectiveBaseline = Math.min(normalizedTotalFps, 60.0f);
                }
            }
            if (effectiveBaseline < MIN_BASELINE_FPS) {
                // Clean low-FPS window breaks any prior degraded streak and does NOT clear
                // awaitingRecoveryCheck (preserving ineffective-rebuild accounting).
                this.degradedStreak = 0;
                this.fullRateHealthyStreak = 0;
                this.healthyStreak++;
                this.currentIntervalMs = nextHealthyInterval(this.healthyStreak);
                this.nextProbeAtMs = nowMs + this.currentIntervalMs;
                return new Decision(Action.NONE, Health.CALIBRATING, renderedFps, this.baselineFps,
                        dropRatio, this.currentIntervalMs);
            }
        }

        float displayCap = Math.max(effectiveBaseline, 50.0f);
        float expectedFps = safeSpeed < 1.0f
                ? effectiveBaseline * safeSpeed
                : Math.min(displayCap, effectiveBaseline * safeSpeed);
        float fpsRatio = expectedFps > 0f ? renderedFps / expectedFps : 1.0f;

        // Keep rebuild triggers (decoderFallingBehind == true, fpsRatio < 0.80) strictly mutually
        // exclusive with both recovery confirmation (fullRateHealthy) and sparse-scene deferral
        // (onTimeSparseScene, which requires !decoderFallingBehind).
        boolean decoderFallingBehind = dropRatio >= WARNING_DROP_RATIO
                || framesArrivingLate
                || videoFrozen;
        boolean fullRateHealthy = !videoFrozen
                && fpsRatio >= RECOVERED_FPS_RATIO
                && dropRatio < RECOVERED_DROP_RATIO
                && !framesArrivingLate;
        boolean onTimeSparseScene = !decoderFallingBehind
                && (dOffsetCount > 0L || noNewSamplesDue);

        if (this.awaitingRecoveryCheck) {
            if (fullRateHealthy) {
                // Rebuild genuinely fixed the degradation: reset ineffective/abort budgets and back off.
                this.awaitingRecoveryCheck = false;
                this.ineffectiveRebuilds = 0;
                this.failedRebuildRequests = 0;
                this.cooldownMs = BASE_COOLDOWN_MS;
            } else if (!onTimeSparseScene) {
                // Charge an ineffective rebuild whenever post-rebuild counters still show
                // falling-behind evidence (drops >= 8%, lateness, freeze) or unverified low FPS,
                // deferring judgment only across healthy on-time sparse/held VFR scenes.
                this.awaitingRecoveryCheck = false;
                this.ineffectiveRebuilds++;
                if (this.ineffectiveRebuilds >= MAX_INEFFECTIVE_REBUILDS) {
                    this.disabledForTitle = true;
                    this.currentIntervalMs = MAX_HEALTHY_INTERVAL_MS;
                    this.nextProbeAtMs = nowMs + MAX_HEALTHY_INTERVAL_MS;
                    return new Decision(Action.NONE, Health.DEGRADED, renderedFps, effectiveBaseline,
                            dropRatio, MAX_HEALTHY_INTERVAL_MS);
                }
                this.cooldownMs = Math.min(10 * 60_000L, this.cooldownMs * 2L);
            }
        }

        boolean perceptibleDrop = decoderFallingBehind
                && (fpsRatio < DEGRADED_FPS_RATIO || (dropRatio >= DEGRADED_DROP_RATIO && fpsRatio < 0.80f));
        boolean mildSlowdown = !perceptibleDrop
                && (dropRatio >= WARNING_DROP_RATIO
                        || framesArrivingLate
                        || (fpsRatio < WARNING_FPS_RATIO && dOffsetCount == 0L && !noNewSamplesDue));

        if (perceptibleDrop) {
            this.healthyStreak = 0;
            this.fullRateHealthyStreak = 0;
            this.degradedStreak++;
            boolean cooldownReady = this.lastRebuildMs == Long.MIN_VALUE
                    || (nowMs - this.lastRebuildMs) >= this.cooldownMs;
            if (this.degradedStreak >= CONFIRM_STREAK_REQUIRED && cooldownReady) {
                this.rebuildInFlight = true;
                this.degradedStreak = 0;
                this.currentIntervalMs = INITIAL_PROBE_DELAY_MS;
                this.nextProbeAtMs = nowMs + INITIAL_PROBE_DELAY_MS;
                return new Decision(Action.REBUILD_DECODER, Health.DEGRADED, renderedFps,
                        effectiveBaseline, dropRatio, INITIAL_PROBE_DELAY_MS);
            }
            this.currentIntervalMs = CONFIRM_INTERVAL_MS;
            this.nextProbeAtMs = nowMs + CONFIRM_INTERVAL_MS;
            return new Decision(Action.NONE, Health.DEGRADED, renderedFps, effectiveBaseline,
                    dropRatio, CONFIRM_INTERVAL_MS);
        }

        this.degradedStreak = 0;
        // Apply the same fullRateHealthy recovery criterion for aborted requests as for installed
        // rebuilds, before branching on MILD_SLOWDOWN, so isolated failures do not accumulate across
        // windows that already satisfy the recovery threshold (e.g. 27 rendered + 3 dropped on time).
        if (fullRateHealthy) {
            this.fullRateHealthyStreak++;
            if (this.failedRebuildRequests > 0
                    && this.fullRateHealthyStreak >= CONFIRM_STREAK_REQUIRED) {
                this.failedRebuildRequests = 0;
                if (this.ineffectiveRebuilds == 0) {
                    this.cooldownMs = BASE_COOLDOWN_MS;
                }
            }
        } else {
            this.fullRateHealthyStreak = 0;
        }
        if (mildSlowdown) {
            this.healthyStreak = 0;
            this.currentIntervalMs = WARNING_INTERVAL_MS;
            this.nextProbeAtMs = nowMs + WARNING_INTERVAL_MS;
            return new Decision(Action.NONE, Health.MILD_SLOWDOWN, renderedFps, effectiveBaseline,
                    dropRatio, WARNING_INTERVAL_MS);
        }

        // Healthy playback: cap sampling interval at 15s so sudden degradation is caught quickly.
        this.healthyStreak++;
        this.currentIntervalMs = nextHealthyInterval(this.healthyStreak);
        this.nextProbeAtMs = nowMs + this.currentIntervalMs;
        return new Decision(Action.NONE, Health.HEALTHY, renderedFps, effectiveBaseline,
                dropRatio, this.currentIntervalMs);
    }

    private static long nextHealthyInterval(int streak) {
        if (streak <= 1) {
            return INITIAL_PROBE_DELAY_MS;
        }
        if (streak == 2) {
            return HEALTHY_STEP_1_MS;
        }
        return MAX_HEALTHY_INTERVAL_MS;
    }

    private void setAnchor(long nowMs, long posMs, long rendered, long dropped,
            long processingOffsetUs, long processingOffsetCount, float speed) {
        this.hasAnchor = true;
        this.anchorTimeMs = nowMs;
        this.anchorPositionMs = posMs;
        this.anchorRendered = rendered;
        this.anchorDropped = dropped;
        this.anchorProcessingOffsetUs = processingOffsetUs;
        this.anchorProcessingOffsetCount = processingOffsetCount;
        this.anchorSpeed = speed;
    }
}
