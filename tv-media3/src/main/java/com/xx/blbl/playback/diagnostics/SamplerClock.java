package com.xx.blbl.playback.diagnostics;

/** Clock and scheduling seam so sampling can be tested without real time. */
public interface SamplerClock {

    long elapsedRealtimeMs();

    void postDelayed(Runnable runnable, long delayMs);

    void removeCallbacks(Runnable runnable);
}
