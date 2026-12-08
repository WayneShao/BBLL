package com.xx.blbl.player.skip;

import android.content.Context;
import android.content.SharedPreferences;
import com.xx.blbl.R;
import com.xx.blbl.playback.skip.SkipSegmentTracker;

/** Persisted modes for official bangumi OP/ED skip and optional UGC SponsorBlock. */
public final class SkipPreferences {

    public static final String FILE = "BLBL";
    public static final String KEY_OPED_MODE = "skipOpEdMode";
    public static final String KEY_SPONSORBLOCK_MODE = "sponsorBlockMode";
    public static final String KEY_SPONSORBLOCK_SERVER_URL = "sponsorBlockServerUrl";

    private SkipPreferences() {
    }

    public static int getOpEdMode(Context context) {
        return readMode(context, KEY_OPED_MODE, SkipSegmentTracker.MODE_PROMPT);
    }

    public static void setOpEdMode(Context context, int mode) {
        if (context == null) return;
        prefs(context).edit().putInt(KEY_OPED_MODE, sanitize(mode)).apply();
    }

    public static int getSponsorBlockMode(Context context) {
        return readMode(context, KEY_SPONSORBLOCK_MODE, SkipSegmentTracker.MODE_OFF);
    }

    public static void setSponsorBlockMode(Context context, int mode) {
        if (context == null) return;
        prefs(context).edit().putInt(KEY_SPONSORBLOCK_MODE, sanitize(mode)).apply();
    }

    /**
     * Raw stored server URL. Always normalized: {@code ""} means "use the
     * built-in mirrors", an invalid stored value also degrades to {@code ""}.
     */
    public static String getSponsorBlockServerUrl(Context context) {
        if (context == null) return "";
        String raw;
        try {
            raw = prefs(context).getString(KEY_SPONSORBLOCK_SERVER_URL, "");
        } catch (ClassCastException ignored) {
            return "";
        }
        String normalized = SponsorBlockClient.normalizeServerUrl(raw);
        return normalized != null ? normalized : "";
    }

    public static void setSponsorBlockServerUrl(Context context, String raw) {
        if (context == null) return;
        String normalized = SponsorBlockClient.normalizeServerUrl(raw);
        String stored = normalized != null ? normalized : "";
        prefs(context).edit().putString(KEY_SPONSORBLOCK_SERVER_URL, stored).apply();
    }

    public static int sanitize(int mode) {
        return (mode >= SkipSegmentTracker.MODE_OFF && mode <= SkipSegmentTracker.MODE_AUTO)
                ? mode : SkipSegmentTracker.MODE_OFF;
    }

    public static String formatMenuSummary(Context context) {
        if (context == null) return "";
        int opEd = getOpEdMode(context);
        int sb = getSponsorBlockMode(context);
        if (opEd == SkipSegmentTracker.MODE_OFF && sb == SkipSegmentTracker.MODE_OFF) {
            return context.getString(R.string.skip_mode_off);
        }
        if (sb == SkipSegmentTracker.MODE_OFF) {
            return modeShortLabel(context, opEd);
        }
        if (opEd == SkipSegmentTracker.MODE_OFF) {
            return modeShortLabel(context, sb);
        }
        return modeShortLabel(context, opEd) + " / " + modeShortLabel(context, sb);
    }

    public static String modeShortLabel(Context context, int mode) {
        switch (sanitize(mode)) {
            case SkipSegmentTracker.MODE_AUTO:
                return context.getString(R.string.skip_mode_auto);
            case SkipSegmentTracker.MODE_PROMPT:
                return context.getString(R.string.skip_mode_prompt);
            default:
                return context.getString(R.string.skip_mode_off);
        }
    }

    private static int readMode(Context context, String key, int defValue) {
        if (context == null) return defValue;
        try {
            return sanitize(prefs(context).getInt(key, defValue));
        } catch (ClassCastException ignored) {
            return defValue;
        }
    }

    private static SharedPreferences prefs(Context context) {
        Context app = context.getApplicationContext();
        return (app != null ? app : context).getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }
}
