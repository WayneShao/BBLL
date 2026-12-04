package com.xx.blbl.rayneo;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * Verifies the RayNeo X3 Pro temple long-press prohibition:
 * stationary holds (and their release) must NEVER trigger click, back, or any app action,
 * and a held second contact must cancel any pending first tap.
 */
public class TapStateLongPressTest {

    private static final class FakeScheduler implements TapState.Scheduler {
        final List<Entry> entries = new ArrayList<>();
        long now = 0L;

        static final class Entry {
            final Runnable task;
            final long runAt;
            Entry(Runnable task, long runAt) {
                this.task = task;
                this.runAt = runAt;
            }
        }

        @Override public void post(Runnable task, long delayMillis) {
            entries.add(new Entry(task, now + delayMillis));
        }

        @Override public void remove(Runnable task) {
            entries.removeIf(e -> e.task == task);
        }

        void advanceTo(long target) {
            while (true) {
                Entry next = null;
                for (Entry e : entries) {
                    if (e.runAt <= target && (next == null || e.runAt < next.runAt)) {
                        next = e;
                    }
                }
                if (next == null) break;
                entries.remove(next);
                now = next.runAt;
                next.task.run();
            }
            now = target;
        }
    }

    @Test
    public void templeStationaryHoldAndReleaseProducesNoAppAction() {
        FakeScheduler scheduler = new FakeScheduler();
        List<String> events = new ArrayList<>();
        TapState tap = new TapState(scheduler, new TapState.Actions() {
            @Override public void click() { events.add("click"); }
            @Override public void back() { events.add("back"); }
            @Override public void move(float dx, float dy) { }
        });

        for (long holdMs : new long[]{301L, 450L, 1000L}) {
            events.clear();
            long start = scheduler.now;
            tap.down(start, 100f, 100f);
            scheduler.advanceTo(start + holdMs);
            assertTrue("holding for " + holdMs + "ms must not fire app actions", events.isEmpty());
            tap.up(start + holdMs);
            scheduler.advanceTo(start + holdMs + 1000L);
            assertTrue("releasing after " + holdMs + "ms hold must not fire click/back", events.isEmpty());
        }
    }

    @Test
    public void secondTapLongHoldCancelsPendingFirstTapWithoutClickOrBack() {
        FakeScheduler scheduler = new FakeScheduler();
        List<String> events = new ArrayList<>();
        TapState tap = new TapState(scheduler, new TapState.Actions() {
            @Override public void click() { events.add("click"); }
            @Override public void back() { events.add("back"); }
            @Override public void move(float dx, float dy) { }
        });

        tap.down(0L, 50f, 50f);
        tap.up(80L);
        scheduler.advanceTo(150L);
        tap.down(150L, 50f, 50f);
        scheduler.advanceTo(600L);
        assertTrue("pending first tap must be canceled while second contact is held", events.isEmpty());
        tap.up(600L);
        scheduler.advanceTo(1500L);
        assertTrue("releasing held second contact must trigger neither click nor back", events.isEmpty());
    }

    @Test
    public void quickTapAndDoubleTapRemainUnchanged() {
        FakeScheduler scheduler = new FakeScheduler();
        List<String> events = new ArrayList<>();
        TapState tap = new TapState(scheduler, new TapState.Actions() {
            @Override public void click() { events.add("click"); }
            @Override public void back() { events.add("back"); }
            @Override public void move(float dx, float dy) { }
        });

        tap.down(0L, 50f, 50f);
        tap.up(100L);
        scheduler.advanceTo(100L + TapState.DOUBLE_TAP_MS);
        assertEquals(List.of("click"), events);

        events.clear();
        scheduler.now = 1000L;
        tap.down(1000L, 50f, 50f);
        tap.up(1080L);
        tap.down(1200L, 50f, 50f);
        tap.up(1260L);
        scheduler.advanceTo(2000L);
        assertEquals(List.of("back"), events);
    }

    @Test
    public void swipeProducesNeitherClickNorBack() {
        FakeScheduler scheduler = new FakeScheduler();
        List<String> events = new ArrayList<>();
        TapState tap = new TapState(scheduler, new TapState.Actions() {
            @Override public void click() { events.add("click"); }
            @Override public void back() { events.add("back"); }
            @Override public void move(float dx, float dy) { }
        });

        tap.down(0L, 50f, 50f);
        tap.move(90f, 50f);
        scheduler.advanceTo(1000L);
        tap.up(1000L);
        assertTrue(events.isEmpty());
    }

    @Test
    public void realisticHumanDoubleTapWhereSecondUpExceedsWindowStillTriggersBack() {
        FakeScheduler scheduler = new FakeScheduler();
        List<String> events = new ArrayList<>();
        TapState tap = new TapState(scheduler, new TapState.Actions() {
            @Override public void click() { events.add("click"); }
            @Override public void back() { events.add("back"); }
            @Override public void move(float dx, float dy) { }
        });

        // Tap 1: 0..100ms; Tap 2 down at 320ms (220ms gap <= 320ms), up at 440ms (120ms tap <= 300ms,
        // even though 440 - 100 = 340ms > DOUBLE_TAP_MS). Must trigger back, never misfire click.
        tap.down(0L, 50f, 50f);
        scheduler.advanceTo(100L);
        tap.up(100L);
        scheduler.advanceTo(320L);
        tap.down(320L, 50f, 50f);
        scheduler.advanceTo(440L);
        tap.up(440L);
        scheduler.advanceTo(1200L);
        assertEquals(List.of("back"), events);
    }
}
