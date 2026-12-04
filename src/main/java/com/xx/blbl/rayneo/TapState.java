package com.xx.blbl.rayneo;

/** Window-local gesture timing; independent of Android so event races can be tested. */
public final class TapState {
    public interface Scheduler {
        void post(Runnable task, long delayMillis);
        void remove(Runnable task);
    }
    public interface Actions {
        void click();
        void back();
        void move(float dx, float dy);
        default void longPressStart() { }
        default void longPressEnd() { }
    }
    public static final long DOUBLE_TAP_MS = 320;
    public static final long LONG_PRESS_MS = 450;
    private final Scheduler scheduler;
    private final Actions actions;
    private boolean down;
    private boolean moved;
    private boolean secondTap;
    private boolean longPressed;
    private long downTime;
    private long firstUp = -1;
    private float startX, startY, lastX, lastY;
    private Runnable pending;
    private Runnable pendingLongPress;

    public TapState(Scheduler scheduler, Actions actions) {
        this.scheduler = scheduler;
        this.actions = actions;
    }

    public void down(long time, float x, float y) {
        if (down) return;
        secondTap = pending != null && time >= firstUp && time - firstUp <= DOUBLE_TAP_MS;
        if (secondTap) removePending();
        down = true;
        moved = false;
        longPressed = false;
        downTime = time;
        startX = lastX = x;
        startY = lastY = y;
        if (!secondTap) {
            removePendingLongPress();
            pendingLongPress = new Runnable() {
                @Override public void run() {
                    if (pendingLongPress != this) return;
                    pendingLongPress = null;
                    if (down && !moved && !longPressed) {
                        longPressed = true;
                        removePending();
                        firstUp = -1;
                        actions.longPressStart();
                    }
                }
            };
            scheduler.post(pendingLongPress, LONG_PRESS_MS);
        }
    }

    public void move(float x, float y) {
        if (!down) return;
        float dx = (x - lastX) * 0.7f;
        float dy = (y - lastY) * 0.7f;
        lastX = x;
        lastY = y;
        float distX = Math.abs((x - startX) * 0.7f);
        float distY = Math.abs((y - startY) * 0.7f);
        if (longPressed) {
            // Allow minor temple finger tremor while holding 2x speed, cancel only on large swipe.
            if (distX > 24 || distY > 24) {
                endLongPress();
                moved = true;
            }
            return;
        }
        if (distX > 8 || distY > 8) {
            moved = true;
            removePendingLongPress();
            removePending();
            firstUp = -1;
        }
        if (dx != 0 || dy != 0) actions.move(dx, dy);
    }

    public void up(long time) {
        if (!down) return;
        down = false;
        removePendingLongPress();
        if (longPressed) {
            endLongPress();
            cancel();
            return;
        }
        if (moved || time < downTime || time - downTime > 300) {
            cancel();
            return;
        }
        if (secondTap && firstUp >= 0 && time - firstUp <= DOUBLE_TAP_MS) {
            cancel();
            actions.back();
            return;
        }
        removePending();
        secondTap = false;
        firstUp = time;
        pending = new Runnable() {
            @Override public void run() {
                if (pending != this) return;
                pending = null;
                firstUp = -1;
                if (!down) actions.click();
            }
        };
        scheduler.post(pending, DOUBLE_TAP_MS);
    }

    public boolean isLongPressed() {
        return longPressed;
    }

    public void cancel() {
        removePending();
        removePendingLongPress();
        endLongPress();
        down = moved = secondTap = false;
        firstUp = -1;
    }

    private void endLongPress() {
        if (longPressed) {
            longPressed = false;
            actions.longPressEnd();
        }
    }

    private void removePending() {
        if (pending != null) scheduler.remove(pending);
        pending = null;
    }

    private void removePendingLongPress() {
        if (pendingLongPress != null) scheduler.remove(pendingLongPress);
        pendingLongPress = null;
    }
}
