package com.xx.blbl.playback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;
import org.junit.Test;

/** Pure-JVM tests for the per-network VOD CDN route penalty table. */
public class VodRouteHealthTest {

    private static final String VIDEO_A = "https://upos-a.example/v.m4s?token=1";
    private static final String VIDEO_B = "https://upos-b.example/v.m4s?token=1";
    private static final String VIDEO_C = "https://upos-c.example/v.m4s?token=1";
    private static final String AUDIO_X = "https://audio-x.example/a.m4s?token=1";
    private static final String AUDIO_Y = "https://audio-y.example/a.m4s?token=1";

    private static final class FakeClock implements VodRouteHealth.Clock {
        long now;

        @Override
        public long nowMs() {
            return now;
        }
    }

    @Test
    public void hostOfExtractsHostWithoutSchemePortOrUserInfo() {
        assertEquals("upos-sz-mirrorcos.bilivideo.com",
                VodRouteHealth.hostOf("https://upos-sz-mirrorcos.bilivideo.com/upgcx/a.m4s?x=1"));
        assertEquals("upos.example", VodRouteHealth.hostOf("http://user:pw@upos.example:8080/a.m4s"));
        assertEquals("upos.example", VodRouteHealth.hostOf("upos.example/a.m4s"));
        assertEquals("upos.example", VodRouteHealth.hostOf("https://UPOS.example/a.m4s"));
        assertEquals("", VodRouteHealth.hostOf(null));
        assertEquals("", VodRouteHealth.hostOf(""));
    }

    @Test
    public void emptyNetworkKeyDisablesTheMechanism() {
        FakeClock clock = new FakeClock();
        VodRouteHealth health = new VodRouteHealth(clock);

        health.recordRecovered("", VIDEO_A, AUDIO_X, VIDEO_B, AUDIO_X);
        assertEquals(0, health.size());
        assertFalse(health.hasObservations(""));
        assertFalse(health.isPenalized("", VIDEO_A, AUDIO_X));

        List<String> ordered = health.orderCandidates("", Arrays.asList(VIDEO_A, VIDEO_B), AUDIO_X);
        assertEquals(Arrays.asList(VIDEO_A, VIDEO_B), ordered);
    }

    @Test
    public void recoveredPairPenalizesFailedRouteForTtl() {
        FakeClock clock = new FakeClock();
        VodRouteHealth health = new VodRouteHealth(clock);

        health.recordRecovered("wifi", VIDEO_A, AUDIO_X, VIDEO_B, AUDIO_X);
        assertTrue(health.hasObservations("wifi"));
        assertTrue(health.isPenalized("wifi", VIDEO_A, AUDIO_X));
        assertFalse("the recovered pair must be cleared", health.isPenalized("wifi", VIDEO_B, AUDIO_X));
        assertEquals(1, health.size());

        clock.now = VodRouteHealth.PENALTY_TTL_MS - 1L;
        assertTrue(health.isPenalized("wifi", VIDEO_A, AUDIO_X));

        clock.now = VodRouteHealth.PENALTY_TTL_MS;
        assertFalse("penalty must expire at the TTL boundary", health.isPenalized("wifi", VIDEO_A, AUDIO_X));
        assertEquals(0, health.size());
    }

    @Test
    public void observationsAreScopedPerNetwork() {
        FakeClock clock = new FakeClock();
        VodRouteHealth health = new VodRouteHealth(clock);

        health.recordRecovered("wifi", VIDEO_A, AUDIO_X, VIDEO_B, AUDIO_X);
        assertTrue(health.isPenalized("wifi", VIDEO_A, AUDIO_X));
        assertFalse(health.isPenalized("mobile", VIDEO_A, AUDIO_X));
        assertFalse(health.hasObservations("mobile"));
    }

    @Test
    public void orderCandidatesRotatesHealthyPairToFrontAndKeepsEveryUrl() {
        FakeClock clock = new FakeClock();
        VodRouteHealth health = new VodRouteHealth(clock);
        // a+x failed, then b+x delivered sustained playback.
        health.recordRecovered("wifi", VIDEO_A, AUDIO_X, VIDEO_B, AUDIO_X);

        List<String> ordered = health.orderCandidates(
                "wifi", Arrays.asList(VIDEO_A, VIDEO_B, VIDEO_C), AUDIO_X);
        assertEquals(Arrays.asList(VIDEO_B, VIDEO_A, VIDEO_C), ordered);
        assertEquals(3, ordered.size());
        assertTrue(ordered.containsAll(Arrays.asList(VIDEO_A, VIDEO_B, VIDEO_C)));

        // A different audio peer means the old penalty no longer applies.
        List<String> otherPeer = health.orderCandidates(
                "wifi", Arrays.asList(VIDEO_A, VIDEO_B, VIDEO_C), AUDIO_Y);
        assertEquals(VIDEO_A, otherPeer.get(0));

        // Unknown network falls back to the original order.
        List<String> otherNetwork = health.orderCandidates(
                "mobile", Arrays.asList(VIDEO_A, VIDEO_B, VIDEO_C), AUDIO_X);
        assertEquals(VIDEO_A, otherNetwork.get(0));
    }

    @Test
    public void recordRecoveredWithSamePairIsANoOp() {
        FakeClock clock = new FakeClock();
        VodRouteHealth health = new VodRouteHealth(clock);

        health.recordRecovered("wifi", VIDEO_A, AUDIO_X, VIDEO_A, AUDIO_X);
        assertEquals(0, health.size());
        assertFalse(health.isPenalized("wifi", VIDEO_A, AUDIO_X));
    }

    @Test
    public void tableIsBoundedAndClearResetsEverything() {
        FakeClock clock = new FakeClock();
        VodRouteHealth health = new VodRouteHealth(clock);

        for (int i = 0; i < 40; i++) {
            health.recordRecovered("wifi",
                    "https://video-" + i + ".example/v.m4s", AUDIO_X,
                    "https://ok.example/v.m4s", AUDIO_X);
        }
        assertEquals(VodRouteHealth.MAX_ENTRIES, health.size());

        health.clear();
        assertEquals(0, health.size());
        assertFalse(health.hasObservations("wifi"));
    }
}
