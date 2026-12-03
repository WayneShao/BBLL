package com.xx.blbl.playback;

import java.math.BigInteger;

/** Converts Bilibili's numeric video ID and its case-sensitive BV form. */
public final class VideoId {
    private static final String ALPHABET = "FcwAPNKTMug3GV5Lj7EJnHpWsx4tb8haYeviqBz6rkCy12mUSDQX9RdoZf";
    private static final BigInteger RADIX = BigInteger.valueOf(ALPHABET.length());
    private static final BigInteger HIGH_BIT = BigInteger.ONE.shiftLeft(51);
    private static final BigInteger MASK = HIGH_BIT.subtract(BigInteger.ONE);
    private static final BigInteger XOR = BigInteger.valueOf(23442827791579L);

    private VideoId() {}

    public static String toBvid(long aid) {
        char[] digits = "BV1000000000".toCharArray();
        BigInteger value = HIGH_BIT.or(BigInteger.valueOf(aid)).xor(XOR);
        for (int i = digits.length - 1; value.signum() > 0; i--) {
            BigInteger[] parts = value.divideAndRemainder(RADIX);
            digits[i] = ALPHABET.charAt(parts[1].intValue());
            value = parts[0];
        }
        permute(digits);
        return new String(digits);
    }

    public static long toAid(String bvid) {
        char[] digits = bvid.toCharArray();
        permute(digits);
        BigInteger value = BigInteger.ZERO;
        for (int i = 3; i < digits.length; i++) {
            value = value.multiply(RADIX).add(BigInteger.valueOf(ALPHABET.indexOf(digits[i])));
        }
        return value.and(MASK).xor(XOR).longValue();
    }

    private static void permute(char[] digits) {
        char tmp = digits[3]; digits[3] = digits[9]; digits[9] = tmp;
        tmp = digits[4]; digits[4] = digits[7]; digits[7] = tmp;
    }
}
