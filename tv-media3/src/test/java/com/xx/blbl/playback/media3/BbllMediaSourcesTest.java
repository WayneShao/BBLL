package com.xx.blbl.playback.media3;

import android.net.Uri;
import androidx.media3.datasource.DataSpec;
import androidx.media3.exoplayer.source.ClippingMediaSource;
import androidx.media3.exoplayer.source.ConcatenatingMediaSource;
import androidx.media3.exoplayer.source.MediaSource;
import androidx.media3.exoplayer.source.MergingMediaSource;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE)
public class BbllMediaSourcesTest {
    @Test public void resolutionReplacesHeadersAndPreservesByteRange() {
        Map<String, String> headers = Collections.singletonMap("Referer", "https://example.invalid/video/");
        DataSpec requested = new DataSpec.Builder().setUri("https://example.invalid/1.m4s")
                .setPosition(256).setLength(128).setKey("segment")
                .setHttpRequestHeaders(Collections.singletonMap("X-Old", "old")).build();
        DataSpec resolved = BbllMediaSources.resolve(requested, headers);
        assertEquals(headers, resolved.httpRequestHeaders);
        assertEquals(requested.uri, resolved.uri);
        assertEquals(256, resolved.position);
        assertEquals(128, resolved.length);
        assertEquals("segment", resolved.key);
    }

    @Test public void constructsOneMergedItemAndKeepsSegmentOrder() {
        Map<String, String> headers = Collections.emptyMap();
        String url = "https://example.invalid/1.m4s";
        MediaSource video = BbllMediaSources.source(headers, url);
        MediaSource audio = BbllMediaSources.source(headers, "https://example.invalid/2.m4s");
        assertEquals(Uri.parse(url), video.getMediaItem().localConfiguration.uri);
        assertTrue(BbllMediaSources.merge(video, audio) instanceof MergingMediaSource);
        MediaSource first = BbllMediaSources.clipSegment(video, 1500L);
        assertTrue(first instanceof ClippingMediaSource);
        ConcatenatingMediaSource list = (ConcatenatingMediaSource) BbllMediaSources.concatenate(Arrays.asList(first, audio));
        assertEquals(2, list.getSize());
        // Media3 exposes a MaskingMediaSource per entry; compare the public media items.
        assertEquals(first.getMediaItem(), list.getMediaSource(0).getMediaItem());
        assertEquals(audio.getMediaItem(), list.getMediaSource(1).getMediaItem());
    }
}
