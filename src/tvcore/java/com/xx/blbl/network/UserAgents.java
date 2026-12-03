package com.xx.blbl.network;

import java.util.Random;

/**
 * Port of the shipped user-agent generator {@code com.bumptech.glide.d.i()}.
 *
 * <p>The shipped class was an app helper that R8 relocated into the
 * {@code com.bumptech.glide} package; it is not part of Glide. The generator
 * picks one of four templates built from the constant Chrome/116 agent plus
 * random version components.</p>
 *
 * <p>Randomness is not bit-compatible with the shipped Kotlin
 * {@code Random.Default}; only the distribution of the four templates is
 * preserved.</p>
 */
public final class UserAgents {

    private static final String BASE = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/116.0.0.0 Safari/537.36";

    private UserAgents() {
    }

    /** Shipped {@code com.bumptech.glide.d.i()}. */
    public static String random() {
        int chrome = range(120, 133);
        String[] templates = {
                BASE + range(12, 15) + '_' + range(1, 7)
                        + ") AppleWebKit/537.36 (KHTML, like Gecko) Chrome/" + chrome + ".0.0.0 Safari/537.36",
                BASE + range(12, 15) + '_' + range(1, 7)
                        + ") AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.3 Safari/605.1.15",
                BASE + chrome + ".0.0.0 Safari/537.36 Edg/" + chrome + ".0.0.0",
                BASE + chrome + ".0.0.0 Safari/537.36",
        };
        return templates[new Random().nextInt(templates.length)];
    }

    /** Shipped {@code com.bumptech.glide.d.e(int, int)}. */
    private static int range(int from, int to) {
        if (from > to) {
            return 123;
        }
        return new Random().nextInt((to - from) + 1) + from;
    }
}
