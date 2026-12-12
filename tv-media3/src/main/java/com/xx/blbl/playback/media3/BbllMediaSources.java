package com.xx.blbl.playback.media3;

import android.content.Context;
import android.os.Handler;
import androidx.media3.common.MediaItem;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DataSpec;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.datasource.HttpDataSource;
import androidx.media3.datasource.ResolvingDataSource;
import androidx.media3.decoder.DecoderInputBuffer;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.ExoPlaybackException;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.Renderer;
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector;
import androidx.media3.exoplayer.source.ClippingMediaSource;
import androidx.media3.exoplayer.source.ConcatenatingMediaSource;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.exoplayer.source.MediaSource;
import androidx.media3.exoplayer.source.MergingMediaSource;
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer;
import androidx.media3.exoplayer.video.VideoRendererEventListener;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Media3 implementation used by the shared VOD and live playback fragment. */
@UnstableApi
public final class BbllMediaSources {
    private static final int BUFFER_MIN_MS = 50_000;
    private static final int BUFFER_MAX_MS = 50_000;
    private static volatile boolean forceSetOutputSurfaceWorkaround = false;
    private static final Map<ExoPlayer, VideoFreezeProbe> FREEZE_PROBES =
            Collections.synchronizedMap(new WeakHashMap<>());

    private BbllMediaSources() {}

    /**
     * Forces {@link MediaCodecVideoRenderer} to recreate the video decoder
     * instead of calling {@code MediaCodec.setOutputSurface} in-place when
     * moving playback across windows/stages (e.g. spatial follow panels).
     */
    public static void setForceSetOutputSurfaceWorkaround(boolean enabled) {
        forceSetOutputSurfaceWorkaround = enabled;
    }

