package com.xx.blbl.danmaku.mask;

import android.os.SystemClock;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import okhttp3.Call;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Bounded background loader and segment-cached frame lookup for {@code dm_mask}.
 *
 * <p>Only a bounded number of segments stay decoded, updates are throttled to
 * ~12 Hz, and any network, size, URL or parse issue fails closed to
 * {@code null}. Segment decompression and SVG/bitmap parsing happen exclusively
 * on the worker thread: {@link #frameAt(long)} never blocks the main thread and
 * simply asks for the missing segment to be decoded in the background.</p>
 *
 * <p>{@link #clear()}/{@link #cancel()} cancel the in-flight request and throw
 * away decoded state but keep the executor alive so a rebuilt view can reuse the
 * controller. Only {@link #release()} shuts the executor down, and calling
 * {@link #load(String)} afterwards safely does nothing.</p>
 */
public final class DanmakuMaskController {

    private static final int MAX_FILE_BYTES = 12 * 1024 * 1024;
    private static final int MAX_CACHED_SEGMENTS = 3;
    private static final long MIN_UPDATE_INTERVAL_MS = 80L; // ~12.5 Hz

    private static final OkHttpClient CLIENT = new OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .callTimeout(10, TimeUnit.SECONDS)
            .build();

    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "bbll-dm-mask");
        t.setDaemon(true);
        return t;
    });

    /** Bounded LRU of decoded segments; access order keeps the latest hot. */
    private final Map<Integer, List<DanmakuMaskParser.MaskFrame>> decodedSegments =
            new LinkedHashMap<Integer, List<DanmakuMaskParser.MaskFrame>>(
                    4, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(
                        Map.Entry<Integer, List<DanmakuMaskParser.MaskFrame>> eldest) {
                    return size() > MAX_CACHED_SEGMENTS;
                }
            };
    private final Set<Integer> decodingSegments = new HashSet<>();

    private volatile int generation = 0;
    private volatile Call activeCall;
    private volatile byte[] containerBytes;
    private volatile DanmakuMaskParser.MaskHeader header;
    private long lastLookupElapsedMs = 0L;
    private long lastLookupPositionMs = -1L;
    private DanmakuMaskParser.MaskFrame lastFrame;

    public void load(String maskUrl) {
        HttpUrl parsed = parseHttpsUrl(maskUrl);
        synchronized (this) {
            cancelLocked();
            if (parsed == null || worker.isShutdown()) {
                return;
            }
            final int gen = this.generation;
            try {
                worker.execute(() -> download(gen, parsed));
            } catch (RejectedExecutionException ignored) {
                // The executor was released concurrently; stay disabled.
            }
        }
    }

    /**
     * Returns the decoded frame for {@code positionMs} without ever decoding on
     * the calling thread. On a cache miss the segment is queued for background
     * decoding and {@code null} is returned immediately.
     */
    public synchronized DanmakuMaskParser.MaskFrame frameAt(long positionMs) {
        if (header == null || containerBytes == null || positionMs < 0L) {
            return null;
        }
        long now = SystemClock.elapsedRealtime();
        boolean nearbyPosition = lastLookupPositionMs >= 0L
                && positionMs >= lastLookupPositionMs
                && positionMs - lastLookupPositionMs <= MIN_UPDATE_INTERVAL_MS * 2L;
        if (lastFrame != null
                && nearbyPosition
                && now - lastLookupElapsedMs < MIN_UPDATE_INTERVAL_MS) {
            return lastFrame;
        }
        lastLookupElapsedMs = now;
        lastLookupPositionMs = positionMs;

        int segIdx = findSegmentIndex(header, positionMs);
        if (segIdx < 0) {
            lastFrame = null;
            return null;
        }
        List<DanmakuMaskParser.MaskFrame> frames = decodedSegments.get(segIdx);
        if (frames == null) {
            requestSegmentDecodeLocked(segIdx);
            lastFrame = null;
            return null;
        }
        DanmakuMaskParser.MaskFrame picked = null;
        for (DanmakuMaskParser.MaskFrame frame : frames) {
            if (frame.timeMs <= positionMs) {
                picked = frame;
            } else {
                break;
            }
        }
        lastFrame = picked;
        return picked;
    }

    /** Cancels the current download/decode generation and clears all caches. */
    public void cancel() {
        synchronized (this) {
            cancelLocked();
        }
    }

    /** Kept as an alias for {@link #cancel()}: both leave the executor usable. */
    public void clear() {
        cancel();
    }

    /** Final teardown: cancels everything and closes the worker thread pool. */
    public void release() {
        cancel();
        worker.shutdownNow();
    }

    private void cancelLocked() {
        generation++;
        Call call = activeCall;
        activeCall = null;
        if (call != null) {
            call.cancel();
        }
        containerBytes = null;
        header = null;
        decodedSegments.clear();
        decodingSegments.clear();
        lastFrame = null;
        lastLookupElapsedMs = 0L;
        lastLookupPositionMs = -1L;
    }

    private void download(int gen, HttpUrl url) {
        Call call = null;
        try {
            Request request;
            try {
                request = new Request.Builder().url(url).build();
            } catch (Exception malformed) {
                return;
            }
            call = CLIENT.newCall(request);
            synchronized (this) {
                if (gen != generation) {
                    return;
                }
                activeCall = call;
            }
            try (Response response = call.execute()) {
                if (!isCurrent(gen) || !response.isSuccessful()) {
                    return;
                }
                ResponseBody body = response.body();
                if (body == null || body.contentLength() > MAX_FILE_BYTES) {
                    return;
                }
                byte[] bytes = readBounded(body.byteStream(), MAX_FILE_BYTES);
                if (!isCurrent(gen) || bytes == null) {
                    return;
                }
                DanmakuMaskParser.MaskHeader parsed = DanmakuMaskParser.parseHeader(bytes);
                if (!isCurrent(gen) || parsed == null) {
                    return;
                }
                synchronized (this) {
                    if (gen != generation) {
                        return;
                    }
                    installContainerLocked(bytes, parsed);
                }
            }
        } catch (Exception ignored) {
            // Never let a malformed/blocked response escape to the caller.
        } finally {
            synchronized (this) {
                if (activeCall == call) {
                    activeCall = null;
                }
            }
        }
    }

    /**
     * Installs a parsed container and kicks off the first segment decode. The
     * caller holds the monitor and has already checked the generation.
     * Also reachable from tests through reflection so async decoding can be
     * exercised without a network round-trip.
     */
    private boolean installContainerLocked(byte[] bytes,
            DanmakuMaskParser.MaskHeader parsed) {
        if (bytes == null || parsed == null || parsed.segments.isEmpty()) {
            return false;
        }
        containerBytes = bytes;
        header = parsed;
        decodedSegments.clear();
        decodingSegments.clear();
        lastFrame = null;
        lastLookupElapsedMs = 0L;
        lastLookupPositionMs = -1L;
        requestSegmentDecodeLocked(0);
        return true;
    }

    private boolean isCurrent(int gen) {
        return gen == generation;
    }

    private void requestSegmentDecodeLocked(int segIdx) {
        DanmakuMaskParser.MaskHeader currentHeader = header;
        byte[] currentBytes = containerBytes;
        if (currentHeader == null || currentBytes == null || segIdx < 0
                || segIdx >= currentHeader.segments.size()
                || decodedSegments.containsKey(segIdx)
                || decodingSegments.contains(segIdx)
                || worker.isShutdown()) {
            return;
        }
        final int gen = generation;
        decodingSegments.add(segIdx);
        try {
            worker.execute(() -> decodeSegment(gen, currentBytes, currentHeader, segIdx));
        } catch (RejectedExecutionException ignored) {
            decodingSegments.remove(segIdx);
        }
    }

    private void decodeSegment(int gen, byte[] bytes,
            DanmakuMaskParser.MaskHeader sourceHeader, int segIdx) {
        List<DanmakuMaskParser.MaskFrame> decoded = null;
        try {
            decoded = DanmakuMaskParser.decodeSegment(bytes, sourceHeader, segIdx);
        } catch (Throwable ignored) {
            // Fail closed: a broken segment simply stays undecoded.
        }
        synchronized (this) {
            decodingSegments.remove(segIdx);
            if (gen != generation) {
                // A newer source (or clear/release) owns the state now.
                return;
            }
            decodedSegments.put(segIdx,
                    decoded == null ? Collections.<DanmakuMaskParser.MaskFrame>emptyList()
                            : decoded);
        }
    }

    private static HttpUrl parseHttpsUrl(String maskUrl) {
        if (maskUrl == null) {
            return null;
        }
        String normalized = maskUrl.trim();
        if (normalized.isEmpty()) {
            return null;
        }
        if (normalized.startsWith("//")) {
            normalized = "https:" + normalized;
        }
        try {
            HttpUrl parsed = HttpUrl.parse(normalized);
            if (parsed == null || !"https".equalsIgnoreCase(parsed.scheme())) {
                return null;
            }
            return parsed;
        } catch (Exception malformed) {
            return null;
        }
    }

    private static int findSegmentIndex(DanmakuMaskParser.MaskHeader h, long posMs) {
        List<DanmakuMaskParser.SegmentIndex> segs = h.segments;
        int chosen = -1;
        for (int i = 0; i < segs.size(); i++) {
            if (segs.get(i).startTimeMs <= posMs) {
                chosen = i;
            } else {
                break;
            }
        }
        return chosen;
    }

    private static byte[] readBounded(InputStream in, int maxBytes) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int total = 0;
        int n;
        while ((n = in.read(buf)) >= 0) {
            total += n;
            if (total > maxBytes) return null;
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }
}
