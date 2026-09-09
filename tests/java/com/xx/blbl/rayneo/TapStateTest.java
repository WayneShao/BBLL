package com.xx.blbl.rayneo;

import java.util.ArrayList;
import java.util.List;

public final class TapStateTest {
    static final class Fixture implements TapState.Scheduler, TapState.Actions {
        long now;
        int clicks, backs, moves;
        final List<Runnable> jobs = new ArrayList<>();
        final List<Long> due = new ArrayList<>();
        final TapState state = new TapState(this, this);
        public void post(Runnable job, long delay) { jobs.add(job); due.add(now + delay); }
        public void remove(Runnable job) { int i = jobs.indexOf(job); if (i >= 0) { jobs.remove(i); due.remove(i); } }
        public void click() { clicks++; }
        public void back() { backs++; }
        public void move(float x, float y) { moves++; }
        void tick(long time) {
            now = time;
            for (int i = jobs.size() - 1; i >= 0; i--) if (due.get(i) <= now) {
                Runnable job = jobs.remove(i); due.remove(i); job.run();
            }
        }
        void down(long time) { tick(time); state.down(time, 10, 10); }
        void up(long time) { tick(time); state.up(time); }
        void check(int c, int b) { if (clicks != c || backs != b) throw new AssertionError(clicks + "/" + backs + " expected " + c + "/" + b); }
    }
    public static void main(String[] args) {
        Fixture f = new Fixture(); f.down(0); f.up(20); f.tick(339); f.check(0, 0); f.tick(340); f.check(1, 0);
        f = new Fixture(); f.down(0); f.up(20); f.down(280); f.up(310); f.tick(1000); f.check(0, 1);
        f = new Fixture(); f.down(0); f.up(20); f.state.cancel(); f.tick(1000); f.check(0, 0);
        f = new Fixture(); f.down(0); f.up(20); f.down(100); f.state.move(100, 10); f.up(150); f.tick(1000); f.check(0, 0);
        f = new Fixture(); f.state.up(20); f.tick(1000); f.check(0, 0);
        f = new Fixture(); f.down(0); f.up(20); f.state.up(21); f.tick(400); f.check(1, 0);
        f = new Fixture(); f.down(0); f.up(400); f.tick(1000); f.check(0, 0);
        f = new Fixture(); f.down(0); f.up(20); f.tick(400); f.down(500); f.up(520); f.tick(900); f.check(2, 0);
        Fixture oldWindow = new Fixture(); oldWindow.down(0); oldWindow.up(20); oldWindow.state.cancel();
        Fixture newWindow = new Fixture(); newWindow.down(30); newWindow.up(50); oldWindow.tick(1000); newWindow.tick(1000);
        oldWindow.check(0, 0); newWindow.check(1, 0);
        System.out.println("PASS: 9 gesture timing, cancellation and ownership scenarios");
    }
}
