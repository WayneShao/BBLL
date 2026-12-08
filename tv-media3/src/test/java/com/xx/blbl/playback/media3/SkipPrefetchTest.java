package com.xx.blbl.playback.media3;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.net.Uri;
import androidx.media3.common.C;
import androidx.media3.datasource.BaseDataSource;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DataSpec;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import okhttp3.OkHttpClient;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SkipPrefetchTest {

    /** Builds a valid ISO BMFF v0 or v1 sidx box with equal-sized subsegments. */
    private static byte[] buildSidxBox(
            int version,
            long timescale,
            long earliestPts,
            long firstOffset,
            int[] sizes,
            int[] durations) {
        int headerBytes = version == 0 ? 32 : 44;
        int totalSize = headerBytes + sizes.length * 12;
        ByteBuffer buf = ByteBuffer.allocate(totalSize);
        buf.putInt(totalSize);
        buf.put((byte) 's');
        buf.put((byte) 'i');
        buf.put((byte) 'd');
        buf.put((byte) 'x');
        buf.put((byte) version);
        buf.put((byte) 0);
        buf.put((byte) 0);
        buf.put((byte) 0);
        buf.putInt(1); // reference_ID
        buf.putInt((int) timescale);
        if (version == 0) {
            buf.putInt((int) earliestPts);
            buf.putInt((int) firstOffset);
        } else {
            buf.putLong(earliestPts);
            buf.putLong(firstOffset);
        }
        buf.putShort((short) 0); // reserved
        buf.putShort((short) sizes.length);
        for (int i = 0; i < sizes.length; i++) {
            buf.putInt(sizes[i] & 0x7FFFFFFF);
            buf.putInt(durations[i]);
            buf.putInt(0x80000000); // startsWithSAP = 1
        }
        return buf.array();
    }

    @Test
    public void sidxParserParsesV0AndV1AndFindsPrefetchByteWindow() {
        // 4 subsegments, 5s each (timescale 1000), sidx starts at 900
        int[] sizes = {1000, 1200, 1400, 1600};
        int[] durations = {5000, 5000, 5000, 5000};
        byte[] v0 = buildSidxBox(0, 1000L, 0L, 0L, sizes, durations);
        long sidxStart = 900L;
        long sidxEnd = sidxStart + v0.length - 1L;
        Mp4SidxParser.SidxIndex indexV0 = Mp4SidxParser.parse(v0, sidxStart);
        assertNotNull(indexV0);
        assertEquals(4, indexV0.count());
        assertEquals(sidxEnd + 1L, indexV0.offsets[0]);
        assertEquals(1000, indexV0.sizes[0]);

        // Target 6000ms lands in subsegment 1 (5s..10s); 9s window spans subsegments 1 & 2 (5s..15s)
        Mp4SidxParser.ByteRange window = indexV0.findPrefetchRange(6_000L, 9_000L, 10_000);
        assertNotNull(window);
        assertEquals(sidxEnd + 1001L, window.startByte);
        assertEquals(sidxEnd + 1000L + 1200L + 1400L, window.endByteInclusive);

        // Cap maxBytes to 1300 bytes -> only subsegment 1 (1200 bytes) fits
        Mp4SidxParser.ByteRange capped = indexV0.findPrefetchRange(6_000L, 9_000L, 1300);
        assertNotNull(capped);
        assertEquals(sidxEnd + 1001L, capped.startByte);
        assertEquals(sidxEnd + 1000L + 1200L, capped.endByteInclusive);

        // v1 sidx with non-zero firstOffset: sidxStart=1000, boxSize=v1.length, firstOffset=256
        byte[] v1 = buildSidxBox(1, 90_000L, 0L, 256L,
                new int[]{2000, 2000}, new int[]{450_000, 450_000});
        Mp4SidxParser.SidxIndex indexV1 = Mp4SidxParser.parse(v1, 1000L);
        assertNotNull(indexV1);
        assertEquals(1000L + v1.length + 256L, indexV1.offsets[0]);
        assertEquals(5_000_000L, indexV1.timesUs[1]);

        // Index range and Content-Range helpers
        Mp4SidxParser.ByteRange ir = Mp4SidxParser.parseIndexRange("936-2199");
        assertNotNull(ir);
        assertEquals(936L, ir.startByte);
        assertEquals(2199L, ir.endByteInclusive);
        assertEquals(123456L, Mp4SidxParser.parseContentRangeTotalLength("bytes 936-2199/123456"));
        assertEquals(C.LENGTH_UNSET, Mp4SidxParser.parseContentRangeTotalLength("bytes 936-2199/*"));
        assertNull(Mp4SidxParser.parseIndexRange("bad-range"));
    }

    @Test
    public void prefetchCacheEnforcesBudgetAndTrackIsolation() {
        SkipPrefetchCache cache = new SkipPrefetchCache(100);
        cache.put("v:1", 1000L, new byte[40], 10_000L);
        cache.put("v:1", 2000L, new byte[40], 10_000L);
        assertEquals(80, cache.totalBytes());
        // Touching 1000 promotes it to MRU so 2000 becomes the LRU entry
        assertNotNull(cache.findMatch("v:1", 1010L));
        assertNull(cache.findMatch("v:2", 1010L));

        // Adding 40 more bytes evicts the LRU entry (2000..2039) to stay <= 100 bytes
        cache.put("v:1", 3000L, new byte[40], 10_000L);
        assertTrue(cache.totalBytes() <= 100);
        assertNotNull(cache.findMatch("v:1", 1010L));
        assertNull(cache.findMatch("v:1", 2010L));
        assertNotNull(cache.findMatch("v:1", 3010L));

        cache.clearTrack("v:1");
        assertEquals(0, cache.totalBytes());
        assertEquals(0, cache.entryCount());
    }

    @Test
    public void cacheDataSourceServesRamHitWithoutUpstreamAndSeamlesslyContinuesPastEnd() throws Exception {
        byte[] fullStream = new byte[500];
        for (int i = 0; i < fullStream.length; i++) {
            fullStream[i] = (byte) (i & 0xFF);
        }
        AtomicInteger upstreamOpens = new AtomicInteger();
        DataSource.Factory upstreamFactory = () -> new InMemoryDataSource(fullStream, upstreamOpens);

        SkipPrefetchCache cache = new SkipPrefetchCache();
        byte[] cachedSlice = new byte[100];
        System.arraycopy(fullStream, 200, cachedSlice, 0, 100);
        cache.put("v:1", 200L, cachedSlice, fullStream.length);

        PrefetchCacheDataSourceFactory factory =
                new PrefetchCacheDataSourceFactory(upstreamFactory, cache, "v:1");

        // 1. Bounded read fully inside cached slice -> 0 upstream opens
        DataSource ds1 = factory.createDataSource();
        long len1 = ds1.open(new DataSpec.Builder()
                .setUri(Uri.parse("https://cdn.example/video.m4s"))
                .setPosition(220L)
                .setLength(50L)
                .build());
        assertEquals(50L, len1);
        byte[] got1 = readAll(ds1);
        ds1.close();
        assertEquals(0, upstreamOpens.get());
        byte[] expected1 = new byte[50];
        System.arraycopy(fullStream, 220, expected1, 0, 50);
        assertArrayEquals(expected1, got1);

        // 2. Open-ended read starting inside cache -> serves cached bytes first, then opens upstream at 300
        DataSource ds2 = factory.createDataSource();
        long len2 = ds2.open(new DataSpec.Builder()
                .setUri(Uri.parse("https://cdn.example/video.m4s"))
                .setPosition(250L)
                .setLength(C.LENGTH_UNSET)
                .build());
        assertEquals(250L, len2); // 500 - 250
        assertEquals(0, upstreamOpens.get()); // upstream NOT opened until cached bytes drain!
        byte[] got2 = readAll(ds2);
        ds2.close();
        assertEquals(1, upstreamOpens.get());
        byte[] expected2 = new byte[250];
        System.arraycopy(fullStream, 250, expected2, 0, 250);
        assertArrayEquals(expected2, got2);
    }

    @Test
    public void prefetcherFetchesSidxAndTargetBytesIntoCacheAndRejects200() throws Exception {
        // Construct a synthetic media file: [0..199 init][200..267 sidx][268..2267 2x1000B subsegments]
        byte[] sidx = buildSidxBox(0, 1000L, 0L, 0L,
                new int[]{1000, 1000}, new int[]{5000, 5000});
        int sidxStart = 200;
        int sidxEnd = sidxStart + sidx.length - 1;
        int mediaStart = sidxEnd + 1;
        byte[] fileBytes = new byte[mediaStart + 2000];
        System.arraycopy(sidx, 0, fileBytes, sidxStart, sidx.length);
        for (int i = mediaStart; i < fileBytes.length; i++) {
            fileBytes[i] = (byte) ((i * 7) & 0xFF);
        }

        AtomicInteger requestCount = new AtomicInteger();
        boolean[] return200InsteadOf206 = {false};
        ServerSocket server = new ServerSocket(0, 16, InetAddress.getLoopbackAddress());
        int port = server.getLocalPort();
        ExecutorService serverExec = Executors.newCachedThreadPool();
        serverExec.execute(() -> {
            while (!server.isClosed()) {
                try {
                    Socket s = server.accept();
                    serverExec.execute(() -> handleRangeSocket(s, fileBytes, requestCount, return200InsteadOf206[0]));
                } catch (IOException ignored) {
                    break;
                }
            }
        });

        ExecutorService worker = Executors.newSingleThreadExecutor();
        SkipPrefetchCache cache = new SkipPrefetchCache();
        SkipSegmentPrefetcher prefetcher = new SkipSegmentPrefetcher(cache, new OkHttpClient(), worker);
        try {
            String url = "http://127.0.0.1:" + port + "/track.m4s";
            String idxRange = sidxStart + "-" + sidxEnd;
            int gen = prefetcher.resetForNewSource();
            SkipSegmentPrefetcher.TrackSpec videoSpec = new SkipSegmentPrefetcher.TrackSpec(
                    "v:1", Collections.singletonList(url), idxRange,
                    Collections.singletonMap("Referer", "https://www.bilibili.com"), 100_000);

            // Prefetch targetTimeMs = 5_500ms -> subsegment 1 starts at mediaStart + 1000
            assertTrue(prefetcher.prefetchSegment(gen, "sb-1", 5_500L, 5_000L, videoSpec, null));
            // Duplicate call is deduplicated immediately
            assertFalse(prefetcher.prefetchSegment(gen, "sb-1", 5_500L, 5_000L, videoSpec, null));

            // Wait for single-threaded worker to finish
            CountDownLatch done = new CountDownLatch(1);
            worker.execute(done::countDown);
            assertTrue(done.await(5, TimeUnit.SECONDS));

            long expectedStart = mediaStart + 1000L;
            SkipPrefetchCache.Entry cached = cache.findMatch("v:1", expectedStart);
            assertNotNull("Expected subsegment 1 to be cached", cached);
            assertEquals(expectedStart, cached.startByte);
            assertEquals(1000, cached.data.length);
            byte[] expectedBytes = new byte[1000];
            System.arraycopy(fileBytes, (int) expectedStart, expectedBytes, 0, 1000);
            assertArrayEquals(expectedBytes, cached.data);
            assertEquals(2, requestCount.get()); // 1 sidx + 1 media range

            // Now force HTTP 200 (server ignores Range) -> must NOT cache
            int gen2 = prefetcher.resetForNewSource();
            assertEquals(0, cache.totalBytes());
            return200InsteadOf206[0] = true;
            assertTrue(prefetcher.prefetchSegment(gen2, "sb-2", 5_500L, 5_000L, videoSpec, null));
            CountDownLatch done2 = new CountDownLatch(1);
            worker.execute(done2::countDown);
            assertTrue(done2.await(5, TimeUnit.SECONDS));
            assertEquals(0, cache.totalBytes());
        } finally {
            prefetcher.shutdown();
            worker.shutdownNow();
            server.close();
            serverExec.shutdownNow();
        }
    }

    private static void handleRangeSocket(
            Socket socket,
            byte[] fileBytes,
            AtomicInteger requestCount,
            boolean force200) {
        try (Socket s = socket) {
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(s.getInputStream(), StandardCharsets.US_ASCII));
            String line;
            String rangeHeader = null;
            while ((line = reader.readLine()) != null && !line.isEmpty()) {
                if (line.toLowerCase(Locale.US).startsWith("range:")) {
                    rangeHeader = line.substring(6).trim();
                }
            }
            requestCount.incrementAndGet();
            OutputStream out = s.getOutputStream();
            if (force200 || rangeHeader == null || !rangeHeader.startsWith("bytes=")) {
                String hdr = "HTTP/1.1 200 OK\r\n"
                        + "Content-Length: " + fileBytes.length + "\r\n"
                        + "Connection: close\r\n\r\n";
                out.write(hdr.getBytes(StandardCharsets.US_ASCII));
                out.write(fileBytes);
                out.flush();
                return;
            }
            String[] parts = rangeHeader.substring("bytes=".length()).split("-");
            int start = Integer.parseInt(parts[0]);
            int end = Math.min(fileBytes.length - 1, Integer.parseInt(parts[1]));
            int len = end - start + 1;
            String hdr = "HTTP/1.1 206 Partial Content\r\n"
                    + "Content-Range: bytes " + start + "-" + end + "/" + fileBytes.length + "\r\n"
                    + "Content-Length: " + len + "\r\n"
                    + "Connection: close\r\n\r\n";
            out.write(hdr.getBytes(StandardCharsets.US_ASCII));
            out.write(fileBytes, start, len);
            out.flush();
        } catch (IOException ignored) {
        }
    }

    private static byte[] readAll(DataSource ds) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[64];
        int n;
        while ((n = ds.read(buf, 0, buf.length)) != C.RESULT_END_OF_INPUT) {
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }

    private static final class InMemoryDataSource extends BaseDataSource {
        private final byte[] bytes;
        private final AtomicInteger openCounter;
        private Uri uri;
        private int pos;
        private int remaining;

        InMemoryDataSource(byte[] bytes, AtomicInteger openCounter) {
            super(false);
            this.bytes = bytes;
            this.openCounter = openCounter;
        }

        @Override
        public long open(DataSpec dataSpec) {
            openCounter.incrementAndGet();
            this.uri = dataSpec.uri;
            this.pos = (int) Math.min(bytes.length, Math.max(0L, dataSpec.position));
            int avail = bytes.length - pos;
            this.remaining = dataSpec.length == C.LENGTH_UNSET
                    ? avail : (int) Math.min(avail, dataSpec.length);
            return remaining;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) {
            if (remaining <= 0) {
                return C.RESULT_END_OF_INPUT;
            }
            int toRead = Math.min(length, remaining);
            System.arraycopy(bytes, pos, buffer, offset, toRead);
            pos += toRead;
            remaining -= toRead;
            return toRead;
        }

        @Override
        public Uri getUri() {
            return uri;
        }

        @Override
        public void close() {
        }
    }
}
