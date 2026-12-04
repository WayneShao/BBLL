package com.xx.blbl.danmaku;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.kuaishou.akdanmaku.data.DanmakuItemData;

/**
 * Converts Bilibili danmaku payloads (protobuf, XML fallback, and live sends)
 * into {@link DanmakuItemData} entries understood by AkDanmaku.
 *
 * <ul>
 *   <li>Modes 1, 2, 3, 6: ordinary / reverse scrolling -&gt; rolling.</li>
 *   <li>Mode 4: bottom fixed -&gt; center bottom.</li>
 *   <li>Mode 5: top fixed -&gt; center top.</li>
 *   <li>Mode 7: advanced positioned JSON array -&gt; extract text at index 4,
 *       drop blank or pure-symbol art, and map normalized {@code startY} to
 *       top / bottom / rolling.</li>
 *   <li>Modes 8 (script), 9 (BAS), and unknown modes -&gt; dropped ({@code null}).</li>
 * </ul>
 */
public final class DanmakuItems {
    static final int MODE_SCROLL_NORMAL = 1;
    static final int MODE_SCROLL_ALT_2 = 2;
    static final int MODE_SCROLL_ALT_3 = 3;
    static final int MODE_BOTTOM = 4;
    static final int MODE_TOP = 5;
    static final int MODE_SCROLL_REVERSE = 6;
    static final int MODE_ADVANCED = 7;

    private static final double TOP_BAND_MAX = 0.25d;
    private static final double BOTTOM_BAND_MIN = 0.75d;
    private static final double HORIZONTAL_MOVE_THRESHOLD = 0.15d;
    private static final int DEFAULT_TEXT_SIZE = 25;

    private DanmakuItems() {}

    public static DanmakuItemData create(long id, long positionMs, String content, int mode,
            int textSize, int color, int rank) {
        return create(id, positionMs, content, mode, textSize, color, rank, 0);
    }

    public static DanmakuItemData create(long id, long positionMs, String content, int mode,
            int textSize, int color, int rank, int weight) {
        if (content == null) {
            return null;
        }
        int safeTextSize = textSize > 0 ? textSize : DEFAULT_TEXT_SIZE;
        int safeScore = Math.max(0, weight);
        if (mode == MODE_ADVANCED) {
            return createFromAdvanced(id, positionMs, content, safeTextSize, color, rank, safeScore);
        }
        int mappedMode = mapStandardMode(mode);
        if (mappedMode == 0) {
            return null;
        }
        String text = content.trim();
        if (text.isEmpty()) {
            return null;
        }
        return new DanmakuItemData(id, positionMs, text, mappedMode, safeTextSize, color,
                safeScore, DanmakuItemData.DANMAKU_STYLE_NONE, rank, null, DanmakuItemData.MERGED_TYPE_NORMAL);
    }

    private static int mapStandardMode(int mode) {
        switch (mode) {
            case MODE_SCROLL_NORMAL:
            case MODE_SCROLL_ALT_2:
            case MODE_SCROLL_ALT_3:
            case MODE_SCROLL_REVERSE:
                return DanmakuItemData.DANMAKU_MODE_ROLLING;
            case MODE_BOTTOM:
                return DanmakuItemData.DANMAKU_MODE_CENTER_BOTTOM;
            case MODE_TOP:
                return DanmakuItemData.DANMAKU_MODE_CENTER_TOP;
            default:
                return 0;
        }
    }

    private static DanmakuItemData createFromAdvanced(long id, long positionMs, String raw,
            int textSize, int color, int rank, int score) {
        String trimmed = raw.trim();
        if (!trimmed.startsWith("[")) {
            return null;
        }
        JsonArray array;
        try {
            JsonElement parsed = JsonParser.parseString(trimmed);
            if (!parsed.isJsonArray()) {
                return null;
            }
            array = parsed.getAsJsonArray();
        } catch (RuntimeException ignored) {
            return null;
        }
        if (array.size() <= 4) {
            return null;
        }
        JsonElement textElem = array.get(4);
        if (textElem == null || !textElem.isJsonPrimitive()) {
            return null;
        }
        String text = normalizeAdvancedText(textElem.getAsString());
        if (text.isEmpty() || !hasReadableText(text)) {
            return null;
        }
        int mappedMode = mapAdvancedPosition(array);
        return new DanmakuItemData(id, positionMs, text, mappedMode, textSize, color,
                score, DanmakuItemData.DANMAKU_STYLE_NONE, rank, null, DanmakuItemData.MERGED_TYPE_NORMAL);
    }

    private static String normalizeAdvancedText(String raw) {
        if (raw == null) {
            return "";
        }
        String replaced = raw.replace("/n", " ").replace('\r', ' ').replace('\n', ' ');
        StringBuilder sb = new StringBuilder(replaced.length());
        boolean lastSpace = false;
        for (int i = 0; i < replaced.length(); i++) {
            char c = replaced.charAt(i);
            if (Character.isWhitespace(c)) {
                if (sb.length() > 0 && !lastSpace) {
                    sb.append(' ');
                    lastSpace = true;
                }
            } else {
                sb.append(c);
                lastSpace = false;
            }
        }
        if (sb.length() > 0 && sb.charAt(sb.length() - 1) == ' ') {
            sb.setLength(sb.length() - 1);
        }
        return sb.toString();
    }

    private static boolean hasReadableText(String text) {
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            if (Character.isLetterOrDigit(cp)) {
                return true;
            }
            i += Character.charCount(cp);
        }
        return false;
    }

    private static int mapAdvancedPosition(JsonArray array) {
        double startY = doubleAt(array, 1);
        if (Double.isNaN(startY) || startY < 0.0d || startY > 1.0d) {
            return DanmakuItemData.DANMAKU_MODE_ROLLING;
        }
        double startX = doubleAt(array, 0);
        double endX = doubleAt(array, 7);
        if (!Double.isNaN(startX) && !Double.isNaN(endX)
                && Math.abs(endX - startX) > HORIZONTAL_MOVE_THRESHOLD) {
            return DanmakuItemData.DANMAKU_MODE_ROLLING;
        }
        if (startY <= TOP_BAND_MAX) {
            return DanmakuItemData.DANMAKU_MODE_CENTER_TOP;
        }
        if (startY >= BOTTOM_BAND_MIN) {
            return DanmakuItemData.DANMAKU_MODE_CENTER_BOTTOM;
        }
        return DanmakuItemData.DANMAKU_MODE_ROLLING;
    }

    private static double doubleAt(JsonArray array, int index) {
        if (index < 0 || index >= array.size()) {
            return Double.NaN;
        }
        JsonElement elem = array.get(index);
        if (elem == null || !elem.isJsonPrimitive()) {
            return Double.NaN;
        }
        JsonPrimitive prim = elem.getAsJsonPrimitive();
        try {
            double value = prim.isNumber() ? prim.getAsDouble() : Double.parseDouble(prim.getAsString().trim());
            return Double.isFinite(value) ? value : Double.NaN;
        } catch (RuntimeException ignored) {
            return Double.NaN;
        }
    }
}
