package com.xx.blbl.playback.media3;

import android.content.Context;
import androidx.media3.common.MediaItem;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.DataSpec;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.datasource.ResolvingDataSource;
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
    private BbllMediaSources() {}

    static DataSpec resolve(DataSpec request, Map<String, String> headers) {
        return request.withRequestHeaders(headers);
    }

    private static DefaultMediaSourceFactory factory(Map<String, String> headers) {
        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory().setDefaultRequestProperties(headers);
        return new DefaultMediaSourceFactory(new ResolvingDataSource.Factory(http, request -> resolve(request, headers)));
    }

    public static ExoPlayer createPlayer(Context context, Map<String, String> headers) {
        return new ExoPlayer.Builder(context).setMediaSourceFactory(factory(headers)).build();
    }

    public static MediaSource source(Map<String, String> headers, String url) {
        return factory(headers).createMediaSource(MediaItem.fromUri(url));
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
