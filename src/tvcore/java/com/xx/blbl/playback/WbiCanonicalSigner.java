package com.xx.blbl.playback;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * Canonical WBI request signing for the comment APIs.
 *
 * <p>This is the signing rule used by {@code /x/v2/reply/wbi/main} and
 * {@code /x/v2/reply/reply}: the query parameters are sorted by key, the
 * values lose {@code !'()*} and are then percent-encoded as RFC 3986, and the
 * MD5 of {@code canonicalQuery + mixinKey} becomes {@code w_rid}.  The
 * returned map keeps every original value byte-for-byte (notably the
 * {@code pagination_str} JSON string), so callers can hand it straight to a
 * Retrofit {@code @QueryMap}.</p>
 *
 * <p>This class is pure Java on purpose: {@code :tv-playback} compiles it for
 * both the TV and the RayNeo variant and must not pull in Android classes.</p>
 */
public final class WbiCanonicalSigner {

    /** Standard Bilibili WBI mixin order, 64 entries. */
    private static final int[] MIXIN_ORDER = {
            46, 47, 18, 2, 53, 8, 23, 32, 15, 50, 10, 31, 58, 3, 45, 35,
            27, 43, 5, 49, 33, 9, 42, 19, 29, 28, 14, 39, 12, 38, 41, 13,
            37, 48, 7, 16, 24, 55, 40, 61, 26, 17, 0, 1, 60, 51, 30, 4,
            22, 25, 54, 21, 56, 59, 6, 63, 57, 62, 11, 36, 20, 34, 44, 52
    };

    private static final char[] HEX = "0123456789abcdef".toCharArray();

    private WbiCanonicalSigner() {
    }

    /**
     * Builds the 32-character mixin key from the two WBI image URLs.
     *
     * <p>Each URL contributes its file name without the extension (for
     * example {@code https://i0.hdslb.com/bfs/wbi/7cd0...c.png} contributes
     * {@code 7cd0...c}).  A bare key is accepted unchanged.  An empty or
     * truncated key pair yields an empty string; {@link #sign} then leaves the
     * request unsigned instead of emitting a wrong {@code w_rid}.</p>
     */
    public static String mixinKey(String imgUrl, String subUrl) {
        String img = keyFromUrl(imgUrl);
        String sub = keyFromUrl(subUrl);
        if (img.isEmpty() || sub.isEmpty()) {
            return "";
        }
        String source = img + sub;
        if (source.length() < MIXIN_ORDER.length) {
            return "";
        }
        StringBuilder mixed = new StringBuilder(32);
        for (int index = 0; index < 32; index++) {
            mixed.append(source.charAt(MIXIN_ORDER[index]));
        }
        return mixed.toString();
    }

    /**
     * Returns the canonical, already percent-encoded query string for
     * {@code params}, sorted by key, without {@code w_rid}.
     *
     * <p>Keys are emitted verbatim; only values are filtered and encoded.</p>
     */
    public static String canonicalQuery(Map<String, String> params) {
        if (params == null || params.isEmpty()) {
            return "";
        }
        TreeMap<String, String> sorted = new TreeMap<>();
        for (Map.Entry<String, String> entry : params.entrySet()) {
            if (entry.getKey() != null) {
                sorted.put(entry.getKey(), entry.getValue());
            }
        }
        StringBuilder query = new StringBuilder();
        for (Map.Entry<String, String> entry : sorted.entrySet()) {
            if (query.length() > 0) {
                query.append('&');
            }
            query.append(entry.getKey()).append('=').append(encodeValue(entry.getValue()));
        }
        return query.toString();
    }

    /**
     * Filters and percent-encodes one parameter value.
     *
     * <p>{@code !'()*} is removed first, then every byte outside
     * {@code A-Z a-z 0-9 - _ . ~} is written as an upper-case {@code %XX}
     * escape.  A space therefore becomes {@code %20}, never {@code +}.</p>
     */
    public static String encodeValue(String value) {
        String filtered = value == null ? "" : value
                .replace("!", "")
                .replace("'", "")
                .replace("(", "")
                .replace(")", "")
                .replace("*", "");
        byte[] bytes = filtered.getBytes(StandardCharsets.UTF_8);
        StringBuilder encoded = new StringBuilder(bytes.length + 16);
        for (byte raw : bytes) {
            int valueByte = raw & 0xFF;
            if (isUnreserved(valueByte)) {
                encoded.append((char) valueByte);
            } else {
                encoded.append('%')
                        .append(Character.toUpperCase(HEX[valueByte >>> 4]))
                        .append(Character.toUpperCase(HEX[valueByte & 0x0F]));
            }
        }
        return encoded.toString();
    }

    /**
     * Signs a copy of {@code params} for the given second timestamp.
     *
     * <p>The result starts with the caller's parameters in their original
     * order, then {@code wts} and (when the key pair is usable) {@code w_rid}.
     * Original values are not rewritten: the filtered form exists only inside
     * the canonical query used for the digest.</p>
     *
     * @param params  request parameters; {@code null} is treated as empty
     * @param imgUrl  WBI image URL or bare image key
     * @param subUrl  WBI sub URL or bare sub key
     * @param wtsSec  request timestamp in seconds
     * @return a mutable insertion-ordered map safe to pass to {@code @QueryMap}
     */
    public static Map<String, String> sign(Map<String, String> params,
            String imgUrl, String subUrl, long wtsSec) {
        LinkedHashMap<String, String> result = new LinkedHashMap<>();
        if (params != null) {
            result.putAll(params);
        }
        result.put("wts", Long.toString(wtsSec));

        String mixin = mixinKey(imgUrl, subUrl);
        if (mixin.isEmpty()) {
            return result;
        }
        String canonical = canonicalQuery(result) + mixin;
        result.put("w_rid", md5Hex(canonical));
        return result;
    }

    private static String keyFromUrl(String url) {
        if (url == null) {
            return "";
        }
        String value = url.trim();
        int query = value.indexOf('?');
        if (query >= 0) {
            value = value.substring(0, query);
        }
        int fragment = value.indexOf('#');
        if (fragment >= 0) {
            value = value.substring(0, fragment);
        }
        int slash = Math.max(value.lastIndexOf('/'), value.lastIndexOf('\\'));
        if (slash >= 0) {
            value = value.substring(slash + 1);
        }
        int dot = value.lastIndexOf('.');
        if (dot > 0) {
            value = value.substring(0, dot);
        }
        return value;
    }

    private static boolean isUnreserved(int value) {
        return (value >= 'A' && value <= 'Z')
                || (value >= 'a' && value <= 'z')
                || (value >= '0' && value <= '9')
                || value == '-' || value == '_' || value == '.' || value == '~';
    }

    private static String md5Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("MD5");
            byte[] bytes = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(bytes.length * 2);
            for (byte raw : bytes) {
                int valueByte = raw & 0xFF;
                hex.append(HEX[valueByte >>> 4]).append(HEX[valueByte & 0x0F]);
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException error) {
            throw new AssertionError(error);
        }
    }
}
