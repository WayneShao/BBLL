package com.xx.blbl.player.skip;

import com.xx.blbl.playback.skip.SkipSegment;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.xx.blbl.model.player.ClipInfoModel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Defensive parsers for official Bilibili {@code clip_info_list} and SponsorBlock JSON. */
public final class SkipSegmentParser {

    private SkipSegmentParser() {
    }

    public static List<SkipSegment> fromClipInfoList(List<ClipInfoModel> clips) {
        if (clips == null || clips.isEmpty()) {
            return Collections.emptyList();
        }
        ArrayList<SkipSegment> out = new ArrayList<>(clips.size());
        for (int i = 0; i < clips.size(); i++) {
            ClipInfoModel clip = clips.get(i);
            if (clip == null || clip.getClipType() == null) {
                continue;
            }
            SkipSegment.Kind kind;
            if ("CLIP_TYPE_OP".equals(clip.getClipType())) {
                kind = SkipSegment.Kind.OP;
            } else if ("CLIP_TYPE_ED".equals(clip.getClipType())) {
                kind = SkipSegment.Kind.ED;
            } else {
                continue;
            }
            double startSec = clip.getStart();
            double endSec = clip.getEnd();
            if (Double.isNaN(startSec) || Double.isNaN(endSec)
                    || Double.isInfinite(startSec) || Double.isInfinite(endSec)
                    || startSec < 0d || endSec <= startSec) {
                continue;
            }
            long startMs = Math.round(startSec * 1000.0d);
            long endMs = Math.round(endSec * 1000.0d);
            if (endMs - startMs < 1000L) {
                continue;
            }
            out.add(new SkipSegment("pgc:" + kind.name() + ":" + startMs + "-" + endMs, kind, startMs, endMs));
        }
        sortByStart(out);
        return out;
    }

    public static List<SkipSegment> fromSponsorBlockJson(String json, long expectedCid) {
        if (json == null || json.trim().isEmpty()) {
            return Collections.emptyList();
        }
        JsonElement root;
        try {
            root = JsonParser.parseString(json);
        } catch (RuntimeException ignored) {
            return Collections.emptyList();
        }
        if (root == null || !root.isJsonArray()) {
            return Collections.emptyList();
        }
        JsonArray array = root.getAsJsonArray();
        ArrayList<SkipSegment> out = new ArrayList<>(array.size());
        for (int i = 0; i < array.size(); i++) {
            JsonElement elem = array.get(i);
            if (elem == null || !elem.isJsonObject()) {
                continue;
            }
            JsonObject obj = elem.getAsJsonObject();
            String actionType = getString(obj, "actionType");
            if (actionType != null && !actionType.isEmpty() && !"skip".equals(actionType)) {
                continue;
            }
            String cidStr = getString(obj, "cid");
            if (expectedCid > 0L && cidStr != null && !cidStr.isEmpty()) {
                try {
                    long parsedCid = Long.parseLong(cidStr.trim());
                    if (parsedCid > 0L && parsedCid != expectedCid) {
                        continue;
                    }
                } catch (NumberFormatException ignored) {
                    // Ignore non-numeric cid metadata
                }
            }
            SkipSegment.Kind kind = mapCategory(getString(obj, "category"));
            if (kind == null) {
                continue;
            }
            JsonElement segElem = obj.get("segment");
            if (segElem == null || !segElem.isJsonArray()) {
                continue;
            }
            JsonArray segArr = segElem.getAsJsonArray();
            if (segArr.size() < 2) {
                continue;
            }
            double startSec;
            double endSec;
            try {
                startSec = segArr.get(0).getAsDouble();
                endSec = segArr.get(1).getAsDouble();
            } catch (RuntimeException ignored) {
                continue;
            }
            if (Double.isNaN(startSec) || Double.isNaN(endSec)
                    || Double.isInfinite(startSec) || Double.isInfinite(endSec)
                    || startSec < 0d || endSec <= startSec) {
                continue;
            }
            long startMs = Math.round(startSec * 1000.0d);
            long endMs = Math.round(endSec * 1000.0d);
            if (endMs - startMs < 1000L) {
                continue;
            }
            String uuid = getString(obj, "UUID");
            String id = (uuid != null && !uuid.isEmpty())
                    ? "sb:" + uuid
                    : "sb:" + kind.name() + ":" + startMs + "-" + endMs;
            out.add(new SkipSegment(id, kind, startMs, endMs));
        }
        sortByStart(out);
        return out;
    }

    private static SkipSegment.Kind mapCategory(String category) {
        if (category == null) {
            return null;
        }
        switch (category) {
            case "sponsor":
                return SkipSegment.Kind.SPONSOR;
            case "intro":
                return SkipSegment.Kind.INTRO;
            case "outro":
                return SkipSegment.Kind.OUTRO;
            case "selfpromo":
                return SkipSegment.Kind.SELFPROMO;
            case "interaction":
                return SkipSegment.Kind.INTERACTION;
            default:
                return null;
        }
    }

    private static String getString(JsonObject obj, String key) {
        JsonElement e = obj.get(key);
        if (e == null || e.isJsonNull() || !e.isJsonPrimitive()) {
            return null;
        }
        try {
            return e.getAsString();
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static void sortByStart(List<SkipSegment> list) {
        Collections.sort(list, new Comparator<SkipSegment>() {
            @Override
            public int compare(SkipSegment a, SkipSegment b) {
                return Long.compare(a.startMs, b.startMs);
            }
        });
    }
}
