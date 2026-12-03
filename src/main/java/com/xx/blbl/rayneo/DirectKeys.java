package com.xx.blbl.rayneo;

import android.app.Instrumentation;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.KeyEvent;

/** Serial ordinary-app input injection. Never blocks the UI thread or adopts shell permissions. */
public final class DirectKeys {
    public interface Owner {
        void cancelKey(KeyEvent event);
        void failed();
        default void completed(int code) { }
    }
    private final Owner owner;
    private final Handler main = new Handler(Looper.getMainLooper());
    private HandlerThread thread;
    private Handler worker;
    private volatile int generation;
    private volatile int lifetime;
    private int queued;

    public DirectKeys(Owner owner) { this.owner = owner; }

    public synchronized void send(final int code) {
        if (queued >= 4) return;
        if (thread == null) {
            thread = new HandlerThread("BBLL-TV-keys"); thread.start();
            worker = new Handler(thread.getLooper());
        }
        final int token = generation;
        final int epoch = lifetime;
        queued++;
        worker.post(new Runnable() {
            @Override public void run() {
                if (generation != token) return;
                final long downTime = SystemClock.uptimeMillis();
                boolean downSent = false, upSent = false;
                try {
                    Instrumentation instrumentation = new Instrumentation();
                    if (generation != token) return;
                    instrumentation.sendKeySync(new KeyEvent(downTime, downTime, KeyEvent.ACTION_DOWN, code, 0));
                    downSent = true;
                    if (generation != token) return;
                    instrumentation.sendKeySync(new KeyEvent(downTime, SystemClock.uptimeMillis(), KeyEvent.ACTION_UP, code, 0));
                    upSent = true;
                    main.post(new Runnable() { public void run() {
                        if (generation == token && lifetime == epoch) owner.completed(code);
                    } });
                    if (WindowInput.isTracing()) Log.d("BBLLRayNeoInput", "injected key=" + code + " uid=" + android.os.Process.myUid());
                } catch (RuntimeException error) {
                    Log.e("BBLLRayNeoInput", "Key injection failed: " + code, error);
                    main.post(new Runnable() { public void run() { if (generation == token && lifetime == epoch) owner.failed(); } });
                } finally {
                    if (downSent && !upSent) {
                        final KeyEvent cancel = new KeyEvent(downTime, SystemClock.uptimeMillis(), KeyEvent.ACTION_UP, code, 0, 0, -1, 0, KeyEvent.FLAG_CANCELED);
                        main.post(new Runnable() { public void run() { if (lifetime == epoch) owner.cancelKey(cancel); } });
                    }
                    synchronized (DirectKeys.this) { if (generation == token) queued--; }
                }
            }
        });
    }

    public synchronized void cancel() {
        generation++; queued = 0;
        if (worker != null) worker.removeCallbacksAndMessages(null);
        // A Binder injection already in flight finishes naturally; queued keys are discarded.
    }
    public synchronized void close() {
        lifetime++;
        cancel();
        if (thread != null) thread.quitSafely();
        worker = null; thread = null;
        main.removeCallbacksAndMessages(null);
    }
}
