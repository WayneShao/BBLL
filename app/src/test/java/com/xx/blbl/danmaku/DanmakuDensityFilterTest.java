package com.xx.blbl.danmaku;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.kuaishou.akdanmaku.DanmakuConfig;
import com.kuaishou.akdanmaku.data.DanmakuItem;
import com.kuaishou.akdanmaku.data.DanmakuItemData;
import com.kuaishou.akdanmaku.ecs.component.filter.DanmakuFilters;
import com.kuaishou.akdanmaku.ecs.component.filter.TypeFilter;
import com.kuaishou.akdanmaku.utils.DanmakuTimer;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Robolectric is required even for the pure policy checks: constructing the
 * library's {@code DanmakuItem} initialises {@code DanmakuContext}, which needs
 * an Android {@code Looper}, and the config logging calls {@code android.util.Log}.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = android.app.Application.class)
public class DanmakuDensityFilterTest {

    /** Robolectric 4.12.2 cannot instrument JDK 23+ class files. */
    @BeforeClass
    public static void requireInstrumentableJvm() {
        Assume.assumeTrue("Robolectric 4.12.2 needs a JDK it can instrument (<= 22); run on JDK 17/21",
                jvmMajor() <= 22);
    }

    private static int jvmMajor() {
        String spec = System.getProperty("java.specification.version", "21");
        try {
            return spec.startsWith("1.") ? Integer.parseInt(spec.substring(2))
                    : Integer.parseInt(spec.split("\\.")[0]);
        } catch (NumberFormatException e) {
            return 21;
        }
    }

    private static DanmakuConfig config(long windowMs) {
        DanmakuConfig config = new DanmakuConfig();
        config.setRollingDurationMs(windowMs);
        config.setDurationMs(windowMs);
        return config;
    }

    private static DanmakuDensityFilter filter(int cap) {
        return new DanmakuDensityFilter(c -> cap);
    }

    private static DanmakuItemData data(long id, long position, int mode) {
        return new DanmakuItemData(id, position, "d" + id, mode, 25, -1, 0, 0, 0,
                (Long) null, DanmakuItemData.MERGED_TYPE_NORMAL);
    }

    private static DanmakuItem item(long id, long position, int mode) {
        // A null player still gives the item the library's default timer.
        return new DanmakuItem(data(id, position, mode), null);
    }

    /**
     * Mirrors {@code MyPlayerView.dmDensityCapacity}: the cap comes from the
     * real view metrics plus the config values the settings panel changes.
     */
    private static final class Viewport implements DanmakuDensityFilter.Capacity {
        int level = DanmakuDisplayOptions.DENSITY_LOOSE;
        int widthPx = 1920;
        int heightPx = 1080;
        float displayDensity = 2f;

        @Override
        public int maxConcurrent(DanmakuConfig config) {
            return DanmakuDensityFilter.capacity(level, widthPx, heightPx,
                    config.getScreenPart(), config.getTextSizeScale(), displayDensity);
        }
    }

    /**
     * The settings the player starts from: a quarter-height area, default text
     * size and the default 3.8s rolling time.  At 1080p this leaves three lanes
     * (three rolling items for the loose level).
     */
    private static DanmakuConfig viewportConfig() {
        DanmakuConfig config = config(4000);
        config = DanmakuSettings.withTextSize(config, 1.0f);
        config = DanmakuSettings.withScreenPart(config, 0.125f);
        return config;
    }

    private static long windowOf(DanmakuConfig config) {
        return config.getRollingDurationMs() > 0
                ? config.getRollingDurationMs() : config.getDurationMs();
    }

    /** Re-submits the same batch, in the same time order, like the engine does. */
    private static void assertRollingVerdicts(DanmakuDensityFilter filter,
            DanmakuConfig config, int total, int allowed) {
        DanmakuTimer timer = new DanmakuTimer();
        for (int id = 1; id <= total; id++) {
            boolean blocked = filter.filter(
                    item(id, id - 1, DanmakuItemData.DANMAKU_MODE_ROLLING), timer, config);
            if (id <= allowed) {
                assertFalse("item " + id + " must stay shown", blocked);
            } else {
                assertTrue("item " + id + " must be capped", blocked);
            }
        }
    }

