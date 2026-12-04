package com.xx.blbl.danmaku;

import com.kuaishou.akdanmaku.DanmakuConfig;
import com.kuaishou.akdanmaku.utils.DanmakuTimer;
import com.kuaishou.akdanmaku.data.DanmakuItem;
import com.kuaishou.akdanmaku.data.DanmakuItemData;
import com.kuaishou.akdanmaku.ecs.component.filter.DanmakuDataFilter;
import com.kuaishou.akdanmaku.ecs.component.filter.DanmakuFilters;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Content-level danmaku filter inserted before {@link DanmakuDensityFilter}:
 * <ul>
 *   <li>Weight threshold (1..10; 12/0 = off; items with unknown weight 0 pass);</li>
 *   <li>Color filter (white-only when enabled);</li>
 *   <li>Local case-insensitive substring keyword blocklist;</li>
 *   <li>Bounded, idempotent short-window duplicate suppression (5 s window).</li>
 * </ul>
 */
public final class DanmakuContentFilter extends DanmakuDataFilter {

    public static final int FILTER_ID = DanmakuFilters.FILTER_TYPE_USER_GUEST + 100;
    public static final long DUPLICATE_WINDOW_MS = 5_000L;
    private static final int MAX_DECISION_ENTRIES = 2048;
    private static final int MAX_WINDOW_KEYS = 512;

    private volatile int weightLevel = DanmakuDisplayOptions.WEIGHT_OFF;
    private volatile boolean mergeDuplicates;
    private volatile boolean blockColor;
    private volatile List<String> keywords = Collections.emptyList();

    private static final class WindowRecord {
        final long firstId;
        final long firstPositionMs;

        WindowRecord(long firstId, long firstPositionMs) {
            this.firstId = firstId;
            this.firstPositionMs = firstPositionMs;
        }
    }

    private final Map<Long, Boolean> dedupDecisions = new LinkedHashMap<Long, Boolean>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, Boolean> eldest) {
            return size() > MAX_DECISION_ENTRIES;
        }
    };

    private final Map<String, WindowRecord> recentByKey = new LinkedHashMap<String, WindowRecord>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, WindowRecord> eldest) {
            return size() > MAX_WINDOW_KEYS;
        }
    };

    public DanmakuContentFilter() {
        super(FILTER_ID);
    }

    public void configure(DanmakuDisplayOptions options) {
        DanmakuDisplayOptions safe = options != null ? options : DanmakuDisplayOptions.defaults();
        boolean dedupChanged = this.mergeDuplicates != safe.isMergeDuplicates();
        this.weightLevel = safe.getWeightLevel();
        this.mergeDuplicates = safe.isMergeDuplicates();
        this.blockColor = safe.isBlockColor();
        this.keywords = DanmakuDisplayOptions.parseKeywords(safe.getBlockKeywords());
        if (dedupChanged) {
            reset();
        }
    }

    public synchronized void reset() {
        dedupDecisions.clear();
        recentByKey.clear();
    }

    @Override
    public boolean filter(DanmakuItem item, DanmakuTimer timer, DanmakuConfig config) {
        return shouldReject(item);
    }

    public boolean shouldReject(DanmakuItem item) {
        if (item == null) {
            return false;
        }
        DanmakuItemData data = item.getData();
        if (data == null) {
            return false;
        }
        // 1. Weight threshold: preserve XML/live items whose score is 0 (unknown).
        int minWeight = this.weightLevel;
        if (minWeight >= DanmakuDisplayOptions.MIN_WEIGHT && minWeight <= DanmakuDisplayOptions.MAX_WEIGHT) {
            int score = data.getScore();
            if (score > 0 && score < minWeight) {
                return true;
            }
        }
        // 2. Color filter: keep white (0xFFFFFF) and unset (0).
        if (this.blockColor) {
            int rgb = data.getTextColor() & 0x00FFFFFF;
            if (rgb != 0 && rgb != 0x00FFFFFF) {
                return true;
            }
        }
        // 3. Keyword blocklist.
        List<String> blocked = this.keywords;
        String content = data.getContent();
        String normalized = null;
        if (!blocked.isEmpty() && content != null && !content.isEmpty()) {
            normalized = normalize(content);
            for (int i = 0; i < blocked.size(); i++) {
                if (normalized.contains(blocked.get(i))) {
                    return true;
                }
            }
        }
        // 4. Short-window duplicate merge (idempotent per danmakuId).
        if (this.mergeDuplicates && content != null && !content.isEmpty()) {
            if (normalized == null) {
                normalized = normalize(content);
            }
            if (!normalized.isEmpty()) {
                return filterDuplicate(data.getDanmakuId(), data.getMode(), normalized, data.getPosition());
            }
        }
        return false;
    }

    private synchronized boolean filterDuplicate(long id, int mode, String normalizedText, long positionMs) {
        if (id != 0L) {
            Boolean remembered = dedupDecisions.get(id);
            if (remembered != null) {
                return remembered;
            }
        }
        String key = mode + ":" + normalizedText;
        WindowRecord prev = recentByKey.get(key);
        boolean reject;
        if (prev != null && prev.firstId != id
                && Math.abs(positionMs - prev.firstPositionMs) <= DUPLICATE_WINDOW_MS) {
            reject = true;
        } else {
            recentByKey.put(key, new WindowRecord(id, positionMs));
            reject = false;
        }
        if (id != 0L) {
            dedupDecisions.put(id, reject);
        }
        return reject;
    }

    static String normalize(String text) {
        String trimmed = text.trim().toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder(trimmed.length());
        boolean lastSpace = false;
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            if (Character.isWhitespace(c)) {
                if (!lastSpace) {
                    sb.append(' ');
                    lastSpace = true;
                }
            } else {
                sb.append(c);
                lastSpace = false;
            }
        }
        return sb.toString();
    }
}
