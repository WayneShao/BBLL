package com.xx.blbl.playback;

/**
 * Deterministic error-recovery policy for VOD playback.
 *
 * <p>Long-running Bilibili DASH streams (2+ hours) fail with HTTP 403/410 as soon as
 * the player opens a new range/reconnect request past the signed URL {@code deadline}.
 * Because Media3 transitions to {@code STATE_IDLE} on a fatal load error, the buffering-only
 * {@link StallWatchdog} never sees it. This policy decides whether a VOD playback error
 * should automatically recover by switching mirror or refreshing the play URL.</p>
 *
 * <p>Rate limiting uses a rolling 5-minute window ({@link #MAX_ATTEMPTS_PER_WINDOW} attempts)
 * with short backoff ({@code 0ms -> 1.5s -> 4s}): genuine outages stop retrying quickly and
 * surface the error, while 8-10 hour continuous sessions seamlessly refresh every 2 hours
 * without ever running out of lifetime budget.</p>
 */
public final class VodErrorRecoveryPolicy {

    /** Media3 {@code PlaybackException} IO error code constants (pure-JVM mirror). */
    public static final int ERROR_CODE_IO_UNSPECIFIED = 2000;
    public static final int ERROR_CODE_IO_NETWORK_CONNECTION_FAILED = 2001;
    public static final int ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT = 2002;
    public static final int ERROR_CODE_IO_BAD_HTTP_STATUS = 2004;
    public static final int ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE = 2008;

    public static final long WINDOW_MS = 5 * 60_000L;
    public static final int MAX_ATTEMPTS_PER_WINDOW = 3;
    /** Hard cap on consecutive recoveries before playhead progress is observed. */
    public static final int MAX_CONSECUTIVE_WITHOUT_PROGRESS = 3;
    /** Minimum continuous playhead advancement confirming a recovered stream is healthy. */
    public static final long PROGRESS_CONFIRM_MS = 1_000L;
    public static final long DEFAULT_DEADLINE_LEEWAY_SEC = 30L;

    private static final long[] BACKOFF_MS = { 0L, 1_500L, 4_000L };
    private static final int ATTEMPT_HISTORY = 8;

    public enum ErrorKind {
        /** Signed URL expired or rejected (401/403/410, or IO error past URL deadline). */
        HTTP_EXPIRED,
        /** Transient transport / timeout / 5xx error where mirror switch or URL refresh can help. */
        RECOVERABLE_NETWORK,
        /** Decoder, container parsing, DRM, or fatal client error that URL refresh will not fix. */
        NON_RECOVERABLE
    }

    public enum Action {
        NONE,
        SWITCH_MIRROR,
        REFRESH_PLAY_URL
    }

    public static final class Decision {
        public final Action action;
        public final ErrorKind errorKind;
        public final long delayMs;
        public final int attemptInWindow;

        public Decision(Action action, ErrorKind errorKind, long delayMs, int attemptInWindow) {
            this.action = action;
            this.errorKind = errorKind;
            this.delayMs = delayMs;
            this.attemptInWindow = attemptInWindow;
        }

        public boolean isActionable() {
            return this.action != Action.NONE;
        }
    }

    private static final Decision NONE =
            new Decision(Action.NONE, ErrorKind.NON_RECOVERABLE, 0L, 0);

    private boolean live;
    private int remainingCandidates;
    private boolean mirrorSwitchTriedInBurst;
    private boolean inFlight;
    private boolean manualReloadInFlight;
    private int consecutiveWithoutProgress;
    private boolean hasProgressAnchor;
    private long progressAnchorPosMs;

    private final long[] attemptTimesMs = new long[ATTEMPT_HISTORY];
    private int attemptCursor;
    private int attemptCount;

