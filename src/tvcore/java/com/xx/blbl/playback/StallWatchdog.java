package com.xx.blbl.playback;

/**
 * Deterministic stall / frequent-rebuffer watchdog for VOD playback.
 *
 * <p>The player feeds it the Media3 playback state and the watchdog answers
 * whether the title is genuinely stuck and which bounded recovery step — if
 * any — is still allowed. It never touches the player itself and never reads a
 * clock, so the whole policy is unit-testable with synthetic timestamps.</p>
 *
 * <p>Budgets are per title and per {@link #onNewTitleInstalled} session: at most
 * one mirror switch followed by at most one play-URL refresh. Automatic
 * rebuilds keep the budgets consumed so that a recovered title cannot loop
 * through the same two attempts forever; only a new title resets them.</p>
 *
 * <p>Live playback is excluded by design: a live edge rebuffer is handled by
 * the live reconnect policy, not by this watchdog.</p>
 */
public final class StallWatchdog {

    public enum Action {
        NONE,
        SWITCH_MIRROR,
        REFRESH_PLAY_URL
    }

    public enum TriggerReason {
        NONE,
        STALL_TIMEOUT,
        FREQUENT_REBUFFER
    }

    public static final class Decision {
        public final Action action;
        public final TriggerReason reason;
        public final long decidedAtMs;

        public Decision(Action action, TriggerReason reason, long decidedAtMs) {
            this.action = action;
            this.reason = reason;
            this.decidedAtMs = decidedAtMs;
        }

        public boolean isActionable() {
            return this.action != Action.NONE;
        }
    }

    public static final long STALL_TIMEOUT_MS = 15_000L;
    public static final long REBUFFER_WINDOW_MS = 45_000L;
    public static final int REBUFFER_THRESHOLD = 3;
    public static final long PROGRESS_EPSILON_MS = 250L;
    public static final int MAX_MIRROR_SWITCHES = 1;
    public static final int MAX_URL_REFRESHES = 1;
    /** Continuous healthy playhead-advancing playback duration before budgets replenish. */
    public static final long HEALTHY_BUDGET_RESET_MS = 10 * 60_000L;
    /** Max gap between playhead advances before healthy streak resets (prevents frozen replenishment). */
    public static final long HEALTHY_PLAYHEAD_GAP_MS = 5_000L;

    private static final int REBUFFER_HISTORY = 8;

    private static final Decision NONE =
            new Decision(Action.NONE, TriggerReason.NONE, 0L);

    private boolean live;
    private int remainingCandidates;
    private int mirrorSwitchesUsed;
    private int urlRefreshesUsed;

    private boolean hasConfirmedPlayback;
    private boolean buffering;
    private boolean playWhenReady;
    private boolean suppressed;
    private boolean inFlight;
    /**
     * A user reload owns the player until it finishes; the watchdog must not
     * stack an automatic recovery attempt on top of it, no matter how long the
     * reload takes.
     */
    private boolean manualReloadInFlight;

    private long lastProgressMs;
    /** A manual reload has no timestamp, so its clock starts at the next observation. */
    private boolean clockResetPending;
    private boolean hasPositionBaseline;
    private long lastPositionMs;
    private long lastBufferedPositionMs;
    private boolean hasHealthySince;
    private long healthySinceMs;
    private boolean hasHealthyPlayheadBaseline;
    private long lastHealthyPlayheadPosMs;
    private long lastHealthyPlayheadAdvanceAtMs;

    private final long[] rebufferTimesMs = new long[REBUFFER_HISTORY];
    private int rebufferCursor;
    private int rebufferCount;

