package com.xx.blbl.playback;

/**
 * Deterministic verification for {@link DecoderHealthWatchdog}.
 *
 * <p>Covers bounded healthy cadence (10s -> 15s max), early slowdown tightening (8s),
 * fast two-window confirmation (5s) for perceptible frame drops (like MT9655 30fps -> 8.5fps
 * within ~12-20s), declared-FPS fallback when starting already degraded, high-speed severe
 * drop detection, seek/pause discontinuity rejection, low-FPS slideshow immunity, repeated
 * healing on long marathons, and anti-loop backoff when a rebuild does not restore FPS.</p>
 */
public final class DecoderHealthWatchdogCheck {

    private static int checks;

    private static void check(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError(msg);
        }
        checks++;
    }

    public static void main(String[] args) {
        verifyHealthyBackoffAndMtkDegradation();
        verifyPreDegradedStartRecoversUsingDeclaredFps();
        verifyHealthy60FpsAt2xNeverTriggers();
        verifySlowPlaybackNormalizesBaselineToMediaTime();
        verifyHighSpeedSevereDropTriggersRebuild();
        verifyZeroBaselineCalibratingSafeguards();
        verifyVfrOnTimeNeverTriggersWhileLateZeroDropWedgedDecoderHeals();
        verifyCompleteVideoFreezeRebuildsWithBaselineAndColdStart();
        verifyColdStartMinus40msLateFramesRebuilds();
        verifyVfrPostRebuildDefersRecoveryCheckWithoutExhaustingBudget();
        verifyTenPercentDropOnTimeStillChargesIneffectiveRebuildBudget();
        verifyFailedRebuildRequestsApplyCooldownAndDisableBudget();
        verifyFailedRebuildRequestsResetAfterConfirmedHealthyRecovery();
        verifyFailedRequestsResetAcrossMildSlowdownMeetingRecoveryThreshold();
        verifyManualReloadInFlightSuppressesWatchdogUntilSettled();
        verifySeekAndPauseDiscontinuityIgnored();
        verifyLowFpsContentNeverTriggers();
        verifyRepeatedHealingOnLongMarathon();
        verifyIneffectiveRebuildStopsLooping();
        verifyLiveAndSuppressedNeverTrigger();
        System.out.println("DecoderHealthWatchdogCheck OK: " + checks + " assertions");
    }

    private static void verifyHealthyBackoffAndMtkDegradation() {
        DecoderHealthWatchdog w = new DecoderHealthWatchdog();
        long t = 0L;
        w.onNewTitleInstalled(t, false);
        check(!w.shouldSample(9_999L), "must not sample before initial 10s delay");
        check(w.shouldSample(10_000L), "must sample at 10s");

        // Anchor at t=10s
        t = 10_000L;
        long pos = 10_000L;
        long rendered = 300L;
        long dropped = 0L;
        DecoderHealthWatchdog.Decision d = w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped);
        check(!d.shouldRebuild(), "anchor does not rebuild");
        check(d.nextProbeDelayMs == 5_000L, "first baseline window is 5s");

        // Healthy window 1 (+5s @ 30fps) -> baseline=30fps, next=10s
        t += 5_000L; pos += 5_000L; rendered += 150L;
        d = w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped);
        check(!d.shouldRebuild() && d.health == DecoderHealthWatchdog.Health.HEALTHY, "healthy window 1");
        check(Math.abs(w.getBaselineFps() - 30.0f) < 0.2f, "baseline learned as 30fps");
        check(d.nextProbeDelayMs == 10_000L, "healthy streak 1 -> 10s");

        // Healthy window 2 (+10s @ 30fps) -> next=10s
        t += 10_000L; pos += 10_000L; rendered += 300L;
        d = w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped);
        check(d.health == DecoderHealthWatchdog.Health.HEALTHY && d.nextProbeDelayMs == 10_000L,
                "healthy streak 2 -> 10s");

        // Healthy window 3 (+10s @ 29.8fps) -> capped at 15s (never 120s blind window)
        t += 10_000L; pos += 10_000L; rendered += 298L;
        d = w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped);
        check(d.health == DecoderHealthWatchdog.Health.HEALTHY && d.nextProbeDelayMs == 15_000L,
                "healthy streak 3 -> 15s cap");
        check(!w.shouldSample(t + 14_000L), "skips sampling during 15s interval");

        // Mid-window degradation: 8s @ 30fps + 7s @ 8.5fps (~20fps = 67%) -> mild slowdown -> 8s
        long degradeStart = t + 8_000L;
        t += 15_000L; pos += 15_000L; rendered += 300L; dropped += 150L;
        d = w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped);
        check(!d.shouldRebuild() && (d.health == DecoderHealthWatchdog.Health.MILD_SLOWDOWN
                        || d.health == DecoderHealthWatchdog.Health.DEGRADED),
                "mid-window drop tightens immediately");

        // Degradation window 1 (+8s @ 8.5fps) -> confirm in 5s
        t += d.nextProbeDelayMs; pos += d.nextProbeDelayMs;
        rendered += (long) (8.5 * d.nextProbeDelayMs / 1000.0);
        dropped += (long) (21.5 * d.nextProbeDelayMs / 1000.0);
        d = w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped);
        if (!d.shouldRebuild()) {
            check(d.health == DecoderHealthWatchdog.Health.DEGRADED,
                    "first degraded window confirms before acting");
            check(d.nextProbeDelayMs == 5_000L, "confirmation delay is 5s");

            // Degradation window 2 (+5s @ 8.5fps) -> triggers seamless rebuild!
            t += 5_000L; pos += 5_000L; rendered += 42L; dropped += 108L;
            d = w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped);
        }
        check(d.shouldRebuild(), "second consecutive degraded window triggers rebuild");
        check((t - degradeStart) <= 22_000L,
                "total stutter before auto-rebuild must be <=22s, was " + (t - degradeStart));
        check(!w.shouldSample(t + 60_000L), "sampling pauses while rebuild is in flight");
    }

    private static void verifyPreDegradedStartRecoversUsingDeclaredFps() {
        DecoderHealthWatchdog w = new DecoderHealthWatchdog();
        long t = 0L;
        w.onNewTitleInstalled(t, false);
        t = 10_000L;
        long pos = 10_000L;
        // Decoder is ALREADY degraded at 8.5fps / 70% drop from the start (baselineFps == 0)
        w.observe(t, true, false, pos, 1.0f, 30f, 85L, 215L); // anchor
        t += 5_000L; pos += 5_000L;
        DecoderHealthWatchdog.Decision d1 = w.observe(t, true, false, pos, 1.0f, 30f, 127L, 323L);
        check(!d1.shouldRebuild() && d1.health == DecoderHealthWatchdog.Health.DEGRADED,
                "pre-degraded stream arms via declaredFps when active dropping occurs");
        t += 5_000L; pos += 5_000L;
        DecoderHealthWatchdog.Decision d2 = w.observe(t, true, false, pos, 1.0f, 30f, 170L, 430L);
        check(d2.shouldRebuild(), "pre-degraded stream triggers rebuild on second window");

        // Even when container declaredFps is unknown (-1), severe active dropping (>=35%) still recovers
        DecoderHealthWatchdog w2 = new DecoderHealthWatchdog();
        w2.onNewTitleInstalled(0L, false);
        long t2 = 10_000L;
        long p2 = 10_000L;
        w2.observe(t2, true, false, p2, 1.0f, -1f, 85L, 215L); // anchor
        t2 += 5_000L; p2 += 5_000L;
        DecoderHealthWatchdog.Decision u1 = w2.observe(t2, true, false, p2, 1.0f, -1f, 127L, 323L);
        check(!u1.shouldRebuild() && u1.health == DecoderHealthWatchdog.Health.DEGRADED,
                "unknown declaredFps with 70% drop enters degraded confirmation");
        t2 += 5_000L; p2 += 5_000L;
        DecoderHealthWatchdog.Decision u2 = w2.observe(t2, true, false, p2, 1.0f, -1f, 170L, 430L);
        check(u2.shouldRebuild(), "unknown declaredFps with 70% drop triggers rebuild");

        // Cold-start degradation with ZERO Media3-counted drops but severely late frames (-200ms avg earlyUs)
        DecoderHealthWatchdog w3 = new DecoderHealthWatchdog();
        w3.onNewTitleInstalled(0L, false);
        long t3 = 10_000L;
        long p3 = 10_000L;
        long offCount = 85L;
        long offUs = offCount * (-200_000L);
        w3.observe(t3, true, false, p3, 1.0f, 30f, 85L, 0L, offUs, offCount); // anchor
        t3 += 5_000L; p3 += 5_000L;
        offCount += 42L; offUs += 42L * (-200_000L);
        DecoderHealthWatchdog.Decision l1 = w3.observe(t3, true, false, p3, 1.0f, 30f, 127L, 0L, offUs, offCount);
        check(!l1.shouldRebuild() && l1.health == DecoderHealthWatchdog.Health.DEGRADED,
                "cold-start 8.5fps zero-drop with -200ms late frames must arm via declaredFps");
        t3 += 5_000L; p3 += 5_000L;
        offCount += 43L; offUs += 43L * (-200_000L);
        DecoderHealthWatchdog.Decision l2 = w3.observe(t3, true, false, p3, 1.0f, 30f, 170L, 0L, offUs, offCount);
        check(l2.shouldRebuild(), "cold-start zero-drop late-frame degradation triggers rebuild on window 2");

        // Cold-start 8.5fps zero-drop with ON-TIME frames (+10ms earlyUs) is a healthy low-FPS clip -> CALIBRATING
        DecoderHealthWatchdog w4 = new DecoderHealthWatchdog();
        w4.onNewTitleInstalled(0L, false);
        long t4 = 10_000L;
        long p4 = 10_000L;
        long okCount = 85L;
        long okUs = okCount * 10_000L;
        w4.observe(t4, true, false, p4, 1.0f, 30f, 85L, 0L, okUs, okCount);
        for (int i = 0; i < 4; i++) {
            t4 += 10_000L; p4 += 10_000L;
            okCount += 85L; okUs += 85L * 10_000L;
            DecoderHealthWatchdog.Decision d = w4.observe(t4, true, false, p4, 1.0f, 30f, okCount, 0L, okUs, okCount);
            check(!d.shouldRebuild() && d.health == DecoderHealthWatchdog.Health.CALIBRATING,
                    "on-time 8.5fps zero-drop clip in 30fps container must stay CALIBRATING");
        }
    }

    private static void verifyHealthy60FpsAt2xNeverTriggers() {
        DecoderHealthWatchdog w = new DecoderHealthWatchdog();
        w.onNewTitleInstalled(0L, false);
        long t = 10_000L;
        long pos = 20_000L;
        long rendered = 600L;
        w.observe(t, true, false, pos, 2.0f, 60f, rendered, 0L); // anchor
        for (int i = 0; i < 6; i++) {
            t += 15_000L; pos += 30_000L; rendered += 900L; // steady 60fps @ 2x, 0 genuine drops
            DecoderHealthWatchdog.Decision d = w.observe(t, true, false, pos, 2.0f, 60f, rendered, 0L);
            check(!d.shouldRebuild() && d.health == DecoderHealthWatchdog.Health.HEALTHY,
                    "60fps @ 2x on 60Hz must remain HEALTHY");
        }
    }

    private static void verifySlowPlaybackNormalizesBaselineToMediaTime() {
        // 60fps title starting at 0.5x renders 30fps on-time -> must learn 60fps media baseline (NOT 30fps)
        DecoderHealthWatchdog w = new DecoderHealthWatchdog();
        w.onNewTitleInstalled(0L, false);
        long t = 10_000L;
        long pos = 5_000L;
        long rendered = 300L;
        long offCount = 300L;
        long offUs = offCount * 10_000L;
        w.observe(t, true, false, pos, 0.5f, 60f, rendered, 0L, offUs, offCount); // anchor
        t += 5_000L; pos += 2_500L; rendered += 150L; offCount += 150L; offUs += 150L * 10_000L;
        DecoderHealthWatchdog.Decision healthy = w.observe(t, true, false, pos, 0.5f, 60f, rendered, 0L, offUs, offCount);
        check(!healthy.shouldRebuild() && healthy.health == DecoderHealthWatchdog.Health.HEALTHY,
                "60fps @ 0.5x healthy window");
        check(Math.abs(w.getBaselineFps() - 60.0f) < 0.5f,
                "60fps @ 0.5x must normalize baseline to 60fps media time, got " + w.getBaselineFps());

        // Drop to 15fps rendered + 15fps dropped at 0.5x -> fpsRatio = 15/30 = 0.50, dropRatio = 0.50 -> DEGRADED!
        long dropped = 0L;
        t += 10_000L; pos += 5_000L; rendered += 150L; dropped += 150L;
        offCount += 300L; offUs += 300L * (-100_000L);
        DecoderHealthWatchdog.Decision d1 = w.observe(t, true, false, pos, 0.5f, 60f, rendered, dropped, offUs, offCount);
        check(!d1.shouldRebuild() && d1.health == DecoderHealthWatchdog.Health.DEGRADED,
                "50% drop at 0.5x must be DEGRADED, not hidden as MILD_SLOWDOWN");
        t += 5_000L; pos += 2_500L; rendered += 75L; dropped += 75L;
        offCount += 150L; offUs += 150L * (-100_000L);
        DecoderHealthWatchdog.Decision d2 = w.observe(t, true, false, pos, 0.5f, 60f, rendered, dropped, offUs, offCount);
        check(d2.shouldRebuild(), "second degraded window at 0.5x must trigger rebuild");

        // 30fps title starting at 0.5x renders 15fps -> normalized media rate is 30fps >= 18 -> learns 30fps
        DecoderHealthWatchdog w30 = new DecoderHealthWatchdog();
        w30.onNewTitleInstalled(0L, false);
        w30.observe(10_000L, true, false, 5_000L, 0.5f, 30f, 150L, 0L, 150L * 10_000L, 150L);
        w30.observe(15_000L, true, false, 7_500L, 0.5f, 30f, 225L, 0L, 225L * 10_000L, 225L);
        check(Math.abs(w30.getBaselineFps() - 30.0f) < 0.5f,
                "30fps @ 0.5x must learn 30fps media baseline, got " + w30.getBaselineFps());
    }

    private static void verifyZeroBaselineCalibratingSafeguards() {
        // 1. Clean low-FPS window between two zero-baseline degraded windows must reset degradedStreak
        DecoderHealthWatchdog w = new DecoderHealthWatchdog();
        w.onNewTitleInstalled(0L, false);
        long t = 10_000L;
        long pos = 10_000L;
        long rendered = 85L;
        long dropped = 215L;
        w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped); // anchor
        t += 5_000L; pos += 5_000L; rendered += 42L; dropped += 108L;
        DecoderHealthWatchdog.Decision d1 = w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped);
        check(!d1.shouldRebuild() && d1.health == DecoderHealthWatchdog.Health.DEGRADED, "first degraded");
        // Middle clean low-FPS window (10fps, 0 drops) -> CALIBRATING and resets degradedStreak=0
        t += 5_000L; pos += 5_000L; rendered += 50L;
        DecoderHealthWatchdog.Decision mid = w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped);
        check(!mid.shouldRebuild() && mid.health == DecoderHealthWatchdog.Health.CALIBRATING,
                "clean low-fps returns CALIBRATING");
        // Next degraded window must be streak=1 again, NOT rebuild!
        t += 10_000L; pos += 10_000L; rendered += 85L; dropped += 215L;
        DecoderHealthWatchdog.Decision d2 = w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped);
        check(!d2.shouldRebuild() && d2.health == DecoderHealthWatchdog.Health.DEGRADED,
                "clean middle low-fps window must have reset degradedStreak");

        // 2. Clean low-FPS window after a zero-baseline rebuild must NOT clear awaitingRecoveryCheck
        t += 5_000L; pos += 5_000L; rendered += 42L; dropped += 108L;
        check(w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped).shouldRebuild(), "rebuild #1");
        w.onRebuildInstalled(t);
        t += 10_000L; pos += 10_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, 100L, 0L); // anchor
        t += 5_000L; pos += 5_000L;
        // Clean 10fps window returns CALIBRATING without clearing awaitingRecoveryCheck
        w.observe(t, true, false, pos, 1.0f, 30f, 150L, 0L);
        // Subsequent degraded window MUST still be charged as ineffective rebuild #1 (cooldown escalates to 4m)
        t += 10_000L; pos += 10_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, 235L, 215L); // ineffective #1 charged here
        // At +3m (< 4m escalated cooldown) must NOT rebuild yet
        t += 3 * 60_000L; pos += 3 * 60_000L;
        check(!w.observe(t, true, false, pos, 1.0f, 30f, 235L + 1530L, 215L + 3870L).shouldRebuild(),
                "awaitingRecoveryCheck must survive clean CALIBRATING window and escalate cooldown to 4m");
    }

    private static void verifyVfrOnTimeNeverTriggersWhileLateZeroDropWedgedDecoderHeals() {
        DecoderHealthWatchdog w = new DecoderHealthWatchdog();
        w.onNewTitleInstalled(0L, false);
        long t = 10_000L;
        long pos = 10_000L;
        long rendered = 300L;
        long offCount = 300L;
        long offUs = offCount * 10_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, rendered, 0L, offUs, offCount); // anchor
        t += 5_000L; pos += 5_000L; rendered += 150L; offCount += 150L; offUs += 150L * 10_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, rendered, 0L, offUs, offCount); // baseline=30fps

        // 6 consecutive windows (60+ seconds) of healthy 10fps zero-drop VFR content whose frames
        // arrive ON TIME (+10ms earlyUs) must NEVER trigger a rebuild!
        for (int i = 0; i < 6; i++) {
            t += 10_000L; pos += 10_000L; rendered += 100L; offCount += 100L; offUs += 100L * 10_000L;
            DecoderHealthWatchdog.Decision d = w.observe(t, true, false, pos, 1.0f, 30f,
                    rendered, 0L, offUs, offCount);
            check(!d.shouldRebuild() && d.health == DecoderHealthWatchdog.Health.HEALTHY,
                    "sustained on-time VFR 10fps scene must stay HEALTHY and never rebuild (window " + i + ")");
        }

        // Now decoder genuinely wedges at 8.5fps with ZERO counted drops, but frames arrive -150ms LATE
        t += 10_000L; pos += 10_000L; rendered += 85L; offCount += 85L; offUs += 85L * (-150_000L);
        DecoderHealthWatchdog.Decision l1 = w.observe(t, true, false, pos, 1.0f, 30f,
                rendered, 0L, offUs, offCount);
        check(!l1.shouldRebuild() && l1.health == DecoderHealthWatchdog.Health.DEGRADED,
                "zero-drop wedged decoder with -150ms late arrivals enters DEGRADED");
        t += 5_000L; pos += 5_000L; rendered += 42L; offCount += 42L; offUs += 42L * (-150_000L);
        DecoderHealthWatchdog.Decision l2 = w.observe(t, true, false, pos, 1.0f, 30f,
                rendered, 0L, offUs, offCount);
        check(l2.shouldRebuild(),
                "zero-drop wedged decoder with -150ms late arrivals triggers rebuild on window 2");
    }

    private static void verifyFailedRebuildRequestsApplyCooldownAndDisableBudget() {
        DecoderHealthWatchdog w = new DecoderHealthWatchdog();
        w.onNewTitleInstalled(0L, false);
        long t = 10_000L;
        long pos = 10_000L;
        long rendered = 300L;
        long dropped = 0L;
        w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped);
        t += 5_000L; pos += 5_000L; rendered += 150L;
        w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped); // baseline=30fps

        // Trigger rebuild #1
        t += 10_000L; pos += 10_000L; rendered += 85L; dropped += 215L;
        w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped);
        t += 5_000L; pos += 5_000L; rendered += 42L; dropped += 108L;
        check(w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped).shouldRebuild(),
                "rebuild request #1");

        // Request fails -> abort #1 (duplicate call must be idempotent!)
        w.onRebuildAborted(t);
        w.onRebuildAborted(t);
        check(!w.isDisabledForTitle(), "first abort must not disable watchdog yet");

        // 21s and 60s later (< 2m BASE_COOLDOWN_MS) must NOT spam another play-URL request
        t += 8_000L; pos += 8_000L; rendered += 68L; dropped += 172L;
        w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped); // re-anchor
        t += 8_000L; pos += 8_000L; rendered += 68L; dropped += 172L;
        check(!w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped).shouldRebuild(),
                "must respect 2m cooldown after aborted request (window 1)");
        t += 5_000L; pos += 5_000L; rendered += 42L; dropped += 108L;
        check(!w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped).shouldRebuild(),
                "must respect 2m cooldown after aborted request (21s after abort)");

        // After 2m cooldown elapses, request #2 is allowed and aborts -> cooldown escalates to 4m
        t += 2 * 60_000L; pos += 2 * 60_000L; rendered += 1020L; dropped += 2580L;
        check(w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped).shouldRebuild(),
                "rebuild request #2 allowed after 2m cooldown");
        w.onRebuildAborted(t);
        check(!w.isDisabledForTitle(), "second abort must not disable yet");

        // At +3m (< 4m escalated cooldown) must still be blocked
        t += 8_000L; pos += 8_000L; rendered += 68L; dropped += 172L;
        w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped); // re-anchor
        t += 3 * 60_000L; pos += 3 * 60_000L; rendered += 1530L; dropped += 3870L;
        check(!w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped).shouldRebuild(),
                "must respect 4m escalated cooldown after abort #2");
        t += 5_000L; pos += 5_000L; rendered += 42L; dropped += 108L;
        check(!w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped).shouldRebuild(),
                "still blocked before 4m cooldown completes");

        // After 4m elapses, request #3 aborts -> permanently disabled for this title
        t += 60_000L; pos += 60_000L; rendered += 510L; dropped += 1290L;
        check(w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped).shouldRebuild(),
                "rebuild request #3 allowed after 4m cooldown");
        w.onRebuildAborted(t);
        check(w.isDisabledForTitle(), "3 failed rebuild requests must disable auto-rebuild for title");
        check(!w.shouldSample(t + 60 * 60_000L), "disabled watchdog stops sampling");

        // Manual reload re-enables monitoring cleanly
        w.onManualReloadStarted(t + 10_000L);
        check(!w.isDisabledForTitle(), "manual reload resets disabled state");
    }

    private static void verifyCompleteVideoFreezeRebuildsWithBaselineAndColdStart() {
        // Case A: learned 30fps baseline -> codec renders last frame AND fills its input queue
        // in the same window; subsequent windows have 0 rendered/0 dropped with overdueVideoSample=true!
        DecoderHealthWatchdog w = new DecoderHealthWatchdog();
        w.onNewTitleInstalled(0L, false);
        long t = 10_000L;
        long pos = 10_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, 300L, 0L, 300L * 10_000L, 300L, false);
        t += 5_000L; pos += 5_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, 450L, 0L, 450L * 10_000L, 450L, false); // baseline=30fps

        // Window 1 frozen: playhead advances 10s, 0 output, queued sample's PTS has passed
        t += 10_000L; pos += 10_000L;
        DecoderHealthWatchdog.Decision f1 = w.observe(t, true, false, pos, 1.0f, 30f,
                450L, 0L, 450L * 10_000L, 450L, true);
        check(!f1.shouldRebuild() && f1.health == DecoderHealthWatchdog.Health.DEGRADED,
                "overdue queued sample with 0 output must enter DEGRADED on window 1");
        // Window 2 still frozen (+5s) -> triggers rebuild
        t += 5_000L; pos += 5_000L;
        DecoderHealthWatchdog.Decision f2 = w.observe(t, true, false, pos, 1.0f, 30f,
                450L, 0L, 450L * 10_000L, 450L, true);
        check(f2.shouldRebuild(),
                "overdue queued sample across window 2 must trigger REBUILD_DECODER");

        // Case B: cold start with UNKNOWN declaredFps (-1f) and overdue queued video sample
        DecoderHealthWatchdog cold = new DecoderHealthWatchdog();
        cold.onNewTitleInstalled(0L, false);
        t = 10_000L; pos = 10_000L;
        cold.observe(t, true, false, pos, 1.0f, -1f, 0L, 0L, 0L, 0L, true); // anchor
        t += 5_000L; pos += 5_000L;
        DecoderHealthWatchdog.Decision cf1 = cold.observe(t, true, false, pos, 1.0f, -1f, 0L, 0L, 0L, 0L, true);
        check(!cf1.shouldRebuild() && cf1.health == DecoderHealthWatchdog.Health.DEGRADED,
                "cold-start complete video freeze with unknown declaredFps must enter DEGRADED");
        t += 5_000L; pos += 5_000L;
        DecoderHealthWatchdog.Decision cf2 = cold.observe(t, true, false, pos, 1.0f, -1f, 0L, 0L, 0L, 0L, true);
        check(cf2.shouldRebuild(),
                "cold-start complete video freeze with unknown declaredFps must trigger REBUILD_DECODER");

        // Case C: healthy 30fps intro followed by a 30-second held VFR slide while narration plays
        // (even if future slide is queued ahead, its PTS has not passed -> overdueVideoSample=false)
        DecoderHealthWatchdog vfrSlide = new DecoderHealthWatchdog();
        vfrSlide.onNewTitleInstalled(0L, false);
        t = 10_000L; pos = 10_000L;
        vfrSlide.observe(t, true, false, pos, 1.0f, 30f, 300L, 0L, 300L * 10_000L, 300L, false);
        t += 5_000L; pos += 5_000L;
        vfrSlide.observe(t, true, false, pos, 1.0f, 30f, 450L, 0L, 450L * 10_000L, 450L, false); // baseline=30fps
        for (int i = 0; i < 4; i++) {
            t += 10_000L; pos += 10_000L;
            DecoderHealthWatchdog.Decision held = vfrSlide.observe(t, true, false, pos, 1.0f, 30f,
                    450L, 0L, 450L * 10_000L, 450L, false);
            check(!held.shouldRebuild() && held.health == DecoderHealthWatchdog.Health.HEALTHY,
                    "held VFR slide with no overdue sample must stay HEALTHY and never rebuild (window " + i + ")");
        }
    }

    private static void verifyColdStartMinus40msLateFramesRebuilds() {
        DecoderHealthWatchdog w = new DecoderHealthWatchdog();
        w.onNewTitleInstalled(0L, false);
        long t = 10_000L;
        long pos = 10_000L;
        long rendered = 85L;
        long offCount = 85L;
        long offUs = 85L * (-40_000L);
        w.observe(t, true, false, pos, 1.0f, 30f, rendered, 0L, offUs, offCount); // anchor

        // Cold start at declared 30fps, 8.5fps rendered, 0 drops, -40ms mean offset (late)
        t += 5_000L; pos += 5_000L; rendered += 42L; offCount += 42L; offUs += 42L * (-40_000L);
        DecoderHealthWatchdog.Decision d1 = w.observe(t, true, false, pos, 1.0f, 30f,
                rendered, 0L, offUs, offCount);
        check(!d1.shouldRebuild() && d1.health == DecoderHealthWatchdog.Health.DEGRADED,
                "cold-start -40ms late frames must arm DEGRADED instead of staying CALIBRATING");

        t += 5_000L; pos += 5_000L; rendered += 43L; offCount += 43L; offUs += 43L * (-40_000L);
        DecoderHealthWatchdog.Decision d2 = w.observe(t, true, false, pos, 1.0f, 30f,
                rendered, 0L, offUs, offCount);
        check(d2.shouldRebuild(),
                "cold-start -40ms late frames must trigger REBUILD_DECODER on window 2");
    }

    private static void verifyVfrPostRebuildDefersRecoveryCheckWithoutExhaustingBudget() {
        DecoderHealthWatchdog w = new DecoderHealthWatchdog();
        w.onNewTitleInstalled(0L, false);
        long t = 10_000L;
        long pos = 10_000L;
        long rendered = 300L;
        long offCount = 300L;
        long offUs = 300L * 10_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, rendered, 0L, offUs, offCount);
        t += 5_000L; pos += 5_000L; rendered += 150L; offCount += 150L; offUs += 150L * 10_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, rendered, 0L, offUs, offCount); // baseline=30fps

        // Perform 3 rebuild cycles where each rebuild immediately enters an on-time 10fps VFR scene
        // before returning to 30fps; on-time VFR must defer recovery judgment and NEVER exhaust budget!
        for (int cycle = 0; cycle < 3; cycle++) {
            t += 10_000L; pos += 10_000L; rendered += 85L; offCount += 85L; offUs += 85L * (-120_000L);
            w.observe(t, true, false, pos, 1.0f, 30f, rendered, 0L, offUs, offCount);
            t += 5_000L; pos += 5_000L; rendered += 42L; offCount += 42L; offUs += 42L * (-120_000L);
            check(w.observe(t, true, false, pos, 1.0f, 30f, rendered, 0L, offUs, offCount).shouldRebuild(),
                    "cycle " + cycle + " triggers rebuild");
            w.onRebuildInstalled(t);

            // Re-anchor + 2 windows of healthy on-time 10fps VFR right after rebuild
            t += 10_000L; pos += 10_000L; rendered = 100L; offCount = 100L; offUs = 100L * 10_000L;
            w.observe(t, true, false, pos, 1.0f, 30f, rendered, 0L, offUs, offCount); // anchor
            for (int v = 0; v < 2; v++) {
                t += 10_000L; pos += 10_000L; rendered += 100L; offCount += 100L; offUs += 100L * 10_000L;
                DecoderHealthWatchdog.Decision vfr = w.observe(t, true, false, pos, 1.0f, 30f,
                        rendered, 0L, offUs, offCount);
                check(!vfr.shouldRebuild() && vfr.health == DecoderHealthWatchdog.Health.HEALTHY
                        && !w.isDisabledForTitle(),
                        "post-rebuild on-time 10fps VFR must stay HEALTHY without charging ineffective rebuild");
            }
            // Return to 30fps -> confirms genuine recovery
            t += 10_000L; pos += 10_000L; rendered += 300L; offCount += 300L; offUs += 300L * 10_000L;
            DecoderHealthWatchdog.Decision rec = w.observe(t, true, false, pos, 1.0f, 30f,
                    rendered, 0L, offUs, offCount);
            check(rec.health == DecoderHealthWatchdog.Health.HEALTHY && !w.isDisabledForTitle(),
                    "full-rate 30fps after VFR confirms recovery cleanly");
            // Advance past base 2m cooldown for next cycle
            t += 3 * 60_000L; pos += 3 * 60_000L; rendered += 5400L; offCount += 5400L; offUs += 5400L * 10_000L;
            w.observe(t, true, false, pos, 1.0f, 30f, rendered, 0L, offUs, offCount);
        }
    }

    private static void verifyTenPercentDropOnTimeStillChargesIneffectiveRebuildBudget() {
        // Exact trace: 30fps baseline -> 9fps rendered + 1fps dropped (10% drop ratio >= 8%, < 12%)
        // with on-time mean offset (+10ms). Must NEVER loop every 2m indefinitely!
        DecoderHealthWatchdog w = new DecoderHealthWatchdog();
        w.onNewTitleInstalled(0L, false);
        long t = 10_000L;
        long pos = 10_000L;
        long rendered = 300L;
        long dropped = 0L;
        long offCount = 300L;
        long offUs = 300L * 10_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped, offUs, offCount, false);
        t += 5_000L; pos += 5_000L; rendered += 150L; offCount += 150L; offUs += 150L * 10_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped, offUs, offCount, false); // baseline=30fps

        // Trigger rebuild #1 with 9fps rendered + 1fps dropped (10% drop ratio) and +10ms offset
        t += 10_000L; pos += 10_000L; rendered += 90L; dropped += 10L; offCount += 100L; offUs += 100L * 10_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped, offUs, offCount, false);
        t += 5_000L; pos += 5_000L; rendered += 45L; dropped += 5L; offCount += 50L; offUs += 50L * 10_000L;
        check(w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped, offUs, offCount, false).shouldRebuild(),
                "10% drop + 9fps triggers rebuild #1");
        w.onRebuildInstalled(t);

        // Post-rebuild #1 still sees 9fps + 1fps (10% drop) + +10ms offset -> MUST charge ineffective #1 (4m cooldown)
        t += 10_000L; pos += 10_000L; rendered = 90L; dropped = 10L; offCount = 100L; offUs = 100L * 10_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped, offUs, offCount, false); // anchor
        t += 10_000L; pos += 10_000L; rendered += 90L; dropped += 10L; offCount += 100L; offUs += 100L * 10_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped, offUs, offCount, false); // ineffective #1 charged!
        check(!w.isDisabledForTitle(), "first ineffective rebuild escalates cooldown instead of disabling");

        // At +2.5m (< 4m escalated cooldown) must NOT rebuild!
        t += 150_000L; pos += 150_000L; rendered += 1350L; dropped += 150L; offCount += 1500L; offUs += 1500L * 10_000L;
        check(!w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped, offUs, offCount, false).shouldRebuild(),
                "10% drop ineffective rebuild #1 must escalate cooldown to 4m (blocked at 2.5m)");

        // After 4m cooldown elapses -> triggers rebuild #2
        t += 120_000L; pos += 120_000L; rendered += 1080L; dropped += 120L; offCount += 1200L; offUs += 1200L * 10_000L;
        check(w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped, offUs, offCount, false).shouldRebuild(),
                "rebuild #2 allowed after 4m escalated cooldown");
        w.onRebuildInstalled(t);

        // Post-rebuild #2 still sees 9fps + 1fps (10% drop) -> MUST charge ineffective #2 and disable title!
        t += 10_000L; pos += 10_000L; rendered = 90L; dropped = 10L; offCount = 100L; offUs = 100L * 10_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped, offUs, offCount, false); // anchor
        t += 10_000L; pos += 10_000L; rendered += 90L; dropped += 10L; offCount += 100L; offUs += 100L * 10_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped, offUs, offCount, false); // ineffective #2 -> disabled!
        check(w.isDisabledForTitle(),
                "10% drop with on-time offset must exhaust ineffective-rebuild budget and disable after 2 rebuilds");
    }

    private static void verifyFailedRequestsResetAcrossMildSlowdownMeetingRecoveryThreshold() {
        // Exact trace: 30fps baseline -> 27 rendered + 3 dropped (10% drop, 90% fps, +10ms on time)
        // satisfies fullRateHealthy even though dropRatio >= 8% returns MILD_SLOWDOWN.
        // Separated request failures must NOT accumulate and disable the title!
        DecoderHealthWatchdog w = new DecoderHealthWatchdog();
        w.onNewTitleInstalled(0L, false);
        long t = 10_000L;
        long pos = 10_000L;
        long rendered = 300L;
        long dropped = 0L;
        long offCount = 300L;
        long offUs = 300L * 10_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped, offUs, offCount, false);
        t += 5_000L; pos += 5_000L; rendered += 150L; offCount += 150L; offUs += 150L * 10_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped, offUs, offCount, false); // baseline=30fps

        for (int ep = 0; ep < 4; ep++) {
            t += 10_000L; pos += 10_000L; rendered += 85L; dropped += 215L; offCount += 300L; offUs += 300L * (-80_000L);
            w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped, offUs, offCount, false);
            t += 5_000L; pos += 5_000L; rendered += 42L; dropped += 108L; offCount += 150L; offUs += 150L * (-80_000L);
            check(w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped, offUs, offCount, false).shouldRebuild(),
                    "mildSlowdown-recovery episode " + ep + " triggers rebuild");
            w.onRebuildAborted(t);
            check(!w.isDisabledForTitle(), "isolated abort " + ep + " must not disable watchdog");

            // Recover to 27 rendered + 3 dropped/s (90% fps, 10% drop, +10ms on time)
            t += 10_000L; pos += 10_000L; rendered += 270L; dropped += 30L; offCount += 300L; offUs += 300L * 10_000L;
            w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped, offUs, offCount, false); // anchor
            t += 10_000L; pos += 10_000L; rendered += 270L; dropped += 30L; offCount += 300L; offUs += 300L * 10_000L;
            DecoderHealthWatchdog.Decision r1 = w.observe(t, true, false, pos, 1.0f, 30f,
                    rendered, dropped, offUs, offCount, false);
            check(r1.health == DecoderHealthWatchdog.Health.MILD_SLOWDOWN, "10% drop at 27fps stays MILD_SLOWDOWN");
            t += 10_000L; pos += 10_000L; rendered += 270L; dropped += 30L; offCount += 300L; offUs += 300L * 10_000L;
            w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped, offUs, offCount, false); // resets failedRebuildRequests!

            // Advance past 2m base cooldown
            t += 2 * 60_000L; pos += 2 * 60_000L; rendered += 3240L; dropped += 360L; offCount += 3600L; offUs += 3600L * 10_000L;
            w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped, offUs, offCount, false);
        }
    }

    private static void verifyManualReloadInFlightSuppressesWatchdogUntilSettled() {
        // With a learned 30fps baseline, starting a manual reload must suppress decoder
        // auto-rebuild indefinitely while the manual response is pending, and resume
        // monitoring cleanly once onManualReloadFinished(nowMs) settles a failed/cancelled reload.
        DecoderHealthWatchdog w = new DecoderHealthWatchdog();
        w.onNewTitleInstalled(0L, false);
        long t = 10_000L;
        long pos = 10_000L;
        long rendered = 300L;
        long dropped = 0L;
        w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped);
        t += 5_000L; pos += 5_000L; rendered += 150L;
        w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped); // baseline=30fps

        w.onManualReloadStarted(t);
        for (int step = 0; step < 6; step++) {
            t += 10_000L; pos += 10_000L; rendered += 85L; dropped += 215L;
            check(!w.shouldSample(t), "must not sample while manual reload is in flight (step " + step + ")");
            DecoderHealthWatchdog.Decision d = w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped);
            check(!d.shouldRebuild(), "must not trigger rebuild while manual reload is in flight");
        }

        // Manual reload fails/settles -> monitoring resumes after initial 10s delay and can rebuild.
        w.onManualReloadFinished(t);
        check(!w.shouldSample(t + 5_000L), "waits initial delay after manual reload settles");
        t += 10_000L; pos += 10_000L; rendered += 85L; dropped += 215L;
        check(w.shouldSample(t), "resumes sampling after manual reload settles");
        w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped); // anchor
        t += 10_000L; pos += 10_000L; rendered += 85L; dropped += 215L;
        w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped); // degraded #1
        t += 5_000L; pos += 5_000L; rendered += 42L; dropped += 108L;
        check(w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped).shouldRebuild(),
                "triggers rebuild once manual reload has settled");
    }

    private static void verifyFailedRebuildRequestsResetAfterConfirmedHealthyRecovery() {
        DecoderHealthWatchdog w = new DecoderHealthWatchdog();
        w.onNewTitleInstalled(0L, false);
        long t = 10_000L;
        long pos = 10_000L;
        long rendered = 300L;
        long dropped = 0L;
        long offCount = 300L;
        long offUs = 300L * 10_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped, offUs, offCount);
        t += 5_000L; pos += 5_000L; rendered += 150L; offCount += 150L; offUs += 150L * 10_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped, offUs, offCount); // baseline=30fps

        // Repeat 4 isolated abort -> full-rate recovery episodes: must NEVER disable monitoring!
        for (int ep = 0; ep < 4; ep++) {
            t += 10_000L; pos += 10_000L; rendered += 85L; dropped += 215L; offCount += 300L; offUs += 300L * (-80_000L);
            w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped, offUs, offCount);
            t += 5_000L; pos += 5_000L; rendered += 42L; dropped += 108L; offCount += 150L; offUs += 150L * (-80_000L);
            check(w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped, offUs, offCount).shouldRebuild(),
                    "isolated episode " + ep + " triggers rebuild");
            w.onRebuildAborted(t);
            check(!w.isDisabledForTitle(), "isolated abort " + ep + " must not disable watchdog");

            // Genuine recovery: re-anchor + 2 full-rate 30fps healthy windows clears failedRebuildRequests
            t += 10_000L; pos += 10_000L; rendered += 300L; offCount += 300L; offUs += 300L * 10_000L;
            w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped, offUs, offCount); // anchor
            t += 10_000L; pos += 10_000L; rendered += 300L; offCount += 300L; offUs += 300L * 10_000L;
            w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped, offUs, offCount); // full-rate #1
            t += 10_000L; pos += 10_000L; rendered += 300L; offCount += 300L; offUs += 300L * 10_000L;
            w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped, offUs, offCount); // full-rate #2 -> resets!

            // Advance past 2m base cooldown (would be 4m+ if failure streak hadn't reset)
            t += 2 * 60_000L; pos += 2 * 60_000L; rendered += 3600L; offCount += 3600L; offUs += 3600L * 10_000L;
            w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped, offUs, offCount);
        }
    }

    private static void verifyHighSpeedSevereDropTriggersRebuild() {
        DecoderHealthWatchdog w = new DecoderHealthWatchdog();
        w.onNewTitleInstalled(0L, false);
        long t = 10_000L;
        long pos = 20_000L;
        w.observe(t, true, false, pos, 2.0f, 25f, 500L, 0L); // anchor @ 2x
        t += 5_000L; pos += 10_000L;
        w.observe(t, true, false, pos, 2.0f, 25f, 750L, 0L); // baseline=25fps
        // At 2x, 22fps rendered + 28fps dropped (56% drop ratio) -> SEVERE_DROP_RATIO triggers
        t += 10_000L; pos += 20_000L;
        DecoderHealthWatchdog.Decision d1 = w.observe(t, true, false, pos, 2.0f, 25f, 970L, 280L);
        check(!d1.shouldRebuild() && d1.health == DecoderHealthWatchdog.Health.DEGRADED,
                "severe drop at 2x enters degraded confirmation");
        t += 5_000L; pos += 10_000L;
        DecoderHealthWatchdog.Decision d2 = w.observe(t, true, false, pos, 2.0f, 25f, 1080L, 420L);
        check(d2.shouldRebuild(), "second severe drop window at 2x triggers rebuild");
    }

    private static void verifySeekAndPauseDiscontinuityIgnored() {
        DecoderHealthWatchdog w = new DecoderHealthWatchdog();
        w.onNewTitleInstalled(0L, false);
        w.observe(10_000L, true, false, 10_000L, 1.0f, 30f, 300L, 0L);
        w.observe(15_000L, true, false, 15_000L, 1.0f, 30f, 450L, 0L); // baseline=30

        // User seeks forward by 5 minutes during the next window with few frames rendered
        DecoderHealthWatchdog.Decision d = w.observe(25_000L, true, false, 325_000L, 1.0f, 30f, 550L, 0L);
        check(!d.shouldRebuild() && d.health == DecoderHealthWatchdog.Health.CALIBRATING,
                "seek window discarded as calibrating");

        // Pause inside window (media position only advanced 2s over 10s wall time)
        d = w.observe(35_000L, true, false, 327_000L, 1.0f, 30f, 610L, 0L);
        check(!d.shouldRebuild() && d.health == DecoderHealthWatchdog.Health.CALIBRATING,
                "paused/stalled progress window discarded");

        // Explicit discontinuity resets streak
        w.onDiscontinuity(36_000L);
        check(!w.shouldSample(40_000L), "discontinuity defers next probe");
    }

    private static void verifyLowFpsContentNeverTriggers() {
        DecoderHealthWatchdog w = new DecoderHealthWatchdog();
        w.onNewTitleInstalled(0L, false);
        long t = 10_000L;
        long pos = 10_000L;
        long rendered = 100L;
        w.observe(t, true, false, pos, 1.0f, 30f, rendered, 0L); // even if container declares 30fps, dropRatio==0!
        for (int i = 0; i < 5; i++) {
            t += 15_000L; pos += 15_000L; rendered += 150L; // steady 10fps slideshow, 0 drops
            DecoderHealthWatchdog.Decision d = w.observe(t, true, false, pos, 1.0f, 30f, rendered, 0L);
            check(!d.shouldRebuild(), "10fps zero-drop slideshow never triggers rebuild");
        }
        check(w.getCurrentIntervalMs() == 15_000L, "low-fps stream caps at 15s interval");
    }

    private static void verifyRepeatedHealingOnLongMarathon() {
        DecoderHealthWatchdog w = new DecoderHealthWatchdog();
        w.onNewTitleInstalled(0L, false);
        long t = 10_000L;
        long pos = 10_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, 300L, 0L);
        t += 5_000L; pos += 5_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, 450L, 0L); // baseline 30

        // Cycle 1: degrades -> rebuilds -> recovers
        t += 10_000L; pos += 10_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, 540L, 210L);
        t += 5_000L; pos += 5_000L;
        check(w.observe(t, true, false, pos, 1.0f, 30f, 582L, 318L).shouldRebuild(), "cycle 1 rebuild");
        w.onRebuildInstalled(t + 500L);

        // Fresh decoder after rebuild: counters reset to 0 and render 30fps cleanly!
        t += 10_500L; pos += 10_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, 300L, 0L); // anchor
        t += 10_000L; pos += 10_000L;
        DecoderHealthWatchdog.Decision rec = w.observe(t, true, false, pos, 1.0f, 30f, 600L, 0L);
        check(!rec.shouldRebuild() && rec.health == DecoderHealthWatchdog.Health.HEALTHY,
                "post-rebuild recovery verified");

        // 60 minutes later on 8-hour marathon: degrades a second time -> heals again!
        t += 60 * 60_000L; pos += 60 * 60_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, 600L + 30L * 3600L, 0L);
        t += 15_000L; pos += 15_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, 600L + 30L * 3600L + 130L, 320L);
        t += 5_000L; pos += 5_000L;
        check(w.observe(t, true, false, pos, 1.0f, 30f, 600L + 30L * 3600L + 172L, 428L).shouldRebuild(),
                "cycle 2 heals again after cooldown on 8h marathon");
    }

    private static void verifyIneffectiveRebuildStopsLooping() {
        DecoderHealthWatchdog w = new DecoderHealthWatchdog();
        w.onNewTitleInstalled(0L, false);
        long t = 10_000L;
        long pos = 10_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, 300L, 0L);
        t += 5_000L; pos += 5_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, 450L, 0L); // baseline 30

        // Rebuild #1
        t += 10_000L; pos += 10_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, 540L, 210L);
        t += 5_000L; pos += 5_000L;
        check(w.observe(t, true, false, pos, 1.0f, 30f, 582L, 318L).shouldRebuild(), "first rebuild");
        w.onRebuildInstalled(t);

        // Post-rebuild #1 is STILL degraded (e.g. thermal throttle) -> cooldown escalates to 4 min
        t += 10_000L; pos += 10_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, 90L, 210L);
        t += 10_000L; pos += 10_000L;
        check(!w.observe(t, true, false, pos, 1.0f, 30f, 180L, 420L).shouldRebuild(),
                "cooldown escalated after ineffective rebuild 1");

        // Wait >4m escalated cooldown -> rebuild #2 triggers on the confirmed degraded window
        t += 5 * 60_000L; pos += 5 * 60_000L;
        check(w.observe(t, true, false, pos, 1.0f, 30f, 180L + 2700L, 420L + 6300L).shouldRebuild(),
                "second rebuild allowed after escalated cooldown");
        w.onRebuildInstalled(t);

        // Post-rebuild #2 STILL degraded -> permanently disabled for this title
        t += 10_000L; pos += 10_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, 90L, 210L);
        t += 10_000L; pos += 10_000L;
        check(!w.observe(t, true, false, pos, 1.0f, 30f, 180L, 420L).shouldRebuild(),
                "ineffective rebuild 2 disables auto-rebuild for title");
        check(w.isDisabledForTitle(), "watchdog disabled for title after 2 ineffective rebuilds");
        check(!w.shouldSample(t + 60 * 60_000L), "no further sampling once disabled for title");
    }

    private static void verifyLiveAndSuppressedNeverTrigger() {
        DecoderHealthWatchdog w = new DecoderHealthWatchdog();
        w.onNewTitleInstalled(0L, true);
        check(!w.shouldSample(100_000L), "live stream never sampled");

        w.onNewTitleInstalled(0L, false);
        DecoderHealthWatchdog.Decision d = w.observe(10_000L, true, true, 10_000L, 1.0f, 30f, 100L, 500L);
        check(!d.shouldRebuild(), "suppressed playback never triggers");
    }
}
