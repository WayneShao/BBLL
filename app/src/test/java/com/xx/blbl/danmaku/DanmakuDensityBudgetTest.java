package com.xx.blbl.danmaku;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * The engine caches each entity's filter verdict by filter generation, so the
 * player must bump the generation exactly when the density budget moves.  The
 * gate is small but a regression here either freezes stale verdicts (no bump) or
 * re-evaluates on every layout pass (bump too often).
 */
public class DanmakuDensityBudgetTest {

    @Test
    public void theFirstPublishIsAlwaysNeeded() {
        DanmakuDensityBudget budget = new DanmakuDensityBudget();
        assertTrue(budget.update(4, 3800L));
        assertEquals(4, budget.getMax());
        assertEquals(3800L, budget.getWindowMs());
    }

    @Test
    public void anUnchangedBudgetNeverReevaluates() {
        DanmakuDensityBudget budget = new DanmakuDensityBudget();
        assertTrue(budget.update(4, 3800L));
        assertFalse(budget.update(4, 3800L));
        assertFalse(budget.update(4, 3800L));
    }

    @Test
    public void aShrinkOrExpansionAlwaysReevaluates() {
        DanmakuDensityBudget budget = new DanmakuDensityBudget();
        assertTrue(budget.update(6, 3800L));
        assertTrue("text size or screen area shrank the budget", budget.update(3, 3800L));
        assertTrue("the budget grew back", budget.update(6, 3800L));
        assertFalse(budget.update(6, 3800L));
    }

    @Test
    public void aNewRollingWindowReevaluatesEvenWithTheSameCap() {
        DanmakuDensityBudget budget = new DanmakuDensityBudget();
        assertTrue(budget.update(3, 3800L));
        assertTrue("speed change", budget.update(3, 1200L));
        assertTrue("speed change back", budget.update(3, 7000L));
        assertFalse(budget.update(3, 7000L));
    }

    @Test
    public void theUnlimitedLevelNeverLoopsAndLeavingItReevaluates() {
        DanmakuDensityBudget budget = new DanmakuDensityBudget();
        assertTrue(budget.update(DanmakuDensityBudget.NO_LIMIT, 0L));
        assertFalse("layout passes at unlimited density do nothing",
                budget.update(DanmakuDensityBudget.NO_LIMIT, 0L));
        assertFalse(budget.update(DanmakuDensityBudget.NO_LIMIT, 0L));

        assertTrue("entering a capped level re-evaluates", budget.update(5, 3800L));
        assertTrue("leaving it must bring the dropped items back",
                budget.update(DanmakuDensityBudget.NO_LIMIT, 0L));
        assertFalse(budget.update(DanmakuDensityBudget.NO_LIMIT, 0L));
    }
}