    /**
     * The engine never calls {@code allow} itself; it iterates the configured
     * data filters and calls {@link DanmakuDataFilter#filter}.  This drives that
     * exact method with real library objects.
     */
    @Test
    public void engineEntryPointRejectsOnlyRollingItemsOverTheCap() {
        DanmakuDensityFilter filter = filter(2);
        DanmakuConfig config = config(4000);
        DanmakuTimer timer = new DanmakuTimer();

        assertFalse("first rolling item is shown",
                filter.filter(item(1, 0, DanmakuItemData.DANMAKU_MODE_ROLLING), timer, config));
        assertFalse("second rolling item is shown",
                filter.filter(item(2, 1, DanmakuItemData.DANMAKU_MODE_ROLLING), timer, config));
        assertTrue("third rolling item is capped",
                filter.filter(item(3, 2, DanmakuItemData.DANMAKU_MODE_ROLLING), timer, config));
        assertFalse("top danmaku are not part of the budget",
                filter.filter(item(4, 3, DanmakuItemData.DANMAKU_MODE_CENTER_TOP), timer, config));
        assertFalse("bottom danmaku are not part of the budget",
                filter.filter(item(5, 4, DanmakuItemData.DANMAKU_MODE_CENTER_BOTTOM), timer, config));
    }

    /**
     * Same behaviour through {@code DanmakuFilters}, the public object the
     * player builds from {@code DanmakuConfig.dataFilter}: the first filter that
     * rejects wins and reports its own filter id.
     */
    @Test
    public void libraryFilterChainReportsTheDensityFilterAsTheBlocker() {
        DanmakuDensityFilter density = filter(1);
        TypeFilter types = new TypeFilter();
        DanmakuFilters chain = new DanmakuFilters();
        chain.setDataFilter(Arrays.asList(types, density));
        DanmakuConfig config = config(4000);
        DanmakuTimer timer = new DanmakuTimer();

        assertFalse(chain.filterData(item(1, 0, DanmakuItemData.DANMAKU_MODE_ROLLING), timer, config)
                .getFiltered());
        DanmakuFilters.FilterResult capped =
                chain.filterData(item(2, 1, DanmakuItemData.DANMAKU_MODE_ROLLING), timer, config);
        assertTrue(capped.getFiltered());
        assertEquals(DanmakuDensityFilter.FILTER_PARAMS, capped.getFilterParam());
    }

    /** The library type filter must keep rejecting the switched-off modes. */    @Test
    public void typeFilterEntryPointStillHidesTheSwitchedOffModes() {
        TypeFilter types = new TypeFilter();
        DanmakuFilterPolicy.configureTypeFilter(types, true, false, false);
        DanmakuConfig config = config(4000);
        DanmakuTimer timer = new DanmakuTimer();

        assertFalse(types.filter(item(1, 0, DanmakuItemData.DANMAKU_MODE_ROLLING), timer, config));
        assertTrue(types.filter(item(2, 0, DanmakuItemData.DANMAKU_MODE_CENTER_TOP), timer, config));
        assertTrue(types.filter(item(3, 0, DanmakuItemData.DANMAKU_MODE_CENTER_BOTTOM), timer, config));

        DanmakuFilterPolicy.configureTypeFilter(types, true, true, true);
        assertFalse(types.filter(item(2, 0, DanmakuItemData.DANMAKU_MODE_CENTER_TOP), timer, config));
        assertFalse(types.filter(item(3, 0, DanmakuItemData.DANMAKU_MODE_CENTER_BOTTOM), timer, config));
    }

