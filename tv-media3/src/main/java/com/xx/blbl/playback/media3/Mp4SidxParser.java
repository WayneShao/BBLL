package com.xx.blbl.playback.media3;

import androidx.annotation.Nullable;
import androidx.media3.common.C;
import androidx.media3.common.util.UnstableApi;

/**
 * Pure-Java parser for ISO BMFF {@code sidx} (Segment Index) boxes carried in
 * Bilibili DASH {@code segment_base.index_range} payloads.
 *
 * <p>Uses the same timestamp scaling and floor-search semantics as Media3's
 * {@code FragmentedMp4Extractor} / {@code ChunkIndex} so a prefetched byte
 * range starts at the exact file offset Media3 requests on {@code seekTo(endMs)}.
 */
@UnstableApi
public final class Mp4SidxParser {

    /** Box type 'sidx' = 0x73696478. */
    private static final int BOX_TYPE_SIDX = 0x73696478;
    /** Reject abnormally large index ranges (> 512 KB) to bound prefetch overhead. */
    public static final int MAX_INDEX_RANGE_BYTES = 512 * 1024;

    private Mp4SidxParser() {}

    /** Inclusive byte range {@code [startByte, endByteInclusive]}. */
    public static final class ByteRange {
        public final long startByte;
        public final long endByteInclusive;

        public ByteRange(long startByte, long endByteInclusive) {
            this.startByte = startByte;
            this.endByteInclusive = endByteInclusive;
        }

        public long length() {
            return endByteInclusive - startByte + 1L;
        }
    }

    /** Parsed subsegment index extracted from a single {@code sidx} box. */
    public static final class SidxIndex {
        public final long[] timesUs;
        public final long[] durationsUs;
        public final long[] offsets;
        public final int[] sizes;

        SidxIndex(long[] timesUs, long[] durationsUs, long[] offsets, int[] sizes) {
            this.timesUs = timesUs;
            this.durationsUs = durationsUs;
            this.offsets = offsets;
            this.sizes = sizes;
        }

        public int count() {
            return timesUs.length;
        }

        /**
         * Returns the contiguous byte range covering {@code targetTimeMs} and up to
         * {@code windowDurationMs} following it, bounded by {@code maxBytes}.
         *
         * <p>Returns {@code null} if the index is empty or even the landing subsegment
         * alone exceeds {@code maxBytes}.
         */
        @Nullable
        public ByteRange findPrefetchRange(long targetTimeMs, long windowDurationMs, int maxBytes) {
            int n = timesUs.length;
            if (n == 0 || maxBytes <= 0) {
                return null;
            }
            long targetUs = Math.max(0L, targetTimeMs) * 1000L;
            int startIdx = binarySearchFloor(timesUs, targetUs);
            if (startIdx < 0) {
                startIdx = 0;
            }
            int firstSize = sizes[startIdx];
            if (firstSize <= 0 || firstSize > maxBytes) {
                return null;
            }
            long startByte = offsets[startIdx];
            long totalBytes = firstSize;
            long endTargetUs = targetUs + Math.max(0L, windowDurationMs) * 1000L;
            long coveredEndUs = timesUs[startIdx] + durationsUs[startIdx];
            int idx = startIdx + 1;
            while (idx < n && coveredEndUs < endTargetUs) {
                int nextSize = sizes[idx];
                if (nextSize <= 0 || totalBytes + nextSize > maxBytes) {
                    break;
                }
                // Subsegments must remain contiguous to serve as a single Range fetch.
                if (offsets[idx] != startByte + totalBytes) {
                    break;
                }
                totalBytes += nextSize;
                coveredEndUs = timesUs[idx] + durationsUs[idx];
                idx++;
            }
            return new ByteRange(startByte, startByte + totalBytes - 1L);
        }

        private static int binarySearchFloor(long[] values, long target) {
            int lo = 0;
            int hi = values.length - 1;
            int ans = 0;
            while (lo <= hi) {
                int mid = (lo + hi) >>> 1;
                if (values[mid] <= target) {
                    ans = mid;
                    lo = mid + 1;
                } else {
                    hi = mid - 1;
                }
            }
            return ans;
        }
    }

