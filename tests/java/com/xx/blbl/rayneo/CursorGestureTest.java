package com.xx.blbl.rayneo;

import java.util.ArrayList;
import java.util.List;

public final class CursorGestureTest {
    static final class Fixture implements TapState.Scheduler, CursorGesture.Actions {
        long now;
        int clicks, backs, moves, scrollStarts;
        float wheel;
        final List<Runnable> tasks = new ArrayList<>();
        final List<Long> deadlines = new ArrayList<>();
        final CursorGesture gesture = new CursorGesture(this, this);
        public void post(Runnable task, long delay) { tasks.add(task); deadlines.add(now + delay); }
        public void remove(Runnable task) { int i = tasks.indexOf(task); if (i >= 0) { tasks.remove(i); deadlines.remove(i); } }
        public void click() { clicks++; }
        public void back() { backs++; }
        public void move(float dx, float dy) { moves++; }
        public void beginScroll() { scrollStarts++; }
        public void scroll(float dy) { wheel += dy; }
        void event(int action, int count, float x, float y, long time) { now = time; gesture.event(action, count, x, y, time); }
        void tick(long time) {
            now = time;
            for (int i = tasks.size() - 1; i >= 0; i--) if (deadlines.get(i) <= time) { Runnable r = tasks.remove(i); deadlines.remove(i); r.run(); }
        }
        void check(boolean value) { if (!value) throw new AssertionError("click=" + clicks + " moves=" + moves + " wheel=" + wheel); }
    }
    public static void main(String[] args) {
        Fixture f = new Fixture(); f.event(0,1,10,10,0); f.event(1,1,10,10,10); f.tick(330); f.check(f.clicks == 1);
        f = new Fixture(); f.event(0,1,10,10,0); f.event(1,1,10,10,10); f.event(0,1,10,10,50); f.event(5,2,20,20,60); f.tick(500); f.check(f.clicks == 0);
        f = new Fixture(); f.event(0,1,10,10,0); f.event(5,2,20,20,10); f.event(2,2,20,-20,20); f.check(f.moves == 0 && f.wheel == -40 && f.scrollStarts == 1);
        f.event(6,2,20,-20,30); f.event(2,1,300,200,40); f.event(1,1,300,200,50); f.tick(500); f.check(f.moves == 0 && f.clicks == 0);
        f.event(0,1,100,100,600); f.event(2,1,120,100,610); f.event(1,1,120,100,620); f.check(f.moves == 1 && f.clicks == 0);
        f = new Fixture(); f.event(0,1,10,10,0); f.event(3,1,10,10,10); f.event(1,1,10,10,20); f.tick(500); f.check(f.clicks == 0);
        f = new Fixture(); f.event(7,1,10,10,0); f.event(7,1,20,10,10); f.event(1,1,20,10,20); f.tick(500); f.check(f.moves == 1 && f.clicks == 0);
        f = new Fixture(); f.event(0,1,10,10,0); f.event(5,2,20,20,10); f.event(2,2,20,23,20); f.check(f.wheel == 0); f.event(2,2,20,29,30); f.check(f.wheel == 9);
        f = new Fixture(); f.event(0,1,10,10,0); f.event(5,3,20,20,10); f.event(6,3,20,20,20); f.event(2,2,20,100,30); f.event(1,1,20,100,40); f.tick(500); f.check(f.wheel == 0 && f.clicks == 0);
        f = new Fixture(); f.event(9,1,10,10,0); f.event(7,1,20,10,10); f.event(10,1,20,10,20); f.tick(500); f.check(f.moves == 1 && f.clicks == 0);
        f = new Fixture(); f.event(0,1,100,100,0); f.event(2,1,108,100,10); f.event(1,1,150,100,20); f.tick(500); f.check(f.clicks == 0);
        System.out.println("PASS: 11 cursor/two-finger handoff and cancellation scenarios");
    }
}
