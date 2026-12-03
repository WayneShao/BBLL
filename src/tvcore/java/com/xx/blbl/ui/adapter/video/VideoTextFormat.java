package com.xx.blbl.ui.adapter.video;

import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Text formatters used by the video and history cards.
 *
 * <p>Direct port of the shipped play/danmaku count helper and publish-time
 * helper from the app's R8-merged utility class. That class also carried media
 * and okhttp code, so it cannot be staged as-is; the bodies below keep the exact
 * thresholds, rounding mode, labels and locale. The duration helper that shipped
 * beside them is
 * {@link com.xx.blbl.playback.PlaybackTime#formatSeconds(long)}.</p>
 */
public final class VideoTextFormat {

    private VideoTextFormat() {
    }

    /**
     * Shipped play-count helper: {@code 12.3万} / {@code 1.2亿},
     * floored to one decimal, plain digits at or below ten thousand.
     */
    public static String playCount(long value) {
        DecimalFormat decimalFormat = new DecimalFormat("0.#");
        decimalFormat.setRoundingMode(RoundingMode.FLOOR);
        if (value > 100000000L) {
            return String.format("%s亿", decimalFormat.format(value / 1.0E8d));
        }
        return value > 10000L
                ? String.format("%s万", decimalFormat.format(value / 10000.0d))
                : String.format("%d", value);
    }

    /**
     * Shipped publish-time helper: {@code 刚刚}, {@code N分前},
     * {@code N小时前}, {@code N天前} up to three days, then {@code MM-dd} in the
     * current year and {@code yyyy-MM-dd} otherwise.
     */
    public static String publishDate(long seconds) {
        Date date = new Date(seconds * 1000L);
        Date now = new Date();
        long elapsed = (now.getTime() - date.getTime()) / 1000L;
        long days = elapsed / 86400L;
        if (days >= 1L) {
            if (days > 3L) {
                boolean sameYear = year(date) == year(now);
                return new SimpleDateFormat(sameYear ? "MM-dd" : "yyyy-MM-dd", Locale.CHINA)
                        .format(date);
            }
            return days + "天前";
        }
        long hours = (elapsed % 86400L) / 3600L;
        if (hours >= 1L) {
            return hours + "小时前";
        }
        long minutes = (elapsed % 3600L) / 60L;
        if (minutes < 1L) {
            return "刚刚";
        }
        return minutes + "分前";
    }

    /** The shipped helper compared the deprecated {@code Date.getYear()} values. */
    private static int year(Date date) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(date);
        return calendar.get(Calendar.YEAR);
    }
}
