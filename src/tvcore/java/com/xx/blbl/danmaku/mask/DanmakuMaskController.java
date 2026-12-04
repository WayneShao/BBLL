package com.xx.blbl.danmaku.mask;

import android.os.SystemClock;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import okhttp3.Call;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Bounded background loader and segment-cached frame lookup for {@code dm_mask}.
 * Keeps only current + adjacent segment decoded, throttles updates to ~12 Hz,
 * and fails closed to {@code null} on any network, size, or parse issue.
 */
public final class DanmakuMaskController {

    private static final int MAX_FILE_BYTES = 12 * 1024 * 1024;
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

    private volatile int generation = 0;
    private volatile Call activeCall;
    private volatile byte[] containerBytes;
    private volatile DanmakuMaskParser.MaskHeader header;
    private int cachedSegA = -1;
    private List<DanmakuMaskParser.MaskFrame> cachedFramesA = Collections.emptyList();
    private int cachedSegB = -1;
    private List<DanmakuMaskParser.MaskFrame> cachedFramesB = Collections.emptyList();
    private long lastLookupElapsedMs = 0L;
    private DanmakuMaskParser.MaskFrame lastFrame;

    public synchronized void load(String maskUrl) {
        clear();
        if (maskUrl == null || maskUrl.trim().isEmpty()) {
            return;
        }
        String normalized = maskUrl.trim();
        if (normalized.startsWith("//")) {
            normalized = "https:" + normalized;
        }
        if (!normalized.startsWith("https://")) {
            return;
        }
        final int gen = this.generation;
        final String url = normalized;
        worker.execute(() -> {
            Request req = new Request.Builder().url(url).build();
            Call call = CLIENT.newCall(req);
            activeCall = call;
            try (Response res = call.execute()) {
                if (gen != generation || !res.isSuccessful()) return;
                ResponseBody body = res.body();
                if (body == null || body.contentLength() > MAX_FILE_BYTES) return;
                byte[] bytes = readBounded(body.byteStream(), MAX_FILE_BYTES);
                if (gen != generation || bytes == null) return;
                DanmakuMaskParser.MaskHeader parsed = DanmakuMaskParser.parseHeader(bytes);
                if (gen != generation || parsed == null) return;
                synchronized (DanmakuMaskController.this) {
                    if (gen != generation) return;
                    containerBytes = bytes;
                    header = parsed;
                }
            } catch (Exception ignored) {
            }
        });
    }

    public synchronized DanmakuMaskParser.MaskFrame frameAt(long positionMs) {
        if (header == null || containerBytes == null || positionMs < 0L) {
            return null;
        }
        long now = SystemClock.elapsedRealtime();
        if (lastFrame != null && now - lastLookupElapsedMs < MIN_UPDATE_INTERVAL_MS) {
            return lastFrame;
        }
        lastLookupElapsedMs = now;

        int segIdx = findSegmentIndex(header, positionMs);
        if (segIdx < 0) {
            lastFrame = null;
            return null;
        }
        List<DanmakuMaskParser.MaskFrame> frames = getDecodedSegment(segIdx);
        DanmakuMaskParser.MaskFrame picked = null;
        for (DanmakuMaskParser.MaskFrame f : frames) {
            if (f.timeMs <= positionMs) {
                picked = f;
            } else {
                break;
            }
        }
        lastFrame = picked;
        return picked;
    }

    private List<DanmakuMaskParser.MaskFrame> getDecodedSegment(int segIdx) {
        if (segIdx == cachedSegA) return cachedFramesA;
        if (segIdx == cachedSegB) return cachedFramesB;
        List<DanmakuMaskParser.MaskFrame> decoded = DanmakuMaskParser.decodeSegment(containerBytes, header, segIdx);
        cachedSegB = cachedSegA;
        cachedFramesB = cachedFramesA;
        cachedSegA = segIdx;
        cachedFramesA = decoded;
        return decoded;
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

    public synchronized void clear() {
        generation++;
        Call c = activeCall;
        activeCall = null;
        if (c != null) {
            c.cancel();
        }
        containerBytes = null;
        header = null;
        cachedSegA = -1;
        cachedFramesA = Collections.emptyList();
        cachedSegB = -1;
        cachedFramesB = Collections.emptyList();
        lastFrame = null;
        lastLookupElapsedMs = 0L;
    }

    public void release() {
        clear();
        worker.shutdownNow();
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
