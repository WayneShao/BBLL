package com.xx.blbl.rayneo;

import android.graphics.Canvas;
import android.os.Build;
import android.util.Log;
import android.view.View;

/** Reuses the existing root and its layout/input behavior; only its draw boundary changes. */
public final class HardwareMirror {
    public interface Content { void rayneoDrawContent(Canvas canvas); }
    private static final int STATE_TAG = 0x7e00bb02;
    private static final int MODE_TAG = 0x7e00bb03;
    private HardwareMirror() { }

    public static boolean active(View source) {
        if (!(source instanceof Content) || Build.VERSION.SDK_INT < 29) return false;
        Object selected = source.getTag(MODE_TAG);
        if (!(selected instanceof Boolean)) {
            selected = RayNeoRuntime.enabled(source.getContext())
                    && source.getContext().getSharedPreferences("rayneo_adaptation", 0).getBoolean("hardware_mirror", true);
            // Controller installation and drawing must use the same choice for this root's lifetime.
            source.setTag(MODE_TAG, selected);
        }
        return (Boolean) selected;
    }

    public static boolean draw(View source, Canvas canvas) {
        if (!active(source)) return false;
        State state = (State) source.getTag(STATE_TAG);
        if (state == null) {
            state = new State(source); source.setTag(STATE_TAG, state);
            source.addOnAttachStateChangeListener(state);
            Log.i("BBLLHardwareMirror", "installed source=" + source.getClass().getName()
                    + " width=" + source.getWidth() + " hardware=" + canvas.isHardwareAccelerated());
        }
        state.drawing.draw(canvas, source.getWidth()/2, source.getHeight(), state);
        return true;
    }

    public static long getRecordings(View source) {
        State state = (State) source.getTag(STATE_TAG);
        return state == null ? 0 : state.drawing.recordings;
    }

    public static long getSoftwareRecordings(View source) {
        State state = (State) source.getTag(STATE_TAG);
        return state == null ? 0 : state.drawing.softwareRecordings;
    }

    private static final class State implements View.OnAttachStateChangeListener, StereoDraw.Content {
        final View source;
        final StereoDraw drawing = new StereoDraw();
        State(View source) { this.source = source; }
        @Override public void draw(Canvas canvas) { ((Content) source).rayneoDrawContent(canvas); }
        @Override public void onViewAttachedToWindow(View view) { }
        @Override public void onViewDetachedFromWindow(View view) {
            drawing.release();
            if (view.getTag(STATE_TAG) == this) view.setTag(STATE_TAG, null);
            view.removeOnAttachStateChangeListener(this);
        }
    }
}
