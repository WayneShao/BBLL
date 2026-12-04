package com.xx.blbl.playback;

/**
 * Deterministic verification for {@link DecoderHealthWatchdog}.
 *
 * <p>Covers adaptive healthy backoff (30s -> 60s -> 120s), early slowdown tightening,
 * two-window confirmation for perceptible frame drops (like MT9655 30fps -> 8.7fps),
 * seek/pause discontinuity rejection, low-FPS slideshow immunity, repeated healing on
 * long marathons, and anti-loop backoff when a rebuild does not restore FPS.</p>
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
        check(!w.shouldSample(29_999L), "must not sample before initial 30s delay");
        check(w.shouldSample(30_000L), "must sample at 30s");

        // Anchor at t=30s
        t = 30_000L;
        long pos = 30_000L;
        long rendered = 900L;
        long dropped = 0L;
        DecoderHealthWatchdog.Decision d = w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped);
        check(!d.shouldRebuild(), "anchor does not rebuild");
        check(d.nextProbeDelayMs == 15_000L, "first baseline window is 15s");

        // Healthy window 1 (+15s @ 30fps) -> baseline=30fps, next=30s
        t += 15_000L; pos += 15_000L; rendered += 450L;
        d = w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped);
        check(!d.shouldRebuild() && d.health == DecoderHealthWatchdog.Health.HEALTHY, "healthy window 1");
        check(Math.abs(w.getBaselineFps() - 30.0f) < 0.2f, "baseline learned as 30fps");
        check(d.nextProbeDelayMs == 30_000L, "healthy streak 1 -> 30s");

        // Healthy window 2 (+30s @ 30fps) -> next=60s
        t += 30_000L; pos += 30_000L; rendered += 900L;
        d = w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped);
        check(d.health == DecoderHealthWatchdog.Health.HEALTHY && d.nextProbeDelayMs == 60_000L,
                "healthy streak 2 -> 60s");

        // Healthy window 3 (+60s @ 29.8fps) -> next=120s (minimal overhead)
        t += 60_000L; pos += 60_000L; rendered += 1788L;
        d = w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped);
        check(d.health == DecoderHealthWatchdog.Health.HEALTHY && d.nextProbeDelayMs == 120_000L,
                "healthy streak 3 -> 120s backoff");
        check(!w.shouldSample(t + 119_000L), "skips sampling during 120s backoff");

        // Mild slowdown (+120s @ 22fps = 73%) -> tightens to 30s, does NOT rebuild yet
        t += 120_000L; pos += 120_000L; rendered += 2640L;
        d = w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped);
        check(!d.shouldRebuild() && d.health == DecoderHealthWatchdog.Health.MILD_SLOWDOWN,
                "mild slowdown does not rebuild");
        check(d.nextProbeDelayMs == 30_000L, "mild slowdown tightens probe to 30s");

        // Perceptible degradation window 1 (+30s @ 10fps = 33%, like MT9655 at ~70min) -> confirm in 15s
        t += 30_000L; pos += 30_000L; rendered += 300L; dropped += 600L;
        d = w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped);
        check(!d.shouldRebuild() && d.health == DecoderHealthWatchdog.Health.DEGRADED,
                "first degraded window confirms before acting");
        check(d.nextProbeDelayMs == 15_000L, "confirmation delay is 15s");

        // Perceptible degradation window 2 (+15s @ 8.7fps) -> triggers seamless rebuild!
        t += 15_000L; pos += 15_000L; rendered += 130L; dropped += 320L;
        d = w.observe(t, true, false, pos, 1.0f, 30f, rendered, dropped);
        check(d.shouldRebuild(), "second consecutive degraded window triggers rebuild");
        check(!w.shouldSample(t + 60_000L), "sampling pauses while rebuild is in flight");
    }

    private static void verifySeekAndPauseDiscontinuityIgnored() {
        DecoderHealthWatchdog w = new DecoderHealthWatchdog();
        w.onNewTitleInstalled(0L, false);
        w.observe(30_000L, true, false, 30_000L, 1.0f, 30f, 900L, 0L);
        w.observe(45_000L, true, false, 45_000L, 1.0f, 30f, 1350L, 0L); // baseline=30

        // User seeks forward by 5 minutes during the next window with few frames rendered
        DecoderHealthWatchdog.Decision d = w.observe(75_000L, true, false, 375_000L, 1.0f, 30f, 1500L, 0L);
        check(!d.shouldRebuild() && d.health == DecoderHealthWatchdog.Health.CALIBRATING,
                "seek window discarded as calibrating");

        // Pause inside window (media position only advanced 5s over 30s wall time)
        d = w.observe(105_000L, true, false, 380_000L, 1.0f, 30f, 1650L, 0L);
        check(!d.shouldRebuild() && d.health == DecoderHealthWatchdog.Health.CALIBRATING,
                "paused/stalled progress window discarded");

        // Explicit discontinuity resets streak
        w.onDiscontinuity(106_000L);
        check(!w.shouldSample(110_000L), "discontinuity defers next probe");
    }

    private static void verifyLowFpsContentNeverTriggers() {
        DecoderHealthWatchdog w = new DecoderHealthWatchdog();
        w.onNewTitleInstalled(0L, false);
        long t = 30_000L;
        long pos = 30_000L;
        long rendered = 300L;
        w.observe(t, true, false, pos, 1.0f, 10f, rendered, 0L);
        for (int i = 0; i < 5; i++) {
            t += 30_000L; pos += 30_000L; rendered += 300L; // steady 10fps slideshow
            DecoderHealthWatchdog.Decision d = w.observe(t, true, false, pos, 1.0f, 10f, rendered, 0L);
            check(!d.shouldRebuild(), "10fps video never triggers rebuild");
        }
        check(w.getCurrentIntervalMs() == 120_000L, "low-fps stream also backs off to 120s");
    }

    private static void verifyRepeatedHealingOnLongMarathon() {
        DecoderHealthWatchdog w = new DecoderHealthWatchdog();
        w.onNewTitleInstalled(0L, false);
        long t = 30_000L;
        long pos = 30_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, 900L, 0L);
        t += 15_000L; pos += 15_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, 1350L, 0L); // baseline 30

        // Cycle 1: degrades -> rebuilds -> recovers
        t += 30_000L; pos += 30_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, 1650L, 400L);
        t += 15_000L; pos += 15_000L;
        check(w.observe(t, true, false, pos, 1.0f, 30f, 1780L, 650L).shouldRebuild(), "cycle 1 rebuild");
        w.onRebuildInstalled(t + 500L);

        // Fresh decoder after rebuild: counters reset to 0 and render 30fps cleanly!
        t += 30_500L; pos += 30_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, 900L, 0L); // anchor
        t += 30_000L; pos += 30_000L;
        DecoderHealthWatchdog.Decision rec = w.observe(t, true, false, pos, 1.0f, 30f, 1800L, 0L);
        check(!rec.shouldRebuild() && rec.health == DecoderHealthWatchdog.Health.HEALTHY,
                "post-rebuild recovery verified");

        // 60 minutes later on 8-hour marathon: degrades a second time -> heals again!
        t += 60 * 60_000L; pos += 60 * 60_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, 1800L + 30L * 3600L, 0L);
        t += 30_000L; pos += 30_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, 1800L + 30L * 3600L + 270L, 500L);
        t += 15_000L; pos += 15_000L;
        check(w.observe(t, true, false, pos, 1.0f, 30f, 1800L + 30L * 3600L + 390L, 800L).shouldRebuild(),
                "cycle 2 heals again after cooldown on 8h marathon");
    }

    private static void verifyIneffectiveRebuildStopsLooping() {
        DecoderHealthWatchdog w = new DecoderHealthWatchdog();
        w.onNewTitleInstalled(0L, false);
        long t = 30_000L;
        long pos = 30_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, 900L, 0L);
        t += 15_000L; pos += 15_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, 1350L, 0L); // baseline 30

        // Rebuild #1
        t += 30_000L; pos += 30_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, 1650L, 500L);
        t += 15_000L; pos += 15_000L;
        check(w.observe(t, true, false, pos, 1.0f, 30f, 1780L, 800L).shouldRebuild(), "first rebuild");
        w.onRebuildInstalled(t);

        // Post-rebuild #1 is STILL degraded (e.g. thermal throttle)
        t += 30_000L; pos += 30_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, 300L, 600L);
        t += 30_000L; pos += 30_000L;
        check(!w.observe(t, true, false, pos, 1.0f, 30f, 600L, 1200L).shouldRebuild(),
                "cooldown escalated after ineffective rebuild 1");

        // Wait >10m escalated cooldown -> rebuild #2 triggers on the confirmed degraded window
        t += 11 * 60_000L; pos += 11 * 60_000L;
        check(w.observe(t, true, false, pos, 1.0f, 30f, 600L + 6600L, 1200L + 13200L).shouldRebuild(),
                "second rebuild allowed after escalated cooldown");
        w.onRebuildInstalled(t);

        // Post-rebuild #2 STILL degraded -> permanently disabled for this title
        t += 30_000L; pos += 30_000L;
        w.observe(t, true, false, pos, 1.0f, 30f, 300L, 600L);
        t += 30_000L; pos += 30_000L;
        check(!w.observe(t, true, false, pos, 1.0f, 30f, 600L, 1200L).shouldRebuild(),
                "ineffective rebuild 2 disables auto-rebuild for title");
        check(w.isDisabledForTitle(), "watchdog disabled for title after 2 ineffective rebuilds");
        check(!w.shouldSample(t + 60 * 60_000L), "no further sampling once disabled for title");
    }

    private static void verifyLiveAndSuppressedNeverTrigger() {
        DecoderHealthWatchdog w = new DecoderHealthWatchdog();
        w.onNewTitleInstalled(0L, true);
        check(!w.shouldSample(100_000L), "live stream never sampled");

        w.onNewTitleInstalled(0L, false);
        DecoderHealthWatchdog.Decision d = w.observe(30_000L, true, true, 30_000L, 1.0f, 30f, 100L, 500L);
        check(!d.shouldRebuild(), "suppressed playback never triggers");
    }
}
