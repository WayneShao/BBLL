package com.xx.blbl.player;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Persists the independent player volume and the loudness-normalization toggle.
 *
 * <p>Both values live in the app-wide {@code BLBL} preferences file next to the
 * other playback switches ({@link IncognitoPreferences},
 * {@link SubtitlePreferences}), so a restart restores the user's listening
 * setup. Audio-only mode is deliberately session-scoped and is not stored
 * here: leaving a video must always bring pictures back.</p>
 */
public final class AudioControlPreferences {

    public static final String FILE = "BLBL";
    public static final String KEY_VOLUME_PERCENT = "playerVolumePercent";
    public static final String KEY_LOUDNESS_NORMALIZATION = "loudnessNormalization";

    public static final int DEFAULT_VOLUME_PERCENT = 100;
    public static final int MIN_VOLUME_PERCENT = 0;
    public static final int MAX_VOLUME_PERCENT = 100;

    private AudioControlPreferences() {
    }

    /** Player volume in percent, clamped to 0..100; defaults to 100. */
    public static int getVolumePercent(Context context) {
        if (context == null) {
            return DEFAULT_VOLUME_PERCENT;
        }
        try {
            return clampPercent(prefs(context).getInt(KEY_VOLUME_PERCENT, DEFAULT_VOLUME_PERCENT));
        } catch (ClassCastException ignored) {
            return DEFAULT_VOLUME_PERCENT;
        }
    }

    /** Stores the volume in percent after clamping it to 0..100. */
    public static void setVolumePercent(Context context, int percent) {
        if (context == null) {
            return;
        }
        prefs(context).edit().putInt(KEY_VOLUME_PERCENT, clampPercent(percent)).apply();
    }

    /** Player volume as a 0..1 fraction for the audio pipeline. */
    public static float getVolumeFraction(Context context) {
        return clampPercent(getVolumePercent(context)) / 100f;
    }

    /** Whether loudness normalization is enabled; defaults to off. */
    public static boolean isLoudnessNormalizationEnabled(Context context) {
        if (context == null) {
            return false;
        }
        try {
            return prefs(context).getBoolean(KEY_LOUDNESS_NORMALIZATION, false);
        } catch (ClassCastException ignored) {
            return false;
        }
    }

    public static void setLoudnessNormalizationEnabled(Context context, boolean enabled) {
        if (context == null) {
            return;
        }
        prefs(context).edit().putBoolean(KEY_LOUDNESS_NORMALIZATION, enabled).apply();
    }

    public static int clampPercent(int percent) {
        return Math.max(MIN_VOLUME_PERCENT, Math.min(MAX_VOLUME_PERCENT, percent));
    }

    private static SharedPreferences prefs(Context context) {
        Context app = context.getApplicationContext();
        return (app != null ? app : context).getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }
}
