package com.xx.blbl.playback.diagnostics;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/** Main-thread clock used by the production sampler. */
final class AndroidSamplerClock implements SamplerClock {

    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    public long elapsedRealtimeMs() {
        return SystemClock.elapsedRealtime();
    }

    @Override
    public void postDelayed(Runnable runnable, long delayMs) {
        handler.postDelayed(runnable, delayMs);
    }

    @Override
    public void removeCallbacks(Runnable runnable) {
        handler.removeCallbacks(runnable);
    }
}