    @Test
    public void unlimitedLeavesEveryRollingItemAlone() {
        DanmakuDensityFilter filter = filter(0);
        DanmakuConfig config = config(4000);
        for (int i = 0; i < 500; i++) {
            assertTrue("item " + i, filter.allow(i, i, config));
        }
    }

    @Test
    public void capLimitsItemsInsideTheVisibleWindow() {
        DanmakuDensityFilter filter = filter(5);
        DanmakuConfig config = config(8000);
        for (int i = 0; i < 5; i++) {
            assertTrue("accepted " + i, filter.allow(i, i, config));
        }
        for (int i = 5; i < 50; i++) {
            assertFalse("rejected " + i, filter.allow(i, i, config));
        }
    }

    @Test
    public void itemsThatLeftTheWindowMakeRoom() {
        DanmakuDensityFilter filter = filter(2);
        DanmakuConfig config = config(1000);
        assertTrue(filter.allow(1, 0, config));
        assertTrue(filter.allow(2, 100, config));
        assertFalse(filter.allow(3, 200, config));
        // 0 and 100 are both outside [1500, 3500], so both slots are free again.
        assertTrue(filter.allow(4, 2500, config));
        assertTrue(filter.allow(5, 2501, config));
        assertFalse(filter.allow(6, 2502, config));
    }

    @Test
    public void seekBackwardsDropsItemsThatAreNowInTheFuture() {
        DanmakuDensityFilter filter = filter(2);
        DanmakuConfig config = config(2000);
        assertTrue(filter.allow(1, 10000, config));
        assertTrue(filter.allow(2, 10001, config));
        assertFalse(filter.allow(3, 10002, config));
        // New position far before the accepted pair: they cannot be on screen.
        assertTrue(filter.allow(4, 0, config));
        assertTrue(filter.allow(5, 1, config));
        assertFalse(filter.allow(6, 2, config));
    }

    @Test
    public void theSameItemIsNeverCountedTwice() {
        DanmakuDensityFilter filter = filter(1);
        DanmakuConfig config = config(4000);
        assertTrue(filter.allow(7, 0, config));
        assertTrue("re-evaluation of the same item", filter.allow(7, 0, config));
        assertFalse(filter.allow(8, 1, config));
    }

    @Test
    public void resetFreesTheBudget() {
        DanmakuDensityFilter filter = filter(2);
        DanmakuConfig config = config(8000);
        assertTrue(filter.allow(1, 0, config));
        assertTrue(filter.allow(2, 1, config));
        assertFalse(filter.allow(3, 2, config));

        filter.reset();

        assertTrue(filter.allow(4, 3, config));
        assertTrue(filter.allow(5, 4, config));
        assertFalse(filter.allow(6, 5, config));
    }

    /**
     * The engine filters on its own thread while a settings change rebuilds the
     * list on the UI thread and calls {@code reset()}.  This used to be a plain
     * {@code LinkedHashMap}, so the prune iterator could see a concurrent
     * {@code clear()} and throw {@link java.util.ConcurrentModificationException}.
     */
    @Test
    public void resetFromAnotherThreadNeverCorruptsTheWindow() throws Exception {
        final DanmakuDensityFilter filter = filter(3);
        final DanmakuConfig config = config(4000);
        final int iterations = 20000;
        final CountDownLatch start = new CountDownLatch(1);
        final boolean[] failed = {false};

        Thread engine = new Thread(() -> {
            try {
                start.await();
                for (int i = 0; i < iterations; i++) {
                    filter.allow(i, i, config);
                }
            } catch (Throwable error) {
                failed[0] = true;
            }
        }, "engine-filter");
        Thread ui = new Thread(() -> {
            try {
                start.await();
                for (int i = 0; i < iterations; i++) {
                    filter.reset();
                }
            } catch (Throwable error) {
                failed[0] = true;
            }
        }, "ui-rebuild");

        engine.start();
        ui.start();
        start.countDown();
        engine.join(TimeUnit.SECONDS.toMillis(20));
        ui.join(TimeUnit.SECONDS.toMillis(20));

        if (engine.isAlive() || ui.isAlive()) {
            fail("filter and reset deadlocked");
        }
        assertFalse("concurrent filter/reset threw", failed[0]);
    }