    public static boolean isForceSetOutputSurfaceWorkaround() {
        return forceSetOutputSurfaceWorkaround;
    }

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
        return new DefaultMediaSourceFactory(
                new HevcSanitizingDataSourceFactory(httpDataSourceFactory(headers)))
                .setLoadErrorHandlingPolicy(new BbllLoadErrorHandlingPolicy());
    }

    public static ExoPlayer createPlayer(Context context, Map<String, String> headers) {
        final VideoFreezeProbe freezeProbe = new VideoFreezeProbe();
        DefaultRenderersFactory renderersFactory = new DefaultRenderersFactory(context) {
            @Override
            protected void buildVideoRenderers(
                    Context ctx,
                    int extensionRendererMode,
                    MediaCodecSelector mediaCodecSelector,
                    boolean enableDecoderFallback,
                    Handler eventHandler,
                    VideoRendererEventListener eventListener,
                    long allowedVideoJoiningTimeMs,
                    ArrayList<Renderer> out) {
                out.add(new MediaCodecVideoRenderer(
                        ctx,
                        getCodecAdapterFactory(),
                        mediaCodecSelector,
                        allowedVideoJoiningTimeMs,
                        enableDecoderFallback,
                        eventHandler,
                        eventListener,
                        MAX_DROPPED_VIDEO_FRAME_COUNT_TO_NOTIFY) {
                    @Override
                    protected boolean codecNeedsSetOutputSurfaceWorkaround(String name) {
                        return forceSetOutputSurfaceWorkaround
                                || super.codecNeedsSetOutputSurfaceWorkaround(name);
                    }

                    @Override
                    protected void onPositionReset(long positionUs, boolean joining)
                            throws ExoPlaybackException {
                        super.onPositionReset(positionUs, joining);
                        freezeProbe.onPositionReset(positionUs);
                    }

                    @Override
                    protected void resetCodecStateForFlush() {
                        super.resetCodecStateForFlush();
                        freezeProbe.clear();
                    }

                    @Override
                    protected void onDisabled() {
                        super.onDisabled();
                        freezeProbe.clear();
                    }

                    @Override
                    protected void onReset() {
                        super.onReset();
                        freezeProbe.clear();
                    }

                    @Override
                    protected void onQueueInputBuffer(DecoderInputBuffer buffer)
                            throws ExoPlaybackException {
                        super.onQueueInputBuffer(buffer);
                        freezeProbe.onQueueInputBuffer(buffer.timeUs, buffer.isEndOfStream());
                    }

                    @Override
                    protected void onProcessedOutputBuffer(long presentationTimeUs) {
                        super.onProcessedOutputBuffer(presentationTimeUs);
                        freezeProbe.onProcessedOutputBuffer(presentationTimeUs);
                    }

                    @Override
                    public void render(long positionUs, long elapsedRealtimeUs)
                            throws ExoPlaybackException {
                        super.render(positionUs, elapsedRealtimeUs);
                        freezeProbe.onRenderPosition(positionUs);
                    }
                });
            }
        };
        ExoPlayer.Builder builder = new ExoPlayer.Builder(context, renderersFactory)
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
        ExoPlayer player = builder.build();
        FREEZE_PROBES.put(player, freezeProbe);
        return player;
    }

    /**
     * Returns {@code true} when a compressed video sample queued into {@code MediaCodec} for
     * {@code player} has a presentation time at least 1 second behind the renderer's live
     * playback position without yet producing an output buffer.
     */
    public static boolean hasOverdueVideoSample(ExoPlayer player) {
        if (player == null) {
            return false;
        }
        VideoFreezeProbe probe = FREEZE_PROBES.get(player);
        return probe != null && probe.hasOverdueSample(VideoFreezeProbe.DEFAULT_OVERDUE_THRESHOLD_US);
    }

    public static void registerFreezeProbeForTesting(ExoPlayer player, VideoFreezeProbe probe) {
        if (player == null) {
            return;
        }
        if (probe == null) {
            FREEZE_PROBES.remove(player);
        } else {
            FREEZE_PROBES.put(player, probe);
        }
    }

    /** Single-URL media source retaining Media3's default retry policy (used by live streams). */
    public static MediaSource source(Map<String, String> headers, String url) {
        return factory(headers).createMediaSource(MediaItem.fromUri(url));
    }

    /** Single-URL VOD media source with fail-fast handling for expired 401/403/410 responses. */
    public static MediaSource vodSource(Map<String, String> headers, String url) {
        return vodFactory(headers).createMediaSource(MediaItem.fromUri(url));
    }

    /**
     * Single-URL VOD media source that reports the URL actually opened by the
     * data source (including a successful sticky first open).
     */
    public static MediaSource vodSource(Map<String, String> headers, String url,
            FallbackDataSourceFactory.OpenedUrlListener listener) {
        if (listener == null) {
            return vodSource(headers, url);
        }
        if (url == null || url.isEmpty()) {
            throw new IllegalArgumentException("url must not be empty");
        }
        DataSource.Factory fallback = new FallbackDataSourceFactory(
                httpDataSourceFactory(headers), Collections.singletonList(url), listener);
        return new DefaultMediaSourceFactory(new HevcSanitizingDataSourceFactory(fallback))
                .setLoadErrorHandlingPolicy(new BbllLoadErrorHandlingPolicy())
                .createMediaSource(MediaItem.fromUri(url));
    }

    /** Candidate-list VOD media source with failover. */
    public static MediaSource vodSource(Map<String, String> headers, List<String> candidateUrls) {
        return vodSource(headers, candidateUrls, null);
    }

    /**
     * Candidate-list VOD media source that reports which candidate URL the
     * data source actually opened, including single/sticky candidates.
     */
    public static MediaSource vodSource(Map<String, String> headers, List<String> candidateUrls,
            FallbackDataSourceFactory.OpenedUrlListener listener) {
        return vodSource(headers, candidateUrls, listener, null, null);
    }

    /**
     * Candidate-list VOD media source with optional {@link SkipPrefetchCache}
     * read-through acceleration for seamless auto-skip landings.
     */
    public static MediaSource vodSource(
            Map<String, String> headers,
            List<String> candidateUrls,
            @androidx.annotation.Nullable FallbackDataSourceFactory.OpenedUrlListener listener,
            @androidx.annotation.Nullable SkipPrefetchCache prefetchCache,
            @androidx.annotation.Nullable String prefetchTrackKey) {
        if (candidateUrls == null || candidateUrls.isEmpty()) {
            throw new IllegalArgumentException("candidateUrls must not be empty");
        }
        boolean usePrefetch = prefetchCache != null
                && prefetchTrackKey != null
                && !prefetchTrackKey.isEmpty();
        if (!usePrefetch && (candidateUrls.size() == 1 || !PlaybackRuntimeConfig.useUrlFailover())) {
            return vodSource(headers, candidateUrls.get(0), listener);
        }
        List<String> effectiveUrls = (candidateUrls.size() == 1 || !PlaybackRuntimeConfig.useUrlFailover())
                ? Collections.singletonList(candidateUrls.get(0))
                : candidateUrls;
        DataSource.Factory upstream = new FallbackDataSourceFactory(
                httpDataSourceFactory(headers), effectiveUrls, listener);
        DataSource.Factory factory = usePrefetch
                ? new PrefetchCacheDataSourceFactory(upstream, prefetchCache, prefetchTrackKey)
                : upstream;
        return new DefaultMediaSourceFactory(new HevcSanitizingDataSourceFactory(factory))
                .setLoadErrorHandlingPolicy(new BbllLoadErrorHandlingPolicy())
                .createMediaSource(MediaItem.fromUri(effectiveUrls.get(0)));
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
        return new DefaultMediaSourceFactory(new HevcSanitizingDataSourceFactory(fallback))
                .setLoadErrorHandlingPolicy(new BbllLoadErrorHandlingPolicy())
                .createMediaSource(MediaItem.fromUri(candidateUrls.get(0)));
    }

    public static MediaSource merge(MediaSource video, MediaSource audio) {
        return new MergingMediaSource(video, audio);
    }

    public static MediaSource clipSegment(MediaSource input, long durationMs) {
        if (durationMs <= 0L) {
            return input;
        }
        return new ClippingMediaSource(input, 0L, durationMs * 1000L, true, false, true);
    }

    public static MediaSource concatenate(List<MediaSource> segments) {
        return new ConcatenatingMediaSource(segments.toArray(new MediaSource[0]));
    }
}
