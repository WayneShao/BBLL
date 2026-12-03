package com.xx.blbl.network.chat;

import android.os.Handler;
import android.os.Looper;

/**
 * Delivers heartbeat ticks on the Android main looper, matching the timing the
 * original controller relied on.
 */
final class AndroidHeartbeatScheduler implements WebSocketEcho.HeartbeatScheduler {

    private final Handler handler;

    AndroidHeartbeatScheduler() {
        this(new Handler(Looper.getMainLooper()));
    }

    AndroidHeartbeatScheduler(Handler handler) {
        this.handler = handler;
    }

    @Override
    public void schedule(Runnable task, long delayMillis) {
        handler.postDelayed(task, delayMillis);
    }

    @Override
    public void cancel(Runnable task) {
        handler.removeCallbacks(task);
    }
}