    @Test
    public void capacityUsesVisibleLanesAndLevel() {
        int loose = DanmakuDensityFilter.capacity(DanmakuDisplayOptions.DENSITY_LOOSE,
                1920, 1080, 1.0f, 1.0f, 2.0f);
        int standard = DanmakuDensityFilter.capacity(DanmakuDisplayOptions.DENSITY_STANDARD,
                1920, 1080, 1.0f, 1.0f, 2.0f);
        int dense = DanmakuDensityFilter.capacity(DanmakuDisplayOptions.DENSITY_DENSE,
                1920, 1080, 1.0f, 1.0f, 2.0f);

        assertTrue("loose must allow at least one lane", loose >= 1);
        assertEquals(loose * 2, standard);
        assertEquals(loose * 3, dense);
        assertEquals(0, DanmakuDensityFilter.capacity(
                DanmakuDisplayOptions.DENSITY_UNLIMITED, 1920, 1080, 1.0f, 1.0f, 2.0f));
    }

    @Test
    public void capacityFollowsVisibleAreaAndTextSize() {
        int full = DanmakuDensityFilter.capacity(DanmakuDisplayOptions.DENSITY_LOOSE,
                1920, 1080, 1.0f, 1.0f, 2.0f);
        int half = DanmakuDensityFilter.capacity(DanmakuDisplayOptions.DENSITY_LOOSE,
                1920, 1080, 0.5f, 1.0f, 2.0f);
        int largeText = DanmakuDensityFilter.capacity(DanmakuDisplayOptions.DENSITY_LOOSE,
                1920, 1080, 1.0f, 2.0f, 2.0f);

        assertTrue("half the screen must allow fewer lanes", half < full);
        assertTrue("larger text must allow fewer lanes", largeText < full);
        assertTrue("a visible area always allows one lane",
                DanmakuDensityFilter.capacity(DanmakuDisplayOptions.DENSITY_LOOSE,
                        100, 1, 0.05f, 2.8f, 1.0f) >= 1);
    }

    /**
     * The live-update path in the player is
     * {@code DanmakuSettings.withDataFilters(config, filters)} followed by
     * {@code updateFilter()} and {@code player.updateConfig(config)}.  This pins
     * the two config-level halves of that path: the new filter list is actually
     * stored, and the unrelated settings the user already had are untouched.
     */
    @Test
    public void liveUpdateConfigKeepsFiltersAndExistingSettings() {
        DanmakuConfig config = config(5000);
        config.setScreenPart(0.5f);
        config.setTextSizeScale(1.25f);
        config.setAlpha(0.8f);

        DanmakuDensityFilter density = filter(3);
        TypeFilter types = new TypeFilter();
        DanmakuConfig updated = DanmakuSettings.withDataFilters(config,
                Arrays.asList(types, density));

        assertEquals(2, updated.getDataFilter().size());
        assertSame(types, updated.getDataFilter().get(0));
        assertSame(density, updated.getDataFilter().get(1));
        assertEquals(0.5f, updated.getScreenPart(), 0.0001f);
        assertEquals(1.25f, updated.getTextSizeScale(), 0.0001f);
        assertEquals(0.8f, updated.getAlpha(), 0.0001f);
        assertEquals(5000L, updated.getRollingDurationMs());
        assertEquals(5000L, updated.getDurationMs());
        // The engine listens to these generations; bumping them must be safe.
        updated.updateFilter();
    }

