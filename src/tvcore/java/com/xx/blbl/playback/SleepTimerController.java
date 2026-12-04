package com.xx.blbl.playback;

/**
 * Pure state machine for the player's sleep timer.
 *
 * <p>Supports timed shutdowns (15 / 30 / 60 minutes) and "pause after current
 * episode". Uses caller-supplied monotonic milliseconds so timing behavior is
 * deterministic in unit tests.</p>
 */
public final class SleepTimerController {

    public enum Mode {
        OFF,
        MINUTES_15,
        MINUTES_30,
        MINUTES_60,
        AFTER_EPISODE
    }

    public enum TickResult {
        NONE,
        WARN_SOON,
        EXPIRED
    }

    public static final long WARN_BEFORE_EXPIRE_MS = 10_000L;

    private Mode mode = Mode.OFF;
    private long deadlineMs;
    private boolean warned;

    public void select(Mode nextMode, long nowMs) {
        Mode target = nextMode == null ? Mode.OFF : nextMode;
        this.mode = target;
        this.warned = false;
        switch (target) {
            case MINUTES_15:
                this.deadlineMs = nowMs + 15L * 60_000L;
                break;
            case MINUTES_30:
                this.deadlineMs = nowMs + 30L * 60_000L;
                break;
            case MINUTES_60:
                this.deadlineMs = nowMs + 60L * 60_000L;
                break;
            case AFTER_EPISODE:
            case OFF:
            default:
                this.deadlineMs = 0L;
                break;
        }
    }

    public void cancel() {
        mode = Mode.OFF;
        deadlineMs = 0L;
        warned = false;
    }

    public Mode getMode() {
        return mode;
    }

    public boolean isActive() {
        return mode != Mode.OFF;
    }

    public boolean isTimed() {
        return mode == Mode.MINUTES_15 || mode == Mode.MINUTES_30 || mode == Mode.MINUTES_60;
    }

    public long remainingMs(long nowMs) {
        if (!isTimed()) {
            return 0L;
        }
        return Math.max(0L, deadlineMs - nowMs);
    }

    public TickResult onTick(long nowMs) {
        if (!isTimed()) {
            return TickResult.NONE;
        }
        long remaining = deadlineMs - nowMs;
        if (remaining <= 0L) {
            cancel();
            return TickResult.EXPIRED;
        }
        if (!warned && remaining <= WARN_BEFORE_EXPIRE_MS) {
            warned = true;
            return TickResult.WARN_SOON;
        }
        return TickResult.NONE;
    }

    /**
     * Consumes the "pause after current episode" trigger at natural episode end.
     *
     * @return {@code true} if playback should pause instead of advancing
     */
    public boolean consumeEpisodeEnd() {
        if (mode != Mode.AFTER_EPISODE) {
            return false;
        }
        cancel();
        return true;
    }
}
