package com.xx.blbl.player;

import android.content.Context;
import android.content.SharedPreferences;
import com.xx.blbl.playback.SubtitleSelector;

/** Persists user subtitle ON/OFF choice and preferred language across episodes. */
public final class SubtitlePreferences {

    public static final String FILE = "BLBL";
    public static final String KEY_MODE = "subtitlePersistMode";
    public static final String KEY_PREFERRED_LAN = "subtitlePreferredLan";

    private SubtitlePreferences() {
    }

    public static int getMode(Context context) {
        if (context == null) return SubtitleSelector.MODE_UNSET;
        try {
            int v = prefs(context).getInt(KEY_MODE, SubtitleSelector.MODE_UNSET);
            return (v >= SubtitleSelector.MODE_UNSET && v <= SubtitleSelector.MODE_ON)
                    ? v : SubtitleSelector.MODE_UNSET;
        } catch (ClassCastException ignored) {
            return SubtitleSelector.MODE_UNSET;
        }
    }

    public static String getPreferredLan(Context context) {
        if (context == null) return "";
        try {
            String s = prefs(context).getString(KEY_PREFERRED_LAN, "");
            return s != null ? s : "";
        } catch (ClassCastException ignored) {
            return "";
        }
    }

    public static void saveExplicitOff(Context context) {
        if (context == null) return;
        prefs(context).edit().putInt(KEY_MODE, SubtitleSelector.MODE_OFF).apply();
    }

    public static void saveExplicitTrack(Context context, String lan) {
        if (context == null) return;
        SharedPreferences.Editor editor = prefs(context).edit()
                .putInt(KEY_MODE, SubtitleSelector.MODE_ON);
        if (lan != null && !lan.trim().isEmpty()) {
            editor.putString(KEY_PREFERRED_LAN, lan.trim());
        }
        editor.apply();
    }

    private static SharedPreferences prefs(Context context) {
        Context app = context.getApplicationContext();
        return (app != null ? app : context).getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }
}
