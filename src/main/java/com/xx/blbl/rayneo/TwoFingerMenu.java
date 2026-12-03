package com.xx.blbl.rayneo;

import android.view.MotionEvent;

/** Tracks physical pointer identities until the final release; scrolling is owned elsewhere. */
final class TwoFingerMenu {
    private int first = -1, second = -1;
    private float x1, y1, x2, y2;
    private long down;
    private boolean candidate, multi;

    boolean event(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            cancel();
            if (event.getPointerCount() != 1) return false;
            first = event.getPointerId(0); x1 = event.getX(); y1 = event.getY();
            down = event.getEventTime(); candidate = true;
        }
        if (first < 0) return false;
        if ((event.getFlags() & 0x20) != 0 || action == MotionEvent.ACTION_CANCEL
                || event.getPointerCount() > 2 || event.getEventTime() - down >= 500) candidate = false;
        if (action == MotionEvent.ACTION_POINTER_DOWN) {
            if (second != -1 || event.getPointerCount() != 2) candidate = false;
            else {
                int index = event.getActionIndex(); second = event.getPointerId(index);
                if (second == first) candidate = false;
                x2 = event.getX(index); y2 = event.getY(index); multi = true;
            }
        }
        for (int i = 0; i < event.getPointerCount(); i++) {
            int id = event.getPointerId(i);
            float x = id == first ? x1 : x2, y = id == first ? y1 : y2;
            if ((id != first && id != second) || Math.abs(event.getX(i) - x) > 8
                    || Math.abs(event.getY(i) - y) > 8) candidate = false;
        }
        if (action == MotionEvent.ACTION_UP) {
            boolean menu = multi && candidate && event.getEventTime() >= down;
            cancel(); return menu;
        }
        if (action == MotionEvent.ACTION_CANCEL) cancel();
        return false;
    }

    void cancel() { first = second = -1; candidate = multi = false; }
}