    /**
     * Starts a fresh title session: budgets, history and timers all reset.
     *
     * @param candidateCount total playable mirrors for the title, including the
     *                       one being installed (so at least one untried mirror
     *                       exists when this is greater than 1)
     */
    public void onNewTitleInstalled(long nowMs, boolean isLive, int candidateCount) {
        this.live = isLive;
        this.remainingCandidates = Math.max(0, candidateCount - 1);
        this.mirrorSwitchesUsed = 0;
        this.urlRefreshesUsed = 0;
        this.hasConfirmedPlayback = false;
        this.buffering = false;
        this.playWhenReady = false;
        this.suppressed = false;
        this.inFlight = false;
        this.manualReloadInFlight = false;
        this.lastProgressMs = nowMs;
        this.clockResetPending = false;
        this.hasPositionBaseline = false;
        this.lastPositionMs = 0L;
        this.lastBufferedPositionMs = 0L;
        clearHealthyStreak();
        clearRebufferWindow();
    }

    /**
     * A recovery rebuild (mirror switch or play-URL refresh) has been installed.
     * Used attempt budgets survive, the in-flight attempt is finished and the
     * rebuffer history starts over so the previous failure is not counted twice.
     */
    public void onAutoRebuildInstalled(long nowMs, int remainingCandidates) {
        this.remainingCandidates = Math.max(0, remainingCandidates);
        this.buffering = false;
        this.inFlight = false;
        this.manualReloadInFlight = false;
        this.lastProgressMs = nowMs;
        this.clockResetPending = false;
        this.hasPositionBaseline = false;
        this.lastPositionMs = 0L;
        this.lastBufferedPositionMs = 0L;
        clearHealthyStreak();
        clearRebufferWindow();
    }

    /**
     * A user-initiated reload wins over any queued watchdog attempt, and keeps
     * winning until {@link #onManualReloadFinished(long)} or a new install
     * arrives: the stall clock and rebuffer count start from zero afterwards.
     */
    public void onManualReloadStarted() {
        this.manualReloadInFlight = true;
        this.inFlight = false;
        this.buffering = false;
        this.lastProgressMs = 0L;
        this.clockResetPending = true;
        this.hasPositionBaseline = false;
        this.lastPositionMs = 0L;
        this.lastBufferedPositionMs = 0L;
        clearHealthyStreak();
        clearRebufferWindow();
    }

    /** The user reload completed; the next observation starts a fresh clock. */
    public void onManualReloadFinished(long nowMs) {
        this.manualReloadInFlight = false;
        this.inFlight = false;
        this.buffering = false;
        this.lastProgressMs = nowMs;
        this.clockResetPending = false;
        this.hasPositionBaseline = false;
        this.lastPositionMs = 0L;
        this.lastBufferedPositionMs = 0L;
        clearHealthyStreak();
        clearRebufferWindow();
    }

    /** Scrubbing must never look like a stall or an extra rebuffer. */
    public void onSeek(long nowMs) {
        this.lastProgressMs = nowMs;
        this.clockResetPending = false;
        this.hasPositionBaseline = false;
        this.lastPositionMs = 0L;
        this.lastBufferedPositionMs = 0L;
        clearHealthyStreak();
        clearRebufferWindow();
    }

