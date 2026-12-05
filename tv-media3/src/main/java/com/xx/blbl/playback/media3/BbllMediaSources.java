package com.xx.blbl.playback.media3;

import android.content.Context;
import androidx.media3.common.MediaItem;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DataSpec;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.datasource.HttpDataSource;
import androidx.media3.datasource.ResolvingDataSource;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.ClippingMediaSource;
import androidx.media3.exoplayer.source.ConcatenatingMediaSource;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.exoplayer.source.MediaSource;
import androidx.media3.exoplayer.source.MergingMediaSource;
import java.util.List;
import java.util.Map;

/** Media3 implementation used by the shared VOD and live playback fragment. */
@UnstableApi
public final class BbllMediaSources {
    private static final int BUFFER_MIN_MS = 50_000;
    private static final int BUFFER_MAX_MS = 50_000;

    private BbllMediaSources() {}

    static DataSpec resolve(DataSpec request, Map<String, String> headers) {
        return request.withRequestHeaders(headers);
    }

    private static DataSource.Factory httpDataSourceFactory(Map<String, String> headers) {
        HttpDataSource.Factory http;
        if (PlaybackRuntimeConfig.useOkHttpDataSource()) {
            http = new OkHttpHttpDataSource.Factory(OkHttpHttpDataSource.sharedClient())
                    .setDefaultRequestProperties(headers);
        } else {
            DefaultHttpDataSource.Factory def = new DefaultHttpDataSource.Factory()
                    .setDefaultRequestProperties(headers)
                    .setAllowCrossProtocolRedirects(true);
            if (PlaybackRuntimeConfig.useFastLoadControl()) {
                def.setConnectTimeoutMs(6_000).setReadTimeoutMs(15_000);
            }
            http = def;
        }
        return new ResolvingDataSource.Factory(http, request -> resolve(request, headers));
    }

    private static DefaultMediaSourceFactory factory(Map<String, String> headers) {
        return new DefaultMediaSourceFactory(httpDataSourceFactory(headers));
    }

    private static DefaultMediaSourceFactory vodFactory(Map<String, String> headers) {
        return new DefaultMediaSourceFactory(httpDataSourceFactory(headers))
                .setLoadErrorHandlingPolicy(new BbllLoadErrorHandlingPolicy());
    }

    public static ExoPlayer createPlayer(Context context, Map<String, String> headers) {
        ExoPlayer.Builder builder = new ExoPlayer.Builder(context)
                .setMediaSourceFactory(factory(headers));
        if (PlaybackRuntimeConfig.useFastLoadControl()) {
            // Fixed 50s window; only the user-preset start-up/resume thresholds vary.
            DefaultLoadControl loadControl = new DefaultLoadControl.Builder()
                    .setBufferDurationsMs(
                            BUFFER_MIN_MS,
                            BUFFER_MAX_MS,
                            PlaybackRuntimeConfig.getBufferForPlaybackMs(),
                            PlaybackRuntimeConfig.getBufferForPlaybackAfterRebufferMs())
                    .build();
            builder.setLoadControl(loadControl);
        }
        return builder.build();
    }

    /** Single-URL media source retaining Media3's default retry policy (used by live streams). */
    public static MediaSource source(Map<String, String> headers, String url) {
        return factory(headers).createMediaSource(MediaItem.fromUri(url));
    }

    /** Single-URL VOD media source with fail-fast handling for expired 401/403/410 responses. */
    public static MediaSource vodSource(Map<String, String> headers, String url) {
        return vodFactory(headers).createMediaSource(MediaItem.fromUri(url));
    }

    public static MediaSource source(Map<String, String> headers, List<String> candidateUrls) {
        if (candidateUrls == null || candidateUrls.isEmpty()) {
            throw new IllegalArgumentException("candidateUrls must not be empty");
        }
        if (candidateUrls.size() == 1 || !PlaybackRuntimeConfig.useUrlFailover()) {
            return vodSource(headers, candidateUrls.get(0));
        }
        DataSource.Factory fallback = new FallbackDataSourceFactory(
                httpDataSourceFactory(headers), candidateUrls);
        return new DefaultMediaSourceFactory(fallback)
                .setLoadErrorHandlingPolicy(new BbllLoadErrorHandlingPolicy())
                .createMediaSource(MediaItem.fromUri(candidateUrls.get(0)));
    }

    public static MediaSource merge(MediaSource video, MediaSource audio) {
        return new MergingMediaSource(video, audio);
    }

    public static MediaSource clipSegment(MediaSource input, long durationMs) {
        return new ClippingMediaSource(input, 0L, durationMs * 1000L, true, false, true);
    }

    public static MediaSource concatenate(List<MediaSource> segments) {
        return new ConcatenatingMediaSource(segments.toArray(new MediaSource[0]));
    }
}
