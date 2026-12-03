package com.xx.blbl.ui.view.seekpreview;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SeekPreviewPolicyTest {

    @Test
    public void newerRequestSupersedesTheOlderOne() {
        SeekPreviewPolicy policy = new SeekPreviewPolicy();
        SeekPreviewRequest first = policy.request(10);
        assertTrue(policy.isCurrent(first));
        SeekPreviewRequest second = policy.request(20);
        assertFalse(policy.isCurrent(first));
        assertTrue(policy.isCurrent(second));
    }

    @Test
    public void changingEpisodeInvalidatesEveryOutstandingRequest() {
        SeekPreviewPolicy policy = new SeekPreviewPolicy();
        long generation = policy.generation();
        SeekPreviewRequest request = policy.request(30);
        assertTrue(policy.isCurrent(request));

        long next = policy.newGeneration();
        assertEquals(generation + 1, next);
        assertFalse(policy.isCurrent(request));

        SeekPreviewRequest afterSwitch = policy.request(40);
        assertTrue(policy.isCurrent(afterSwitch));
        assertFalse(policy.isCurrent(request));
    }

    @Test
    public void nullAndForeignRequestsAreNeverCurrent() {
        SeekPreviewPolicy policy = new SeekPreviewPolicy();
        assertFalse(policy.isCurrent(null));
        SeekPreviewRequest request = policy.request(5);
        policy.newGeneration();
        assertFalse(policy.isCurrent(request));
    }

    @Test
    public void requestCarriesGenerationSequenceAndSeconds() {
        SeekPreviewPolicy policy = new SeekPreviewPolicy();
        SeekPreviewRequest first = policy.request(7);
        SeekPreviewRequest second = policy.request(8);
        assertEquals(policy.generation(), first.generation());
        assertEquals(policy.generation(), second.generation());
        assertEquals(7, first.seconds());
        assertEquals(8, second.seconds());
        assertTrue(second.sequence() > first.sequence());
    }
}
