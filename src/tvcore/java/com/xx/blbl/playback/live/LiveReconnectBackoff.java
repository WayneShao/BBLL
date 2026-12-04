package com.xx.blbl.playback.live;

/**
 * Capped exponential backoff for unexpected live-socket disconnects.
 *
 * <p>The delay doubles from 2 s up to a 30 s ceiling and stops after
 * {@link #MAX_ATTEMPTS} consecutive failures; a successful auth reply calls
 * {@link #reset()} so the next disconnect starts again at 2 s.</p>
 */
public final class LiveReconnectBackoff {

    public static final long INITIAL_DELAY_MS = 2_000L;
    public static final long MAX_DELAY_MS = 30_000L;
    public static final int MAX_ATTEMPTS = 8;

    private int attempts;

    /** Whether another reconnect may be attempted. */
    public boolean canRetry() {
        return attempts < MAX_ATTEMPTS;
    }

    /**
     * Delay for the next attempt and records it.
     *
     * @return 2 s, 4 s, 8 s, 16 s, then 30 s capped, or {@code -1} when the
     *         attempt budget is exhausted
     */
    public long nextDelayMs() {
        if (!canRetry()) {
            return -1L;
        }
        attempts++;
        long delay = INITIAL_DELAY_MS;
        for (int i = 1; i < attempts; i++) {
            delay = Math.min(delay * 2L, MAX_DELAY_MS);
        }
        return delay;
    }

    /** Forgets every failure; the next delay is {@link #INITIAL_DELAY_MS}. */
    public void reset() {
        attempts = 0;
    }

    /** Number of delays handed out since the last reset. */
    public int getAttempts() {
        return attempts;
    }
}