    public void onPlaybackState(
            boolean isBuffering,
            boolean playWhenReady,
            boolean suppressed,
            long positionMs,
            long bufferedPositionMs,
            long nowMs) {
        boolean wasBuffering = this.buffering;
        this.playWhenReady = playWhenReady;
        this.suppressed = suppressed;
        this.buffering = isBuffering;
        if (this.clockResetPending) {
            this.lastProgressMs = nowMs;
            this.clockResetPending = false;
        }

        if (this.live || suppressed) {
            // Not our problem (live edge) or not measurable right now.
            this.lastProgressMs = nowMs;
            this.hasPositionBaseline = false;
            this.lastPositionMs = 0L;
            this.lastBufferedPositionMs = 0L;
            clearHealthyStreak();
            return;
        }
        if (!playWhenReady) {
            // Paused: the clock restarts on resume instead of counting the pause.
            this.lastProgressMs = nowMs;
            clearHealthyStreak();
            updateBaselines(positionMs, bufferedPositionMs);
            return;
        }
        if (!isBuffering) {
            boolean advanced = updateBaselines(positionMs, bufferedPositionMs);
            if (advanced && positionMs >= 0) {
                this.hasConfirmedPlayback = true;
            }
            if (this.hasConfirmedPlayback
                    && (this.mirrorSwitchesUsed > 0 || this.urlRefreshesUsed > 0)) {
                observeHealthyPlayheadProgress(positionMs, nowMs);
            } else {
                clearHealthyStreak();
            }
            this.lastProgressMs = nowMs;
            return;
        }

        // Buffering while playing, VOD, not suppressed.
        clearHealthyStreak();
        boolean advanced = updateBaselines(positionMs, bufferedPositionMs);
        if (!wasBuffering) {
            if (this.hasConfirmedPlayback) {
                recordRebuffer(nowMs);
                if (advanced) {
                    this.lastProgressMs = nowMs;
                }
            } else {
                // Initial start-up buffering is not a rebuffer, but it does get
                // the normal 15s stall budget.
                this.lastProgressMs = nowMs;
            }
        } else if (advanced) {
            this.lastProgressMs = nowMs;
        }
    }

    public Decision evaluate(long nowMs) {
        if (this.live
                || this.suppressed
                || !this.buffering
                || !this.playWhenReady
                || this.inFlight
                || this.manualReloadInFlight) {
            return NONE;
        }
        TriggerReason reason = TriggerReason.NONE;
        if (nowMs - this.lastProgressMs >= STALL_TIMEOUT_MS) {
            reason = TriggerReason.STALL_TIMEOUT;
        } else if (rebuffersInWindow(nowMs) >= REBUFFER_THRESHOLD) {
            reason = TriggerReason.FREQUENT_REBUFFER;
        }
        if (reason == TriggerReason.NONE) {
            return NONE;
        }
        Action action;
        if (this.mirrorSwitchesUsed < MAX_MIRROR_SWITCHES && this.remainingCandidates > 0) {
            action = Action.SWITCH_MIRROR;
            this.mirrorSwitchesUsed++;
        } else if (this.urlRefreshesUsed < MAX_URL_REFRESHES) {
            action = Action.REFRESH_PLAY_URL;
            this.urlRefreshesUsed++;
        } else {
            return NONE;
        }
        this.inFlight = true;
        return new Decision(action, reason, nowMs);
    }

    /** The installed attempt did not bring playback back; allow the next one. */
    public void markAttemptFailed() {
        this.inFlight = false;
    }

    public boolean isInFlight() {
        return this.inFlight;
    }

    public int getMirrorSwitchesUsed() {
        return this.mirrorSwitchesUsed;
    }

    public int getUrlRefreshesUsed() {
        return this.urlRefreshesUsed;
    }

    public int getRemainingCandidates() {
        return this.remainingCandidates;
    }

    public boolean isLive() {
        return this.live;
    }

    /**
     * Records a position/buffered-position advance and reports whether it was
     * larger than {@link #PROGRESS_EPSILON_MS} since the baseline.
     *
     * <p>The baseline only moves when real progress exceeded the epsilon, so
     * many tiny 100 ms buffer increments accumulate instead of each one quietly
     * re-anchoring the baseline and hiding the progress. An expected regression
     * (e.g. an unannounced seek) re-anchors without counting as progress.</p>
     */
    private boolean updateBaselines(long positionMs, long bufferedPositionMs) {
        if (!this.hasPositionBaseline) {
            this.hasPositionBaseline = true;
            this.lastPositionMs = positionMs;
            this.lastBufferedPositionMs = bufferedPositionMs;
            return false;
        }
        boolean positionValid = positionMs >= 0L;
        boolean bufferedValid = bufferedPositionMs >= 0L;
        boolean positionRegressed = positionValid && positionMs < this.lastPositionMs;
        boolean bufferedRegressed = bufferedValid
                && bufferedPositionMs < this.lastBufferedPositionMs;
        if (positionRegressed || bufferedRegressed) {
            // Re-anchor to the new sample and do not count the jump as progress.
            if (positionValid) {
                this.lastPositionMs = positionMs;
            }
            if (bufferedValid) {
                this.lastBufferedPositionMs = bufferedPositionMs;
            }
            return false;
        }
        boolean positionAdvanced = positionValid
                && positionMs - this.lastPositionMs > PROGRESS_EPSILON_MS;
        boolean bufferedAdvanced = bufferedValid
                && bufferedPositionMs - this.lastBufferedPositionMs > PROGRESS_EPSILON_MS;
        boolean advanced = positionAdvanced || bufferedAdvanced;
        if (advanced) {
            if (positionValid) {
                this.lastPositionMs = positionMs;
            }
            if (bufferedValid) {
                this.lastBufferedPositionMs = bufferedPositionMs;
            }
        }
        return advanced;
    }

