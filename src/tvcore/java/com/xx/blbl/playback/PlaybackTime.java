package com.xx.blbl.playback;

public final class PlaybackTime {
    private PlaybackTime() {}

    public static String formatSeconds(long seconds) {
        if (seconds <= 0) {
            return "00:00";
        }
        long hours = seconds / 3600;
        String minutesAndSeconds = twoDigits(seconds / 60 % 60) + ":" + twoDigits(seconds % 60);
        return hours == 0 ? minutesAndSeconds : twoDigits(hours) + ":" + minutesAndSeconds;
    }

    private static String twoDigits(long value) {
        return value < 10 ? "0" + value : Long.toString(value);
    }
}
