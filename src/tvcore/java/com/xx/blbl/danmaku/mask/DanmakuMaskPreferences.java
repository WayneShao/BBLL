package com.xx.blbl.danmaku.mask;

import android.content.Context;

/** Opt-in preference for portrait danmaku masking (default OFF). */
public final class DanmakuMaskPreferences {

    public static final String PREF_FILE = "BLBL";
    public static final String KEY_ENABLED = "dmMaskEnabled";

    private DanmakuMaskPreferences() {
    }

    public static boolean isEnabled(Context context) {
        if (context == null) return false;
        return context.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
                .getBoolean(KEY_ENABLED, false);
    }

    public static void setEnabled(Context context, boolean enabled) {
        if (context == null) return;
        context.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_ENABLED, enabled)
                .apply();
    }
}
