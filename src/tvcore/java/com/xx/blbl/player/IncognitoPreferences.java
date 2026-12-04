package com.xx.blbl.player;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Persisted toggle for incognito playback ("无痕播放").
 *
 * <p>When enabled, the player suppresses Bilibili watch-progress heartbeats,
 * local history-resume updates, and title-bearing playback analytics.</p>
 */
public final class IncognitoPreferences {

    public static final String FILE = "BLBL";
    public static final String KEY_INCOGNITO = "incognitoPlayback";

    private IncognitoPreferences() {
    }

    public static boolean isEnabled(Context context) {
        if (context == null) {
            return false;
        }
        try {
            return prefs(context).getBoolean(KEY_INCOGNITO, false);
        } catch (ClassCastException ignored) {
            return false;
        }
    }

    public static void setEnabled(Context context, boolean enabled) {
        if (context == null) {
            return;
        }
        prefs(context).edit().putBoolean(KEY_INCOGNITO, enabled).apply();
    }

    public static boolean toggle(Context context) {
        boolean next = !isEnabled(context);
        setEnabled(context, next);
        return next;
    }

    private static SharedPreferences prefs(Context context) {
        Context app = context.getApplicationContext();
        return (app != null ? app : context).getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }
}
