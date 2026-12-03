package com.xx.blbl.rayneo;

/** A stationary temple tap enters with the current mode, regardless of pointer position. */
public final class ModeConfirmGate {
    private float x, y;
    private boolean moved;
    public void move(float dx, float dy) {
        x += dx; y += dy;
        if (Math.max(Math.abs(x), Math.abs(y)) > 8) moved = true;
    }
    public void markMoved() { moved = true; }
    public boolean unchanged() { return !moved; }
    public void reset() { x = y = 0; moved = false; }
}
