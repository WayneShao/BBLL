package com.xx.blbl.danmaku;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * The rolling-type switch and the density cap owned by this feature.
 *
 * <p>Both values live in the app's existing {@code BLBL} preferences file, next
 * to {@code dmAllowTop} and {@code dmAllowBottom}.  The shipped defaults are
 * "rolling on" and "no density cap", which reproduce the previous rendering
 * exactly: the data filter list stays a single {@code TypeFilter} that only
 * rejects the two centre modes the existing switches already control.</p>
 *
 * <p>Reads are defensive.  A value written by an older build, or by hand, may
 * be out of range or of the wrong type; an unusable value falls back to the
 * default instead of breaking playback setup.</p>
 */
public final class DanmakuDisplayOptions {

    public static final String FILE = "BLBL";
    public static final String KEY_ALLOW_SCROLL = "dmAllowScroll";
    public static final String KEY_DENSITY_LEVEL = "dmDensityLevel";

    /** No cap; this is the shipped default. */
    public static final int DENSITY_UNLIMITED = 0;
    /** One rolling entry per visible lane. */
    public static final int DENSITY_LOOSE = 1;
    /** Up to two rolling entries per visible lane. */
    public static final int DENSITY_STANDARD = 2;
    /** Up to three rolling entries per visible lane. */
    public static final int DENSITY_DENSE = 3;

    private static final int[] DENSITY_VALUES = {
            DENSITY_UNLIMITED, DENSITY_LOOSE, DENSITY_STANDARD, DENSITY_DENSE,
    };

    private final boolean allowScroll;
    private final int densityLevel;

    public DanmakuDisplayOptions(boolean allowScroll, int densityLevel) {
        this.allowScroll = allowScroll;
        this.densityLevel = sanitizeDensity(densityLevel);
    }

    public static DanmakuDisplayOptions defaults() {
        return new DanmakuDisplayOptions(true, DENSITY_UNLIMITED);
    }

    /**
     * @return the density levels in dialog order; callers must not mutate it
     */
    public static int[] densityLevels() {
        return DENSITY_VALUES.clone();
    }

    public static int sanitizeDensity(int level) {
        return level >= DENSITY_UNLIMITED && level <= DENSITY_DENSE
                ? level : DENSITY_UNLIMITED;
    }

    public static DanmakuDisplayOptions load(Context context) {
        SharedPreferences prefs = preferences(context);
        boolean allowScroll = true;
        int density = DENSITY_UNLIMITED;
        try {
            allowScroll = prefs.getBoolean(KEY_ALLOW_SCROLL, allowScroll);
        } catch (ClassCastException ignored) {
            // Stored under this key with another type; keep the default.
        }
        try {
            density = prefs.getInt(KEY_DENSITY_LEVEL, density);
        } catch (ClassCastException ignored) {
            // Stored under this key with another type; keep the default.
        }
        return new DanmakuDisplayOptions(allowScroll, density);
    }

    public static void save(Context context, DanmakuDisplayOptions options) {
        if (options == null) {
            return;
        }
        preferences(context).edit()
                .putBoolean(KEY_ALLOW_SCROLL, options.isAllowScroll())
                .putInt(KEY_DENSITY_LEVEL, sanitizeDensity(options.getDensityLevel()))
                .apply();
    }

    private static SharedPreferences preferences(Context context) {
        Context app = context.getApplicationContext();
        return (app != null ? app : context).getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public boolean isAllowScroll() {
        return allowScroll;
    }

    public int getDensityLevel() {
        return densityLevel;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof DanmakuDisplayOptions)) {
            return false;
        }
        DanmakuDisplayOptions that = (DanmakuDisplayOptions) other;
        return allowScroll == that.allowScroll && densityLevel == that.densityLevel;
    }

    @Override
    public int hashCode() {
        return 31 * (allowScroll ? 1 : 0) + densityLevel;
    }

    @Override
    public String toString() {
        return "DanmakuDisplayOptions{allowScroll=" + allowScroll
                + ", densityLevel=" + densityLevel + '}';
    }
}
