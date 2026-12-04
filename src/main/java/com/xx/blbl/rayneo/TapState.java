package com.xx.blbl.rayneo;

/**
 * Window-local gesture timing; independent of Android so event races can be tested.
 *
 * <p>RayNeo X3 Pro reserves temple long-press for the system Quick Settings panel.
 * Contacts lasting longer than the tap threshold (and their release) must therefore
 * produce no app action, and a held second contact must cancel any pending first tap.</p>
 */
public final class TapState {
    public interface Scheduler {
        void post(Runnable task, long delayMillis);
        void remove(Runnable task);
    }
    public interface Actions {
        void click();
        void back();
        void move(float dx, float dy);
    }
    public static final long TAP_MAX_MS = 300;
    public static final long DOUBLE_TAP_MS = 320;
    private final Scheduler scheduler;
    private final Actions actions;
    private boolean down;
    private boolean moved;
    private boolean secondTap;
    private long downTime;
    private long firstUp = -1;
    private float startX, startY, lastX, lastY;
    private Runnable pending;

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
        downTime = time;
        startX = lastX = x;
        startY = lastY = y;
    }

    public void move(float x, float y) {
        if (!down) return;
        float dx = (x - lastX) * 0.7f;
        float dy = (y - lastY) * 0.7f;
        lastX = x;
        lastY = y;
        if (Math.abs((x - startX) * 0.7f) > 8 || Math.abs((y - startY) * 0.7f) > 8) {
            moved = true;
            removePending();
            firstUp = -1;
        }
        if (dx != 0 || dy != 0) actions.move(dx, dy);
    }

    public void up(long time) {
        if (!down) return;
        down = false;
        if (moved || time < downTime || time - downTime > TAP_MAX_MS) {
            cancel();
            return;
        }
        if (secondTap) {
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

    public void cancel() {
        removePending();
        down = moved = secondTap = false;
        firstUp = -1;
    }

    private void removePending() {
        if (pending != null) scheduler.remove(pending);
        pending = null;
    }
}
