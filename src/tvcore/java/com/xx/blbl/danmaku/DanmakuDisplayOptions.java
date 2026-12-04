package com.xx.blbl.danmaku;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Persisted danmaku display and content-filtering options in {@code BLBL}
 * preferences (reusing the shipped {@code dmFilterWeight} key alongside the
 * rolling/density switches and new dedup/color/keyword filters).
 */
public final class DanmakuDisplayOptions {

    public static final String FILE = "BLBL";
    public static final String KEY_ALLOW_SCROLL = "dmAllowScroll";
    public static final String KEY_DENSITY_LEVEL = "dmDensityLevel";
    public static final String KEY_FILTER_WEIGHT = "dmFilterWeight";
    public static final String KEY_MERGE_DUPLICATES = "dmMergeDuplicates";
    public static final String KEY_BLOCK_COLOR = "dmBlockColor";
    public static final String KEY_BLOCK_KEYWORDS = "dmBlockKeywords";

    /** No cap; this is the shipped default. */
    public static final int DENSITY_UNLIMITED = 0;
    public static final int DENSITY_LOOSE = 1;
    public static final int DENSITY_STANDARD = 2;
    public static final int DENSITY_DENSE = 3;

    public static final int MIN_WEIGHT = 1;
    public static final int MAX_WEIGHT = 10;
    /** Shipped sentinel for weight filtering off. */
    public static final int WEIGHT_OFF = 12;

    private static final int[] DENSITY_VALUES = {
            DENSITY_UNLIMITED, DENSITY_LOOSE, DENSITY_STANDARD, DENSITY_DENSE,
    };

    private static final int[] WEIGHT_PRESETS = {
            WEIGHT_OFF, 2, 4, 6, 8, 10,
    };

    private final boolean allowScroll;
    private final int densityLevel;
    private final int weightLevel;
    private final boolean mergeDuplicates;
    private final boolean blockColor;
    private final String blockKeywords;

    public DanmakuDisplayOptions(boolean allowScroll, int densityLevel) {
        this(allowScroll, densityLevel, WEIGHT_OFF, false, false, "");
    }

    public DanmakuDisplayOptions(boolean allowScroll, int densityLevel,
            int weightLevel, boolean mergeDuplicates, boolean blockColor, String blockKeywords) {
        this.allowScroll = allowScroll;
        this.densityLevel = sanitizeDensity(densityLevel);
        this.weightLevel = sanitizeWeight(weightLevel);
        this.mergeDuplicates = mergeDuplicates;
        this.blockColor = blockColor;
        this.blockKeywords = blockKeywords == null ? "" : blockKeywords.trim();
    }

    public static DanmakuDisplayOptions defaults() {
        return new DanmakuDisplayOptions(true, DENSITY_UNLIMITED, WEIGHT_OFF, false, false, "");
    }

    public static int[] densityLevels() {
        return DENSITY_VALUES.clone();
    }

    public static int[] weightPresets() {
        return WEIGHT_PRESETS.clone();
    }

    public static int sanitizeDensity(int level) {
        return level >= DENSITY_UNLIMITED && level <= DENSITY_DENSE
                ? level : DENSITY_UNLIMITED;
    }

    public static int sanitizeWeight(int weight) {
        if (weight >= MIN_WEIGHT && weight <= MAX_WEIGHT) {
            return weight;
        }
        return WEIGHT_OFF;
    }

    public static List<String> parseKeywords(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return Collections.emptyList();
        }
        String[] parts = raw.split("[,，;；\r\n]+");
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        for (String part : parts) {
            if (part == null) continue;
            String norm = part.trim().toLowerCase(Locale.ROOT);
            if (!norm.isEmpty()) {
                unique.add(norm);
            }
        }
        return unique.isEmpty() ? Collections.<String>emptyList() : new ArrayList<>(unique);
    }

    public static String joinKeywords(List<String> keywords) {
        if (keywords == null || keywords.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (String k : keywords) {
            if (k == null) continue;
            String trimmed = k.trim();
            if (trimmed.isEmpty()) continue;
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(trimmed);
        }
        return sb.toString();
    }

    public static DanmakuDisplayOptions load(Context context) {
        SharedPreferences prefs = preferences(context);
        boolean allowScroll = true;
        int density = DENSITY_UNLIMITED;
        int weight = WEIGHT_OFF;
        boolean merge = false;
        boolean blockColor = false;
        String keywords = "";
        try {
            allowScroll = prefs.getBoolean(KEY_ALLOW_SCROLL, allowScroll);
        } catch (ClassCastException ignored) { }
        try {
            density = prefs.getInt(KEY_DENSITY_LEVEL, density);
        } catch (ClassCastException ignored) { }
        try {
            weight = prefs.getInt(KEY_FILTER_WEIGHT, weight);
        } catch (ClassCastException ignored) { }
        try {
            merge = prefs.getBoolean(KEY_MERGE_DUPLICATES, merge);
        } catch (ClassCastException ignored) { }
        try {
            blockColor = prefs.getBoolean(KEY_BLOCK_COLOR, blockColor);
        } catch (ClassCastException ignored) { }
        try {
            String stored = prefs.getString(KEY_BLOCK_KEYWORDS, "");
            if (stored != null) keywords = stored;
        } catch (ClassCastException ignored) { }
        return new DanmakuDisplayOptions(allowScroll, density, weight, merge, blockColor, keywords);
    }

    public static void save(Context context, DanmakuDisplayOptions options) {
        if (options == null) {
            return;
        }
        preferences(context).edit()
                .putBoolean(KEY_ALLOW_SCROLL, options.isAllowScroll())
                .putInt(KEY_DENSITY_LEVEL, sanitizeDensity(options.getDensityLevel()))
                .putInt(KEY_FILTER_WEIGHT, sanitizeWeight(options.getWeightLevel()))
                .putBoolean(KEY_MERGE_DUPLICATES, options.isMergeDuplicates())
                .putBoolean(KEY_BLOCK_COLOR, options.isBlockColor())
                .putString(KEY_BLOCK_KEYWORDS, options.getBlockKeywords())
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

    public int getWeightLevel() {
        return weightLevel;
    }

    public boolean isMergeDuplicates() {
        return mergeDuplicates;
    }

    public boolean isBlockColor() {
        return blockColor;
    }

    public String getBlockKeywords() {
        return blockKeywords;
    }

    public boolean hasContentFilters() {
        return (weightLevel >= MIN_WEIGHT && weightLevel <= MAX_WEIGHT)
                || mergeDuplicates
                || blockColor
                || !parseKeywords(blockKeywords).isEmpty();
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
        return allowScroll == that.allowScroll
                && densityLevel == that.densityLevel
                && weightLevel == that.weightLevel
                && mergeDuplicates == that.mergeDuplicates
                && blockColor == that.blockColor
                && Objects.equals(blockKeywords, that.blockKeywords);
    }

    @Override
    public int hashCode() {
        return Objects.hash(allowScroll, densityLevel, weightLevel, mergeDuplicates, blockColor, blockKeywords);
    }

    @Override
    public String toString() {
        return "DanmakuDisplayOptions{allowScroll=" + allowScroll
                + ", densityLevel=" + densityLevel
                + ", weightLevel=" + weightLevel
                + ", mergeDuplicates=" + mergeDuplicates
                + ", blockColor=" + blockColor
                + ", keywords=" + parseKeywords(blockKeywords).size() + "}";
    }
}
