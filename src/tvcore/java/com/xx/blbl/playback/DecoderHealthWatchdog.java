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
 * <p>Sampling overhead is kept minimal by adapting the next probe delay to observed
 * performance:
 * <ul>
 *   <li>Healthy playback backs off {@code 30s -> 60s -> 120s}, reading only two
 *       in-memory {@code DecoderCounters} integers once every two minutes.</li>
 *   <li>Early slowdown tightens the delay to {@code 30s} without disturbing playback.</li>
 *   <li>Perceptible frame-rate drop tightens to {@code 15s} and requires two
 *       consecutive degraded windows before requesting a seamless decoder rebuild.</li>
 * </ul>
 * A healthy baseline observed on the current stream is required before any rebuild
 * is allowed, and post-rebuild recovery is verified so low-FPS videos or hardware
 * ceilings never enter a rebuild loop.</p>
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
    public static final long INITIAL_PROBE_DELAY_MS = 30_000L;
    /** Healthy adaptive backoff ladder: 30s -> 60s -> 120s. */
    public static final long HEALTHY_STEP_1_MS = 60_000L;
    public static final long MAX_HEALTHY_INTERVAL_MS = 120_000L;
    /** Tighter probe interval when mild slowdown is detected. */
    public static final long WARNING_INTERVAL_MS = 30_000L;
    /** Confirmation probe interval once perceptible frame drop is observed. */
    public static final long CONFIRM_INTERVAL_MS = 15_000L;
    /** Minimum valid measurement window to ignore brief UI/GC jitters. */
    public static final long MIN_WINDOW_MS = 10_000L;

    /** Minimum healthy baseline FPS required before degradation checks arm. */
    public static final float MIN_BASELINE_FPS = 18.0f;
    /** Rendered FPS ratio below which degradation is perceptible (e.g. <19.5 fps on 30 fps). */
    public static final float DEGRADED_FPS_RATIO = 0.65f;
    /** Rendered FPS ratio below which sampling tightens to watch closely. */
    public static final float WARNING_FPS_RATIO = 0.85f;
    /** Drop ratio indicating severe frame loss when accompanied by sub-target FPS. */
    public static final float DEGRADED_DROP_RATIO = 0.25f;
    public static final float WARNING_DROP_RATIO = 0.08f;
    /** Recovery threshold checked on the first valid window after an auto-rebuild. */
    public static final float RECOVERED_FPS_RATIO = 0.80f;
    public static final float RECOVERED_DROP_RATIO = 0.12f;

    public static final int CONFIRM_STREAK_REQUIRED = 2;
    public static final long BASE_COOLDOWN_MS = 5 * 60_000L;
    public static final int MAX_INEFFECTIVE_REBUILDS = 2;

    private static final float MIN_PROGRESS_RATIO = 0.70f;
    private static final float MAX_PROGRESS_RATIO = 1.35f;

    private static final Decision NO_OP =
            new Decision(Action.NONE, Health.CALIBRATING, 0f, 0f, 0f, INITIAL_PROBE_DELAY_MS);

    private boolean live;
    private boolean disabledForTitle;
    private boolean rebuildInFlight;
    private boolean awaitingRecoveryCheck;
    private boolean hasAnchor;

    private long anchorTimeMs;
    private long anchorPositionMs;
    private long anchorRendered;
    private long anchorDropped;
    private float anchorSpeed = 1.0f;

    private float baselineFps;
    private int degradedStreak;
    private int healthyStreak;
    private int ineffectiveRebuilds;
    private long lastRebuildMs = Long.MIN_VALUE;
    private long cooldownMs = BASE_COOLDOWN_MS;
    private long nextProbeAtMs;
    private long currentIntervalMs = INITIAL_PROBE_DELAY_MS;

    public void onNewTitleInstalled(long nowMs, boolean isLive) {
        this.live = isLive;
        this.disabledForTitle = false;
        this.rebuildInFlight = false;
        this.awaitingRecoveryCheck = false;
        this.hasAnchor = false;
        this.baselineFps = 0f;
        this.degradedStreak = 0;
        this.healthyStreak = 0;
        this.ineffectiveRebuilds = 0;
        this.lastRebuildMs = Long.MIN_VALUE;
        this.cooldownMs = BASE_COOLDOWN_MS;
        this.currentIntervalMs = INITIAL_PROBE_DELAY_MS;
        this.nextProbeAtMs = nowMs + INITIAL_PROBE_DELAY_MS;
    }

    /** Called when playback pauses, seeks, buffers, or switches tracks. */
    public void onDiscontinuity(long nowMs) {
        this.hasAnchor = false;
        this.degradedStreak = 0;
        if (this.nextProbeAtMs < nowMs + CONFIRM_INTERVAL_MS) {
            this.nextProbeAtMs = nowMs + CONFIRM_INTERVAL_MS;
        }
    }

    /** Called when an auto-rebuild finishes installing its fresh MediaSource. */
    public void onRebuildInstalled(long nowMs) {
        this.rebuildInFlight = false;
        this.awaitingRecoveryCheck = true;
        this.hasAnchor = false;
        this.degradedStreak = 0;
        this.healthyStreak = 0;
        this.lastRebuildMs = nowMs;
        this.currentIntervalMs = INITIAL_PROBE_DELAY_MS;
        this.nextProbeAtMs = nowMs + INITIAL_PROBE_DELAY_MS;
    }

    /** Called if an auto-rebuild request fails or is cancelled. */
    public void onRebuildAborted(long nowMs) {
        this.rebuildInFlight = false;
        this.hasAnchor = false;
        this.degradedStreak = 0;
        this.currentIntervalMs = WARNING_INTERVAL_MS;
        this.nextProbeAtMs = nowMs + WARNING_INTERVAL_MS;
    }

    /** Called when the user triggers a manual reload; keeps baseline if healthy. */
    public void onManualReloadStarted(long nowMs) {
        this.rebuildInFlight = false;
        this.awaitingRecoveryCheck = false;
        this.hasAnchor = false;
        this.degradedStreak = 0;
        this.ineffectiveRebuilds = 0;
        this.cooldownMs = BASE_COOLDOWN_MS;
        this.currentIntervalMs = INITIAL_PROBE_DELAY_MS;
        this.nextProbeAtMs = nowMs + INITIAL_PROBE_DELAY_MS;
    }

    /** O(1) gate so the progress loop avoids reading ExoPlayer counters between probes. */
    public boolean shouldSample(long nowMs) {
        return !this.live && !this.disabledForTitle && !this.rebuildInFlight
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
        if (this.live || this.disabledForTitle || this.rebuildInFlight) {
            return NO_OP;
        }
        float safeSpeed = (Float.isNaN(speed) || Float.isInfinite(speed) || speed <= 0.1f) ? 1.0f : speed;
        if (!playingSteady || suppressed || renderedFrames < 0L || droppedFrames < 0L) {
            this.hasAnchor = false;
            this.degradedStreak = 0;
            this.nextProbeAtMs = nowMs + WARNING_INTERVAL_MS;
            return new Decision(Action.NONE, Health.CALIBRATING, 0f, this.baselineFps, 0f, WARNING_INTERVAL_MS);
        }

        if (!this.hasAnchor) {
            setAnchor(nowMs, contentPositionMs, renderedFrames, droppedFrames, safeSpeed);
            // Take the first measurement window after 15s so we can establish baseline quickly
            // without polling frequently afterwards.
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
        long dPosMs = contentPositionMs - this.anchorPositionMs;
        float prevSpeed = this.anchorSpeed;

        // Always advance the anchor to now so the next window is clean and non-overlapping.
        setAnchor(nowMs, contentPositionMs, renderedFrames, droppedFrames, safeSpeed);

        // Counter reset, speed change, seek, or buffering pause inside the window -> discard.
        double expectedPosMs = dtMs * (double) safeSpeed;
        boolean speedChanged = Math.abs(safeSpeed - prevSpeed) > 0.05f;
        boolean progressSteady = dPosMs >= expectedPosMs * MIN_PROGRESS_RATIO
                && dPosMs <= expectedPosMs * MAX_PROGRESS_RATIO;
        if (dRendered < 0L || dDropped < 0L || speedChanged || !progressSteady) {
            this.degradedStreak = 0;
            long delay = this.baselineFps > 0f ? this.currentIntervalMs : CONFIRM_INTERVAL_MS;
            this.nextProbeAtMs = nowMs + delay;
            return new Decision(Action.NONE, Health.CALIBRATING, 0f, this.baselineFps, 0f, delay);
        }

        float renderedFps = (float) (dRendered * 1000.0 / dtMs);
        long totalFrames = dRendered + dDropped;
        float dropRatio = totalFrames > 0L ? (float) dDropped / (float) totalFrames : 0f;

        // Learn healthy baseline FPS from actual playback (prevents false positives on low-FPS clips).
        if (renderedFps >= MIN_BASELINE_FPS && dropRatio < WARNING_DROP_RATIO) {
            float candidate = renderedFps;
            if (safeSpeed > 1.05f) {
                candidate = renderedFps / safeSpeed;
            }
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

        if (this.baselineFps < MIN_BASELINE_FPS) {
            // Stream has never established a >=18 fps healthy baseline (e.g. slideshow or static video).
            this.healthyStreak++;
            this.currentIntervalMs = nextHealthyInterval(this.healthyStreak);
            this.nextProbeAtMs = nowMs + this.currentIntervalMs;
            return new Decision(Action.NONE, Health.CALIBRATING, renderedFps, this.baselineFps,
                    dropRatio, this.currentIntervalMs);
        }

        float expectedFps = safeSpeed < 1.0f ? this.baselineFps * safeSpeed : this.baselineFps;
        float fpsRatio = expectedFps > 0f ? renderedFps / expectedFps : 1.0f;

        if (this.awaitingRecoveryCheck) {
            this.awaitingRecoveryCheck = false;
            if (fpsRatio >= RECOVERED_FPS_RATIO && dropRatio < RECOVERED_DROP_RATIO) {
                // Rebuild genuinely fixed the degradation: reset ineffective budget and back off.
                this.ineffectiveRebuilds = 0;
                this.cooldownMs = BASE_COOLDOWN_MS;
            } else {
                this.ineffectiveRebuilds++;
                if (this.ineffectiveRebuilds >= MAX_INEFFECTIVE_REBUILDS) {
                    this.disabledForTitle = true;
                    this.currentIntervalMs = MAX_HEALTHY_INTERVAL_MS;
                    this.nextProbeAtMs = nowMs + MAX_HEALTHY_INTERVAL_MS;
                    return new Decision(Action.NONE, Health.DEGRADED, renderedFps, this.baselineFps,
                            dropRatio, MAX_HEALTHY_INTERVAL_MS);
                }
                this.cooldownMs = Math.min(20 * 60_000L, this.cooldownMs * 2L);
            }
        }

        boolean perceptibleDrop = fpsRatio < DEGRADED_FPS_RATIO
                || (dropRatio >= DEGRADED_DROP_RATIO && fpsRatio < 0.80f);
        boolean mildSlowdown = !perceptibleDrop
                && (fpsRatio < WARNING_FPS_RATIO || dropRatio >= WARNING_DROP_RATIO);

        if (perceptibleDrop) {
            this.healthyStreak = 0;
            this.degradedStreak++;
            boolean cooldownReady = this.lastRebuildMs == Long.MIN_VALUE
                    || (nowMs - this.lastRebuildMs) >= this.cooldownMs;
            if (this.degradedStreak >= CONFIRM_STREAK_REQUIRED && cooldownReady) {
                this.rebuildInFlight = true;
                this.degradedStreak = 0;
                this.currentIntervalMs = INITIAL_PROBE_DELAY_MS;
                this.nextProbeAtMs = nowMs + INITIAL_PROBE_DELAY_MS;
                return new Decision(Action.REBUILD_DECODER, Health.DEGRADED, renderedFps,
                        this.baselineFps, dropRatio, INITIAL_PROBE_DELAY_MS);
            }
            this.currentIntervalMs = CONFIRM_INTERVAL_MS;
            this.nextProbeAtMs = nowMs + CONFIRM_INTERVAL_MS;
            return new Decision(Action.NONE, Health.DEGRADED, renderedFps, this.baselineFps,
                    dropRatio, CONFIRM_INTERVAL_MS);
        }

        this.degradedStreak = 0;
        if (mildSlowdown) {
            this.healthyStreak = 0;
            this.currentIntervalMs = WARNING_INTERVAL_MS;
            this.nextProbeAtMs = nowMs + WARNING_INTERVAL_MS;
            return new Decision(Action.NONE, Health.MILD_SLOWDOWN, renderedFps, this.baselineFps,
                    dropRatio, WARNING_INTERVAL_MS);
        }

        // Healthy playback: back off sampling frequency progressively up to 120s.
        this.healthyStreak++;
        this.currentIntervalMs = nextHealthyInterval(this.healthyStreak);
        this.nextProbeAtMs = nowMs + this.currentIntervalMs;
        return new Decision(Action.NONE, Health.HEALTHY, renderedFps, this.baselineFps,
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

    private void setAnchor(long nowMs, long posMs, long rendered, long dropped, float speed) {
        this.hasAnchor = true;
        this.anchorTimeMs = nowMs;
        this.anchorPositionMs = posMs;
        this.anchorRendered = rendered;
        this.anchorDropped = dropped;
        this.anchorSpeed = speed;
    }
}
