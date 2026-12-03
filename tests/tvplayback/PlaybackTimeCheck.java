package com.xx.blbl.playback;

public final class PlaybackTimeCheck {
    private static void check(long seconds, String expected) {
        String actual = PlaybackTime.formatSeconds(seconds);
        if (!expected.equals(actual)) {
            throw new AssertionError(seconds + " seconds formatted as " + actual);
        }
    }

    public static void main(String[] args) {
        check(-1, "00:00");
        check(0, "00:00");
        check(9, "00:09");
        check(671, "11:11");
        check(3599, "59:59");
        check(3600, "01:00:00");
        check(3723, "01:02:03");
        check(360005, "100:00:05");
        System.out.println("PlaybackTimeCheck OK");
    }
}
