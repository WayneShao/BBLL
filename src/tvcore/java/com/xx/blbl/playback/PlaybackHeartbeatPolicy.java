package com.xx.blbl.playback;

/**
 * Pure-JVM state machine for Bilibili Web-frequency playback progress reporting.
 *
 * <p>Matches Bilibili Web's 15-second monotonic wall-time cadence while actively playing:
 * <ul>
 *     <li>Emits {@link #PLAY_TYPE_START} once on the first active playing observation of a visit.</li>
 *     <li>Emits {@link #PLAY_TYPE_ONGOING} every {@link #HEARTBEAT_INTERVAL_MS} (15s) while playing,
 *         advancing the deadline from the emission instant without catch-up bursts.</li>
 *     <li>Emits {@link #PLAY_TYPE_PAUSE} on genuine user/sleep pause (never on buffering stalls or
 *         internal seamless rebuilds) and {@link #PLAY_TYPE_RESUME} when playback resumes afterward.</li>
 *     <li>Emits {@link #PLAY_TYPE_ONGOING} on confirmed user seeks (including paused seeks) and
 *         resets the 15-second periodic deadline.</li>
 *     <li>Emits {@link #PLAYED_TIME_COMPLETED} ({@code -1}) on genuine playback completion and
 *         latches completion so subsequent teardown hooks cannot overwrite {@code -1}, clearing
 *         only on explicit replay/seek back into the video.</li>
 *     <li>Preserves state across same-visit quality/CDN/decoder rebuilds and deduplicates
 *         redundant pause/teardown flushes.</li>
 * </ul>
 */
public final class PlaybackHeartbeatPolicy {

    /** Bilibili Web periodic heartbeat cadence (15 seconds of monotonic wall time). */
    public static final long HEARTBEAT_INTERVAL_MS = 15_000L;

    /** Minimum gap to deduplicate identical seek-burst observations at the same whole second. */
    static final long SEEK_DEDUPE_WINDOW_MS = 1_000L;

    /** Margin from EOF below which a playing tick or seek clears the completion latch (replay). */
    static final long REPLAY_CLEAR_MARGIN_MS = 2_000L;

    public static final int PLAY_TYPE_ONGOING = 0;
    public static final int PLAY_TYPE_START = 1;
    public static final int PLAY_TYPE_PAUSE = 2;
    public static final int PLAY_TYPE_RESUME = 3;

    public static final long PLAYED_TIME_COMPLETED = -1L;

    public static final class Emission {
        public final long playedTimeSec;
        public final int playType;
        public final long startTsSec;

        public Emission(long playedTimeSec, int playType, long startTsSec) {
            this.playedTimeSec = playedTimeSec;
            this.playType = playType;
            this.startTsSec = startTsSec;
        }
    }

    private boolean active;
    private String visitKey;
    private long startTsSec;
    private boolean started;
    private boolean paused;
    private boolean completed;
    private long lastSentElapsedMs = -1L;
    private long lastSentPlayedTimeSec = Long.MIN_VALUE;
    private int lastSentPlayType = -1;

    /**
     * Begins or retains a logical playback visit. Calling with the same non-empty
     * {@code visitKey} preserves cadence and state across same-part quality/CDN/decoder reloads.
     */
    public void onVisitStarted(String visitKey, long nowEpochSec) {
        if (visitKey == null || visitKey.isEmpty()) {
            clear();
            return;
        }
        if (this.active && visitKey.equals(this.visitKey)) {
            return;
        }
        this.active = true;
        this.visitKey = visitKey;
        this.startTsSec = Math.max(0L, nowEpochSec);
        this.started = false;
        this.paused = false;
        this.completed = false;
        this.lastSentElapsedMs = -1L;
        this.lastSentPlayedTimeSec = Long.MIN_VALUE;
        this.lastSentPlayType = -1;
    }

    public void clear() {
        this.active = false;
        this.visitKey = null;
        this.startTsSec = 0L;
        this.started = false;
        this.paused = false;
        this.completed = false;
        this.lastSentElapsedMs = -1L;
        this.lastSentPlayedTimeSec = Long.MIN_VALUE;
        this.lastSentPlayType = -1;
    }

    public boolean isActive() {
        return this.active;
    }

    public boolean hasStarted() {
        return this.started;
    }

    public boolean isCompleted() {
        return this.completed;
    }

    public String getVisitKey() {
        return this.visitKey;
    }

    public long getStartTsSec() {
        return this.startTsSec;
    }

