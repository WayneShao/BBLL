package com.xx.blbl.ui.view.seekpreview;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ByteBudgetCacheTest {

    private static ByteBudgetCache<String, Integer> cache(long maxBytes) {
        return new ByteBudgetCache<>(maxBytes, new ByteBudgetCache.SizeOf<Integer>() {
            @Override
            public int sizeOf(Integer value) {
                return value.intValue();
            }
        });
    }

    @Test
    public void retainsEntriesUntilTheByteBudgetIsReached() {
        ByteBudgetCache<String, Integer> cache = cache(10);
        cache.put("a", 4);
        cache.put("b", 4);
        assertEquals(8, cache.retainedBytes());
        assertEquals(2, cache.size());
        assertEquals(Integer.valueOf(4), cache.get("a"));
    }

    @Test
    public void evictsLeastRecentlyUsedEntryToMakeRoom() {
        ByteBudgetCache<String, Integer> cache = cache(6);
        cache.put("a", 2);
        cache.put("b", 2);
        cache.put("c", 2);
        // Touch "a" so "b" becomes the eldest.
        assertEquals(Integer.valueOf(2), cache.get("a"));
        cache.put("d", 2);
        assertEquals(6, cache.retainedBytes());
        assertTrue(cache.containsKey("a"));
        assertFalse(cache.containsKey("b"));
        assertTrue(cache.containsKey("c"));
        assertTrue(cache.containsKey("d"));
    }

    @Test
    public void rejectsAnEntryLargerThanTheWholeBudget() {
        ByteBudgetCache<String, Integer> cache = cache(3);
        cache.put("huge", 4);
        assertFalse(cache.containsKey("huge"));
        assertEquals(0, cache.size());
        assertEquals(0, cache.retainedBytes());
    }

    @Test
    public void replacingAKeyDoesNotDoubleCountItsBytes() {
        ByteBudgetCache<String, Integer> cache = cache(10);
        cache.put("a", 4);
        cache.put("a", 6);
        assertEquals(6, cache.retainedBytes());
        assertEquals(1, cache.size());
        assertEquals(Integer.valueOf(6), cache.get("a"));
    }

    @Test
    public void clearDropsEverything() {
        ByteBudgetCache<String, Integer> cache = cache(10);
        cache.put("a", 4);
        cache.clear();
        assertEquals(0, cache.size());
        assertEquals(0, cache.retainedBytes());
        assertNull(cache.get("a"));
    }

    @Test
    public void ignoresNullAndNonPositiveSizes() {
        ByteBudgetCache<String, Integer> cache = cache(10);
        cache.put(null, 2);
        cache.put("a", null);
        cache.put("zero", 0);
        cache.put("negative", -1);
        assertEquals(0, cache.size());
    }
}
