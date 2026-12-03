package com.xx.blbl.storage;

import java.io.File;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Size and count bookkeeping for the BBLL disk cache directory.
 *
 * <p>Direct port of the shipped {@code C5.b}. The cache is capped at 50&nbsp;MB
 * ({@link #c}) and {@link Integer#MAX_VALUE} entries ({@link #d}); whenever a
 * write would exceed a cap, the entry with the oldest recorded timestamp is
 * deleted until the new file fits.</p>
 *
 * <p>Field names and visibility are part of the canonical contract:
 * {@code com.xx.blbl.ui.fragment.h} purges the cache from the settings screen
 * through {@link #e}, {@link #a} and {@link #f}.</p>
 */
public final class DiskCacheStore {

    /** Cache directory. */
    public final File cacheDir;

    /** File to last-modified mapping used for the eviction order. */
    public final Map lastUsageDates = Collections.synchronizedMap(new HashMap());

    /** Maximum total size in bytes. */
    public final long sizeLimitBytes = 50000000L;

    /** Maximum number of cache files. */
    public final int countLimit = Integer.MAX_VALUE;

    /** Current total size in bytes. */
    public final AtomicLong cacheSizeBytes = new AtomicLong();

    /** Current number of cache files. */
    public final AtomicInteger cacheCount = new AtomicInteger();

    public DiskCacheStore(File file) {
        this.cacheDir = file;
        new Thread(new DiskCacheInitializer(this)).start();
    }

    /**
     * Registers a file that was just written and evicts the oldest entries
     * until the new size fits the caps, then marks the file as most recently
     * used.
     *
     * <p>Mirrors the shipped arithmetic exactly, including the fact that
     * {@link #b()} returns {@code 0} for an empty map; callers are expected to
     * have at least one registered entry whenever a cap is exceeded.</p>
     */
    public static void registerFile(DiskCacheStore owner, File file) {
        AtomicLong size;
        AtomicInteger count = owner.cacheCount;
        int current = count.get();
        while (true) {
            int next = current + 1;
            size = owner.cacheSizeBytes;
            if (next <= owner.countLimit) {
                break;
            }
            size.addAndGet(-owner.evictOldest());
            current = count.addAndGet(-1);
        }
        count.addAndGet(1);

        long length = file.length();
        long total = size.get();
        while (total + length > owner.sizeLimitBytes) {
            total = size.addAndGet(-owner.evictOldest());
        }
        size.addAndGet(length);

        long now = System.currentTimeMillis();
        file.setLastModified(now);
        owner.lastUsageDates.put(file, Long.valueOf(now));
    }

    /**
     * Deletes the entry with the oldest recorded timestamp and returns its
     * length, or {@code 0} when nothing is registered.
     *
     * <p>The shipped method removed the map entry only when the delete
     * succeeded; that is preserved so a failed delete cannot silently shrink
     * the accounting.</p>
     */
    public final long evictOldest() {
        if (this.lastUsageDates.isEmpty()) {
            return 0L;
        }
        Set<Map.Entry> entries = this.lastUsageDates.entrySet();
        File victim = null;
        Long oldest = null;
        synchronized (this.lastUsageDates) {
            for (Map.Entry entry : entries) {
                if (victim == null) {
                    victim = (File) entry.getKey();
                    oldest = (Long) entry.getValue();
                } else {
                    Long value = (Long) entry.getValue();
                    if (value.longValue() < oldest.longValue()) {
                        victim = (File) entry.getKey();
                        oldest = value;
                    }
                }
            }
        }
        long length = victim.length();
        if (victim.delete()) {
            this.lastUsageDates.remove(victim);
        }
        return length;
    }
}
