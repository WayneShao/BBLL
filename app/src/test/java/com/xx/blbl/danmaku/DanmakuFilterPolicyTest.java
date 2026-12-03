package com.xx.blbl.danmaku;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.kuaishou.akdanmaku.data.DanmakuItemData;
import com.kuaishou.akdanmaku.ecs.component.filter.TypeFilter;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;

/**
 * Pins the shipped rendering.  Before this feature the type filter was created
 * empty and only 5 (top) and 4 (bottom) were added from the two existing
 * switches; mode 1 (rolling) was never mentioned.  The default options must
 * keep exactly that filter set.
 */
public class DanmakuFilterPolicyTest {

    private static Set<Integer> modes(boolean scroll, boolean top, boolean bottom) {
        TypeFilter filter = new TypeFilter();
        DanmakuFilterPolicy.configureTypeFilter(filter, scroll, top, bottom);
        return new HashSet<>(filter.getFilterSet());
    }

    @Test
    public void defaultsMatchTheOldTopBottomFilterExactly() {
        Set<Integer> defaults = modes(true, false, false);
        assertEquals(2, defaults.size());
        assertTrue(defaults.contains(DanmakuItemData.DANMAKU_MODE_CENTER_TOP));
        assertTrue(defaults.contains(DanmakuItemData.DANMAKU_MODE_CENTER_BOTTOM));
        assertFalse(defaults.contains(DanmakuItemData.DANMAKU_MODE_ROLLING));
    }

    @Test
    public void switchingRollingOffAddsOnlyModeOne() {
        Set<Integer> modes = modes(false, false, false);
        assertEquals(3, modes.size());
        assertTrue(modes.contains(DanmakuItemData.DANMAKU_MODE_ROLLING));
        assertTrue(modes.contains(DanmakuItemData.DANMAKU_MODE_CENTER_TOP));
        assertTrue(modes.contains(DanmakuItemData.DANMAKU_MODE_CENTER_BOTTOM));
    }

    @Test
    public void allVisibleProducesNoFilteredMode() {
        assertTrue(modes(true, true, true).isEmpty());
    }

    @Test
    public void reconfigureDoesNotLeaveStaleModesBehind() {
        TypeFilter filter = new TypeFilter();
        DanmakuFilterPolicy.configureTypeFilter(filter, false, false, false);
        DanmakuFilterPolicy.configureTypeFilter(filter, true, true, true);
        assertTrue(filter.getFilterSet().isEmpty());
    }

    @Test
    public void topAndBottomSwitchesKeepTheirHistoricalMeaning() {
        // The filter holds the modes that are hidden, so an off switch shows up
        // as a member and an on switch does not.
        assertTrue(modes(true, true, false).contains(DanmakuItemData.DANMAKU_MODE_CENTER_BOTTOM));
        assertFalse(modes(true, true, false).contains(DanmakuItemData.DANMAKU_MODE_CENTER_TOP));
        assertTrue(modes(true, false, true).contains(DanmakuItemData.DANMAKU_MODE_CENTER_TOP));
        assertFalse(modes(true, false, true).contains(DanmakuItemData.DANMAKU_MODE_CENTER_BOTTOM));
    }
}

