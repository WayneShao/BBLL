package com.xx.blbl.playback.media3;

import androidx.annotation.Nullable;
import androidx.media3.common.C;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.VideoSize;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.analytics.AnalyticsListener;
import androidx.media3.exoplayer.source.LoadEventInfo;
import androidx.media3.exoplayer.source.MediaLoadData;
import com.xx.blbl.playback.diagnostics.AppFileLog;
import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Attaches to an {@link ExoPlayer} to record detailed startup, load throughput,
 * decoder init, buffering and first-frame render timings into {@link AppFileLog}.
 */
@UnstableApi
public final class PlaybackTraceListener implements AnalyticsListener {

    private final ExoPlayer player;
    private final String surfaceKind;
    private final AtomicInteger loadStartCount = new AtomicInteger(0);
    private final AtomicInteger loadDoneCount = new AtomicInteger(0);
    private volatile boolean firstFrameLogged;

    private PlaybackTraceListener(ExoPlayer player, String surfaceKind) {
        this.player = player;
        this.surfaceKind = surfaceKind;
    }

    public static PlaybackTraceListener attach(ExoPlayer player, String surfaceKind) {
        PlaybackTraceListener listener = new PlaybackTraceListener(player, surfaceKind);
        player.addAnalyticsListener(listener);
        return listener;
    }

    public void resetForNewSource() {
        loadStartCount.set(0);
        loadDoneCount.set(0);
        firstFrameLogged = false;
    }

    public void detach() {
        player.removeAnalyticsListener(this);
    }

    @Override
    public void onLoadStarted(EventTime eventTime, LoadEventInfo loadEventInfo, MediaLoadData mediaLoadData) {
        if (!AppFileLog.isEnabled(AppFileLog.LEVEL_DEBUG)) return;
        int n = loadStartCount.incrementAndGet();
        if (n <= 8) {
            AppFileLog.debug("LOAD", "START#" + n
                    + " type=" + trackTypeName(mediaLoadData.trackType)
                    + " host=" + AppFileLog.hostOf(loadEventInfo.uri != null ? loadEventInfo.uri.toString() : null)
                    + " range=" + loadEventInfo.dataSpec.position + "+" + loadEventInfo.dataSpec.length);
        }
    }

    @Override
    public void onLoadCompleted(EventTime eventTime, LoadEventInfo loadEventInfo, MediaLoadData mediaLoadData) {
        if (!AppFileLog.isEnabled(AppFileLog.LEVEL_INFO)) return;
        int n = loadDoneCount.incrementAndGet();
        long ms = loadEventInfo.loadDurationMs;
        long bytes = loadEventInfo.bytesLoaded;
        if (n <= 8 || ms >= 500L) {
            double mbps = ms > 0L ? (bytes * 8.0 / 1000.0 / ms) : 0.0;
            AppFileLog.info("LOAD", String.format(Locale.US,
                    "DONE#%d type=%s host=%s bytes=%d dur=%dms rate=%.2fMbps",
                    n,
                    trackTypeName(mediaLoadData.trackType),
                    AppFileLog.hostOf(loadEventInfo.uri != null ? loadEventInfo.uri.toString() : null),
                    bytes, ms, mbps));
        }
    }

    @Override
    public void onLoadError(EventTime eventTime, LoadEventInfo loadEventInfo,
            MediaLoadData mediaLoadData, IOException error, boolean wasCanceled) {
        AppFileLog.warn("LOAD", "ERR type=" + trackTypeName(mediaLoadData.trackType)
                + " host=" + AppFileLog.hostOf(loadEventInfo.uri != null ? loadEventInfo.uri.toString() : null)
                + " canceled=" + wasCanceled
                + " dur=" + loadEventInfo.loadDurationMs + "ms"
                + " err=" + error.getClass().getSimpleName() + ":" + safeMsg(error.getMessage()));
    }

    @Override
    public void onVideoDecoderInitialized(EventTime eventTime, String decoderName,
            long initializedTimestampMs, long initializationDurationMs) {
        AppFileLog.info("DEC", "VIDEO_INIT decoder=" + decoderName
                + " initDur=" + initializationDurationMs + "ms");
    }

    @Override
    public void onAudioDecoderInitialized(EventTime eventTime, String decoderName,
            long initializedTimestampMs, long initializationDurationMs) {
        AppFileLog.info("DEC", "AUDIO_INIT decoder=" + decoderName
                + " initDur=" + initializationDurationMs + "ms");
    }

    @Override
    public void onPlaybackStateChanged(EventTime eventTime, int state) {
        AppFileLog.info("STATE", "state=" + stateName(state)
                + " pos=" + player.getCurrentPosition()
                + "ms buf=" + player.getBufferedPosition()
                + "ms ahead=" + (player.getBufferedPosition() - player.getCurrentPosition()) + "ms");
    }

    @Override
    public void onIsPlayingChanged(EventTime eventTime, boolean isPlaying) {
        AppFileLog.info("STATE", "isPlaying=" + isPlaying
                + " pos=" + player.getCurrentPosition()
                + "ms buf=" + player.getBufferedPosition() + "ms");
    }

    @Override
    public void onVideoSizeChanged(EventTime eventTime, VideoSize videoSize) {
        AppFileLog.info("RENDER", "VIDEO_SIZE " + videoSize.width + "x" + videoSize.height
                + " surface=" + surfaceKind);
    }

    @Override
    public void onRenderedFirstFrame(EventTime eventTime, Object output, long renderTimeMs) {
        if (!firstFrameLogged) {
            firstFrameLogged = true;
            AppFileLog.info("RENDER", "FIRST_FRAME surface=" + surfaceKind
                    + " pos=" + player.getCurrentPosition()
                    + "ms buf=" + player.getBufferedPosition()
                    + "ms totalT0=" + AppFileLog.elapsedSinceTraceStartMs()
                    + "ms sincePrep=" + AppFileLog.elapsedSincePrepareMs() + "ms");
        }
    }

    @Override
    public void onDroppedVideoFrames(EventTime eventTime, int droppedFrames, long elapsedMs) {
        AppFileLog.warn("RENDER", "DROPPED count=" + droppedFrames + " window=" + elapsedMs + "ms");
    }

    @Override
    public void onPlayerError(EventTime eventTime, PlaybackException error) {
        AppFileLog.error("PLAYER", "ERROR code=" + error.getErrorCodeName()
                + " msg=" + safeMsg(error.getMessage()));
    }

    private static String trackTypeName(int trackType) {
        switch (trackType) {
            case C.TRACK_TYPE_VIDEO: return "VIDEO";
            case C.TRACK_TYPE_AUDIO: return "AUDIO";
            case C.TRACK_TYPE_TEXT: return "TEXT";
            default: return "TYPE_" + trackType;
        }
    }

    private static String stateName(int state) {
        switch (state) {
            case Player.STATE_IDLE: return "IDLE";
            case Player.STATE_BUFFERING: return "BUFFERING";
            case Player.STATE_READY: return "READY";
            case Player.STATE_ENDED: return "ENDED";
            default: return "STATE_" + state;
        }
    }

    private static String safeMsg(@Nullable String msg) {
        if (msg == null) return "";
        int q = msg.indexOf('?');
        if (q >= 0) msg = msg.substring(0, q);
        return msg.length() > 100 ? msg.substring(0, 100) : msg;
    }
}
