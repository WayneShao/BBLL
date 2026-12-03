package com.xx.blbl.danmaku;

/**
 * Remembers the limited-density budget that was last published to the engine.
 *
 * <p>The library caches every entity's filter verdict per filter generation, so
 * the player must bump the generation when the budget actually changes and must
 * not bump it for unrelated work.  Feeding the freshly computed values here
 * makes that decision explicit: layout passes, unchanged settings and the
 * unlimited level all report "no change", while a new visible height, screen
 * area, text size or rolling time reports a change and forces re-evaluation.</p>
 *
 * <p>Only the UI thread touches this object.</p>
 */
public final class DanmakuDensityBudget {

    /** Value used for levels that do not cap the danmaku count. */
    public static final int NO_LIMIT = 0;

    private int max = -1;
    private long windowMs = -1L;
    private boolean valid;

    /**
     * Records the budget the engine should enforce.
     *
     * @return {@code true} when the values differ from the last recorded ones
     *         (or nothing was recorded yet), meaning the engine has to
     *         re-evaluate the already cached verdicts
     */
    public boolean update(int max, long windowMs) {
        if (valid && max == this.max && windowMs == this.windowMs) {
            return false;
        }
        this.max = max;
        this.windowMs = windowMs;
        this.valid = true;
        return true;
    }

    /** The current cap, or {@link #NO_LIMIT} when density is unlimited. */
    public int getMax() {
        return max;
    }

    /** The rolling window that was recorded with {@link #getMax()}. */
    public long getWindowMs() {
        return windowMs;
    }
}