    /**
     * Parses a Bilibili DASH byte-range string such as {@code "936-2199"}.
     * Returns {@code null} if malformed, negative, inverted, or larger than
     * {@link #MAX_INDEX_RANGE_BYTES}.
     */
    @Nullable
    public static ByteRange parseIndexRange(@Nullable String spec) {
        if (spec == null) {
            return null;
        }
        String trimmed = spec.trim();
        int dash = trimmed.indexOf('-');
        if (dash <= 0 || dash >= trimmed.length() - 1) {
            return null;
        }
        try {
            long start = Long.parseLong(trimmed.substring(0, dash).trim());
            long end = Long.parseLong(trimmed.substring(dash + 1).trim());
            if (start < 0L || end < start) {
                return null;
            }
            long len = end - start + 1L;
            if (len < 32L || len > MAX_INDEX_RANGE_BYTES) {
                return null;
            }
            return new ByteRange(start, end);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    /**
     * Extracts the total resource length from an HTTP {@code Content-Range} header
     * such as {@code "bytes 936-2199/49333889"}. Returns {@link C#LENGTH_UNSET} when
     * absent, wildcarded ({@code *}), or malformed.
     */
    public static long parseContentRangeTotalLength(@Nullable String contentRange) {
        if (contentRange == null) {
            return C.LENGTH_UNSET;
        }
        int slash = contentRange.lastIndexOf('/');
        if (slash < 0 || slash >= contentRange.length() - 1) {
            return C.LENGTH_UNSET;
        }
        String totalStr = contentRange.substring(slash + 1).trim();
        if ("*".equals(totalStr)) {
            return C.LENGTH_UNSET;
        }
        try {
            long total = Long.parseLong(totalStr);
            return total > 0L ? total : C.LENGTH_UNSET;
        } catch (NumberFormatException ignored) {
            return C.LENGTH_UNSET;
        }
    }

    /**
     * Parses an ISO BMFF {@code sidx} box from {@code data} fetched starting at
     * {@code sidxStartByte} in the underlying media resource.
     */
    @Nullable
    public static SidxIndex parse(@Nullable byte[] data, long sidxStartByte) {
        if (data == null || data.length < 32 || sidxStartByte < 0L) {
            return null;
        }
        long boxSize = readUint32(data, 0);
        int boxType = readInt32(data, 4);
        int pos = 8;
        if (boxType != BOX_TYPE_SIDX) {
            return null;
        }
        if (boxSize == 1L) {
            if (data.length < 40) {
                return null;
            }
            boxSize = readInt64(data, 8);
            pos = 16;
        } else if (boxSize == 0L) {
            boxSize = data.length;
        }
        if (boxSize < 32L || boxSize > data.length) {
            return null;
        }
        int boxEnd = (int) boxSize;
        if (pos + 12 > boxEnd) {
            return null;
        }
        int version = data[pos] & 0xFF;
        pos += 4; // version (1) + flags (3)
        pos += 4; // reference_ID
        long timescale = readUint32(data, pos);
        pos += 4;
        if (timescale <= 0L) {
            return null;
        }
        long earliestPresentationTime;
        long firstOffset;
        if (version == 0) {
            if (pos + 8 > boxEnd) {
                return null;
            }
            earliestPresentationTime = readUint32(data, pos);
            pos += 4;
            firstOffset = readUint32(data, pos);
            pos += 4;
        } else if (version == 1) {
            if (pos + 16 > boxEnd) {
                return null;
            }
            earliestPresentationTime = readInt64(data, pos);
            pos += 8;
            firstOffset = readInt64(data, pos);
            pos += 8;
        } else {
            return null;
        }
        if (earliestPresentationTime < 0L || firstOffset < 0L) {
            return null;
        }
        if (pos + 4 > boxEnd) {
            return null;
        }
        pos += 2; // reserved
        int referenceCount = readUint16(data, pos);
        pos += 2;
        if (referenceCount <= 0 || pos + (long) referenceCount * 12L > boxEnd) {
            return null;
        }
        long[] timesUs = new long[referenceCount];
        long[] durationsUs = new long[referenceCount];
        long[] offsets = new long[referenceCount];
        int[] sizes = new int[referenceCount];

        long offset = sidxStartByte + boxSize + firstOffset;
        long time = earliestPresentationTime;
        for (int i = 0; i < referenceCount; i++) {
            int word0 = readInt32(data, pos);
            long subsegmentDuration = readUint32(data, pos + 4);
            pos += 12; // skip 4-byte SAP word too
            if ((word0 & 0x80000000) != 0) {
                // Hierarchical sidx (reference_type == 1) is not supported.
                return null;
            }
            int referencedSize = word0 & 0x7FFFFFFF;
            if (referencedSize <= 0) {
                return null;
            }
            offsets[i] = offset;
            sizes[i] = referencedSize;
            timesUs[i] = scaleToMicros(time, timescale);
            durationsUs[i] = scaleToMicros(subsegmentDuration, timescale);
            offset += referencedSize;
            time += subsegmentDuration;
        }
        return new SidxIndex(timesUs, durationsUs, offsets, sizes);
    }

    private static long scaleToMicros(long value, long timescale) {
        // Avoid overflow for long streams while matching Media3's microsecond precision.
        long wholeSeconds = value / timescale;
        long remainder = value % timescale;
        return wholeSeconds * 1_000_000L + (remainder * 1_000_000L) / timescale;
    }

    private static int readUint16(byte[] b, int off) {
        return ((b[off] & 0xFF) << 8) | (b[off + 1] & 0xFF);
    }

    private static int readInt32(byte[] b, int off) {
        return ((b[off] & 0xFF) << 24)
                | ((b[off + 1] & 0xFF) << 16)
                | ((b[off + 2] & 0xFF) << 8)
                | (b[off + 3] & 0xFF);
    }

    private static long readUint32(byte[] b, int off) {
        return readInt32(b, off) & 0xFFFFFFFFL;
    }

    private static long readInt64(byte[] b, int off) {
        return ((readUint32(b, off) << 32) | readUint32(b, off + 4));
    }
}
