package com.xx.blbl.playback.media3;

import androidx.annotation.Nullable;
import androidx.media3.common.C;
import androidx.media3.common.util.UnstableApi;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import okhttp3.Call;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Low-priority background prefetcher that resolves DASH {@code sidx} indexes and
 * preloads ~9 seconds of video + audio bytes starting at an upcoming auto-skip
 * destination ({@code segment.endMs}) into {@link SkipPrefetchCache}.
 *
 * <p>All network work runs off the main thread on a single daemon worker using
 * BBLL's shared OkHttp connection pool, strictly requires HTTP 206 Partial Content
 * with a matching {@code Content-Range}, and cancels immediately on source/track
 * change or view destruction.</p>
 */
@UnstableApi
public final class SkipSegmentPrefetcher {

    public static final long DEFAULT_PREFETCH_WINDOW_MS = 9_000L;
    public static final int DEFAULT_VIDEO_MAX_BYTES = 10 * 1024 * 1024;
    public static final int DEFAULT_AUDIO_MAX_BYTES = 2 * 1024 * 1024;
    private static final int READ_BUFFER_BYTES = 16 * 1024;

    /** Immutable descriptor for a single DASH track eligible for range prefetch. */
    public static final class TrackSpec {
        public final String trackKey;
        public final List<String> candidateUrls;
        @Nullable public final String indexRange;
        public final Map<String, String> headers;
        public final int maxPrefetchBytes;

        public TrackSpec(
                String trackKey,
                List<String> candidateUrls,
                @Nullable String indexRange,
                @Nullable Map<String, String> headers,
                int maxPrefetchBytes) {
            this.trackKey = trackKey;
            this.candidateUrls = candidateUrls != null
                    ? Collections.unmodifiableList(new ArrayList<>(candidateUrls))
                    : Collections.emptyList();
            this.indexRange = indexRange;
            this.headers = headers != null
                    ? Collections.unmodifiableMap(new LinkedHashMap<>(headers))
                    : Collections.emptyMap();
            this.maxPrefetchBytes = maxPrefetchBytes;
        }
    }

    private static final class CachedSidx {
        final Mp4SidxParser.SidxIndex index;
        final long totalResourceLength;
        final int preferredUrlIndex;

        CachedSidx(Mp4SidxParser.SidxIndex index, long totalResourceLength, int preferredUrlIndex) {
            this.index = index;
            this.totalResourceLength = totalResourceLength;
            this.preferredUrlIndex = preferredUrlIndex;
        }
    }

    private static final class RangeFetchResult {
        final byte[] data;
        final long totalResourceLength;
        final int urlIndex;

        RangeFetchResult(byte[] data, long totalResourceLength, int urlIndex) {
            this.data = data;
            this.totalResourceLength = totalResourceLength;
            this.urlIndex = urlIndex;
        }
    }

    private final SkipPrefetchCache cache;
    private final OkHttpClient client;
    private final ExecutorService executor;
    private final boolean ownsExecutor;

    private final Object lock = new Object();
    private volatile int activeGeneration = 0;
    private volatile boolean shutdown = false;
    private final Set<String> attemptedKeys = new HashSet<>();
    private final Map<String, CachedSidx> sidxByTrackKey = new HashMap<>();
    private final Set<Call> activeCalls = new HashSet<>();

    public SkipSegmentPrefetcher(SkipPrefetchCache cache) {
        this(cache, OkHttpHttpDataSource.sharedClient(), createDefaultExecutor(), true);
    }

    public SkipSegmentPrefetcher(
            SkipPrefetchCache cache,
            OkHttpClient client,
            ExecutorService executor) {
        this(cache, client, executor, false);
    }

    private SkipSegmentPrefetcher(
            SkipPrefetchCache cache,
            OkHttpClient client,
            ExecutorService executor,
            boolean ownsExecutor) {
        this.cache = cache;
        this.client = client;
        this.executor = executor;
        this.ownsExecutor = ownsExecutor;
    }

    private static ExecutorService createDefaultExecutor() {
        return Executors.newSingleThreadExecutor(new ThreadFactory() {
            @Override
            public Thread newThread(Runnable r) {
                Thread t = new Thread(r, "bbll-skip-prefetch");
                t.setDaemon(true);
                t.setPriority(Thread.MIN_PRIORITY + 1);
                return t;
            }
        });
    }

    public SkipPrefetchCache getCache() {
        return cache;
    }

