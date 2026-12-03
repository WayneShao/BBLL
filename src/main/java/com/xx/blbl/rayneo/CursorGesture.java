package com.xx.blbl.rayneo;

/** Recognizes only temple motion; pointer count transitions never become clicks. */
public final class CursorGesture {
    public interface Actions extends TapState.Actions {
        void beginScroll();
        void scroll(float dy);
    }
    private static final int IDLE = 0, ONE = 1, TWO = 2, SUPPRESSED = 3, HOVER = 4;
    private final TapState tap;
    private final Actions actions;
    private int phase;
    private float lastX, lastY, scrollStart;
    private boolean scrolling;

    public CursorGesture(TapState.Scheduler scheduler, Actions actions) {
        this.actions = actions;
        tap = new TapState(scheduler, actions);
    }

    // Action values follow MotionEvent; keeping this class Android-free allows race tests.
    public void event(int action, int count, float x, float y, long time) {
        if (action == 3) { cancel(); return; }
        if (action == 0 && count == 1) {
            phase = ONE;
            tap.down(time, x, y);
            return;
        }
        if (count > 2) { tap.cancel(); phase = SUPPRESSED; return; }
        if (action == 1) {
            if (phase == ONE) { tap.move(x, y); tap.up(time); }
            phase = IDLE;
            return;
        }
        if (phase == SUPPRESSED) return;
        if (action == 6) { tap.cancel(); phase = SUPPRESSED; return; }
        if (count == 2) {
            if (phase != TWO) {
                tap.cancel(); phase = TWO; scrolling = false;
                scrollStart = lastY = y;
                actions.beginScroll();
            } else if (action == 2) {
                if (!scrolling && Math.abs(y - scrollStart) > 8) scrolling = true;
                if (scrolling) { actions.scroll(y - lastY); lastY = y; }
            }
            return;
        }
        if (phase == TWO) { phase = SUPPRESSED; return; }
        if (action == 9) {
            tap.cancel(); phase = HOVER; lastX = x; lastY = y; return;
        }
        if (action == 2 && phase == ONE) tap.move(x, y);
        else if (action == 7) {
            tap.cancel();
            if (phase == HOVER) actions.move((x - lastX) * 0.7f, (y - lastY) * 0.7f);
            phase = HOVER; lastX = x; lastY = y;
        } else if (action == 10) cancel();
    }

    public boolean isMultiTouch() { return phase == TWO || phase == SUPPRESSED; }
    public void cancel() { tap.cancel(); phase = IDLE; scrolling = false; }
}
