package com.xx.blbl.ui.view.seekpreview;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import okhttp3.Interceptor;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Response;
import okhttp3.ResponseBody;

import org.junit.Test;

/**
 * Offline tests for the cancellable Bilibili client.
 *
 * <p>An application interceptor stands in for the two HTTP endpoints, so no
 * socket is opened and the order of the two calls is fully controlled:</p>
 * <ul>
 *   <li>a cancel while the description call is blocked must make that call
 *   fail without ever starting the pvdata download;</li>
 *   <li>the epoch captured before the description answer is exactly what
 *   {@code loadInfo} passes to the pvdata download, so a cancel in the gap
 *   between the two calls refuses the download;</li>
 *   <li>a closed source refuses both calls;</li>
 *   <li>without a cancel the description still chains exactly one pvdata
 *   download and returns a usable preview description.</li>
 * </ul>
 */
public class BiliVideoShotSourceTest {

    private static final String PVDATA_URL = "https://i0.hdslb.com/bfs/videoshot/pv.bin";

    private static final String DESCRIPTION_JSON = "{"
            + "\"code\":0,"
            + "\"message\":\"0\","
            + "\"data\":{"
            + "\"pvdata\":\"//i0.hdslb.com/bfs/videoshot/pv.bin\","
            + "\"img_x_len\":1,"
            + "\"img_y_len\":1,"
            + "\"img_x_size\":160,"
            + "\"img_y_size\":90,"
            + "\"image\":[\"//i0.hdslb.com/bfs/videoshot/a.png\"]"
            + "}"
            + "}";

    /** Big-endian uint16 samples: origin, 10s, 20s. */
    private static final byte[] PVDATA_BYTES = new byte[] {0, 0, 0, 10, 0, 20};

    @Test
    public void cancelWhileTheDescriptionIsInFlightNeverStartsPvdata() throws Exception {
        AtomicInteger pvdataCalls = new AtomicInteger();
        CountDownLatch descriptionEntered = new CountDownLatch(1);
        CountDownLatch descriptionRelease = new CountDownLatch(1);
        BiliVideoShotSource source = new BiliVideoShotSource(
                client(pvdataCalls, descriptionEntered, descriptionRelease));

        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            Future<?> call = executor.submit(() -> {
                try {
                    source.loadInfo(1L, "BV1", 2L);
                    throw new AssertionError("a cancelled description must fail");
                } catch (IOException expected) {
                    // The aborted call surfaces as an ordinary IOException.
                }
                return null;
            });

            assertTrue("the description call must be in flight",
                    descriptionEntered.await(2, TimeUnit.SECONDS));
            source.cancel();
            descriptionRelease.countDown();
            call.get(5, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
        }

        assertEquals("cancel must not start the pvdata download", 0, pvdataCalls.get());
    }

    @Test
    public void aCancelBetweenTheTwoCallsRefusesThePvdataDownload() throws Exception {
        AtomicInteger pvdataCalls = new AtomicInteger();
        BiliVideoShotSource source = new BiliVideoShotSource(
                client(pvdataCalls, null, null));

        // loadInfo captures cancelEpoch before its JSON call and passes that
        // value to loadPage. After cancel() the captured value is stale, which
        // is the window between the two calls this test pins.
        long epochBeforeCancel = cancelEpoch(source);
        source.cancel();

        assertThrows(IOException.class, () -> source.loadPage(PVDATA_URL, epochBeforeCancel));
        assertEquals("a stale epoch must not open the pvdata socket", 0, pvdataCalls.get());
    }

    @Test
    public void aClosedSourceRefusesBothCalls() {
        AtomicInteger pvdataCalls = new AtomicInteger();
        BiliVideoShotSource source = new BiliVideoShotSource(
                client(pvdataCalls, null, null));
        source.close();

        assertThrows(IOException.class, () -> source.loadInfo(1L, "BV1", 2L));
        assertThrows(IOException.class, () -> source.loadPage(PVDATA_URL));
        assertEquals("nothing may be downloaded after close", 0, pvdataCalls.get());
    }

    @Test
    public void aSuccessfulDescriptionChainsExactlyOnePvdataDownload() throws Exception {
        AtomicInteger pvdataCalls = new AtomicInteger();
        BiliVideoShotSource source = new BiliVideoShotSource(
                client(pvdataCalls, null, null));

        VideoShotInfo info = source.loadInfo(1L, "BV1", 2L);

        assertNotNull("the described sprite must be usable", info);
        assertEquals(1, pvdataCalls.get());
        assertEquals(2, info.timeline().size());
        assertEquals(10, info.timeline().secondsAt(0));
        assertEquals(20, info.timeline().secondsAt(1));
        assertEquals("https://i0.hdslb.com/bfs/videoshot/a.png", info.pageUrl(0));
    }

    private static OkHttpClient client(AtomicInteger pvdataCalls,
            CountDownLatch descriptionEntered, CountDownLatch descriptionRelease) {
        return new OkHttpClient.Builder()
                .addInterceptor(chain -> {
                    okhttp3.Request request = chain.request();
                    if ("api.bilibili.com".equals(request.url().host())) {
                        if (descriptionEntered != null) {
                            descriptionEntered.countDown();
                        }
                        if (descriptionRelease != null) {
                            await(descriptionRelease);
                        }
                        return jsonResponse(request);
                    }
                    pvdataCalls.incrementAndGet();
                    return new Response.Builder()
                            .request(request)
                            .protocol(Protocol.HTTP_1_1)
                            .code(200)
                            .message("OK")
                            .body(ResponseBody.create(PVDATA_BYTES,
                                    MediaType.parse("application/octet-stream")))
                            .build();
                })
                .build();
    }

    private static Response jsonResponse(okhttp3.Request request) {
        return new Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(ResponseBody.create(DESCRIPTION_JSON,
                        MediaType.parse("application/json; charset=utf-8")))
                .build();
    }

    /** Blocks the fake endpoint like a slow host would. */
    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("test endpoint timed out");
            }
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(error);
        }
    }

    /** Reads the epoch {@code loadInfo} captures before its description call. */
    private static long cancelEpoch(BiliVideoShotSource source) throws Exception {
        Field field = BiliVideoShotSource.class.getDeclaredField("cancelEpoch");
        field.setAccessible(true);
        return field.getLong(source);
    }
}
