package com.xx.blbl.ui.view.seekpreview;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Small LRU cache bounded by the retained payload size instead of an entry
 * count, so one large sprite page cannot silently exceed the preview budget.
 *
 * <p>Not thread-safe on its own: {@link SeekPreviewLoader} owns every access
 * and guards it with its state lock.</p>
 */
public final class ByteBudgetCache<K, V> {

    public interface SizeOf<V> {
        int sizeOf(V value);
    }

    private final long maxBytes;
    private final SizeOf<V> sizeOf;
    private final LinkedHashMap<K, V> entries;
    private long retainedBytes;

    public ByteBudgetCache(long maxBytes, SizeOf<V> sizeOf) {
        if (maxBytes <= 0) {
            throw new IllegalArgumentException("maxBytes must be positive");
        }
        if (sizeOf == null) {
            throw new NullPointerException("sizeOf");
        }
        this.maxBytes = maxBytes;
        this.sizeOf = sizeOf;
        this.entries = new LinkedHashMap<>(16, 0.75f, true);
    }

    public V get(K key) {
        return this.entries.get(key);
    }

    public boolean containsKey(K key) {
        return this.entries.containsKey(key);
    }

    /**
     * Stores an entry and evicts least-recently-used entries until the budget
     * fits. An entry larger than the whole budget is rejected instead of
     * flushing the cache for something that can never fit.
     */
    public void put(K key, V value) {
        if (key == null || value == null) {
            return;
        }
        int valueBytes = this.sizeOf.sizeOf(value);
        if (valueBytes <= 0 || valueBytes > this.maxBytes) {
            return;
        }
        V previous = this.entries.remove(key);
        if (previous != null) {
            this.retainedBytes -= this.sizeOf.sizeOf(previous);
        }
        this.entries.put(key, value);
        this.retainedBytes += valueBytes;
        trim();
    }

    public void clear() {
        this.entries.clear();
        this.retainedBytes = 0;
    }

    public int size() {
        return this.entries.size();
    }

    public long retainedBytes() {
        return this.retainedBytes;
    }

    private void trim() {
        Iterator<Map.Entry<K, V>> iterator = this.entries.entrySet().iterator();
        while (this.retainedBytes > this.maxBytes && iterator.hasNext()) {
            Map.Entry<K, V> eldest = iterator.next();
            this.retainedBytes -= this.sizeOf.sizeOf(eldest.getValue());
            iterator.remove();
        }
    }
}
