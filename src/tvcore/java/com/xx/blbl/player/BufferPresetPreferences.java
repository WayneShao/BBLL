package com.xx.blbl.player;

import android.content.Context;
import android.content.SharedPreferences;
import com.xx.blbl.playback.BufferPreset;
import com.xx.blbl.playback.media3.PlaybackRuntimeConfig;

/**
 * Persists the user buffer preset and pushes it into the Media3 runtime config.
 *
 * <p>The stored value is the numeric {@link BufferPreset#getCode()}, so an old
 * or corrupt value degrades to {@link BufferPreset#BALANCED} instead of
 * breaking playback.</p>
 */
public final class BufferPresetPreferences {

    public static final String FILE = "BLBL";
    public static final String KEY_BUFFER_PRESET = "bufferPreset";

    private BufferPresetPreferences() {
    }

    public static BufferPreset load(Context context) {
        if (context == null) return BufferPreset.BALANCED;
        try {
            int code = prefs(context).getInt(KEY_BUFFER_PRESET, BufferPreset.BALANCED.getCode());
            return BufferPreset.fromCode(code);
        } catch (ClassCastException ignored) {
            return BufferPreset.BALANCED;
        }
    }

    public static void save(Context context, BufferPreset preset) {
        if (context == null || preset == null) return;
        prefs(context).edit().putInt(KEY_BUFFER_PRESET, preset.getCode()).apply();
    }

    /** Loads the stored preset and applies its thresholds to the next player. */
    public static void applyToRuntime(Context context) {
        BufferPreset preset = load(context);
        PlaybackRuntimeConfig.setBufferPresetMs(
                preset.getBufferForPlaybackMs(),
                preset.getBufferForPlaybackAfterRebufferMs());
    }

    private static SharedPreferences prefs(Context context) {
        Context app = context.getApplicationContext();
        return (app != null ? app : context).getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }
}