    private void recordRebuffer(long nowMs) {
        this.rebufferTimesMs[this.rebufferCursor] = nowMs;
        this.rebufferCursor = (this.rebufferCursor + 1) % REBUFFER_HISTORY;
        if (this.rebufferCount < REBUFFER_HISTORY) {
            this.rebufferCount++;
        }
    }

    private int rebuffersInWindow(long nowMs) {
        long fromMs = nowMs - REBUFFER_WINDOW_MS;
        int count = 0;
        for (int i = 0; i < this.rebufferCount; i++) {
            long at = this.rebufferTimesMs[i];
            if (at >= fromMs && at <= nowMs) {
                count++;
            }
        }
        return count;
    }

    private void observeHealthyPlayheadProgress(long positionMs, long nowMs) {
        if (positionMs < 0L) {
            clearHealthyStreak();
            return;
        }
        if (!this.hasHealthyPlayheadBaseline) {
            this.hasHealthyPlayheadBaseline = true;
            this.lastHealthyPlayheadPosMs = positionMs;
            this.lastHealthyPlayheadAdvanceAtMs = nowMs;
            this.hasHealthySince = false;
            return;
        }
        if (positionMs < this.lastHealthyPlayheadPosMs) {
            this.lastHealthyPlayheadPosMs = positionMs;
            this.lastHealthyPlayheadAdvanceAtMs = nowMs;
            this.hasHealthySince = false;
            return;
        }
        if (positionMs - this.lastHealthyPlayheadPosMs > PROGRESS_EPSILON_MS) {
            long gap = nowMs - this.lastHealthyPlayheadAdvanceAtMs;
            this.lastHealthyPlayheadPosMs = positionMs;
            if (!this.hasHealthySince || gap > HEALTHY_PLAYHEAD_GAP_MS) {
                this.hasHealthySince = true;
                this.healthySinceMs = nowMs;
            } else if (nowMs - this.healthySinceMs >= HEALTHY_BUDGET_RESET_MS) {
                this.mirrorSwitchesUsed = 0;
                this.urlRefreshesUsed = 0;
                clearHealthyStreak();
                return;
            }
            this.lastHealthyPlayheadAdvanceAtMs = nowMs;
        } else if (this.hasHealthySince
                && nowMs - this.lastHealthyPlayheadAdvanceAtMs > HEALTHY_PLAYHEAD_GAP_MS) {
            this.hasHealthySince = false;
        }
    }

    private void clearHealthyStreak() {
        this.hasHealthySince = false;
        this.healthySinceMs = 0L;
        this.hasHealthyPlayheadBaseline = false;
        this.lastHealthyPlayheadPosMs = 0L;
        this.lastHealthyPlayheadAdvanceAtMs = 0L;
    }

    private void clearRebufferWindow() {
        for (int i = 0; i < this.rebufferTimesMs.length; i++) {
            this.rebufferTimesMs[i] = 0L;
        }
        this.rebufferCursor = 0;
        this.rebufferCount = 0;
    }
}
