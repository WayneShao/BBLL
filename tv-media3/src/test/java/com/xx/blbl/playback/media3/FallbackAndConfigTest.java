package com.xx.blbl.playback.media3;

import android.net.Uri;
import androidx.media3.common.C;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.BaseDataSource;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DataSpec;
import com.xx.blbl.playback.diagnostics.AppFileLog;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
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
}
