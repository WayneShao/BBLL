package com.xx.blbl.playback.media3;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.media3.common.C;
import androidx.media3.datasource.DataSpec;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Verifies the overseas-CDN {@code Range: bytes=0-} backfill without opening a
 * socket: an in-process interceptor records the outgoing request.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE)
public class OkHttpHttpDataSourceTest {

    private static final String VOD =
            "https://upos-sz-mirrorcosov.bilivideo.com/upgcxcode/v.m4s?token=abc";
    private static final String HLS =
            "https://example.invalid/live/index.M3U8?token=abc";

    @Test
    public void vodFirstPacketGetsOpenRange() throws Exception {
        assertEquals("bytes=0-",
                captureRange(dataSpec(VOD, 0L, C.LENGTH_UNSET, null)));
        assertEquals("query strings must not hide the media path", "bytes=0-",
                captureRange(dataSpec(VOD + "&x=1", 0L, C.LENGTH_UNSET, null)));
    }

    @Test
    public void explicitRangeHeaderIsNeverOverridden() throws Exception {
        assertEquals("bytes=0-1023", captureRange(dataSpec(VOD, 0L, C.LENGTH_UNSET,
                Collections.singletonMap("range", "bytes=0-1023"))));
        assertEquals("bytes=5-", captureRange(dataSpec(VOD, 0L, C.LENGTH_UNSET,
                Collections.singletonMap("Range", "bytes=5-"))));
    }

    @Test
    public void defaultRequestPropertiesRangeIsRespected() throws Exception {
        List<String> ranges = new ArrayList<>();
        OkHttpHttpDataSource.Factory factory =
                new OkHttpHttpDataSource.Factory(recordingClient(ranges));
        factory.setDefaultRequestProperties(Collections.singletonMap("range", "bytes=8-"));
        assertEquals("bytes=8-",
                captureRange(factory, dataSpec(VOD, 0L, C.LENGTH_UNSET, null), ranges));
    }

    @Test
    public void hlsAndDashManifestsKeepNoRange() throws Exception {
        assertNull(captureRange(dataSpec(HLS, 0L, C.LENGTH_UNSET, null)));
        assertNull(captureRange(dataSpec("https://example.invalid/live/index.mpd", 0L,
                C.LENGTH_UNSET, null)));
    }

    @Test
    public void media3ComputedRangesAreUnchanged() throws Exception {
        assertEquals("bytes=256-", captureRange(dataSpec(VOD, 256L, C.LENGTH_UNSET, null)));
        assertEquals("bytes=0-127", captureRange(dataSpec(VOD, 0L, 128L, null)));
    }

    @Test
    public void helperMatchesBackfillRules() {
        assertTrue(OkHttpHttpDataSource.needsOpenRangeHeader(
                VOD, 0L, C.LENGTH_UNSET, null));
        assertTrue(OkHttpHttpDataSource.isPlaylistUri(HLS));
        assertFalse(OkHttpHttpDataSource.needsOpenRangeHeader(
                VOD, 0L, C.LENGTH_UNSET, "bytes=0-"));
        assertFalse(OkHttpHttpDataSource.needsOpenRangeHeader(
                HLS, 0L, C.LENGTH_UNSET, null));
        assertFalse(OkHttpHttpDataSource.needsOpenRangeHeader(
                VOD, 1L, C.LENGTH_UNSET, null));
        assertFalse(OkHttpHttpDataSource.needsOpenRangeHeader(
                VOD, 0L, 64L, null));
    }

    // ---- helpers ----------------------------------------------------------

    private static DataSpec dataSpec(String uri, long position, long length,
                                     Map<String, String> headers) {
        DataSpec.Builder builder = new DataSpec.Builder()
                .setUri(uri)
                .setPosition(position)
                .setLength(length);
        if (headers != null) {
            builder.setHttpRequestHeaders(headers);
        }
        return builder.build();
    }

    private static String captureRange(DataSpec spec) throws Exception {
        List<String> ranges = new ArrayList<>();
        OkHttpHttpDataSource.Factory factory =
                new OkHttpHttpDataSource.Factory(recordingClient(ranges));
        return captureRange(factory, spec, ranges);
    }

    private static String captureRange(OkHttpHttpDataSource.Factory factory, DataSpec spec,
                                       List<String> ranges) throws Exception {
        OkHttpHttpDataSource source = factory.createDataSource();
        try {
            source.open(spec);
        } finally {
            source.close();
        }
        assertEquals(1, ranges.size());
        return ranges.get(0);
    }

    private static OkHttpClient recordingClient(final List<String> ranges) {
        return new OkHttpClient.Builder()
                .addInterceptor(chain -> {
                    ranges.add(chain.request().header("Range"));
                    return new Response.Builder()
                            .request(chain.request())
                            .protocol(Protocol.HTTP_1_1)
                            .code(206)
                            .message("Partial Content")
                            .header("Content-Range", "bytes 0-0/1")
                            .body(ResponseBody.create("", MediaType.get("application/octet-stream")))
                            .build();
                })
                .build();
    }
}
