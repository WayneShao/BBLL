package com.xx.blbl.model.search;

import java.io.Serializable;

/**
 * Immutable duration/zone filter for the regular and T9 video search screens.
 *
 * <p>The values match the {@code duration} and {@code tids} query parameters of
 * the search API.  Zero in either field means "no restriction", so
 * {@link #DEFAULT} reproduces the unfiltered search request.  Labels live here,
 * like {@link SearchVideoOrder}, so every dialog renders the same text.</p>
 */
public final class SearchVideoFilter implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final int DURATION_ALL = 0;
    public static final int DURATION_UNDER_10 = 1;
    public static final int DURATION_10_TO_30 = 2;
    public static final int DURATION_30_TO_60 = 3;
    public static final int DURATION_OVER_60 = 4;

    public static final int TID_ALL = 0;
    public static final int TID_ANIME = 1;
    public static final int TID_MUSIC = 3;
    public static final int TID_GAME = 4;
    public static final int TID_ENTERTAINMENT = 5;
    public static final int TID_KNOWLEDGE = 36;
    public static final int TID_KICHIKU = 119;
    public static final int TID_DANCE = 129;
    public static final int TID_FASHION = 155;
    public static final int TID_LIFE = 160;
    public static final int TID_CINEMA = 181;
    public static final int TID_DIGITAL = 188;
    public static final int TID_FOOD = 211;
    public static final int TID_ANIMAL = 217;
    public static final int TID_SPORTS = 234;

    private static final int[] DURATION_VALUES = {
            DURATION_ALL, DURATION_UNDER_10, DURATION_10_TO_30,
            DURATION_30_TO_60, DURATION_OVER_60,
    };
    private static final String[] DURATION_LABELS = {
            "全部时长", "10分钟以下", "10-30分钟", "30-60分钟", "60分钟以上",
    };
    private static final int[] TID_VALUES = {
            TID_ALL, TID_ANIME, TID_MUSIC, TID_GAME, TID_ENTERTAINMENT,
            TID_KNOWLEDGE, TID_KICHIKU, TID_DANCE, TID_FASHION, TID_LIFE,
            TID_CINEMA, TID_DIGITAL, TID_FOOD, TID_ANIMAL, TID_SPORTS,
    };
    private static final String[] TID_LABELS = {
            "全部区", "动画", "音乐", "游戏", "娱乐", "知识", "鬼畜", "舞蹈",
            "时尚", "生活", "影视", "数码", "美食", "动物圈", "运动",
    };

    public static final SearchVideoFilter DEFAULT =
            new SearchVideoFilter(DURATION_ALL, TID_ALL);

    private final int duration;
    private final int tid;

    public SearchVideoFilter(int duration, int tid) {
        this.duration = sanitizeDuration(duration);
        this.tid = sanitizeTid(tid);
    }

    public static SearchVideoFilter of(int duration, int tid) {
        return new SearchVideoFilter(duration, tid);
    }

    public static int[] durationValues() {
        return DURATION_VALUES.clone();
    }

    public static int[] tidValues() {
        return TID_VALUES.clone();
    }

    public static boolean isValidDuration(int value) {
        return indexOf(DURATION_VALUES, value) >= 0;
    }

    public static boolean isValidTid(int value) {
        return indexOf(TID_VALUES, value) >= 0;
    }

    public static int sanitizeDuration(int value) {
        return isValidDuration(value) ? value : DURATION_ALL;
    }

    public static int sanitizeTid(int value) {
        return isValidTid(value) ? value : TID_ALL;
    }

    public static String durationLabel(int value) {
        int index = indexOf(DURATION_VALUES, value);
        return DURATION_LABELS[index < 0 ? 0 : index];
    }

    public static String zoneLabel(int tid) {
        int index = indexOf(TID_VALUES, tid);
        return TID_LABELS[index < 0 ? 0 : index];
    }

    public int getDuration() {
        return duration;
    }

    public int getTid() {
        return tid;
    }

    public boolean isDefault() {
        return duration == DURATION_ALL && tid == TID_ALL;
    }

    public String durationLabel() {
        return durationLabel(duration);
    }

    public String zoneLabel() {
        return zoneLabel(tid);
    }

    /** Compact one-line label for the filter button, never empty. */
    public String summaryLabel() {
        if (isDefault()) {
            return "全部";
        }
        if (duration == DURATION_ALL) {
            return zoneLabel();
        }
        if (tid == TID_ALL) {
            return durationLabel();
        }
        return durationLabel() + " · " + zoneLabel();
    }

    private static int indexOf(int[] values, int value) {
        for (int i = 0; i < values.length; i++) {
            if (values[i] == value) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof SearchVideoFilter)) {
            return false;
        }
        SearchVideoFilter filter = (SearchVideoFilter) other;
        return duration == filter.duration && tid == filter.tid;
    }

    @Override
    public int hashCode() {
        return 31 * duration + tid;
    }

    @Override
    public String toString() {
        return "SearchVideoFilter(duration=" + duration + ", tid=" + tid + ')';
    }
}
