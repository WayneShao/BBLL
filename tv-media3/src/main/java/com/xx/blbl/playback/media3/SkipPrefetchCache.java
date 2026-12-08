package com.xx.blbl.playback.media3;

import androidx.annotation.Nullable;
import androidx.media3.common.C;
import androidx.media3.common.util.UnstableApi;
import java.util.Iterator;
import java.util.LinkedList;

/**
 * Bounded, thread-safe in-memory byte-range cache used to hold prefetched DASH
 * media segments right after upcoming auto-skip boundaries (SponsorBlock / OP / ED).
 *
 * <p>Entries are strictly scoped by {@code trackKey} (which embeds the active
 * playback source generation and track role) so bytes from a previous video,
 * quality, codec, or audio track can never be served to a different stream.</p>
 */
@UnstableApi
public final class SkipPrefetchCache {

    /** 16 MiB cap: comfortably holds ~9s of 1080p/4K video + audio without pressuring TV/XR RAM. */
    public static final int DEFAULT_MAX_TOTAL_BYTES = 16 * 1024 * 1024;
    /** Keep at most 3 prefetched ranges per track key. */
    public static final int MAX_ENTRIES_PER_TRACK = 3;

    /** Immutable cached byte slice for a single track key. */
    public static final class Entry {
        public final String trackKey;
        public final long startByte;
        public final byte[] data;
        public final long totalResourceLength;

        Entry(String trackKey, long startByte, byte[] data, long totalResourceLength) {
            this.trackKey = trackKey;
            this.startByte = startByte;
            this.data = data;
            this.totalResourceLength = totalResourceLength > 0L ? totalResourceLength : C.LENGTH_UNSET;
        }

        public long endByteExclusive() {
            return startByte + data.length;
        }
    }

    private final int maxTotalBytes;
    private final LinkedList<Entry> entries = new LinkedList<>();
    private int totalBytes;

    public SkipPrefetchCache() {
        this(DEFAULT_MAX_TOTAL_BYTES);
    }

    public SkipPrefetchCache(int maxTotalBytes) {
        if (maxTotalBytes <= 0) {
            throw new IllegalArgumentException("maxTotalBytes must be > 0");
        }
        this.maxTotalBytes = maxTotalBytes;
    }

    /** Stores a prefetched byte range, evicting oldest entries as needed to stay within budget. */
    public synchronized boolean put(String trackKey, long startByte, byte[] data, long totalResourceLength) {
        if (trackKey == null || trackKey.isEmpty() || startByte < 0L || data == null || data.length == 0) {
            return false;
        }
        if (data.length > this.maxTotalBytes) {
            return false;
        }
        long newEnd = startByte + data.length;
        // Remove any existing entry for the same track at the exact start or completely subsumed.
        int trackCount = 0;
        for (Iterator<Entry> it = this.entries.iterator(); it.hasNext(); ) {
            Entry existing = it.next();
            if (trackKey.equals(existing.trackKey)) {
                if (existing.startByte == startByte
                        || (existing.startByte >= startByte && existing.endByteExclusive() <= newEnd)) {
                    this.totalBytes -= existing.data.length;
                    it.remove();
                } else {
                    trackCount++;
                }
            }
        }
        // Cap entries per track.
        while (trackCount >= MAX_ENTRIES_PER_TRACK) {
            boolean removed = false;
            for (Iterator<Entry> it = this.entries.iterator(); it.hasNext(); ) {
                Entry existing = it.next();
                if (trackKey.equals(existing.trackKey)) {
                    this.totalBytes -= existing.data.length;
                    it.remove();
                    trackCount--;
                    removed = true;
                    break;
                }
            }
            if (!removed) {
                break;
            }
        }
        // Evict global LRU entries until the new slice fits.
        while (this.totalBytes + data.length > this.maxTotalBytes && !this.entries.isEmpty()) {
            Entry oldest = this.entries.removeFirst();
            this.totalBytes -= oldest.data.length;
        }
        if (this.totalBytes + data.length > this.maxTotalBytes) {
            return false;
        }
        this.entries.addLast(new Entry(trackKey, startByte, data, totalResourceLength));
        this.totalBytes += data.length;
        return true;
    }

    /**
     * Looks up a cached entry covering {@code position} for {@code trackKey}.
     * When multiple entries overlap, selects the one providing the most remaining bytes.
     */
    @Nullable
    public synchronized Entry findMatch(@Nullable String trackKey, long position) {
        if (trackKey == null || trackKey.isEmpty() || position < 0L || this.entries.isEmpty()) {
            return null;
        }
        Entry best = null;
        for (Entry entry : this.entries) {
            if (!trackKey.equals(entry.trackKey)) {
                continue;
            }
            if (position >= entry.startByte && position < entry.endByteExclusive()) {
                if (best == null || entry.endByteExclusive() > best.endByteExclusive()) {
                    best = entry;
                }
            }
        }
        if (best != null) {
            this.entries.remove(best);
            this.entries.addLast(best);
        }
        return best;
    }

    /** Returns true if {@code position} is already covered by a cached slice for {@code trackKey}. */
    public synchronized boolean hasCachedByte(@Nullable String trackKey, long position) {
        if (trackKey == null || trackKey.isEmpty() || position < 0L) {
            return false;
        }
        for (Entry entry : this.entries) {
            if (trackKey.equals(entry.trackKey)
                    && position >= entry.startByte
                    && position < entry.endByteExclusive()) {
                return true;
            }
        }
        return false;
    }

    public synchronized void clearTrack(@Nullable String trackKey) {
        if (trackKey == null || trackKey.isEmpty()) {
            return;
        }
        for (Iterator<Entry> it = this.entries.iterator(); it.hasNext(); ) {
            Entry entry = it.next();
            if (trackKey.equals(entry.trackKey)) {
                this.totalBytes -= entry.data.length;
                it.remove();
            }
        }
    }

    public synchronized void clear() {
        this.entries.clear();
        this.totalBytes = 0;
    }

    public synchronized int totalBytes() {
        return this.totalBytes;
    }

    public synchronized int entryCount() {
        return this.entries.size();
    }
}