    /** Starts a fresh title session: resets attempt history, progress cap, and mirror state. */
    public void onNewTitleInstalled(long nowMs, boolean isLive, int candidateCount) {
        this.live = isLive;
        this.remainingCandidates = Math.max(0, candidateCount - 1);
        this.mirrorSwitchTriedInBurst = false;
        this.inFlight = false;
        this.manualReloadInFlight = false;
        this.consecutiveWithoutProgress = 0;
        this.hasProgressAnchor = false;
        this.progressAnchorPosMs = 0L;
        clearAttemptHistory();
    }

    /**
     * A recovery source (mirror switch or refreshed play URL) was installed.
     * Clears {@code inFlight} while preserving the rolling window history and
     * consecutive-without-progress counter until real playhead progress confirms recovery.
     */
    public void onSourceInstalled(long nowMs, int remainingCandidates) {
        this.remainingCandidates = Math.max(0, remainingCandidates);
        this.inFlight = false;
        this.manualReloadInFlight = false;
        this.hasProgressAnchor = false;
        this.progressAnchorPosMs = 0L;
    }

    /** Re-anchors progress tracking on seek so a jump never masquerades as playback progress. */
    public void onSeek() {
        this.hasProgressAnchor = false;
        this.progressAnchorPosMs = 0L;
    }

    /**
     * Observes active playback playhead movement ({@code player.isPlaying()}).
     * Once the playhead advances by at least {@link #PROGRESS_CONFIRM_MS} from its
     * post-install anchor, the consecutive-without-progress counter and mirror-switch
     * burst latch both reset.
     */
    public void onPlaybackProgressObserved(long contentPositionMs) {
        if (this.live || contentPositionMs < 0L) {
            return;
        }
        if (!this.hasProgressAnchor) {
            this.hasProgressAnchor = true;
            this.progressAnchorPosMs = contentPositionMs;
            return;
        }
        if (contentPositionMs < this.progressAnchorPosMs) {
            // Regression (e.g. unannounced seek): re-anchor without counting as progress.
            this.progressAnchorPosMs = contentPositionMs;
            return;
        }
        if (contentPositionMs - this.progressAnchorPosMs >= PROGRESS_CONFIRM_MS) {
            this.consecutiveWithoutProgress = 0;
            this.mirrorSwitchTriedInBurst = false;
            this.progressAnchorPosMs = contentPositionMs;
        }
    }

    public void onManualReloadStarted() {
        this.manualReloadInFlight = true;
        this.inFlight = false;
    }

    public void onManualReloadFinished() {
        this.manualReloadInFlight = false;
        this.inFlight = false;
    }

    /** Releases the in-flight lock when a recovery attempt fails or is cancelled. */
    public void onRecoveryFailed() {
        this.inFlight = false;
    }

    public boolean isInFlight() {
        return this.inFlight;
    }

    public int getRemainingCandidates() {
        return this.remainingCandidates;
    }

    public int getConsecutiveWithoutProgress() {
        return this.consecutiveWithoutProgress;
    }

    public Decision onError(long nowMs, ErrorKind kind) {
        if (this.live
                || this.inFlight
                || this.manualReloadInFlight
                || kind == null
                || kind == ErrorKind.NON_RECOVERABLE) {
            return NONE;
        }
        int recent = attemptsInWindow(nowMs);
        if (recent >= MAX_ATTEMPTS_PER_WINDOW
                || this.consecutiveWithoutProgress >= MAX_CONSECUTIVE_WITHOUT_PROGRESS) {
            return NONE;
        }
        Action action;
        if (kind == ErrorKind.HTTP_EXPIRED) {
            // All mirrors in a play-info response share the same signed deadline;
            // skip mirror rotation and fetch fresh signed URLs immediately.
            action = Action.REFRESH_PLAY_URL;
        } else if (this.remainingCandidates > 0 && !this.mirrorSwitchTriedInBurst) {
            action = Action.SWITCH_MIRROR;
            this.mirrorSwitchTriedInBurst = true;
        } else {
            action = Action.REFRESH_PLAY_URL;
        }
        int backoffIndex = Math.max(recent, this.consecutiveWithoutProgress);
        long delayMs = BACKOFF_MS[Math.min(backoffIndex, BACKOFF_MS.length - 1)];
        recordAttempt(nowMs);
        this.consecutiveWithoutProgress++;
        this.inFlight = true;
        return new Decision(action, kind, delayMs, recent + 1);
    }

