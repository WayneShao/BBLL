package com.xx.blbl.danmaku;

import com.kuaishou.akdanmaku.data.DanmakuItemData;
import com.kuaishou.akdanmaku.ecs.component.filter.TypeFilter;

/**
 * Fills the library's mode filter from the user's type switches.
 *
 * <p>{@link TypeFilter} rejects the modes it contains.  The old code started
 * from an empty filter and added 5 (top) and/or 4 (bottom) when the matching
 * switch was off.  Rolling (1) was never added, so it was always shown.  This
 * helper keeps that exact result for the defaults and adds mode 1 only when the
 * rolling switch is off, which keeps top/bottom filtering untouched.</p>
 */
public final class DanmakuFilterPolicy {

    private DanmakuFilterPolicy() {
    }

    public static void configureTypeFilter(TypeFilter filter, boolean allowScroll,
            boolean allowTop, boolean allowBottom) {
        filter.clear();
        if (!allowScroll) {
            filter.addFilterItem(DanmakuItemData.DANMAKU_MODE_ROLLING);
        }
        if (!allowTop) {
            filter.addFilterItem(DanmakuItemData.DANMAKU_MODE_CENTER_TOP);
        }
        if (!allowBottom) {
            filter.addFilterItem(DanmakuItemData.DANMAKU_MODE_CENTER_BOTTOM);
        }
    }
}