    /**
     * G: the engine caches every entity's verdict per filter generation.  When
     * the text size shrinks the visible lane count, the already-judged batch must
     * be re-evaluated against the smaller budget instead of keeping the old
     * allocation.  The config half mirrors {@code MyPlayerView.onDmTextSize}.
     */
    @Test
    public void shrinkingTextSizeRebudgetsTheSameJudgedBatch() {
        Viewport viewport = new Viewport();
        DanmakuConfig config = viewportConfig();
        DanmakuDensityFilter filter = new DanmakuDensityFilter(viewport);

        assertEquals(3, viewport.maxConcurrent(config));
        assertRollingVerdicts(filter, config, 6, 3);

        // Exact call site: DanmakuSettings.withTextSize + config.updateFilter().
        config = DanmakuSettings.withTextSize(config, 2.8f);
        config.updateFilter();

        assertEquals(1, viewport.maxConcurrent(config));
        assertRollingVerdicts(filter, config, 6, 1);
    }

    /**
     * The opposite direction: a larger visible area must hand the budget back to
     * items that were rejected before, not just unblock new arrivals.
     */
    @Test
    public void expandingScreenAreaRebudgetsTheSameJudgedBatch() {
        Viewport viewport = new Viewport();
        DanmakuConfig config = DanmakuSettings.withTextSize(viewportConfig(), 2.8f);
        DanmakuDensityFilter filter = new DanmakuDensityFilter(viewport);

        assertEquals(1, viewport.maxConcurrent(config));
        assertRollingVerdicts(filter, config, 6, 1);

        // Exact call site: DanmakuSettings.withScreenPart + config.updateFilter().
        config = DanmakuSettings.withScreenPart(config, 0.5f);
        config.updateFilter();

        assertEquals(4, viewport.maxConcurrent(config));
        assertRollingVerdicts(filter, config, 6, 4);
    }

    /**
     * Speed changes move the rolling window.  Expanding it means two items that
     * never shared the screen now share it, so the older verdict is stale.
     */
    @Test
    public void expandingTheRollingWindowInvalidatesTheOldAllocation() {
        DanmakuDensityFilter filter = filter(1);
        DanmakuConfig config = config(2000);
        assertTrue(filter.allow(1, 0, config));
        assertTrue("item 1 has already left the 2s window", filter.allow(2, 5000, config));

        // Exact call site: DanmakuSettings.withDuration + config.updateFilter().
        config = DanmakuSettings.withDuration(config, 8000);
        config.updateFilter();

        assertTrue("the 8s window re-admits the earlier item", filter.allow(1, 0, config));
        assertFalse("both now share the window under a cap of one",
                filter.allow(2, 5000, config));
    }

    /**
     * A rebuild that does not move the budget (top/bottom switch, a layout pass
     * with the same size) must keep the allocation, otherwise accepted items
     * flicker as the filter list is re-submitted.
     */
    @Test
    public void unchangedSettingsKeepTheAlreadyJudgedAllocation() {
        DanmakuDensityFilter filter = filter(2);
        DanmakuConfig config = config(4000);
        assertTrue(filter.allow(1, 0, config));
        assertTrue(filter.allow(2, 1, config));
        assertFalse(filter.allow(3, 2, config));

        // Same batch, reordered: only the retained allocation can explain this.
        assertFalse("a blocked item must stay blocked", filter.allow(3, 2, config));
        assertTrue("an accepted item must stay accepted", filter.allow(2, 1, config));
        assertTrue(filter.allow(1, 0, config));
    }