    /** Classifies a Media3 error code + optional HTTP response code + URL expiry check. */
    public static ErrorKind classifyError(int media3ErrorCode, int httpStatusCode, boolean urlDeadlineExpired) {
        if (httpStatusCode == 401 || httpStatusCode == 403 || httpStatusCode == 410) {
            return ErrorKind.HTTP_EXPIRED;
        }
        if (media3ErrorCode == ERROR_CODE_IO_BAD_HTTP_STATUS) {
            if (httpStatusCode == 404 || httpStatusCode == 408 || httpStatusCode == 429 || httpStatusCode >= 500) {
                return urlDeadlineExpired ? ErrorKind.HTTP_EXPIRED : ErrorKind.RECOVERABLE_NETWORK;
            }
            return ErrorKind.NON_RECOVERABLE;
        }
        if (media3ErrorCode == ERROR_CODE_IO_UNSPECIFIED
                || media3ErrorCode == ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
                || media3ErrorCode == ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
                || media3ErrorCode == ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE) {
            return urlDeadlineExpired ? ErrorKind.HTTP_EXPIRED : ErrorKind.RECOVERABLE_NETWORK;
        }
        return ErrorKind.NON_RECOVERABLE;
    }

    /**
     * Parses a Bilibili CDN URL's {@code deadline=<epochSec>} query parameter and checks
     * whether it has expired (within {@code leewaySec}).
     */
    public static boolean isUrlDeadlineExpired(String url, long nowEpochSec, long leewaySec) {
        long deadline = extractUrlDeadlineSec(url);
        if (deadline <= 0L) {
            return false;
        }
        long safeLeeway = Math.max(0L, leewaySec);
        return nowEpochSec + safeLeeway >= deadline;
    }

    public static long extractUrlDeadlineSec(String url) {
        if (url == null || url.isEmpty()) {
            return -1L;
        }
        int q = url.indexOf('?');
        if (q < 0 || q + 1 >= url.length()) {
            return -1L;
        }
        int end = url.indexOf('#', q + 1);
        if (end < 0) {
            end = url.length();
        }
        int pos = q + 1;
        while (pos < end) {
            int amp = url.indexOf('&', pos);
            int pairEnd = (amp >= 0 && amp < end) ? amp : end;
            int eq = url.indexOf('=', pos);
            if (eq > pos && eq < pairEnd) {
                if (eq - pos == 8 && url.regionMatches(pos, "deadline", 0, 8)) {
                    String val = url.substring(eq + 1, pairEnd).trim();
                    if (!val.isEmpty()) {
                        try {
                            long parsed = Long.parseLong(val);
                            return parsed > 0L ? parsed : -1L;
                        } catch (NumberFormatException ignored) {
                            return -1L;
                        }
                    }
                }
            }
            pos = pairEnd + 1;
        }
        return -1L;
    }

    private void recordAttempt(long nowMs) {
        this.attemptTimesMs[this.attemptCursor] = nowMs;
        this.attemptCursor = (this.attemptCursor + 1) % ATTEMPT_HISTORY;
        if (this.attemptCount < ATTEMPT_HISTORY) {
            this.attemptCount++;
        }
    }

    private int attemptsInWindow(long nowMs) {
        int count = 0;
        for (int i = 0; i < this.attemptCount; i++) {
            long at = this.attemptTimesMs[i];
            if (at <= nowMs && nowMs - at <= WINDOW_MS) {
                count++;
            }
        }
        return count;
    }

    private void clearAttemptHistory() {
        for (int i = 0; i < this.attemptTimesMs.length; i++) {
            this.attemptTimesMs[i] = 0L;
        }
        this.attemptCursor = 0;
        this.attemptCount = 0;
    }
}