    /**
     * Observes active playback ({@code player.isPlaying() == true}).
     * Emits START once, RESUME after a genuine pause, or ONGOING every 15s of wall time.
     */
    public Emission onPlayingTick(long positionMs, long durationMs, long nowElapsedMs) {
        if (!this.active) {
            return null;
        }
        if (this.completed) {
            if (isReplayPosition(positionMs, durationMs)) {
                this.completed = false;
                this.paused = false;
                this.started = false;
            } else {
                return null;
            }
        }
        long sec = toWholeSeconds(positionMs, durationMs);
        if (!this.started) {
            this.started = true;
            this.paused = false;
            return record(sec, PLAY_TYPE_START, nowElapsedMs);
        }
        if (this.paused) {
            this.paused = false;
            return record(sec, PLAY_TYPE_RESUME, nowElapsedMs);
        }
        if (this.lastSentElapsedMs < 0L || nowElapsedMs - this.lastSentElapsedMs >= HEARTBEAT_INTERVAL_MS) {
            if (this.lastSentPlayType == PLAY_TYPE_ONGOING && this.lastSentPlayedTimeSec == sec) {
                // Playhead hasn't moved to a new whole second; advance deadline without spamming.
                this.lastSentElapsedMs = nowElapsedMs;
                return null;
            }
            return record(sec, PLAY_TYPE_ONGOING, nowElapsedMs);
        }
        return null;
    }

    /**
     * Records a genuine user/sleep pause ({@code !playWhenReady}, never buffering).
     */
    public Emission onGenuinePause(long positionMs, long durationMs, long nowElapsedMs) {
        if (!this.active || !this.started || this.completed) {
            return null;
        }
        this.paused = true;
        long sec = toWholeSeconds(positionMs, durationMs);
        if (this.lastSentPlayType == PLAY_TYPE_PAUSE && this.lastSentPlayedTimeSec == sec) {
            return null;
        }
        return record(sec, PLAY_TYPE_PAUSE, nowElapsedMs);
    }

    /**
     * Records a confirmed user seek (including seeks while paused) and resets the 15s deadline.
     */
    public Emission onUserSeek(long positionMs, long durationMs, long nowElapsedMs) {
        if (!this.active) {
            return null;
        }
        if (this.completed) {
            if (isReplayPosition(positionMs, durationMs)) {
                this.completed = false;
            } else {
                return null;
            }
        }
        long sec = toWholeSeconds(positionMs, durationMs);
        if (this.lastSentPlayedTimeSec == sec
                && this.lastSentPlayType == PLAY_TYPE_ONGOING
                && this.lastSentElapsedMs >= 0L
                && (nowElapsedMs - this.lastSentElapsedMs) < SEEK_DEDUPE_WINDOW_MS) {
            return null;
        }
        if (!this.started) {
            this.started = true;
        }
        return record(sec, PLAY_TYPE_ONGOING, nowElapsedMs);
    }

    /**
     * Records genuine playback completion ({@code Player.STATE_ENDED}), sending {@code played_time = -1}
     * once and latching so subsequent exit/teardown hooks cannot overwrite it.
     */
    public Emission onCompleted(long nowElapsedMs) {
        if (!this.active || this.completed) {
            return null;
        }
        this.completed = true;
        this.started = true;
        this.paused = false;
        return record(PLAYED_TIME_COMPLETED, PLAY_TYPE_PAUSE, nowElapsedMs);
    }

    /**
     * Terminal flush on Back, part/episode switch, {@code onPause}/{@code onStop}, or {@code onDestroyView}.
     * Deduplicated across chained lifecycle callbacks and never overwrites completion ({@code -1}).
     */
    public Emission onFlushBeforeExitOrSwitch(long positionMs, long durationMs, long nowElapsedMs) {
        if (!this.active || !this.started || this.completed) {
            return null;
        }
        this.paused = true;
        long sec = toWholeSeconds(positionMs, durationMs);
        if (this.lastSentPlayType == PLAY_TYPE_PAUSE && this.lastSentPlayedTimeSec == sec) {
            return null;
        }
        return record(sec, PLAY_TYPE_PAUSE, nowElapsedMs);
    }

    public static long toWholeSeconds(long positionMs, long durationMs) {
        long clamped = Math.max(0L, positionMs);
        if (durationMs > 0L && clamped > durationMs) {
            clamped = durationMs;
        }
        return clamped / 1000L;
    }

    private static boolean isReplayPosition(long positionMs, long durationMs) {
        if (positionMs < 0L) {
            return false;
        }
        if (durationMs <= 0L) {
            return true;
        }
        if (durationMs <= REPLAY_CLEAR_MARGIN_MS) {
            return positionMs < durationMs / 2L;
        }
        return positionMs < durationMs - REPLAY_CLEAR_MARGIN_MS;
    }

    private Emission record(long playedTimeSec, int playType, long nowElapsedMs) {
        this.lastSentElapsedMs = nowElapsedMs;
        this.lastSentPlayedTimeSec = playedTimeSec;
        this.lastSentPlayType = playType;
        return new Emission(playedTimeSec, playType, this.startTsSec);
    }
}
