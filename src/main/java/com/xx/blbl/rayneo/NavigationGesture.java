package com.xx.blbl.rayneo;

/** One direction per completed temple contact or hover session; never emits on cancel. */
public final class NavigationGesture {
    private static final int NONE = 0, TOUCH = 1, HOVER = 2, SUPPRESSED = 3;
    private int phase;
    private float startX, startY, lastX, lastY;

    public int event(int action, int count, float x, float y) {
        if (action == 3) { cancel(); return 0; }
        if (action == 0 && count == 1) { start(TOUCH, x, y); return 0; }
        if (count != 1 || action == 6) { phase = SUPPRESSED; return 0; }
        if (phase == SUPPRESSED) {
            if (action == 1 || action == 10) cancel();
            return 0;
        }
        if (action == 9) { start(HOVER, x, y); return 0; }
        if (action == 7 && phase != HOVER) { start(HOVER, x, y); return 0; }
        if ((action == 2 && phase == TOUCH) || (action == 7 && phase == HOVER)) {
            lastX = x; lastY = y; return 0;
        }
        if ((action == 1 && phase == TOUCH) || (action == 10 && phase == HOVER)) {
            if (phase == TOUCH) { lastX = x; lastY = y; }
            // EXIT coordinates may already be clipped to a different window; use the last move.
            float dx = (lastX - startX) * 0.7f, dy = (lastY - startY) * 0.7f;
            cancel();
            if (Math.max(Math.abs(dx), Math.abs(dy)) <= 8) return 0;
            // Android DPAD_LEFT=21, RIGHT=22, UP=19, DOWN=20.
            return Math.abs(dx) >= Math.abs(dy) ? (dx > 0 ? 22 : 21) : (dy > 0 ? 20 : 19);
        }
        return 0;
    }
    private void start(int value, float x, float y) { phase = value; startX = lastX = x; startY = lastY = y; }
    public void cancel() { phase = NONE; startX = lastX = startY = lastY = 0; }
}
