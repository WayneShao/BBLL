package com.xx.blbl.storage;

import java.io.File;

/**
 * Initialises {@link b} from the files already on disk.
 *
 * <p>Port of the seeding branch of the shipped {@code C5.a} runnable, which
 * {@code C5.b}'s constructor started as {@code new a(this, 0)}: it stats every
 * file in the cache directory, records its last-modified time and publishes the
 * cached size/count totals.</p>
 */
final class DiskCacheInitializer implements Runnable {

    private final DiskCacheStore owner;

    DiskCacheInitializer(DiskCacheStore owner) {
        this.owner = owner;
    }

    @Override
    public void run() {
        File[] files = this.owner.cacheDir.listFiles();
        if (files == null) {
            return;
        }
        // The shipped scan accumulated the size into an int; kept as-is.
        int size = 0;
        int count = 0;
        for (File file : files) {
            size = (int) (file.length() + ((long) size));
            count++;
            this.owner.lastUsageDates.put(file, Long.valueOf(file.lastModified()));
        }
        this.owner.cacheSizeBytes.set(size);
        this.owner.cacheCount.set(count);
    }
}
