package com.xx.blbl.rayneo;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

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
    public void stationaryHoldTriggersLongPressStartAndEndWithoutClickOrBack() {
        FakeScheduler scheduler = new FakeScheduler();
        List<String> events = new ArrayList<>();
        TapState tap = new TapState(scheduler, new TapState.Actions() {
            @Override public void click() { events.add("click"); }
            @Override public void back() { events.add("back"); }
            @Override public void move(float dx, float dy) { }
            @Override public void longPressStart() { events.add("lp_start"); }
            @Override public void longPressEnd() { events.add("lp_end"); }
        });

        tap.down(0L, 100f, 100f);
        scheduler.advanceTo(TapState.LONG_PRESS_MS - 1);
        assertTrue(events.isEmpty());

        scheduler.advanceTo(TapState.LONG_PRESS_MS);
        assertEquals(List.of("lp_start"), events);
        assertTrue(tap.isLongPressed());

        // Minor temple finger tremor while holding must NOT break long press.
        tap.move(110f, 105f);
        assertTrue(tap.isLongPressed());

        tap.up(900L);
        assertFalse(tap.isLongPressed());
        scheduler.advanceTo(2000L);
        assertEquals(List.of("lp_start", "lp_end"), events);
    }

    @Test
    public void quickTapAndDoubleTapRemainUnchanged() {
        FakeScheduler scheduler = new FakeScheduler();
        List<String> events = new ArrayList<>();
        TapState tap = new TapState(scheduler, new TapState.Actions() {
            @Override public void click() { events.add("click"); }
            @Override public void back() { events.add("back"); }
            @Override public void move(float dx, float dy) { }
            @Override public void longPressStart() { events.add("lp_start"); }
            @Override public void longPressEnd() { events.add("lp_end"); }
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
    public void swipeBeforeThresholdCancelsLongPress() {
        FakeScheduler scheduler = new FakeScheduler();
        List<String> events = new ArrayList<>();
        TapState tap = new TapState(scheduler, new TapState.Actions() {
            @Override public void click() { events.add("click"); }
            @Override public void back() { events.add("back"); }
            @Override public void move(float dx, float dy) { }
            @Override public void longPressStart() { events.add("lp_start"); }
            @Override public void longPressEnd() { events.add("lp_end"); }
        });

        tap.down(0L, 50f, 50f);
        tap.move(90f, 50f);
        scheduler.advanceTo(1000L);
        tap.up(1000L);
        assertTrue(events.isEmpty());
    }
}
