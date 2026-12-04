package com.xx.blbl.playback;

import com.xx.blbl.playback.media3.PlaybackRuntimeConfig;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class StallAndBufferPresetTest {

    private static final long SECOND = 1_000L;

    // ---------------------------------------------------------------- presets

    @Test
    public void bufferPresetCodesAndThresholds() {
        assertEquals(0, BufferPreset.FAST.getCode());
        assertEquals(500, BufferPreset.FAST.getBufferForPlaybackMs());
        assertEquals(1_500, BufferPreset.FAST.getBufferForPlaybackAfterRebufferMs());

        assertEquals(1, BufferPreset.BALANCED.getCode());
        assertEquals(1_000, BufferPreset.BALANCED.getBufferForPlaybackMs());
        assertEquals(2_000, BufferPreset.BALANCED.getBufferForPlaybackAfterRebufferMs());

        assertEquals(2, BufferPreset.STABLE.getCode());
        assertEquals(2_500, BufferPreset.STABLE.getBufferForPlaybackMs());
        assertEquals(5_000, BufferPreset.STABLE.getBufferForPlaybackAfterRebufferMs());

        assertEquals(50_000, BufferPreset.BUFFER_MIN_MS);
        assertEquals(50_000, BufferPreset.BUFFER_MAX_MS);
    }

    @Test
    public void bufferPresetFallsBackToBalanced() {
        assertEquals(BufferPreset.FAST, BufferPreset.fromCode(0));
        assertEquals(BufferPreset.BALANCED, BufferPreset.fromCode(1));
        assertEquals(BufferPreset.STABLE, BufferPreset.fromCode(2));
        assertEquals(BufferPreset.BALANCED, BufferPreset.fromCode(-7));
        assertEquals(BufferPreset.BALANCED, BufferPreset.fromCode(99));
        assertEquals(BufferPreset.BALANCED, BufferPreset.fromCode(Integer.MAX_VALUE));
    }

    @Test
    public void runtimeConfigClampsPresetAndKeepsDefaultsRestored() {
        try {
            PlaybackRuntimeConfig.setBufferPresetMs(1_000, 2_000);
            assertEquals(1_000, PlaybackRuntimeConfig.getBufferForPlaybackMs());
            assertEquals(2_000,
                    PlaybackRuntimeConfig.getBufferForPlaybackAfterRebufferMs());

            PlaybackRuntimeConfig.setBufferPresetMs(0, 0);
            assertEquals(250, PlaybackRuntimeConfig.getBufferForPlaybackMs());
            assertEquals(500, PlaybackRuntimeConfig.getBufferForPlaybackAfterRebufferMs());

            // Rebuffer threshold may never be stricter than the start-up one.
            PlaybackRuntimeConfig.setBufferPresetMs(9_000, 100);
            assertEquals(5_000, PlaybackRuntimeConfig.getBufferForPlaybackMs());
            assertEquals(5_000,
                    PlaybackRuntimeConfig.getBufferForPlaybackAfterRebufferMs());
        } finally {
            PlaybackRuntimeConfig.setBufferPresetMs(1_000, 2_000);
        }
    }

    // -------------------------------------------------------------- stopwatch

    @Test
    public void stallTriggersAfterFifteenSecondsWithoutProgress() {
        StallWatchdog watchdog = playableTitle(2);
        confirmPlayback(watchdog, 1 * SECOND);

        // Rebuffer begins at 2s; last real progress was at 1s.
        watchdog.onPlaybackState(true, true, false, 1_000L, 4_000L, 2 * SECOND);
        assertFalse(watchdog.evaluate(16 * SECOND - 1).isActionable());

        StallWatchdog.Decision decision = watchdog.evaluate(16 * SECOND);
        assertEquals(StallWatchdog.Action.SWITCH_MIRROR, decision.action);
        assertEquals(StallWatchdog.TriggerReason.STALL_TIMEOUT, decision.reason);
        assertTrue(watchdog.isInFlight());
    }

    @Test
    public void bufferedPositionAdvancePreventsFalseStall() {
        StallWatchdog watchdog = playableTitle(2);
        confirmPlayback(watchdog, 1 * SECOND);

        watchdog.onPlaybackState(true, true, false, 1_000L, 4_000L, 2 * SECOND);
        // Buffered position keeps growing while the playhead is stuck.
        watchdog.onPlaybackState(true, true, false, 1_000L, 8_000L, 6 * SECOND);
        watchdog.onPlaybackState(true, true, false, 1_000L, 12_000L, 20 * SECOND);

        assertFalse(watchdog.evaluate(35 * SECOND - 1).isActionable());
        assertEquals(StallWatchdog.TriggerReason.STALL_TIMEOUT,
                watchdog.evaluate(35 * SECOND).reason);
    }

    @Test
    public void threeRebuffersInsideFortyFiveSecondsTriggerRecovery() {
        StallWatchdog watchdog = playableTitle(2);
        confirmPlayback(watchdog, 1 * SECOND);

        rebuffer(watchdog, 2 * SECOND, 3 * SECOND, 2_000L);
        rebuffer(watchdog, 4 * SECOND, 5 * SECOND, 3_000L);
        watchdog.onPlaybackState(true, true, false, 3_000L, 8_000L, 6 * SECOND);

        StallWatchdog.Decision decision = watchdog.evaluate(7 * SECOND);
        assertEquals(StallWatchdog.Action.SWITCH_MIRROR, decision.action);
        assertEquals(StallWatchdog.TriggerReason.FREQUENT_REBUFFER, decision.reason);
    }

    @Test
    public void seekClearsRebufferWindowAndRestartsStallClock() {
        StallWatchdog watchdog = playableTitle(2);
        confirmPlayback(watchdog, 1 * SECOND);
        rebuffer(watchdog, 2 * SECOND, 3 * SECOND, 2_000L);
        rebuffer(watchdog, 4 * SECOND, 5 * SECOND, 3_000L);

        watchdog.onSeek(6 * SECOND);
        assertFalse(watchdog.evaluate(7 * SECOND).isActionable());

        // One rebuffer after the seek is still below the threshold.
        watchdog.onPlaybackState(true, true, false, 3_000L, 8_000L, 8 * SECOND);
        assertFalse(watchdog.evaluate(9 * SECOND).isActionable());
        assertEquals(StallWatchdog.TriggerReason.STALL_TIMEOUT,
                watchdog.evaluate(6 * SECOND + StallWatchdog.STALL_TIMEOUT_MS).reason);
    }

    @Test
    public void livePlaybackIsNeverHandledHere() {
        StallWatchdog watchdog = new StallWatchdog();
        watchdog.onNewTitleInstalled(0L, true, 3);
        watchdog.onPlaybackState(true, true, false, 0L, 0L, 0L);

        assertFalse(watchdog.evaluate(60 * SECOND).isActionable());
        watchdog.onPlaybackState(true, true, false, 0L, 0L, 61 * SECOND);
        assertFalse(watchdog.evaluate(120 * SECOND).isActionable());
        assertEquals(0, watchdog.getMirrorSwitchesUsed());
    }

    @Test
    public void pausedAndSuppressedPlaybackAreExcluded() {
        StallWatchdog watchdog = playableTitle(2);
        confirmPlayback(watchdog, 1 * SECOND);

        // Buffering while paused must not start the stall clock.
        watchdog.onPlaybackState(true, false, false, 1_000L, 4_000L, 2 * SECOND);
        assertFalse(watchdog.evaluate(60 * SECOND).isActionable());

        // Suppressed (e.g. a modal UI owns the player) is equally excluded.
        watchdog.onPlaybackState(true, true, true, 1_000L, 4_000L, 61 * SECOND);
        assertFalse(watchdog.evaluate(62 * SECOND).isActionable());

        // Resuming keeps the buffering episode out of the rebuffer history.
        watchdog.onPlaybackState(true, true, false, 1_000L, 4_000L, 63 * SECOND);
        assertFalse(watchdog.evaluate(63 * SECOND).isActionable());
        assertEquals(StallWatchdog.TriggerReason.STALL_TIMEOUT,
                watchdog.evaluate(63 * SECOND + StallWatchdog.STALL_TIMEOUT_MS).reason);
    }

    @Test
    public void budgetIsOneMirrorSwitchThenOneUrlRefreshThenNothing() {
        StallWatchdog watchdog = playableTitle(2);
        confirmPlayback(watchdog, 1 * SECOND);

        // 1) stall -> mirror switch
        watchdog.onPlaybackState(true, true, false, 1_000L, 4_000L, 2 * SECOND);
        StallWatchdog.Decision first = watchdog.evaluate(16 * SECOND);
        assertEquals(StallWatchdog.Action.SWITCH_MIRROR, first.action);
        // In-flight attempt suppresses a second decision.
        assertFalse(watchdog.evaluate(17 * SECOND).isActionable());

        watchdog.markAttemptFailed();
        watchdog.onAutoRebuildInstalled(18 * SECOND, 0);
        assertEquals(1, watchdog.getMirrorSwitchesUsed());
        assertEquals(0, watchdog.getUrlRefreshesUsed());

        // 2) still stuck -> URL refresh
        watchdog.onPlaybackState(true, true, false, 0L, 0L, 19 * SECOND);
        StallWatchdog.Decision second = watchdog.evaluate(34 * SECOND);
        assertEquals(StallWatchdog.Action.REFRESH_PLAY_URL, second.action);
        assertEquals(StallWatchdog.TriggerReason.STALL_TIMEOUT, second.reason);

        watchdog.markAttemptFailed();
        watchdog.onAutoRebuildInstalled(35 * SECOND, 0);
        assertEquals(1, watchdog.getUrlRefreshesUsed());

        // 3) exhausted -> no action, and no new in-flight attempt.
        watchdog.onPlaybackState(true, true, false, 0L, 0L, 36 * SECOND);
        assertFalse(watchdog.evaluate(52 * SECOND).isActionable());
        assertFalse(watchdog.isInFlight());
        assertEquals(1, watchdog.getMirrorSwitchesUsed());
        assertEquals(1, watchdog.getUrlRefreshesUsed());
    }

    @Test
    public void autoRebuildKeepsConsumedBudget() {
        StallWatchdog watchdog = playableTitle(3);
        confirmPlayback(watchdog, 1 * SECOND);
        rebuffer(watchdog, 2 * SECOND, 3 * SECOND, 2_000L);
        rebuffer(watchdog, 4 * SECOND, 5 * SECOND, 3_000L);
        watchdog.onPlaybackState(true, true, false, 3_000L, 8_000L, 6 * SECOND);

        StallWatchdog.Decision switched = watchdog.evaluate(7 * SECOND);
        assertEquals(StallWatchdog.Action.SWITCH_MIRROR, switched.action);
        watchdog.markAttemptFailed();

        // A second untried mirror existed before the rebuild, one remains after it.
        watchdog.onAutoRebuildInstalled(8 * SECOND, 1);
        assertEquals(1, watchdog.getMirrorSwitchesUsed());
        assertEquals(1, watchdog.getRemainingCandidates());

        // Budget survives: the next automatic recovery is the URL refresh.
        watchdog.onPlaybackState(true, true, false, 0L, 0L, 9 * SECOND);
        assertEquals(StallWatchdog.Action.REFRESH_PLAY_URL,
                watchdog.evaluate(9 * SECOND + StallWatchdog.STALL_TIMEOUT_MS).action);
    }

    @Test
    public void manualReloadCancelsInFlightAttempt() {
        StallWatchdog watchdog = playableTitle(2);
        confirmPlayback(watchdog, 1 * SECOND);
        watchdog.onPlaybackState(true, true, false, 1_000L, 4_000L, 2 * SECOND);
        assertEquals(StallWatchdog.Action.SWITCH_MIRROR,
                watchdog.evaluate(16 * SECOND).action);
        assertTrue(watchdog.isInFlight());

        watchdog.onManualReloadStarted();
        assertFalse(watchdog.isInFlight());
        assertFalse(watchdog.evaluate(16 * SECOND + 1).isActionable());

        // The next observation becomes the new baseline; no instant re-trigger.
        watchdog.onManualReloadFinished(20 * SECOND);
        watchdog.onPlaybackState(true, true, false, 0L, 0L, 20 * SECOND);
        assertFalse(watchdog.evaluate(20 * SECOND).isActionable());
        assertFalse(watchdog.evaluate(35 * SECOND - 1).isActionable());
        assertEquals(StallWatchdog.TriggerReason.STALL_TIMEOUT,
                watchdog.evaluate(35 * SECOND).reason);
    }

    @Test
    public void newTitleResetsBudgetsAndConfirmation() {
        StallWatchdog watchdog = playableTitle(1);
        confirmPlayback(watchdog, 1 * SECOND);
        watchdog.onPlaybackState(true, true, false, 1_000L, 4_000L, 2 * SECOND);
        assertEquals(StallWatchdog.Action.REFRESH_PLAY_URL,
                watchdog.evaluate(16 * SECOND).action);
        assertEquals(1, watchdog.getUrlRefreshesUsed());

        watchdog.onNewTitleInstalled(20 * SECOND, false, 1);
        assertEquals(0, watchdog.getMirrorSwitchesUsed());
        assertEquals(0, watchdog.getUrlRefreshesUsed());
        assertEquals(0, watchdog.getRemainingCandidates());

        // Fresh title: start-up buffering is not a rebuffer, but it can stall.
        watchdog.onPlaybackState(true, true, false, 0L, 0L, 21 * SECOND);
        assertEquals(StallWatchdog.TriggerReason.STALL_TIMEOUT,
                watchdog.evaluate(21 * SECOND + StallWatchdog.STALL_TIMEOUT_MS).reason);
    }

    @Test
    public void manualReloadInFlightSuppressesAutomaticRecoveryBeyondStallTimeout() {
        StallWatchdog watchdog = playableTitle(2);
        confirmPlayback(watchdog, 1 * SECOND);
        watchdog.onPlaybackState(true, true, false, 1_000L, 4_000L, 2 * SECOND);

        watchdog.onManualReloadStarted();
        // The reload takes longer than the 15s budget: never auto-recover on top.
        watchdog.onPlaybackState(true, true, false, 0L, 0L, 20 * SECOND);
        assertFalse(watchdog.evaluate(20 * SECOND).isActionable());
        assertFalse(watchdog.evaluate(31 * SECOND).isActionable());
        assertFalse(watchdog.evaluate(40 * SECOND).isActionable());
        assertEquals(0, watchdog.getMirrorSwitchesUsed());
        assertEquals(0, watchdog.getUrlRefreshesUsed());

        // Once the user reload finishes, a fresh stall clock applies.
        watchdog.onManualReloadFinished(41 * SECOND);
        watchdog.onPlaybackState(true, true, false, 0L, 0L, 41 * SECOND);
        assertFalse(watchdog.evaluate(
                41 * SECOND + StallWatchdog.STALL_TIMEOUT_MS - 1).isActionable());
        assertEquals(StallWatchdog.TriggerReason.STALL_TIMEOUT,
                watchdog.evaluate(41 * SECOND + StallWatchdog.STALL_TIMEOUT_MS).reason);
    }

    @Test
    public void smallBufferedIncrementsAccumulateIntoRealProgress() {
        StallWatchdog watchdog = playableTitle(2);
        confirmPlayback(watchdog, 1 * SECOND);
        watchdog.onPlaybackState(true, true, false, 1_000L, 4_000L, 2 * SECOND);

        // Each sample advances only 100ms (< 250ms epsilon). The baseline must
        // not be overwritten per tick, otherwise the sum is lost.
        watchdog.onPlaybackState(true, true, false, 1_000L, 4_100L, 3 * SECOND);
        watchdog.onPlaybackState(true, true, false, 1_000L, 4_200L, 4 * SECOND);
        // 4_300 - 4_000 > 250ms: this tick is a real progress refresh at 5s.
        watchdog.onPlaybackState(true, true, false, 1_000L, 4_300L, 5 * SECOND);

        // Without accumulation the 1s sample would already look 15s stale here.
        assertFalse(watchdog.evaluate(
                5 * SECOND + StallWatchdog.STALL_TIMEOUT_MS - 1).isActionable());
        assertEquals(StallWatchdog.TriggerReason.STALL_TIMEOUT,
                watchdog.evaluate(5 * SECOND + StallWatchdog.STALL_TIMEOUT_MS).reason);
    }

    // ----------------------------------------------------------------- helpers

    private static StallWatchdog playableTitle(int candidateCount) {
        StallWatchdog watchdog = new StallWatchdog();
        watchdog.onNewTitleInstalled(0L, false, candidateCount);
        watchdog.onPlaybackState(false, true, false, 0L, 0L, 0L);
        return watchdog;
    }

    /** Confirms post-start-up playback by advancing the playhead by one second. */
    private static void confirmPlayback(StallWatchdog watchdog, long nowMs) {
        watchdog.onPlaybackState(false, true, false, 1_000L, 4_000L, nowMs);
    }

    private static void rebuffer(
            StallWatchdog watchdog, long startMs, long endMs, long positionMs) {
        watchdog.onPlaybackState(true, true, false, positionMs, positionMs + 2_000L, startMs);
        watchdog.onPlaybackState(false, true, false, positionMs, positionMs + 4_000L, endMs);
    }
}
