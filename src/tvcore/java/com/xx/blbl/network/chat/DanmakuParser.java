package com.xx.blbl.network.chat;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.xx.blbl.model.dm.DmModel;
import java.util.Collections;
import java.util.List;

/**
 * Turns a live chat JSON payload into {@link DmModel} values.
 *
 * <p>Two notification layouts are recognised:</p>
 *
 * <ul>
 *   <li>the documented layout
 *       {@code {"cmd":"DANMU_MSG","info":[[mode,...,color,...],"text",...]}},
 *       with the text in {@code info[1]}, the mode in {@code info[0][1]} and the
 *       colour in {@code info[0][3]};</li>
 *   <li>the layout the shipped client searched for, where an object with
 *       {@code content}, {@code color} and optional {@code mode} appears at the
 *       top level, under {@code data}, or as a JSON string inside the
 *       {@code info} meta array (Bilibili's special danmaku extra field).</li>
 * </ul>
 *
 * <p>The legacy layout is often escaped once ({@code \"content\":\"...\"}) or
 * wrapped in a JSON string, so parsing retries a bounded number of times after
 * decoding one level. The player assigns {@code progress}; parsing never
 * throws on the WebSocket reader thread.</p>
 */
final class DanmakuParser {

    static final String CMD_DANMU = "DANMU_MSG";

    private static final int META_INDEX = 0;
    private static final int CONTENT_INDEX = 1;
    private static final int MODE_INDEX = 1;
    private static final int COLOR_INDEX = 3;

    private static final int DEFAULT_MODE = 1;
    private static final int DEFAULT_COLOR = 0xffffff;

    /** Guards against a payload that keeps decoding into another payload. */
    private static final int MAX_NESTING = 3;

    /** Returns the parsed danmaku, or an empty list for unrelated payloads. */
    List<DmModel> parse(String payload) {
        JsonObject root = parseObject(payload, 0);
        if (root == null || !isDanmaku(root)) {
            return Collections.emptyList();
        }
        DmModel model = fromInfo(root);
        if (model == null) {
            model = fromNested(root, 0);
        }
        return model == null ? Collections.emptyList() : Collections.singletonList(model);
    }

    /** True for the auth acknowledgement {@code {"code":0}}. */
    boolean isAuthReply(String payload) {
        JsonObject root = parseObject(payload, 0);
        if (root == null || root.has("cmd")) {
            return false;
        }
        JsonElement code = root.get("code");
        return code != null
                && code.isJsonPrimitive()
                && code.getAsJsonPrimitive().isNumber()
                && code.getAsInt() == 0;
    }

    private static boolean isDanmaku(JsonObject root) {
        JsonElement cmd = root.get("cmd");
        if (cmd != null) {
            return cmd.isJsonPrimitive()
                    && cmd.getAsJsonPrimitive().isString()
                    && cmd.getAsString().startsWith(CMD_DANMU);
        }
        // Legacy flat payloads do not always carry cmd.
        return stringOf(root.get("content")) != null;
    }

    private static DmModel fromInfo(JsonObject root) {
        JsonArray info = asArray(root.get("info"), 1);
        if (info == null || info.size() <= CONTENT_INDEX) {
            return null;
        }
        String content = stringOf(info.get(CONTENT_INDEX));
        if (content == null || content.isEmpty()) {
            return null;
        }
        JsonArray meta = asArray(info.get(META_INDEX), 1);
        return model(content, intIn(meta, COLOR_INDEX, DEFAULT_COLOR), intIn(meta, MODE_INDEX, DEFAULT_MODE));
    }