    /**
     * G's other half: the player must ask for re-evaluation only when the
     * budget really moved.  This drives the same capacity formula with the real
     * settings APIs and the gate {@code MyPlayerView.refreshDmDensityBudget}
     * uses.
     */
    @Test
    public void budgetGateOnlyFiresWhenTheRealBudgetMoves() {
        Viewport viewport = new Viewport();
        DanmakuConfig config = viewportConfig();
        DanmakuDensityBudget budget = new DanmakuDensityBudget();

        assertTrue("the first publish is always needed",
                budget.update(viewport.maxConcurrent(config), windowOf(config)));
        assertEquals(3, budget.getMax());
        assertEquals(4000L, budget.getWindowMs());

        assertFalse("an unchanged layout pass must not re-evaluate",
                budget.update(viewport.maxConcurrent(config), windowOf(config)));

        DanmakuConfig slightlyLarger = DanmakuSettings.withTextSize(config, 1.05f);
        assertFalse("still three lanes, so the budget is identical",
                budget.update(viewport.maxConcurrent(slightlyLarger), windowOf(slightlyLarger)));

        DanmakuConfig tooLarge = DanmakuSettings.withTextSize(config, 2.8f);
        assertTrue("one lane is a different budget",
                budget.update(viewport.maxConcurrent(tooLarge), windowOf(tooLarge)));

        assertFalse("recording the same budget twice changes nothing",
                budget.update(viewport.maxConcurrent(tooLarge), windowOf(tooLarge)));

        DanmakuConfig faster = DanmakuSettings.withDuration(tooLarge, 1200);
        assertTrue("a new rolling time is a new budget even at the same cap",
                budget.update(viewport.maxConcurrent(faster), windowOf(faster)));
    }

    /** The unlimited level must never be turned into a reset loop by layout. */
    @Test
    public void unlimitedDensityNeverRequestsReevaluation() {
        DanmakuDensityBudget budget = new DanmakuDensityBudget();
        assertTrue(budget.update(DanmakuDensityBudget.NO_LIMIT, 0L));
        assertFalse(budget.update(DanmakuDensityBudget.NO_LIMIT, 0L));
        assertFalse(budget.update(DanmakuDensityBudget.NO_LIMIT, 0L));

        // Coming back to a capped level is a real change.
        assertTrue(budget.update(3, 4000L));
        // And going unlimited again is one, so previously dropped items return.
        assertTrue(budget.update(DanmakuDensityBudget.NO_LIMIT, 0L));
        assertFalse(budget.update(DanmakuDensityBudget.NO_LIMIT, 0L));
    }

    /**
     * The density cap must sit beside the existing type switches: top/bottom
     * keep following their own prefs and never consume rolling budget.
     */
    @Test
    public void densityCapKeepsTopAndBottomSwitchesWorking() {
        Viewport viewport = new Viewport();
        DanmakuConfig config = viewportConfig();
        DanmakuDensityFilter density = new DanmakuDensityFilter(viewport);
        TypeFilter types = new TypeFilter();
        DanmakuFilters chain = new DanmakuFilters();
        chain.setDataFilter(Arrays.asList(types, density));
        DanmakuTimer timer = new DanmakuTimer();

        DanmakuFilterPolicy.configureTypeFilter(types, true, false, false);
        assertTrue("top is switched off",
                chain.filterData(item(1, 0, DanmakuItemData.DANMAKU_MODE_CENTER_TOP), timer, config)
                        .getFiltered());
        assertTrue("bottom is switched off",
                chain.filterData(item(2, 0, DanmakuItemData.DANMAKU_MODE_CENTER_BOTTOM), timer, config)
                        .getFiltered());

        for (int id = 3; id <= 5; id++) {
            assertFalse("rolling item " + id + " fits the budget",
                    chain.filterData(item(id, id, DanmakuItemData.DANMAKU_MODE_ROLLING), timer, config)
                            .getFiltered());
        }
        DanmakuFilters.FilterResult capped = chain.filterData(
                item(6, 6, DanmakuItemData.DANMAKU_MODE_ROLLING), timer, config);
        assertTrue(capped.getFiltered());
        assertEquals(DanmakuDensityFilter.FILTER_PARAMS, capped.getFilterParam());

        DanmakuFilterPolicy.configureTypeFilter(types, true, true, true);
        assertFalse("top can be switched back on",
                chain.filterData(item(7, 7, DanmakuItemData.DANMAKU_MODE_CENTER_TOP), timer, config)
                        .getFiltered());
        assertFalse("bottom can be switched back on",
                chain.filterData(item(8, 8, DanmakuItemData.DANMAKU_MODE_CENTER_BOTTOM), timer, config)
                        .getFiltered());
    }
}

