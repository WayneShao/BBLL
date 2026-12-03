package com.xx.blbl.network;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

public final class WbiGenerator {
    private static final int[] MIXIN_ORDER = {
        46, 47, 18, 2, 53, 8, 23, 32, 15, 50, 10, 31, 58, 3, 45, 35,
        27, 43, 5, 49, 33, 9, 42, 19, 29, 28, 14, 39, 12, 38, 41, 13,
        37, 48, 7, 16, 24, 55, 40, 61, 26, 17, 0, 1, 60, 51, 30, 4,
        22, 25, 54, 21, 56, 59, 6, 63, 57, 62, 11, 36, 20, 34, 44, 52
    };

    private static String filterValue(String value) {
        try {
            return URLDecoder.decode(value, "UTF-8").replace("!", "").replace("'", "")
                    .replace("(", "").replace(")", "").replace("*", "").replace(",", "").replace(".", "");
        } catch (UnsupportedEncodingException e) {
            throw new AssertionError(e);
        }
    }

    private static String mixinKey(String key) {
        StringBuilder mixed = new StringBuilder(MIXIN_ORDER.length);
        for (int index : MIXIN_ORDER) {
            mixed.append(key.charAt(index));
        }
        return mixed.substring(0, 32);
    }

    public Map<String, String> generatorWbi(HashMap<String, String> params, String imgKey, String subKey) {
        Objects.requireNonNull(params, "params");
        Objects.requireNonNull(imgKey, "imgKey");
        Objects.requireNonNull(subKey, "subKey");
        if (imgKey.isEmpty() || subKey.isEmpty() || params.isEmpty()) {
            return params;
        }
        String mixin = mixinKey(imgKey + subKey);
        long seconds = System.currentTimeMillis() / 1000;
        int timestamp = (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, seconds));
        TreeMap<String, String> sorted = new TreeMap<>((a, b) -> {
            if (a == b) return 0;
            if (a == null) return -1;
            if (b == null) return 1;
            return a.compareTo(b);
        });
        sorted.putAll(params);
        StringBuilder query = new StringBuilder();
        for (Map.Entry<String, String> entry : sorted.entrySet()) {
            String value = filterValue(entry.getValue());
            params.put(entry.getKey(), value);
            query.append(entry.getKey()).append('=').append(value).append('&');
        }
        query.append("wts=").append(timestamp).append(mixin);
        params.put("wts", Integer.toString(timestamp));
        params.put("w_rid", MD5Util.md5(query.toString()));
        return params;
    }
}