    /**
     * Advances the active generation, cancels all in-flight HTTP calls, clears
     * parsed {@code sidx} metadata, and drops all cached bytes. Returns the new generation.
     */
    public int resetForNewSource() {
        List<Call> toCancel;
        int nextGen;
        synchronized (lock) {
            this.activeGeneration++;
            nextGen = this.activeGeneration;
            this.attemptedKeys.clear();
            this.sidxByTrackKey.clear();
            toCancel = new ArrayList<>(this.activeCalls);
            this.activeCalls.clear();
        }
        for (Call call : toCancel) {
            try {
                call.cancel();
            } catch (Throwable ignored) {
            }
        }
        cache.clear();
        return nextGen;
    }

    public int currentGeneration() {
        return this.activeGeneration;
    }

    /**
     * Schedules a single deduplicated prefetch of {@code [targetTimeMs, targetTimeMs + windowMs]}
     * for the given video and audio tracks if {@code generation} is still active.
     */
    public boolean prefetchSegment(
            int generation,
            String segmentId,
            long targetTimeMs,
            long windowDurationMs,
            @Nullable TrackSpec videoSpec,
            @Nullable TrackSpec audioSpec) {
        if (shutdown || segmentId == null || segmentId.isEmpty() || targetTimeMs < 0L) {
            return false;
        }
        if (videoSpec == null && audioSpec == null) {
            return false;
        }
        String dedupeKey = generation + ":" + segmentId + ":" + targetTimeMs;
        synchronized (lock) {
            if (shutdown || generation != this.activeGeneration) {
                return false;
            }
            if (!this.attemptedKeys.add(dedupeKey)) {
                return false;
            }
        }
        final long safeWindowMs = windowDurationMs > 0L ? windowDurationMs : DEFAULT_PREFETCH_WINDOW_MS;
        try {
            executor.execute(() -> {
                if (shutdown || activeGeneration != generation) {
                    return;
                }
                // Prefetch audio first (small, fast) then video so audio lands cleanly even on short lead time.
                if (audioSpec != null) {
                    prefetchTrack(generation, audioSpec, targetTimeMs, safeWindowMs);
                }
                if (videoSpec != null && !shutdown && activeGeneration == generation) {
                    prefetchTrack(generation, videoSpec, targetTimeMs, safeWindowMs);
                }
            });
            return true;
        } catch (Throwable rejected) {
            synchronized (lock) {
                this.attemptedKeys.remove(dedupeKey);
            }
            return false;
        }
    }

    public void shutdown() {
        this.shutdown = true;
        resetForNewSource();
        if (ownsExecutor) {
            executor.shutdownNow();
        }
    }

    private void prefetchTrack(int generation, TrackSpec spec, long targetTimeMs, long windowDurationMs) {
        if (spec.trackKey == null || spec.trackKey.isEmpty() || spec.candidateUrls.isEmpty()) {
            return;
        }
        Mp4SidxParser.ByteRange indexRange = Mp4SidxParser.parseIndexRange(spec.indexRange);
        if (indexRange == null) {
            return;
        }
        CachedSidx cachedSidx = getOrFetchSidx(generation, spec, indexRange);
        if (cachedSidx == null || shutdown || activeGeneration != generation) {
            return;
        }
        Mp4SidxParser.ByteRange mediaRange = cachedSidx.index.findPrefetchRange(
                targetTimeMs, windowDurationMs, spec.maxPrefetchBytes);
        if (mediaRange == null) {
            return;
        }
        if (cache.hasCachedByte(spec.trackKey, mediaRange.startByte)) {
            return;
        }
        RangeFetchResult fetched = fetchExactRange(
                generation,
                spec.candidateUrls,
                cachedSidx.preferredUrlIndex,
                spec.headers,
                mediaRange.startByte,
                mediaRange.endByteInclusive);
        if (fetched == null || shutdown || activeGeneration != generation) {
            return;
        }
        long totalLen = fetched.totalResourceLength != C.LENGTH_UNSET
                ? fetched.totalResourceLength
                : cachedSidx.totalResourceLength;
        // Double-check generation right before publishing into the cache so a concurrent reset cannot be polluted.
        synchronized (lock) {
            if (shutdown || activeGeneration != generation) {
                return;
            }
            cache.put(spec.trackKey, mediaRange.startByte, fetched.data, totalLen);
        }
    }

