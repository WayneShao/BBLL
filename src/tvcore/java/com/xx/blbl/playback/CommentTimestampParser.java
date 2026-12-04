package com.xx.blbl.playback;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Extracts playable timestamps from comment text.
 *
 * <p>Supported forms are {@code mm:ss} and {@code h:mm:ss}.  Both the ASCII
 * colon and the full-width colon are accepted, including a mix of the two.
 * Seconds are always exactly two digits in {@code 00..59}; minutes in a
 * three-part timestamp are also exactly two digits in {@code 00..59}.  A
 * malformed chain such as {@code 1:2:3} or {@code 12:99} is not shortened to a
 * valid prefix.  Complete {@code http(s)://} URLs are blanked before scanning,
 * so a URL path cannot produce a false timestamp.</p>
 *
 * <p>This class is pure Java on purpose: {@code :tv-playback} compiles it for
 * both the TV and the RayNeo variant and must not pull in Android classes.</p>
 */
public final class CommentTimestampParser {

    private static final Pattern URL = Pattern.compile(
            "(?i)\\bhttps?://[^\\s<>\"']+");

    /**
     * Three-part timestamps are tried first.  The look-around pair rejects a
     * match that starts or ends inside a longer digit/colon chain.
     */
    private static final Pattern TIMESTAMP = Pattern.compile(
            "(?<![0-9:：])"
                    + "(?:(\\d{1,3})[:：]([0-5]\\d)[:：]([0-5]\\d)"
                    + "|(\\d{1,2})[:：]([0-5]\\d))"
                    + "(?![0-9:：])");

    private CommentTimestampParser() {
    }

    /** One timestamp occurrence in the original comment text. */
    public static final class TimestampMatch {
        public final int start;
        public final int end;
        public final String rawText;
        public final long timeMs;

        public TimestampMatch(int start, int end, String rawText, long timeMs) {
            this.start = start;
            this.end = end;
            this.rawText = rawText;
            this.timeMs = timeMs;
        }

        public int getStart() {
            return start;
        }

        public int getEnd() {
            return end;
        }

        public String getRawText() {
            return rawText;
        }

        public long getTimeMs() {
            return timeMs;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof TimestampMatch)) {
                return false;
            }
            TimestampMatch that = (TimestampMatch) other;
            return start == that.start && end == that.end && timeMs == that.timeMs
                    && (rawText == null ? that.rawText == null : rawText.equals(that.rawText));
        }

        @Override
        public int hashCode() {
            int result = start;
            result = 31 * result + end;
            result = 31 * result + (rawText == null ? 0 : rawText.hashCode());
            result = 31 * result + (int) (timeMs ^ (timeMs >>> 32));
            return result;
        }

        @Override
        public String toString() {
            return "TimestampMatch{" + rawText + " @" + timeMs + "ms}";
        }
    }

    /** Parses every valid timestamp without a duration limit. */
    public static List<TimestampMatch> parse(String text) {
        return parse(text, -1L);
    }

    /**
     * Parses every valid timestamp and drops occurrences longer than
     * {@code durationMs}.
     *
     * @param text       comment body; {@code null} yields an empty list
     * @param durationMs known video duration, or a non-positive value when the
     *                   duration is unknown
     * @return immutable matches in occurrence order, de-duplicated by time
     */
    public static List<TimestampMatch> parse(String text, long durationMs) {
        if (text == null || text.isEmpty()) {
            return Collections.emptyList();
        }
        String scan = blankUrls(text);
        Map<Long, TimestampMatch> unique = new LinkedHashMap<>();
        Matcher matcher = TIMESTAMP.matcher(scan);
        while (matcher.find()) {
            long timeMs;
            if (matcher.group(1) != null) {
                long hours = parseLong(matcher.group(1));
                long minutes = parseLong(matcher.group(2));
                long seconds = parseLong(matcher.group(3));
                timeMs = ((hours * 3600L) + (minutes * 60L) + seconds) * 1000L;
            } else {
                long minutes = parseLong(matcher.group(4));
                long seconds = parseLong(matcher.group(5));
                timeMs = ((minutes * 60L) + seconds) * 1000L;
            }
            if (timeMs < 0) {
                continue;
            }
            if (durationMs > 0 && timeMs > durationMs) {
                continue;
            }
            if (!unique.containsKey(timeMs)) {
                unique.put(timeMs, new TimestampMatch(matcher.start(), matcher.end(),
                        text.substring(matcher.start(), matcher.end()), timeMs));
            }
        }
        if (unique.isEmpty()) {
            return Collections.emptyList();
        }
        return Collections.unmodifiableList(new ArrayList<>(unique.values()));
    }

    /** Replaces URL characters with spaces so offsets stay valid. */
    private static String blankUrls(String text) {
        Matcher matcher = URL.matcher(text);
        if (!matcher.find()) {
            return text;
        }
        char[] chars = text.toCharArray();
        do {
            for (int index = matcher.start(); index < matcher.end(); index++) {
                chars[index] = ' ';
            }
        } while (matcher.find());
        return new String(chars);
    }

    private static long parseLong(String value) {
        return Long.parseLong(value);
    }
}