    private static DmModel fromNested(JsonObject root, int depth) {
        DmModel own = modelOf(root);
        if (own != null) {
            return own;
        }
        DmModel data = modelOfElement(root.get("data"), depth + 1);
        if (data != null) {
            return data;
        }
        // The escaped extra object sits somewhere in the info array (the
        // shipped client just searched the raw text), so scan it in order.
        JsonArray info = asArray(root.get("info"), depth + 1);
        if (info != null) {
            for (int i = 0; i < info.size(); i++) {
                DmModel candidate = findNested(info.get(i), depth + 1);
                if (candidate != null) {
                    return candidate;
                }
            }
        }
        return null;
    }

    /** Depth-bounded search for an object carrying {@code content} inside arrays. */
    private static DmModel findNested(JsonElement element, int depth) {
        if (element == null || depth > MAX_NESTING) {
            return null;
        }
        if (element.isJsonArray()) {
            JsonArray array = element.getAsJsonArray();
            for (int i = 0; i < array.size(); i++) {
                DmModel candidate = findNested(array.get(i), depth + 1);
                if (candidate != null) {
                    return candidate;
                }
            }
            return null;
        }
        return modelOfElement(element, depth);
    }

    private static DmModel modelOfElement(JsonElement element, int depth) {
        if (element == null || depth > MAX_NESTING) {
            return null;
        }
        if (element.isJsonObject()) {
            return modelOf(element.getAsJsonObject());
        }
        if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
            JsonObject inner = parseObject(element.getAsString(), depth);
            return inner == null ? null : modelOf(inner);
        }
        return null;
    }

    private static DmModel modelOf(JsonObject object) {
        String content = stringOf(object.get("content"));
        if (content == null || content.isEmpty()) {
            return null;
        }
        int color = intOf(object.get("color"), DEFAULT_COLOR);
        int mode = intOf(object.get("mode"), DEFAULT_MODE);
        return model(content, color, mode);
    }

    private static DmModel model(String content, int color, int mode) {
        DmModel dmModel = new DmModel();
        dmModel.setContent(content);
        dmModel.setColor(color);
        dmModel.setMode(mode);
        return dmModel;
    }

    /**
     * Parses an object, a JSON string containing an object, or an escaped
     * object. Depth-bounded so malformed input cannot loop.
     */
    private static JsonObject parseObject(String payload, int depth) {
        if (payload == null || depth > MAX_NESTING) {
            return null;
        }
        String text = payload.trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            JsonElement element = JsonParser.parseString(text);
            if (element.isJsonObject()) {
                return element.getAsJsonObject();
            }
            if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
                return parseObject(element.getAsString(), depth + 1);
            }
        } catch (RuntimeException e) {
            // Fall through to the escaped-object repair below.
        }
        if (depth < MAX_NESTING && text.indexOf("\\\"") >= 0) {
            return parseObject(text.replace("\\\"", "\""), depth + 1);
        }
        return null;
    }

    /** Accepts a JSON array or a string containing one. */
    private static JsonArray asArray(JsonElement element, int depth) {
        if (element == null || depth > MAX_NESTING) {
            return null;
        }
        if (element.isJsonArray()) {
            return element.getAsJsonArray();
        }
        if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
            try {
                JsonElement parsed = JsonParser.parseString(element.getAsString());
                return parsed.isJsonArray() ? parsed.getAsJsonArray() : null;
            } catch (RuntimeException e) {
                return null;
            }
        }
        return null;
    }

    private static String stringOf(JsonElement element) {
        return element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()
                ? element.getAsString()
                : null;
    }

    private static int intIn(JsonArray array, int index, int fallback) {
        return array == null || index >= array.size() ? fallback : intOf(array.get(index), fallback);
    }

    private static int intOf(JsonElement element, int fallback) {
        if (element == null || !element.isJsonPrimitive()) {
            return fallback;
        }
        try {
            if (element.getAsJsonPrimitive().isNumber()) {
                return element.getAsInt();
            }
            if (element.getAsJsonPrimitive().isString()) {
                return Integer.parseInt(element.getAsString().trim());
            }
        } catch (RuntimeException e) {
            return fallback;
        }
        return fallback;
    }
}
