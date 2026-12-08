package com.xx.blbl.playback.media3;

import android.net.Uri;
import androidx.media3.common.C;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.BaseDataSource;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DataSpec;
import androidx.media3.datasource.HttpDataSource;
import androidx.media3.exoplayer.source.LoadEventInfo;
import androidx.media3.exoplayer.source.MediaLoadData;
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy;
import com.xx.blbl.playback.diagnostics.AppFileLog;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@UnstableApi
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class FallbackAndConfigTest {

    @Test
    public void runtimeConfigParsesProfilesAndDefaultsToMyBv() {
        assertEquals(PlaybackRuntimeConfig.Profile.C_MYBV, PlaybackRuntimeConfig.parseProfile(null));
        assertEquals(PlaybackRuntimeConfig.Profile.A_BASELINE, PlaybackRuntimeConfig.parseProfile("A_BASELINE"));
        assertEquals(PlaybackRuntimeConfig.Profile.B_BILISAIL, PlaybackRuntimeConfig.parseProfile("B_BILISAIL"));
        assertEquals(PlaybackRuntimeConfig.Profile.C_MYBV, PlaybackRuntimeConfig.parseProfile("C_MYBV"));
        assertEquals(PlaybackRuntimeConfig.Profile.D_MYBV_SURFACE, PlaybackRuntimeConfig.parseProfile("D_MYBV_SURFACE"));
    }

    @Test
    public void fileLogLevelParsingAndDefaultOff() {
        assertEquals(AppFileLog.LEVEL_OFF, AppFileLog.parseLevel(null));
        assertEquals(AppFileLog.LEVEL_OFF, AppFileLog.parseLevel("OFF"));
        assertEquals(AppFileLog.LEVEL_ERROR, AppFileLog.parseLevel("ERROR"));
        assertEquals(AppFileLog.LEVEL_WARN, AppFileLog.parseLevel("WARN"));
        assertEquals(AppFileLog.LEVEL_INFO, AppFileLog.parseLevel("INFO"));
        assertEquals(AppFileLog.LEVEL_DEBUG, AppFileLog.parseLevel("DEBUG"));
        assertEquals("upos-sz-mirrorcos.bilivideo.com",
                AppFileLog.hostOf("https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/a.m4s?token=secret"));
    }

    @Test
    public void fallbackDataSourceFailsOverAndSticksToHealthyMirror() throws Exception {
        List<String> openedUris = new ArrayList<>();
        DataSource.Factory fakeFactory = () -> new BaseDataSource(true) {
            private Uri current;

            @Override
            public long open(DataSpec dataSpec) throws IOException {
                String s = dataSpec.uri.toString();
                openedUris.add(s);
                if (s.contains("bad-mirror")) {
                    throw new IOException("simulated timeout");
                }
                current = dataSpec.uri;
                return 1024L;
            }

            @Override
            public int read(byte[] buffer, int offset, int length) {
                return C.RESULT_END_OF_INPUT;
            }

            @Override
            public Uri getUri() {
                return current;
            }

            @Override
            public void close() {}
        };

        FallbackDataSourceFactory factory = new FallbackDataSourceFactory(
                fakeFactory,
                Arrays.asList("https://bad-mirror.example/v.m4s", "https://good-mirror.example/v.m4s"));

        DataSource ds1 = factory.createDataSource();
        long len1 = ds1.open(new DataSpec(Uri.parse("https://bad-mirror.example/v.m4s")));
        assertEquals(1024L, len1);
        assertEquals("https://good-mirror.example/v.m4s", ds1.getUri().toString());
        ds1.close();

        // Subsequent open on the same source sticks to index 1 (good-mirror) directly!
        DataSource ds2 = factory.createDataSource();
        long len2 = ds2.open(new DataSpec(Uri.parse("https://bad-mirror.example/v.m4s")));
        assertEquals(1024L, len2);
        assertEquals(3, openedUris.size());
        assertEquals("https://good-mirror.example/v.m4s", openedUris.get(2));
        ds2.close();
    }

    @Test
    public void loadErrorPolicyFailsFastOnExpiredHttpCodesAndRetriesTransientIo() {
        BbllLoadErrorHandlingPolicy policy = new BbllLoadErrorHandlingPolicy();
        DataSpec spec = new DataSpec(Uri.parse("https://upos.bilivideo.com/v.m4s?deadline=100"));
        LoadEventInfo loadInfo = new LoadEventInfo(1L, spec, 0L);
        MediaLoadData mediaData = new MediaLoadData(C.DATA_TYPE_MEDIA);

        HttpDataSource.InvalidResponseCodeException http403 =
                new HttpDataSource.InvalidResponseCodeException(
                        403, "Forbidden", null, Collections.emptyMap(), spec, new byte[0]);
        HttpDataSource.InvalidResponseCodeException http410 =
                new HttpDataSource.InvalidResponseCodeException(
                        410, "Gone", null, Collections.emptyMap(), spec, new byte[0]);
        HttpDataSource.InvalidResponseCodeException http401 =
                new HttpDataSource.InvalidResponseCodeException(
                        401, "Unauthorized", null, Collections.emptyMap(), spec, new byte[0]);
        HttpDataSource.InvalidResponseCodeException http502 =
                new HttpDataSource.InvalidResponseCodeException(
                        502, "Bad Gateway", null, Collections.emptyMap(), spec, new byte[0]);

        assertEquals(C.TIME_UNSET, policy.getRetryDelayMsFor(
                new LoadErrorHandlingPolicy.LoadErrorInfo(loadInfo, mediaData, http403, 1)));
        assertEquals(C.TIME_UNSET, policy.getRetryDelayMsFor(
                new LoadErrorHandlingPolicy.LoadErrorInfo(loadInfo, mediaData, http410, 1)));
        assertEquals(C.TIME_UNSET, policy.getRetryDelayMsFor(
                new LoadErrorHandlingPolicy.LoadErrorInfo(loadInfo, mediaData, http401, 1)));
        assertEquals(C.TIME_UNSET, policy.getRetryDelayMsFor(
                new LoadErrorHandlingPolicy.LoadErrorInfo(loadInfo, mediaData, new IOException("wrapped", http403), 1)));

        long retry502 = policy.getRetryDelayMsFor(
                new LoadErrorHandlingPolicy.LoadErrorInfo(loadInfo, mediaData, http502, 1));
        assertTrue("502 should keep normal Media3 retry delay", retry502 >= 0L);

        long retryTimeout = policy.getRetryDelayMsFor(
                new LoadErrorHandlingPolicy.LoadErrorInfo(loadInfo, mediaData, new SocketTimeoutException("read"), 1));
        assertTrue("SocketTimeoutException should keep normal Media3 retry delay", retryTimeout >= 0L);

        assertEquals(403, BbllLoadErrorHandlingPolicy.extractHttpResponseCode(new RuntimeException(http403)));
        assertEquals(-1, BbllLoadErrorHandlingPolicy.extractHttpResponseCode(new IOException("no http")));
    }

    @Test
    public void sharedOkHttpClientUsesRelaxedReadTimeoutForLongPlayback() {
        assertEquals(6_000, OkHttpHttpDataSource.sharedClient().connectTimeoutMillis());
        assertEquals(15_000, OkHttpHttpDataSource.sharedClient().readTimeoutMillis());
    }

    @Test
    public void vodSourcesUseFailFastPolicyWhileLiveSingleUrlSourceKeepsDefaultPolicy() throws Exception {
        java.util.Map<String, String> headers = Collections.singletonMap("User-Agent", "BBLL-Test");
        androidx.media3.exoplayer.source.MediaSource liveSource =
                BbllMediaSources.source(headers, "https://live.bilivideo.com/live.flv");
        androidx.media3.exoplayer.source.MediaSource vodSingle =
                BbllMediaSources.vodSource(headers, "https://upos.bilivideo.com/v.m4s");
        androidx.media3.exoplayer.source.MediaSource vodList =
                BbllMediaSources.source(headers, Arrays.asList("https://upos1.bilivideo.com/v.m4s", "https://upos2.bilivideo.com/v.m4s"));

        java.lang.reflect.Field policyField =
                androidx.media3.exoplayer.source.ProgressiveMediaSource.class.getDeclaredField("loadableLoadErrorHandlingPolicy");
        policyField.setAccessible(true);

        assertFalse("Live source must keep Media3 default LoadErrorHandlingPolicy",
                policyField.get(liveSource) instanceof BbllLoadErrorHandlingPolicy);
        assertTrue("VOD single-URL source must use BbllLoadErrorHandlingPolicy",
                policyField.get(vodSingle) instanceof BbllLoadErrorHandlingPolicy);
        assertTrue("VOD candidate-list source must use BbllLoadErrorHandlingPolicy",
                policyField.get(vodList) instanceof BbllLoadErrorHandlingPolicy);
    }

    @Test
    public void openedUrlListenerFiresForSingleCandidateAndFailover() throws Exception {
        List<String> opened = new ArrayList<>();
        FallbackDataSourceFactory single = new FallbackDataSourceFactory(
                fakeMirrorFactory(),
                Collections.singletonList("https://only.example/v.m4s"),
                opened::add);
        DataSource ds1 = single.createDataSource();
        assertEquals(1024L, ds1.open(new DataSpec(Uri.parse("https://only.example/v.m4s"))));
        assertEquals(Collections.singletonList("https://only.example/v.m4s"), opened);
        ds1.close();

        opened.clear();
        FallbackDataSourceFactory failover = new FallbackDataSourceFactory(
                fakeMirrorFactory(),
                Arrays.asList("https://bad-mirror.example/v.m4s", "https://good-mirror.example/v.m4s"),
                opened::add);
        DataSource ds2 = failover.createDataSource();
        assertEquals(1024L, ds2.open(new DataSpec(Uri.parse("https://bad-mirror.example/v.m4s"))));
        assertEquals("only the URL that actually opened is reported",
                Collections.singletonList("https://good-mirror.example/v.m4s"), opened);
        ds2.close();
    }

    @Test
    public void openedUrlListenerFailureDoesNotBreakOpen() throws Exception {
        FallbackDataSourceFactory factory = new FallbackDataSourceFactory(
                fakeMirrorFactory(),
                Collections.singletonList("https://only.example/v.m4s"),
                url -> {
                    throw new IllegalStateException("listener boom");
                });
        DataSource ds = factory.createDataSource();
        assertEquals(1024L, ds.open(new DataSpec(Uri.parse("https://only.example/v.m4s"))));
        ds.close();
    }

    @Test
    public void vodSourceListenerOverloadsReturnMediaSources() {
        java.util.Map<String, String> headers = Collections.singletonMap("User-Agent", "BBLL-Test");
        FallbackDataSourceFactory.OpenedUrlListener listener = url -> { };

        assertNotNull(BbllMediaSources.vodSource(headers,
                "https://upos.bilivideo.com/v.m4s", listener));
        assertNotNull(BbllMediaSources.vodSource(headers,
                Arrays.asList("https://upos1.bilivideo.com/v.m4s",
                        "https://upos2.bilivideo.com/v.m4s"), listener));
    }

    private static DataSource.Factory fakeMirrorFactory() {
        return () -> new BaseDataSource(true) {
            private Uri current;

            @Override
            public long open(DataSpec dataSpec) throws IOException {
                if (dataSpec.uri.toString().contains("bad-mirror")) {
                    throw new IOException("simulated timeout");
                }
                current = dataSpec.uri;
                return 1024L;
            }

            @Override
            public int read(byte[] buffer, int offset, int length) {
                return C.RESULT_END_OF_INPUT;
            }

            @Override
            public Uri getUri() {
                return current;
            }

            @Override
            public void close() {
            }
        };
    }
}
