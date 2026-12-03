package com.xx.blbl.playback;

public final class VideoIdCheck {
    public static void main(String[] args) {
        check(170001L, "BV17x411w7KC");
        check(117714836325267L, "BV1KB1rztE4P");
        check(117677758616968L, "BV1dhyrzME9J");
        check(117710105090665L, "BV1X51vzUEPz");
        for (long aid : new long[] {0, 1, 57, 58, 59, Integer.MAX_VALUE, (1L << 51) - 1}) {
            if (VideoId.toAid(VideoId.toBvid(aid)) != aid) throw new AssertionError(aid);
        }
        System.out.println("VideoIdCheck OK (4 known pairs, 7 boundary round trips)");
    }

    private static void check(long aid, String bvid) {
        if (!bvid.equals(VideoId.toBvid(aid)) || aid != VideoId.toAid(bvid)) {
            throw new AssertionError(aid + " / " + bvid);
        }
    }
}
