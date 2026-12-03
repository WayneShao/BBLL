package com.xx.blbl.danmaku;

import com.kuaishou.akdanmaku.DanmakuConfig;
import com.kuaishou.akdanmaku.data.DanmakuItem;
import com.kuaishou.akdanmaku.data.DanmakuItemData;
import com.kuaishou.akdanmaku.ecs.component.filter.DanmakuDataFilter;
import com.kuaishou.akdanmaku.utils.DanmakuTimer;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Caps how many rolling danmaku may share the visible time window.
 *
 * <p>The library's own {@code QuantityFilter} is not a plain count cap: its
 * public contract is a time-spacing filter, so it cannot express "at most N
 * rolling danmaku in the current screen".  This filter instead keeps the
 * accepted rolling items for one rolling duration (the time a rolling item is
 * on screen), prunes entries that left that window, and drops new entries once
 * the visible-area budget is used up.</p>
 *
 * <p>Only rolling danmaku are counted.  Top/bottom danmaku are short centre
 * items that do not occupy a rolling lane and are controlled by the existing
 * type switches.  Accepted ids are remembered so a filter-generation refresh
 * (alpha, text size, screen area, a seek) cannot double-count the same item.</p>
 */
public final class DanmakuDensityFilter extends DanmakuDataFilter {

    /** Filter-map key, kept away from the ids the library itself uses. */
    public static final int FILTER_PARAMS = 1001;

    private static final long MIN_WINDOW_MS = 1000L;
    private static final float BASE_TEXT_SIZE_PX = 25f;
    private static final float LANE_SPACING = 1.15f;
    private static final float MIN_DENSITY = 0.6f;

    /** Supplies the maximum number of concurrent rolling danmaku. */
    public interface Capacity {
        /**
         * @return the cap for the current configuration, or a value {@code <= 0}
         *         to leave this item unfiltered
         */
        int maxConcurrent(DanmakuConfig config);
    }

    private final Capacity capacity;
    private final LinkedHashMap<Long, Long> accepted = new LinkedHashMap<>();
    /**
     * The budget the accepted map was built for.  The engine caches each
     * entity's verdict by filter generation, so a layout / screen-area / text
     * size / speed change must invalidate both that cache and the accepted map;
     * otherwise items admitted with the old budget keep passing forever.
     */
    private int lastMax = Integer.MIN_VALUE;
    private long lastWindowMs = Long.MIN_VALUE;

    public DanmakuDensityFilter(Capacity capacity) {
        super(FILTER_PARAMS);
        this.capacity = capacity;
    }

    @Override
    public boolean filter(DanmakuItem item, DanmakuTimer timer, DanmakuConfig config) {
        if (item == null) {
            return false;
        }
        DanmakuItemData data = item.getData();
        if (data == null || data.getMode() != DanmakuItemData.DANMAKU_MODE_ROLLING) {
            return false;
        }
        return !allow(data.getDanmakuId(), item.getTimePosition(), config);
    }

    /**
     * Core policy, kept package-visible so tests need no player instance.
     *
     * <p>The engine calls this from its filter thread while a settings change
     * rebuilds the filter list on the UI thread and calls {@link #reset()}.  The
     * two may overlap, so every access to the accepted map is serialised.</p>
     */
    synchronized boolean allow(long danmakuId, long position, DanmakuConfig config) {
        int max = capacity.maxConcurrent(config);
        if (max <= 0) {
            // No cap: forget the previous budget exactly once so coming back to
            // a limited level starts from a clean window.  Layout passes while
            // unlimited therefore never clear or re-evaluate anything.
            if (lastMax != Integer.MIN_VALUE || lastWindowMs != Long.MIN_VALUE) {
                accepted.clear();
                lastMax = Integer.MIN_VALUE;
                lastWindowMs = Long.MIN_VALUE;
            }
            return true;
        }
        long window = config.getRollingDurationMs() > 0
                ? config.getRollingDurationMs() : config.getDurationMs();
        window = Math.max(MIN_WINDOW_MS, window);
        if (max != lastMax || window != lastWindowMs) {
            // The visible budget changed (layout, screen area, text size or
            // rolling time).  Rebuild the allocation for the items the engine
            // re-submits after its filter generation bump.
            accepted.clear();
            lastMax = max;
            lastWindowMs = window;
        }
        prune(position - window, position + window);
        if (accepted.containsKey(danmakuId)) {
            return true;
        }
        if (accepted.size() >= max) {
            return false;
        }
        accepted.put(danmakuId, position);
        return true;
    }

    /** Drops remembered items, e.g. when a new source is loaded. */
    public synchronized void reset() {
        accepted.clear();
    }

    /**
     * Forgets accepted items that cannot share the visible window with
     * {@code position}.  Entries after the window are dropped too, which covers
     * a seek backwards where a later item was accepted before an earlier one.
     */
    private void prune(long fromInclusive, long toInclusive) {
        Iterator<Map.Entry<Long, Long>> iterator = accepted.entrySet().iterator();
        while (iterator.hasNext()) {
            long position = iterator.next().getValue();
            if (position < fromInclusive || position > toInclusive) {
                iterator.remove();
            }
        }
    }

    /**
     * Converts the visible area into a rolling-danmaku budget.
     *
     * <p>The renderer's own text size is
     * {@code clamp(itemSize, 12, 25) * (density - 0.6) * textSizeScale}, so the
     * same formula gives the lane height.  The visible height is the danmaku
     * view height limited by the configured screen part, and each lane may hold
     * one (loose), two (standard) or three (dense) concurrent entries.</p>
     */
    public static int capacity(int level, int viewWidthPx, int viewHeightPx,
            float screenPart, float textSizeScale, float displayDensity) {
        if (level <= DanmakuDisplayOptions.DENSITY_UNLIMITED) {
            return 0;
        }
        int perLane = level >= DanmakuDisplayOptions.DENSITY_DENSE ? 3
                : level >= DanmakuDisplayOptions.DENSITY_STANDARD ? 2 : 1;
        float density = Math.max(MIN_DENSITY, displayDensity) - MIN_DENSITY;
        float scale = Math.max(0.1f, textSizeScale);
        float laneHeight = BASE_TEXT_SIZE_PX * density * scale * LANE_SPACING;
        float visibleHeight = Math.max(0, viewHeightPx)
                * clamp(screenPart, 0.05f, 1f);
        int lanes = (int) Math.floor(visibleHeight / Math.max(1f, laneHeight));
        if (lanes < 1) {
            lanes = 1;
        }
        return lanes * perLane;
    }

    private static float clamp(float value, float min, float max) {
        return value < min ? min : Math.min(value, max);
    }
}