    @Nullable
    private CachedSidx getOrFetchSidx(int generation, TrackSpec spec, Mp4SidxParser.ByteRange indexRange) {
        synchronized (lock) {
            if (shutdown || activeGeneration != generation) {
                return null;
            }
            CachedSidx existing = sidxByTrackKey.get(spec.trackKey);
            if (existing != null) {
                return existing;
            }
        }
        RangeFetchResult fetched = fetchExactRange(
                generation,
                spec.candidateUrls,
                0,
                spec.headers,
                indexRange.startByte,
                indexRange.endByteInclusive);
        if (fetched == null || shutdown || activeGeneration != generation) {
            return null;
        }
        Mp4SidxParser.SidxIndex parsed = Mp4SidxParser.parse(fetched.data, indexRange.startByte);
        if (parsed == null) {
            return null;
        }
        CachedSidx cached = new CachedSidx(parsed, fetched.totalResourceLength, fetched.urlIndex);
        synchronized (lock) {
            if (shutdown || activeGeneration != generation) {
                return null;
            }
            sidxByTrackKey.put(spec.trackKey, cached);
        }
        return cached;
    }

    @Nullable
    private RangeFetchResult fetchExactRange(
            int generation,
            List<String> urls,
            int preferredIndex,
            Map<String, String> headers,
            long startByte,
            long endByteInclusive) {
        long expectedLenLong = endByteInclusive - startByte + 1L;
        if (expectedLenLong <= 0L || expectedLenLong > Integer.MAX_VALUE) {
            return null;
        }
        int expectedLen = (int) expectedLenLong;
        int n = urls.size();
        int startIdx = (preferredIndex >= 0 && preferredIndex < n) ? preferredIndex : 0;

        for (int attempt = 0; attempt < n; attempt++) {
            if (shutdown || activeGeneration != generation) {
                return null;
            }
            int idx = (startIdx + attempt) % n;
            String url = urls.get(idx);
            if (url == null || url.isEmpty()) {
                continue;
            }
            Request.Builder rb = new Request.Builder().url(url).get();
            for (Map.Entry<String, String> h : headers.entrySet()) {
                String k = h.getKey();
                String v = h.getValue();
                if (k == null || v == null || "range".equalsIgnoreCase(k) || "accept-encoding".equalsIgnoreCase(k)) {
                    continue;
                }
                rb.header(k, v);
            }
            rb.header("Range", "bytes=" + startByte + "-" + endByteInclusive);
            rb.header("Accept-Encoding", "identity");

            Call call = client.newCall(rb.build());
            synchronized (lock) {
                if (shutdown || activeGeneration != generation) {
                    return null;
                }
                activeCalls.add(call);
            }
            try (Response response = call.execute()) {
                // Strictly require 206 Partial Content so we never accidentally pull a full video.
                if (response.code() != 206) {
                    continue;
                }
                String contentRange = response.header("Content-Range");
                if (!matchesRequestedRange(contentRange, startByte, endByteInclusive)) {
                    continue;
                }
                long totalLen = Mp4SidxParser.parseContentRangeTotalLength(contentRange);
                ResponseBody body = response.body();
                if (body == null) {
                    continue;
                }
                byte[] bytes = readExactBounded(generation, body.byteStream(), expectedLen);
                if (bytes != null) {
                    return new RangeFetchResult(bytes, totalLen, idx);
                }
            } catch (IOException ignored) {
                // Best-effort prefetch: try next CDN candidate or silently fall back to normal seek.
            } finally {
                synchronized (lock) {
                    activeCalls.remove(call);
                }
            }
        }
        return null;
    }

    @Nullable
    private byte[] readExactBounded(int generation, InputStream in, int expectedLen) throws IOException {
        byte[] out = new byte[expectedLen];
        int offset = 0;
        while (offset < expectedLen) {
            if (shutdown || activeGeneration != generation) {
                return null;
            }
            int want = Math.min(READ_BUFFER_BYTES, expectedLen - offset);
            int n = in.read(out, offset, want);
            if (n < 0) {
                // Truncated response: do not poison cache with partial bytes.
                return null;
            }
            offset += n;
        }
        return out;
    }

    private static boolean matchesRequestedRange(
            @Nullable String contentRange, long startByte, long endByteInclusive) {
        if (contentRange == null) {
            return false;
        }
        String lower = contentRange.trim().toLowerCase(Locale.US);
        String prefix = "bytes " + startByte + "-" + endByteInclusive + "/";
        return lower.startsWith(prefix);
    }
}
