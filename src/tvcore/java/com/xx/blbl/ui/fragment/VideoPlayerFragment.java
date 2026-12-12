package com.xx.blbl.ui.fragment;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.ProgressBar;
import android.widget.TextClock;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.appcompat.widget.LinearLayoutCompat;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.fragment.app.Fragment;
import androidx.media3.common.PlaybackParameters;
import androidx.media3.common.Timeline;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.MediaSource;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.kuaishou.akdanmaku.data.DanmakuItemData;
import com.xx.blbl.AppController;
import com.xx.blbl.model.ContinuationPlayEnum;
import com.xx.blbl.model.episode.EpisodeModel;
import com.xx.blbl.model.live.LiveDUrlModel;
import com.xx.blbl.model.player.DashInfoModel;
import com.xx.blbl.model.player.DashMediaModel;
import com.xx.blbl.model.player.DolbyModel;
import com.xx.blbl.model.player.FlacInfoModel;
import com.xx.blbl.model.player.PlayInfoModel;
import com.xx.blbl.model.player.VideoCodecEnum;
import com.xx.blbl.model.player.VideoSegmentModel;
import com.xx.blbl.model.series.UgcEpisodeModel;
import com.xx.blbl.model.series.UgcSeriesModel;
import com.xx.blbl.model.subtitle.SubtitleInfoModel;
import com.xx.blbl.model.subtitle.SubtitleModel;
import com.xx.blbl.model.user.OwnerModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.model.video.VideoPvModel;
import com.xx.blbl.model.video.VideoStatModel;
import com.xx.blbl.model.video.quality.AudioQuality;
import com.xx.blbl.model.video.quality.VideoQuality;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.chat.WebSocketEcho;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.playback.DashAudioSelector;
import com.xx.blbl.playback.DashPlaybackFlow;
import com.xx.blbl.playback.DashVideoSelector;
import com.xx.blbl.playback.PlaybackHeaders;
import com.xx.blbl.playback.PlaybackVideoState;
import com.xx.blbl.playback.QualitySelection;
import com.xx.blbl.playback.UgcEpisodes;
import com.xx.blbl.playback.media3.BbllMediaSources;
import com.xx.blbl.playback.reload.PlaybackReloadPolicy;
import com.xx.blbl.playback.reload.PlaybackReloadSession;
import com.xx.blbl.playback.reload.PlaybackReloadSnapshot;
import com.xx.blbl.diagnostics.DiagnosticsSession;
import com.xx.blbl.ui.MainActivity;
import com.xx.blbl.ui.adapter.video.VideoTextFormat;
import com.xx.blbl.ui.adapter.video.VideoThumbnail;
import com.xx.blbl.ui.dialog.EpisodeChooserDialog;
import com.xx.blbl.ui.dialog.UploaderVideosDialog;
import com.xx.blbl.ui.view.exoplayer.DebugTextViewHelper;
import com.xx.blbl.ui.view.exoplayer.MyPlayerView;
import com.xx.blbl.ui.view.interaction.InteractionVideoHandleView;
import com.xx.blbl.ui.view.seekpreview.SeekPreviewIdentity;
import com.xx.blbl.ui.view.seekpreview.SeekPreviewRequestToken;
import java.io.Serializable;
import java.lang.ref.WeakReference;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.greenrobot.eventbus.EventBus;
import org.koin.java.KoinJavaComponent;

/* JADX INFO: loaded from: classes.dex */
@SuppressLint({"UnsafeOptInUsageError"})
public final class VideoPlayerFragment extends Fragment {

    /* JADX INFO: renamed from: A0, reason: collision with root package name */
    public AppCompatTextView nextEpisodeTitleView;

    /* JADX INFO: renamed from: B0, reason: collision with root package name */
    public AppCompatImageView nextEpisodeCoverView;

    /* JADX INFO: renamed from: C0, reason: collision with root package name */
    public LinearLayoutCompat debugOverlayContainer;

    /* JADX INFO: renamed from: D0, reason: collision with root package name */
    public AppCompatTextView debugTextView;
    public AppCompatTextView subtitleTextView;

    /* JADX INFO: renamed from: F0, reason: collision with root package name */
    public InteractionVideoHandleView interactionView;

    /* JADX INFO: renamed from: I0, reason: collision with root package name */
    public DebugTextViewHelper debugTextHelper;
    public long lastBackPressMs;

    /* JADX INFO: renamed from: K0, reason: collision with root package name */
    public boolean exitingPlayer;

    /* JADX INFO: renamed from: r0, reason: collision with root package name */
    public MyPlayerView playerView;

    /**
     * Playback bridge handed to a spatial presentation layer in
     * {@code onViewCreated}; null on TV/RayNeo, where it is never used.
     */
    private Presentation.PlayerHost presentationPlayerHost;
    private boolean pendingExitToList;

    /**
     * Identity of the part the control view currently has bound. Only a
     * successful install of a normal UGC part updates it; a request that fails
     * or never installs must not move it.
     */
    private SeekPreviewIdentity seekPreviewBound;

    /**
     * Immutable snapshot of the part the newest play-info request was made for.
     * {@code o5.e} rewrites its mutable {@code VideoModel} before asking, so the
     * request boundary and the eventual install both read this snapshot.
     *
     * <p>The token is a fresh object per request. Callbacks carry the token of
     * the request they belong to, so an older request that answers late can
     * neither bind its part nor cancel the newer request's preview.</p>
     */
    private SeekPreviewRequestToken seekPreviewRequested;

    /* JADX INFO: renamed from: s0, reason: collision with root package name */
    public ExoPlayer player;

    /* JADX INFO: renamed from: t0, reason: collision with root package name */
    public TextClock clockView;

    /* JADX INFO: renamed from: u0, reason: collision with root package name */
    public ProgressBar bottomProgressBar;

    /* JADX INFO: renamed from: v0, reason: collision with root package name */
    public PlayerExoListener playerListener;

    /* JADX INFO: renamed from: w0, reason: collision with root package name */
    public RecyclerView relatedRecyclerView;

    /* JADX INFO: renamed from: x0, reason: collision with root package name */
    public ConstraintLayout relatedPanel;

    /* JADX INFO: renamed from: y0, reason: collision with root package name */
    public com.xx.blbl.ui.adapter.video.RelatedVideoAdapter relatedAdapter;

    /* JADX INFO: renamed from: z0, reason: collision with root package name */
    public LinearLayoutCompat nextEpisodeBanner;

    /* JADX INFO: renamed from: G0, reason: collision with root package name */
    public final com.xx.blbl.player.PlaybackController controller = new com.xx.blbl.player.PlaybackController(this);

    /* JADX INFO: renamed from: H0, reason: collision with root package name */
    public final com.xx.blbl.session.SessionState appSession = KoinJavaComponent.get(com.xx.blbl.session.SessionState.class);

    /* JADX INFO: renamed from: L0, reason: collision with root package name */
    public final Handler mainHandler = new Handler(Looper.getMainLooper());

    /* JADX INFO: renamed from: M0, reason: collision with root package name */
    public final Runnable progressUpdateTask = this::updatePlaybackProgress;
    private final com.xx.blbl.playback.SleepTimerController sleepTimer = new com.xx.blbl.playback.SleepTimerController();
    private final Runnable sleepTimerTickTask = this::onSleepTimerTick;
    private final com.xx.blbl.playback.PlaybackHeartbeatPolicy heartbeatPolicy =
            new com.xx.blbl.playback.PlaybackHeartbeatPolicy();
    private VideoModel installedHeartbeatVideo = null;
    private int installedHeartbeatSeasonType = 0;
    private long lastHeartbeatUserMid = -1L;
    private long resumeRestartDeadlineMs = 0L;
    private boolean sleepPaused = false;
    private boolean privateSessionTouched = false;
    private final com.xx.blbl.playback.skip.SkipSegmentTracker skipTracker = new com.xx.blbl.playback.skip.SkipSegmentTracker();
    private com.xx.blbl.player.skip.SponsorBlockClient.RequestHandle sponsorBlockHandle = null;
    private int sponsorBlockRequestGeneration = 0;
    private static final long SKIP_PRE_TRIGGER_LEAD_MS = 80L;
    private static final long SKIP_PREFETCH_BASE_LEAD_MS = 15_000L;
    private static final long SKIP_PREFETCH_MAX_LEAD_MS = 35_000L;
    private static final long SKIP_AUDIO_FADE_SETTLE_MS = 160L;
    private static final long SKIP_AUDIO_FADE_SAFETY_MS = 1_100L;
    private final com.xx.blbl.playback.media3.SkipPrefetchCache skipPrefetchCache =
            new com.xx.blbl.playback.media3.SkipPrefetchCache();
    private final com.xx.blbl.playback.media3.SkipSegmentPrefetcher skipSegmentPrefetcher =
            new com.xx.blbl.playback.media3.SkipSegmentPrefetcher(this.skipPrefetchCache);
    private int skipPrefetchTrackGeneration = 0;
    private String currentVideoPrefetchKey;
    private String currentAudioPrefetchKey;
    private String currentVideoSidxRange;
    private String currentAudioSidxRange;
    private androidx.media3.exoplayer.PlayerMessage armedSkipMessage;
    private String armedSkipSegmentId;
    private long armedSkipTriggerMs = -1L;
    private int skipMessageGeneration = 0;
    private boolean performingSeamlessAutoSkip = false;
    private boolean seamlessSkipPending = false;
    private boolean seamlessSkipSawBuffering = false;
    private final Runnable skipAudioFadeStep2 = () -> this.audioController.setTransientGainScale(0.65f);
    private final Runnable skipAudioFadeStep3 = () -> this.audioController.setTransientGainScale(1.0f);
    private final Runnable skipAudioFadeSettleTask = () -> {
        ExoPlayer cur = this.player;
        if (this.seamlessSkipPending && !this.seamlessSkipSawBuffering
                && cur != null && cur.getPlaybackState() == androidx.media3.common.Player.STATE_READY) {
            finishSeamlessSkipTransition();
        }
    };
    private final Runnable skipAudioFadeSafetyTask = this::cancelSkipAudioFade;
    /** Process-wide CDN route observations; cleared only by tests or network changes. */
    private static final com.xx.blbl.playback.VodRouteHealth VOD_ROUTE_HEALTH =
            new com.xx.blbl.playback.VodRouteHealth();
    private volatile String vodRouteObservedVideoUrl;
    private volatile String vodRouteObservedAudioUrl;
    /** Incremented before each install builds sources; stamps opened-URL callbacks. */
    private int vodOpenGeneration = 0;
    private String vodRouteRecoveryFromVideoUrl;
    private String vodRouteRecoveryFromAudioUrl;
    private int vodRouteConfirmGeneration = -1;
    private long vodRouteConfirmStartPositionMs = -1L;
    private long vodRouteConfirmLastPositionMs = -1L;
    private volatile okhttp3.Call pbpCall;
    private String pbpSourceKey;
    private boolean officialPbpApplied;
    private com.xx.blbl.player.pbp.DanmakuPbpFallbackLoader danmakuPbpFallback;
    private java.util.List<com.xx.blbl.playback.pbp.PbpCurve.Chapter> currentChapters = java.util.Collections.emptyList();
    private java.util.List<com.xx.blbl.playback.pbp.TimelineNode> currentAiNodes = java.util.Collections.emptyList();
    private com.xx.blbl.network.response.AiConclusionResponse cachedAiConclusion;
    private String cachedAiSourceKey;
    private boolean aiConclusionFetched;
    private boolean aiConclusionNotLoggedIn;
    private com.xx.blbl.danmaku.mask.DanmakuMaskController dmMaskController;
    private String activeMaskUrl;
    private final Runnable dmMaskUpdateTask = this::updateDanmakuMaskFrame;
    private boolean liveViewActive = false;
    private android.app.Dialog activeCommentsDialog;
    private android.app.Dialog activeChaptersDialog;
    private PlaybackReloadSession validatedReloadSession;
    private PlaybackReloadSnapshot validatedReloadSnapshot;
    private boolean reloadCapturedAtEnded;

    public void markPlaybackReload(boolean completed) {
        if (completed) DiagnosticsSession.markReloadEnd();
        else DiagnosticsSession.markReloadStart();
    }

    /**
     * Reloads the play url of the title that is already playing.
     *
     * <p>This is a manual refresh of one stream, not a new play: the fragment
     * keeps its player, episode, danmaku cursor, subtitles and progress timer.
     * The captured snapshot records the tracks the player is actually presenting
     * rather than the user's configured request ({@code k0}/{@code b0}), so
     * {@link #applyPlayInfo(PlayInfoModel)} can restore them when the refreshed stream still
     * carries them and fall back to the normal ladder when it does not.
     */
    public final void reloadCurrentPlayback() {
        reloadCurrentPlaybackInternal(false);
    }

    private boolean reloadCurrentPlaybackInternal(boolean autoRecovery) {
        com.xx.blbl.player.PlaybackController controller = this.controller;
        VideoModel videoModel = controller.currentVideo;
        ExoPlayer player = this.player;
        if (videoModel == null || player == null || videoModel.getCid() <= 0L) {
            return false;
        }
        if (controller.playbackType == 2) {
            return false; // live playback has no play-url to reload
        }
        if (this.playerView != null) {
            this.playerView.releaseTempSpeed();
        }
        // The snapshot must describe what is on screen, not what was requested:
        // the resolved tier can be lower than k0/K and the codec can differ from
        // b0. PlaybackVideoState is the record Y writes after each response; it
        // may be null before the first source, in which case only position, speed
        // and play intent are captured and the normal ladder chooses the track.
        PlaybackVideoState.State video = controller.playbackVideo.current();
        int kind = controller.playbackType == 1 || videoModel.getEpid() != 0 || videoModel.getSid() != 0
                ? PlaybackReloadSnapshot.KIND_PGC
                : PlaybackReloadSnapshot.KIND_UGC;
        // DURL playback is a concatenated multi-window list, so the position alone
        // is not enough: keep the playing window too. DASH has one item (index 0).
        int windowIndex = player.getCurrentMediaItemIndex();
        long positionMs = Math.max(0L, player.getContentPosition());
        // The window/offset pair is only valid for the layout that is playing. A
        // reload may re-split the same title (durl 60s+10s -> one DASH window), so
        // also record where that window starts in the whole title. It is computed
        // from the timeline that is actually installed, never from the answer that
        // is about to arrive.
        long absolutePositionMs = PlaybackReloadPolicy.absolutePosition(
                effectiveWindowDurations(player.getCurrentTimeline()), windowIndex, positionMs);
        PlaybackReloadSnapshot snapshot = new PlaybackReloadSnapshot(kind,
                videoModel.getAid(), videoModel.getCid(), videoModel.getEpid(), videoModel.getSid(),
                windowIndex, positionMs, absolutePositionMs,
                video != null ? video.quality() : null,
                video != null ? video.codec() : null,
                controller.selectedAudioQuality,
                player.getPlaybackParameters().speed,
                player.getPlayWhenReady(),
                video != null && video.dash());
        if (autoRecovery && !hasMatchingInstalledVodSource()) {
            return false;
        }
        PlaybackReloadSession session = controller.reloadSlot.begin(snapshot);
        if (session == null) {
            return false;
        }
        this.activeReloadSourceGeneration = this.installedSourceGeneration;
        this.reloadCapturedAtEnded = !autoRecovery
                && player.getPlaybackState() == androidx.media3.common.Player.STATE_ENDED;
        if (!autoRecovery) {
            cancelPendingErrorRecovery();
            this.autoReloadPending = false;
            this.seamlessDecoderRebuildPending = false;
            if (this.playerView != null) {
                this.playerView.setSeamlessRebuildActive(false);
            }
            this.stallWatchdog.onManualReloadStarted();
            this.decoderHealthWatchdog.onManualReloadStarted(android.os.SystemClock.elapsedRealtime());
            this.vodErrorRecovery.onManualReloadStarted();
            // A manual reload invalidates any in-flight route-recovery observation.
            resetVodRouteTracking();
        }
        markPlaybackReload(false);
        controller.reloadCurrent(session);
        return true;
    }

    private void applyReloadedPlayback(PlaybackReloadSnapshot snapshot, long[] installedDurationsMs,
            boolean skipSeek, boolean autoRecovery, boolean livePlayWhenReadyBeforeSwap) {
        ExoPlayer player = this.player;
        if (player == null) {
            return;
        }
        if (!skipSeek) {
            PlaybackReloadPolicy.Position target = PlaybackReloadPolicy.position(
                    snapshot.absolutePositionMs(), installedDurationsMs);
            if (target != null) {
                player.seekTo(target.window(), target.positionMs());
            } else {
                // The captured timeline did not reveal where the playing window starts.
                // Keep the raw window/offset, clamped to the items actually installed.
                int window = Math.min(PlaybackReloadPolicy.resumeWindow(snapshot),
                        Math.max(0, player.getMediaItemCount() - 1));
                player.seekTo(window, PlaybackReloadPolicy.resumePosition(snapshot));
            }
        }
        float pitch = player.getPlaybackParameters().pitch;
        player.setPlaybackParameters(new PlaybackParameters(
                PlaybackReloadPolicy.speed(snapshot), pitch));
        boolean shouldPlay = autoRecovery
                ? (!this.sleepPaused && livePlayWhenReadyBeforeSwap)
                : PlaybackReloadPolicy.playWhenReady(snapshot);
        if (shouldPlay) {
            player.play();
        } else {
            player.setPlayWhenReady(false);
        }
    }

    /**
     * Durations (ms) of every window in {@code timeline}, in order.
     *
     * <p>{@code ExoPlayer} returns {@code C.TIME_UNSET} for a window it has not
     * resolved. It is converted to {@link PlaybackReloadPolicy#UNKNOWN_DURATION}
     * so the position mapper does not treat it as a real (negative) duration.
     */
    private static long[] windowDurations(Timeline timeline) {
        if (timeline == null || timeline.isEmpty()) {
            return new long[0];
        }
        long[] durations = new long[timeline.getWindowCount()];
        Timeline.Window window = new Timeline.Window();
        for (int i = 0; i < durations.length; i++) {
            long duration = timeline.getWindow(i, window).getDurationMs();
            durations[i] = duration > 0L ? duration : PlaybackReloadPolicy.UNKNOWN_DURATION;
        }
        return durations;
    }

    /**
     * The window layout the source just installed has, for position mapping.
     *
     * <p>The durl branch clips every segment with a positive declared length, so
     * positive lengths are the new window durations and missing/non-positive lengths
     * remain {@link PlaybackReloadPolicy#UNKNOWN_DURATION}. A DASH source is one
     * window whose duration may still be unresolved right after {@code prepare}; the
     * mapper keeps the whole-title offset in that window instead of folding it back
     * into a segment.
     */
    private static long[] installedLayout(DashPlaybackFlow.Source source, List<?> segments) {
        if (source == DashPlaybackFlow.Source.SEGMENTS && segments != null) {
            long[] durations = new long[segments.size()];
            for (int i = 0; i < durations.length; i++) {
                Object item = segments.get(i);
                long length = item instanceof VideoSegmentModel
                        ? ((VideoSegmentModel) item).getLength()
                        : 0L;
                durations[i] = length > 0L ? length : PlaybackReloadPolicy.UNKNOWN_DURATION;
            }
            return durations;
        }
        return new long[] {PlaybackReloadPolicy.UNKNOWN_DURATION};
    }

    private com.xx.blbl.playback.media3.PlaybackTraceListener traceListener;
    private final com.xx.blbl.player.PlayerAudioController audioController =
            new com.xx.blbl.player.PlayerAudioController();
    private final com.xx.blbl.playback.StallWatchdog stallWatchdog =
            new com.xx.blbl.playback.StallWatchdog();
    private final com.xx.blbl.playback.DecoderHealthWatchdog decoderHealthWatchdog =
            new com.xx.blbl.playback.DecoderHealthWatchdog();
    private final com.xx.blbl.playback.VodErrorRecoveryPolicy vodErrorRecovery =
            new com.xx.blbl.playback.VodErrorRecoveryPolicy();
    private java.util.List<String> currentVideoCandidates = java.util.Collections.emptyList();
    private java.util.List<String> currentAudioCandidates = java.util.Collections.emptyList();
    private int currentMirrorOffset = 0;
    private boolean currentSourceHasAudioTrack = false;
    private boolean autoReloadPending = false;
    private boolean seamlessDecoderRebuildPending = false;
    private boolean errorRecoveryReloadPending = false;
    private boolean autoReloadUserSeeked = false;
    private String pendingRecoveryErrorMessage = null;
    private int pendingRecoverySourceGen = -1;
    private long pendingRecoveryAid = -1L;
    private long pendingRecoveryCid = -1L;
    private long pendingRecoveryEpid = -1L;
    private Runnable pendingErrorRecoveryTask = null;
    private Runnable deferredResumeRecoveryTask = null;
    private int vodRecoveryGeneration = 0;
    private int installedSourceGeneration = 0;
    private int activeReloadSourceGeneration = -1;
    private long installedSourceAid = -1L;
    private long installedSourceCid = -1L;
    private long installedSourceEpid = -1L;
    private long[] installedWindowDurationsMs = new long[0];
    private int liveBehindWindowRecoveries = 0;

    /**
     * Merges ExoPlayer's live timeline window durations with the declared segment durations
     * captured when the current source was installed, so unresolved preceding DURL windows
     * still map onto exact whole-title positions during DURL -&gt; DASH reloads.
     */
    private long[] effectiveWindowDurations(Timeline timeline) {
        long[] live = windowDurations(timeline);
        long[] fallback = this.installedWindowDurationsMs;
        if (live.length == 0) {
            return fallback;
        }
        if (fallback == null || fallback.length == 0) {
            return live;
        }
        for (int i = 0; i < live.length && i < fallback.length; i++) {
            if (live[i] < 0L && fallback[i] > 0L) {
                live[i] = fallback[i];
            }
        }
        return live;
    }

    private float effectiveBasePlaySpeed(ExoPlayer p, float fallback) {
        MyPlayerView view = this.playerView;
        if (view != null && view.isTempSpeedActive()) {
            float baseSpeed = view.getTempSpeedBaseSpeed();
            if (!Float.isNaN(baseSpeed) && !Float.isInfinite(baseSpeed) && baseSpeed > 0.0f) {
                return baseSpeed;
            }
        }
        if (p != null) {
            float speed = p.getPlaybackParameters().speed;
            if (!Float.isNaN(speed) && !Float.isInfinite(speed) && speed > 0.0f) {
                return speed;
            }
        }
        return fallback;
    }

    /**
     * Guards against a reload (automatic or manual) jumping to the wrong whole-title
     * position or clamping to the end of a truncated/shorter playlist, and caches the
     * exact validated target snapshot so {@link #applyPlayInfo} installs the same
     * position/speed that passed validation without a second racy read. Checked before
     * {@code PlaybackController.applyReload} mutates controller track lists or stops playback.
     */
    public final boolean canSafelyInstallReload(PlaybackReloadSession session, PlayInfoModel playInfoModel) {
        this.validatedReloadSession = null;
        this.validatedReloadSnapshot = null;
        if (session == null || playInfoModel == null) {
            return true;
        }
        PlaybackReloadSnapshot base = session.snapshot();
        ExoPlayer p = this.player;
        int targetWindow;
        long targetPos;
        long targetAbs;
        float targetSpeed = base.speed();
        if (this.autoReloadPending) {
            boolean useLivePlayer = p != null
                    && ((!this.errorRecoveryReloadPending
                            && p.getPlaybackState() != androidx.media3.common.Player.STATE_IDLE)
                        || this.autoReloadUserSeeked);
            if (useLivePlayer) {
                targetWindow = p.getCurrentMediaItemIndex();
                targetPos = Math.max(0L, p.getContentPosition());
                targetAbs = PlaybackReloadPolicy.absolutePosition(
                        effectiveWindowDurations(p.getCurrentTimeline()), targetWindow, targetPos);
            } else {
                targetWindow = PlaybackReloadPolicy.resumeWindow(base);
                targetPos = PlaybackReloadPolicy.resumePosition(base);
                targetAbs = base.absolutePositionMs();
            }
            if (p != null) {
                targetSpeed = effectiveBasePlaySpeed(p, base.speed());
            }
        } else {
            targetWindow = PlaybackReloadPolicy.resumeWindow(base);
            targetPos = PlaybackReloadPolicy.resumePosition(base);
            targetAbs = base.absolutePositionMs();
        }
        if (targetAbs < 0L && targetWindow == 0) {
            targetAbs = targetPos;
        }
        // Reject when the current offset is on a later window whose preceding duration is unknown:
        // without a known preceding boundary duration, neither DASH nor a refreshed DURL (even
        // with the same window count, e.g. 60+60s reloaded as 20+100s) can prove the boundary at
        // targetWindow stayed unchanged, so reusing raw (window, offset) risks silently rewinding
        // across segments.
        if (targetWindow > 0 && targetAbs < 0L) {
            return false;
        }
        // Reject when the replacement's known total duration ends before the resume point
        // (e.g., a truncated/preview DURL or DASH answer that would clamp playback straight to EOF).
        long destKnownTotalMs = com.xx.blbl.playback.reload.PlaybackReloadSources.knownTotalDurationMs(playInfoModel);
        if (destKnownTotalMs > 0L && targetAbs >= destKnownTotalMs) {
            boolean manualEndedAtEof = !this.autoReloadPending
                    && this.reloadCapturedAtEnded
                    && targetAbs <= destKnownTotalMs + 1_000L;
            if (!manualEndedAtEof) {
                return false;
            }
        }
        this.validatedReloadSession = session;
        this.validatedReloadSnapshot = this.autoReloadPending
                ? new PlaybackReloadSnapshot(
                        base.kind(), base.aid(), base.cid(), base.epid(), base.sid(),
                        targetWindow, targetPos, targetAbs,
                        base.quality(), base.codec(), base.audio(),
                        targetSpeed, base.playWhenReady(), base.dash())
                : base;
        return true;
    }

    private void recordInstalledVodSource(VideoModel videoModel) {
        this.installedSourceGeneration++;
        if (videoModel != null && videoModel.getCid() > 0L) {
            this.installedSourceAid = videoModel.getAid();
            this.installedSourceCid = videoModel.getCid();
            this.installedSourceEpid = videoModel.getEpid();
            this.installedHeartbeatVideo = copyHeartbeatVideoIdentity(videoModel);
            this.installedHeartbeatSeasonType = this.controller.seasonType;
            this.heartbeatPolicy.onVisitStarted(
                    heartbeatVisitKey(this.installedHeartbeatVideo),
                    System.currentTimeMillis() / 1000L);
        } else {
            this.installedSourceAid = -1L;
            this.installedSourceCid = -1L;
            this.installedSourceEpid = -1L;
            this.installedHeartbeatVideo = null;
            this.installedHeartbeatSeasonType = 0;
            this.heartbeatPolicy.clear();
        }
    }

    private void clearInstalledVodSource() {
        flushPlayHeartbeatBeforeExitOrSwitch();
        this.installedSourceGeneration++;
        this.installedSourceAid = -1L;
        this.installedSourceCid = -1L;
        this.installedSourceEpid = -1L;
        this.installedWindowDurationsMs = new long[0];
        this.installedHeartbeatVideo = null;
        this.installedHeartbeatSeasonType = 0;
        this.heartbeatPolicy.clear();
    }

    private boolean matchesInstalledVodSource(int expectedSourceGen, long expectedAid,
            long expectedCid, long expectedEpid) {
        VideoModel current = this.controller.currentVideo;
        return !this.controller.hasPendingNormalSelection()
                && this.installedSourceGeneration == expectedSourceGen
                && this.installedSourceCid > 0L
                && this.installedSourceAid == expectedAid
                && this.installedSourceCid == expectedCid
                && this.installedSourceEpid == expectedEpid
                && current != null
                && current.getAid() == expectedAid
                && current.getCid() == expectedCid
                && current.getEpid() == expectedEpid;
    }

    private boolean hasMatchingInstalledVodSource() {
        VideoModel current = this.controller.currentVideo;
        return current != null
                && matchesInstalledVodSource(this.installedSourceGeneration,
                        current.getAid(), current.getCid(), current.getEpid());
    }

    public final boolean matchesActiveReloadSourceGeneration() {
        return this.activeReloadSourceGeneration == -1
                || this.activeReloadSourceGeneration == this.installedSourceGeneration;
    }

    /**
     * Called at every normal playback selection boundary (part, episode, quality,
     * uploader video, interactive branch) so any queued, deferred or in-flight
     * recovery belonging to the prior selection is invalidated immediately.
     */
    public final void onNewPlaybackSelectionRequested() {
        this.installedSourceGeneration++;
        onManualReloadSettled();
    }

    private void cancelPendingErrorRecovery() {
        this.vodRecoveryGeneration++;
        if (this.pendingErrorRecoveryTask != null) {
            this.mainHandler.removeCallbacks(this.pendingErrorRecoveryTask);
            this.pendingErrorRecoveryTask = null;
        }
        this.deferredResumeRecoveryTask = null;
        this.errorRecoveryReloadPending = false;
        this.autoReloadUserSeeked = false;
        this.pendingRecoveryErrorMessage = null;
        this.pendingRecoverySourceGen = -1;
        this.pendingRecoveryAid = -1L;
        this.pendingRecoveryCid = -1L;
        this.pendingRecoveryEpid = -1L;
    }

    private void detachPlaybackDiagnostics(ExoPlayer player) {
        clearInstalledVodSource();
        cancelPendingErrorRecovery();
        this.vodErrorRecovery.onRecoveryFailed();
        this.seamlessDecoderRebuildPending = false;
        if (this.playerView != null) {
            this.playerView.setSeamlessRebuildActive(false);
        }
        this.audioController.release();
        if (debugTextHelper != null) {
            debugTextHelper.stop();
            debugTextHelper = null;
        }
        if (traceListener != null) {
            traceListener.detach();
            traceListener = null;
        }
        DiagnosticsSession.detach(player);
    }

    private void attachAudioControllerToPlayer(ExoPlayer exo) {
        Context ctx = getContext();
        if (ctx != null) {
            this.audioController.setUserVolumePercent(com.xx.blbl.player.AudioControlPreferences.getVolumePercent(ctx));
            this.audioController.setNormalizeEnabled(com.xx.blbl.player.AudioControlPreferences.isLoudnessNormalizationEnabled(ctx));
        }
        this.audioController.attach(exo);
        refreshAudioSummaryOnMenu();
    }

    public final void onPlayerAudioSessionIdChanged(int audioSessionId) {
        this.audioController.onAudioSessionIdChanged(audioSessionId);
    }

    public final boolean isLiveViewActive() {
        return this.liveViewActive && isAdded() && getView() != null && this.playerView != null;
    }

    public final void onManualReloadSettled() {
        long nowMs = android.os.SystemClock.elapsedRealtime();
        boolean wasSeamless = this.seamlessDecoderRebuildPending;
        cancelPendingErrorRecovery();
        this.validatedReloadSession = null;
        this.validatedReloadSnapshot = null;
        this.reloadCapturedAtEnded = false;
        this.activeReloadSourceGeneration = -1;
        this.autoReloadPending = false;
        this.seamlessDecoderRebuildPending = false;
        if (this.playerView != null) {
            this.playerView.setSeamlessRebuildActive(false);
        }
        this.stallWatchdog.onManualReloadFinished(nowMs);
        this.decoderHealthWatchdog.onManualReloadFinished(nowMs);
        this.vodErrorRecovery.onManualReloadFinished();
        this.vodErrorRecovery.onRecoveryFailed();
        if (wasSeamless) {
            this.decoderHealthWatchdog.onRebuildAborted(nowMs);
        }
    }

    /**
     * Called when an active {@link PlaybackReloadSession} fails (network error,
     * non-zero API code, or non-installable play info). Clears all pending
     * auto-recovery flags; if the reload was for VOD error recovery, retries
     * against the same bounded policy budget and surfaces the original error
     * toast only once the budget is exhausted.
     */
    public final void onReloadSessionFailed() {
        onReloadSessionFailed(false);
    }

    public final void onReloadSessionFailed(boolean retryable) {
        boolean wasErrorRecovery = this.errorRecoveryReloadPending;
        String errMsg = this.pendingRecoveryErrorMessage;
        int expectedSourceGen = this.pendingRecoverySourceGen;
        long expectedAid = this.pendingRecoveryAid;
        long expectedCid = this.pendingRecoveryCid;
        long expectedEpid = this.pendingRecoveryEpid;
        onManualReloadSettled();
        if (!wasErrorRecovery) {
            return;
        }
        if (retryable
                && isAdded()
                && !this.sleepPaused
                && this.player != null
                && this.controller.playbackType != 2
                && matchesInstalledVodSource(expectedSourceGen, expectedAid, expectedCid, expectedEpid)) {
            long nowMs = android.os.SystemClock.elapsedRealtime();
            com.xx.blbl.playback.VodErrorRecoveryPolicy.Decision retry =
                    this.vodErrorRecovery.onError(nowMs,
                            com.xx.blbl.playback.VodErrorRecoveryPolicy.ErrorKind.HTTP_EXPIRED);
            if (retry.isActionable()) {
                com.xx.blbl.playback.diagnostics.AppFileLog.warn("PLAY",
                        "VOD_ERR_RELOAD_RETRY delayMs=" + retry.delayMs
                                + " attempt=" + retry.attemptInWindow);
                scheduleVodErrorRecovery(expectedSourceGen, expectedAid, expectedCid, expectedEpid,
                        retry.action, retry.delayMs, errMsg);
                return;
            }
        }
        Context ctx = getContext();
        if (ctx != null && isAdded()) {
            com.xx.blbl.ui.view.InAppToast.show(ctx,
                    errMsg != null ? errMsg : "Source error", 1);
        }
    }

    public final void onPlayerSeekDiscontinuity() {
        long nowMs = android.os.SystemClock.elapsedRealtime();
        this.stallWatchdog.onSeek(nowMs);
        this.decoderHealthWatchdog.onDiscontinuity(nowMs);
        this.vodErrorRecovery.onSeek();
        if (this.autoReloadPending || this.errorRecoveryReloadPending || this.pendingErrorRecoveryTask != null) {
            this.autoReloadUserSeeked = true;
        }
        if (!this.performingSeamlessAutoSkip) {
            cancelArmedSkipMessage();
            cancelSkipAudioFade();
            if (this.playerView != null) {
                this.playerView.setSeamlessSkipActive(false);
            }
            syncAutoSkipSchedulingForCurrentPlayer();
        }
        if (this.player != null
                && this.controller.playbackType != 2
                && !this.autoReloadPending
                && !this.seamlessDecoderRebuildPending
                && this.installedHeartbeatVideo != null
                && hasMatchingInstalledVodSource()) {
            ExoPlayer p = this.player;
            dispatchPlayHeartbeat(
                    this.installedHeartbeatVideo,
                    this.installedHeartbeatSeasonType,
                    this.heartbeatPolicy.onUserSeek(
                            currentHeartbeatPositionMs(p),
                            currentTitleDurationMs(this.controller.installedPlayInfo),
                            nowMs));
        }
        syncDanmakuMaskLoop();
    }

    public final void onPlayerIsPlayingChanged(boolean playing) {
        ExoPlayer p = this.player;
        if (playing) {
            syncDanmakuMaskLoop();
            if (p != null) {
                maybeReportPeriodicPlayHeartbeat(p);
            }
        } else {
            long nowMs = android.os.SystemClock.elapsedRealtime();
            this.decoderHealthWatchdog.onDiscontinuity(nowMs);
            this.mainHandler.removeCallbacks(this.dmMaskUpdateTask);
            if (p != null
                    && this.controller.playbackType != 2
                    && !p.getPlayWhenReady()
                    && p.getPlaybackState() != androidx.media3.common.Player.STATE_ENDED
                    && p.getPlaybackState() != androidx.media3.common.Player.STATE_IDLE
                    && !this.seamlessDecoderRebuildPending
                    && !this.autoReloadPending
                    && this.installedHeartbeatVideo != null) {
                dispatchPlayHeartbeat(
                        this.installedHeartbeatVideo,
                        this.installedHeartbeatSeasonType,
                        this.heartbeatPolicy.onGenuinePause(
                                currentHeartbeatPositionMs(p),
                                currentTitleDurationMs(this.controller.installedPlayInfo),
                                nowMs));
            }
        }
    }

    public final void onPlayerPlaybackStateChanged(int playbackState) {
        ExoPlayer p = this.player;
        if (p == null) {
            return;
        }
        if (playbackState == androidx.media3.common.Player.STATE_READY) {
            this.liveBehindWindowRecoveries = 0;
            if (this.audioController.isAudioOnly() && this.playerView != null) {
                this.playerView.setSeamlessRebuildActive(false);
            }
            if (this.seamlessSkipPending) {
                finishSeamlessSkipTransition();
            }
        } else {
            long nowMs = android.os.SystemClock.elapsedRealtime();
            this.decoderHealthWatchdog.onDiscontinuity(nowMs);
            if (playbackState == androidx.media3.common.Player.STATE_BUFFERING && this.seamlessSkipPending) {
                this.seamlessSkipSawBuffering = true;
                this.mainHandler.removeCallbacks(this.skipAudioFadeSettleTask);
            } else if (playbackState == androidx.media3.common.Player.STATE_IDLE
                    || playbackState == androidx.media3.common.Player.STATE_ENDED) {
                cancelSkipAudioFade();
                if (this.playerView != null) {
                    this.playerView.setSeamlessSkipActive(false);
                }
                if (playbackState == androidx.media3.common.Player.STATE_ENDED
                        && this.controller.playbackType != 2
                        && this.installedHeartbeatVideo != null) {
                    dispatchPlayHeartbeat(
                            this.installedHeartbeatVideo,
                            this.installedHeartbeatSeasonType,
                            this.heartbeatPolicy.onCompleted(nowMs));
                }
            }
        }
        if (this.controller.playbackType == 2) {
            return;
        }
        this.stallWatchdog.onPlaybackState(
                playbackState == androidx.media3.common.Player.STATE_BUFFERING,
                p.getPlayWhenReady(),
                this.sleepPaused || !isResumed(),
                Math.max(0L, p.getContentPosition()),
                Math.max(0L, p.getBufferedPosition()),
                android.os.SystemClock.elapsedRealtime());
    }

    private void refreshAudioSummaryOnMenu() {
        Context ctx = getContext();
        MyPlayerView pv = this.playerView;
        if (ctx == null || pv == null) {
            return;
        }
        int pct = com.xx.blbl.player.AudioControlPreferences.getVolumePercent(ctx);
        boolean norm = com.xx.blbl.player.AudioControlPreferences.isLoudnessNormalizationEnabled(ctx);
        StringBuilder sb = new StringBuilder();
        sb.append(pct).append('%');
        if (norm) {
            sb.append(" · ").append(ctx.getString(com.xx.blbl.R.string.audio_control_loudness_short));
        }
        if (this.audioController.isAudioOnly()) {
            sb.append(" · ").append(ctx.getString(com.xx.blbl.R.string.audio_control_only_short));
        }
        pv.setAudioControlSummary(sb.toString());
    }

    private void syncAudioOnlyOverlay() {
        MyPlayerView pv = this.playerView;
        if (pv == null) {
            return;
        }
        boolean active = this.controller.playbackType != 2 && this.audioController.isAudioOnly();
        VideoModel vm = this.controller.currentVideo;
        pv.setAudioOnlyOverlay(active,
                vm != null ? vm.getTitle() : "",
                vm != null ? vm.getPic() : null);
    }

    public final void openAudioControlDialog() {
        Context ctx = getContext();
        if (ctx == null) {
            return;
        }
        int pct = com.xx.blbl.player.AudioControlPreferences.getVolumePercent(ctx);
        boolean norm = com.xx.blbl.player.AudioControlPreferences.isLoudnessNormalizationEnabled(ctx);
        boolean allowAudioOnly = this.controller.playbackType != 2 && this.currentSourceHasAudioTrack;
        com.xx.blbl.ui.dialog.AudioControlDialog.show(ctx, pct, norm,
                this.audioController.isAudioOnly(), allowAudioOnly,
                new com.xx.blbl.ui.dialog.AudioControlDialog.Listener() {
                    @Override
                    public void onVolumeChanged(int percent) {
                        com.xx.blbl.player.AudioControlPreferences.setVolumePercent(ctx, percent);
                        audioController.setUserVolumePercent(percent);
                        refreshAudioSummaryOnMenu();
                    }

                    @Override
                    public void onLoudnessChanged(boolean enabled) {
                        com.xx.blbl.player.AudioControlPreferences.setLoudnessNormalizationEnabled(ctx, enabled);
                        audioController.setNormalizeEnabled(enabled);
                        refreshAudioSummaryOnMenu();
                    }

                    @Override
                    public void onAudioOnlyChanged(boolean enabled) {
                        if (enabled && (!allowAudioOnly || !audioController.setAudioOnly(true))) {
                            com.xx.blbl.ui.view.InAppToast.show(ctx,
                                    ctx.getString(com.xx.blbl.R.string.audio_only_no_audio_track), 0);
                            return;
                        }
                        if (!enabled) {
                            audioController.setAudioOnly(false);
                        }
                        syncAudioOnlyOverlay();
                        refreshAudioSummaryOnMenu();
                    }
                });
    }

    public final void openLiveStreamOptions() {
        Context ctx = getContext();
        if (ctx == null) {
            return;
        }
        com.xx.blbl.playback.live.LiveStreamPlan plan = this.controller.liveStreamPlan;
        com.xx.blbl.ui.dialog.LiveStreamOptionsDialog.show(ctx, plan,
                new com.xx.blbl.ui.dialog.LiveStreamOptionsDialog.Listener() {
                    @Override
                    public void onSelectQuality(int qn) {
                        controller.switchLiveQuality(qn);
                    }

                    @Override
                    public void onSelectLine(int lineIndex) {
                        controller.switchLiveLine(lineIndex);
                    }

                    @Override
                    public void onOpenAudioControl() {
                        openAudioControlDialog();
                    }

                    @Override
                    public void onOpenSleepTimer() {
                        openSleepTimerDialog();
                    }
                });
    }

    public final void openCommentsSidebar() {
        Context ctx = getContext();
        if (ctx == null || this.controller.playbackType == 2) {
            return;
        }
        if (this.playerView != null) {
            this.playerView.showHideSettingView(false);
        }
        VideoModel vm = this.controller.currentVideo;
        if (vm == null || vm.getAid() <= 0L) {
            return;
        }
        final long aid = vm.getAid();
        final String boundKey = currentSourceIdentityKey();
        long durMs = currentTitleDurationMs(this.controller.installedPlayInfo);
        com.xx.blbl.ui.dialog.CommentsSidebarDialog.CommentSource source = new com.xx.blbl.ui.dialog.CommentsSidebarDialog.CommentSource() {
            @Override
            public void load(com.xx.blbl.ui.dialog.CommentsSidebarDialog.Sort sort, String cursor,
                    final com.xx.blbl.ui.dialog.CommentsSidebarDialog.PageCallback callback) {
                int mode = sort == com.xx.blbl.ui.dialog.CommentsSidebarDialog.Sort.LATEST ? 2 : 3;
                controller.network().getVideoCommentsWbi(aid, mode, cursor,
                        new com.xx.blbl.network.NetResultCallback<com.xx.blbl.network.response.VideoCommentsResponse>() {
                            @Override
                            public void onResponse(com.xx.blbl.network.response.VideoCommentsResponse resp) {
                                if (resp != null && resp.getCode() == 0) {
                                    callback.onPage(resp);
                                } else {
                                    callback.onError();
                                }
                            }

                            @Override
                            public void onFailure(Throwable th) {
                                callback.onError();
                            }
                        });
            }

            @Override
            public void loadReplies(String rootRpid, int page,
                    final com.xx.blbl.ui.dialog.CommentsSidebarDialog.ReplyCallback callback) {
                controller.network().getVideoCommentReplies(aid, rootRpid, page,
                        new com.xx.blbl.network.NetResultCallback<com.xx.blbl.network.response.VideoCommentsResponse>() {
                            @Override
                            public void onResponse(com.xx.blbl.network.response.VideoCommentsResponse resp) {
                                if (resp != null && resp.getCode() == 0) {
                                    callback.onReplies(resp);
                                } else {
                                    callback.onError();
                                }
                            }

                            @Override
                            public void onFailure(Throwable th) {
                                callback.onError();
                            }
                        });
            }
        };
        dismissAuxDialogs();
        this.activeCommentsDialog = com.xx.blbl.ui.dialog.CommentsSidebarDialog.show(ctx,
                com.xx.blbl.ui.dialog.CommentsSidebarDialog.Sort.HOT,
                durMs,
                source,
                targetMs -> {
                    if (!boundKey.equals(currentSourceIdentityKey())) {
                        return;
                    }
                    jumpToAbsolutePositionMs(targetMs);
                });
    }

    public final void openChaptersAndAiSummary() {
        Context ctx = getContext();
        if (ctx == null || this.controller.playbackType == 2) {
            return;
        }
        if (this.playerView != null) {
            this.playerView.showHideSettingView(false);
        }
        VideoModel vm = this.controller.currentVideo;
        String title = vm != null && vm.getTitle() != null ? vm.getTitle() : "";
        final String bvid = vm != null ? vm.getBvid() : "";
        final long cid = vm != null ? vm.getCid() : 0L;
        final String boundKey = currentSourceIdentityKey();
        final long upMid = parseLongSafe(vm != null && vm.getOwner() != null ? vm.getOwner().getMid() : null);
        com.xx.blbl.ui.dialog.ChaptersAndAiSummaryDialog.AiSummarySource aiSource = callback -> {
            if (boundKey.equals(this.cachedAiSourceKey) && this.aiConclusionFetched) {
                if (this.aiConclusionNotLoggedIn) {
                    callback.onNotLoggedIn();
                } else if (this.cachedAiConclusion != null) {
                    callback.onConclusion(this.cachedAiConclusion);
                } else {
                    callback.onUnavailable();
                }
                return;
            }
            if (!appSession.isSignedIn) {
                callback.onNotLoggedIn();
                return;
            }
            if (TextUtils.isEmpty(bvid) || cid <= 0L) {
                callback.onUnavailable();
                return;
            }
            controller.network().getAiConclusionWbi(bvid, cid, upMid,
                    new com.xx.blbl.network.NetResultCallback<com.xx.blbl.network.response.BaseResponse<com.xx.blbl.network.response.AiConclusionResponse>>() {
                        @Override
                        public void onResponse(com.xx.blbl.network.response.BaseResponse<com.xx.blbl.network.response.AiConclusionResponse> resp) {
                            if (resp != null && resp.getCode() == -101) {
                                recordAiConclusionResult(boundKey, null, true);
                                callback.onNotLoggedIn();
                            } else if (resp != null && resp.getCode() == 0 && resp.getData() != null) {
                                recordAiConclusionResult(boundKey, resp.getData(), false);
                                callback.onConclusion(resp.getData());
                            } else {
                                recordAiConclusionResult(boundKey, null, false);
                                callback.onUnavailable();
                            }
                        }

                        @Override
                        public void onFailure(Throwable th) {
                            callback.onUnavailable();
                        }
                    });
        };
        dismissAuxDialogs();
        this.activeChaptersDialog = com.xx.blbl.ui.dialog.ChaptersAndAiSummaryDialog.show(
                ctx, title, this.currentChapters,
                targetMs -> {
                    if (!boundKey.equals(currentSourceIdentityKey())) {
                        return;
                    }
                    jumpToAbsolutePositionMs(targetMs);
                }, aiSource);
    }

    private static long parseLongSafe(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return 0L;
        }
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException ignored) {
            return 0L;
        }
    }

    private String currentSourceIdentityKey() {
        if (this.pbpSourceKey != null && !this.pbpSourceKey.isEmpty()) {
            return this.pbpSourceKey;
        }
        VideoModel vm = this.controller.currentVideo;
        if (vm == null) {
            return "";
        }
        return vm.getAid() + ":" + vm.getCid() + ":" + (vm.getBvid() == null ? "" : vm.getBvid());
    }

    private void dismissAuxDialogs() {
        android.app.Dialog c = this.activeCommentsDialog;
        this.activeCommentsDialog = null;
        if (c != null && c.isShowing()) {
            try { c.dismiss(); } catch (Exception ignored) {}
        }
        android.app.Dialog ch = this.activeChaptersDialog;
        this.activeChaptersDialog = null;
        if (ch != null && ch.isShowing()) {
            try { ch.dismiss(); } catch (Exception ignored) {}
        }
    }

    private long currentTitleDurationMs(PlayInfoModel info) {
        ArrayList segments = this.controller.durlSegments;
        if (segments != null && !segments.isEmpty() && (info == null || info.getDash() == null)) {
            long total = 0L;
            for (Object item : segments) {
                if (item instanceof VideoSegmentModel) {
                    long len = ((VideoSegmentModel) item).getLength();
                    if (len > 0L) {
                        total += len;
                    }
                }
            }
            if (total > 0L) {
                return total;
            }
        }
        ExoPlayer p = this.player;
        if (p != null) {
            long[] durs = windowDurations(p.getCurrentTimeline());
            if (durs.length > 1) {
                long sum = 0L;
                for (long d : durs) {
                    if (d > 0L) {
                        sum += d;
                    }
                }
                if (sum > 0L) {
                    return sum;
                }
            }
            if (p.getDuration() > 0L) {
                return p.getDuration();
            }
        }
        if (info != null && info.getDash() != null && info.getDash().getDuration() > 0L) {
            return info.getDash().getDuration() * 1000L;
        }
        return 0L;
    }

    private long currentTitlePositionMs() {
        ExoPlayer p = this.player;
        if (p == null) {
            return 0L;
        }
        long posMs = Math.max(0L, p.getContentPosition());
        long[] durs = windowDurations(p.getCurrentTimeline());
        if (durs.length <= 1) {
            return posMs;
        }
        return PlaybackReloadPolicy.absolutePosition(durs, p.getCurrentMediaItemIndex(), posMs);
    }

    private void jumpToAbsolutePositionMs(long targetMs) {
        ExoPlayer p = this.player;
        if (p == null) {
            return;
        }
        seekToTitlePosition(p, windowDurations(p.getCurrentTimeline()), targetMs);
    }

    public final void onPlayerExtraMetadataLoaded(
            java.util.List<com.xx.blbl.network.response.ViewPointModel> viewPoints,
            com.xx.blbl.network.response.DmMaskInfoModel maskInfo) {
        if (!isAdded() || getView() == null || this.playerView == null || this.controller.playbackType == 2) {
            return;
        }
        long durMs = currentTitleDurationMs(this.controller.installedPlayInfo);
        java.util.List<com.xx.blbl.playback.pbp.PbpCurve.Chapter> chapters =
                com.xx.blbl.ui.dialog.ChaptersAndAiSummaryDialog.toChapters(viewPoints, durMs);
        this.currentChapters = chapters;
        publishMergedTimelineNodes(durMs);
        refreshDanmakuMaskState(maskInfo);
    }

    private void publishMergedTimelineNodes(long durMs) {
        if (!isAdded() || this.playerView == null || this.controller.playbackType == 2) {
            return;
        }
        long effectiveDurMs = durMs > 0L ? durMs : currentTitleDurationMs(this.controller.installedPlayInfo);
        java.util.List<com.xx.blbl.playback.pbp.TimelineNode> merged =
                com.xx.blbl.playback.pbp.TimelineNode.merge(
                        this.currentChapters, this.currentAiNodes, effectiveDurMs);
        this.playerView.setTimelineNodes(merged, effectiveDurMs);
        int displayCount = !this.currentChapters.isEmpty() ? this.currentChapters.size() : merged.size();
        String summary = displayCount == 0
                ? getString(com.xx.blbl.R.string.chapters_ai_menu_summary_default)
                : getString(com.xx.blbl.R.string.chapters_ai_menu_summary_count, displayCount);
        this.playerView.setChaptersSummary(summary);
    }

    private void recordAiConclusionResult(String sourceKey,
            com.xx.blbl.network.response.AiConclusionResponse conclusion,
            boolean notLoggedIn) {
        if (sourceKey == null || !sourceKey.equals(currentSourceIdentityKey())) {
            return;
        }
        this.cachedAiSourceKey = sourceKey;
        this.cachedAiConclusion = conclusion;
        this.aiConclusionFetched = true;
        this.aiConclusionNotLoggedIn = notLoggedIn;
        this.currentAiNodes = com.xx.blbl.player.pbp.TimelineNodeMapper.fromAiConclusion(conclusion);
        publishMergedTimelineNodes(currentTitleDurationMs(this.controller.installedPlayInfo));
    }

    private void clearAiConclusionCache() {
        this.currentAiNodes = java.util.Collections.emptyList();
        this.cachedAiConclusion = null;
        this.cachedAiSourceKey = null;
        this.aiConclusionFetched = false;
        this.aiConclusionNotLoggedIn = false;
    }

    private void cancelDanmakuPbpFallback() {
        com.xx.blbl.player.pbp.DanmakuPbpFallbackLoader loader = this.danmakuPbpFallback;
        this.danmakuPbpFallback = null;
        if (loader != null) {
            loader.cancel();
        }
    }

    private void cancelPbpCall() {
        okhttp3.Call call = this.pbpCall;
        this.pbpCall = null;
        if (call != null) {
            call.cancel();
        }
        this.officialPbpApplied = false;
        cancelDanmakuPbpFallback();
    }

    public final void onDanmakuSegmentLoadedForPbp(
            long cid, int segmentIndex, java.util.List<com.xx.blbl.model.proto.Dm.DanmakuElem> elems) {
        if (!isAdded() || this.officialPbpApplied || this.danmakuPbpFallback == null) {
            return;
        }
        this.danmakuPbpFallback.recordSegment(cid, segmentIndex, elems);
    }

    public final void onDanmakuXmlLoadedForPbp(long cid, java.util.List<DanmakuItemData> items) {
        if (!isAdded() || this.officialPbpApplied || this.danmakuPbpFallback == null) {
            return;
        }
        this.danmakuPbpFallback.recordXmlFallback(cid, items);
    }

    private void bindPbpForInstalledSource(PlayInfoModel info, com.xx.blbl.ui.view.seekpreview.SeekPreviewRequestToken req) {
        VideoModel current = this.controller.currentVideo;
        com.xx.blbl.ui.view.seekpreview.SeekPreviewIdentity ident = req != null ? req.identity() : null;
        long aid = ident != null ? ident.aid() : (current != null ? current.getAid() : 0L);
        long cid = ident != null ? ident.cid() : (current != null ? current.getCid() : 0L);
        String bvid = (ident != null && ident.bvid() != null && !ident.bvid().isEmpty())
                ? ident.bvid() : (current != null ? current.getBvid() : "");
        final String sourceKey = aid + ":" + cid + ":" + bvid;
        if (sourceKey.equals(this.pbpSourceKey)) {
            refreshDanmakuMaskState(this.controller.dmMaskInfo);
            return;
        }
        this.pbpSourceKey = sourceKey;
        this.currentChapters = java.util.Collections.emptyList();
        clearAiConclusionCache();
        dismissAuxDialogs();
        cancelPbpCall();
        stopDanmakuMask();
        if (this.playerView != null) {
            this.playerView.clearHighEnergyAndChapters();
            this.playerView.setChaptersSummary(null);
        }
        if (this.controller.playbackType == 2 || cid <= 0L) {
            return;
        }
        final long durMs = currentTitleDurationMs(info);
        final com.xx.blbl.player.pbp.DanmakuPbpFallbackLoader fallbackLoader =
                new com.xx.blbl.player.pbp.DanmakuPbpFallbackLoader(
                        this.mainHandler,
                        aid,
                        cid,
                        durMs,
                        (targetCid, targetAid, segIdx, cb) ->
                                this.controller.network().getVideoCommentWbi(targetCid, targetAid, segIdx, cb),
                        fallbackCurve -> this.mainHandler.post(() -> {
                            if (!isAdded() || !sourceKey.equals(this.pbpSourceKey)
                                    || this.officialPbpApplied || this.playerView == null) {
                                return;
                            }
                            if (fallbackCurve != null) {
                                this.playerView.setHighEnergyCurve(fallbackCurve);
                            }
                        }));
        this.danmakuPbpFallback = fallbackLoader;
        this.pbpCall = com.xx.blbl.player.pbp.PbpClient.fetch(
                aid, cid, bvid, durMs, com.xx.blbl.playback.pbp.PbpCurve.DEFAULT_MAX_BUCKETS,
                curve -> this.mainHandler.post(() -> {
                    if (!isAdded() || !sourceKey.equals(this.pbpSourceKey) || this.playerView == null) {
                        return;
                    }
                    if (curve != null) {
                        this.officialPbpApplied = true;
                        cancelDanmakuPbpFallback();
                        this.playerView.setHighEnergyCurve(curve);
                    } else {
                        this.playerView.setHighEnergyCurve(null);
                        if (this.danmakuPbpFallback == fallbackLoader) {
                            fallbackLoader.updateDurationMs(currentTitleDurationMs(this.controller.installedPlayInfo));
                            fallbackLoader.startAfterDelay(
                                    com.xx.blbl.player.pbp.DanmakuPbpFallbackLoader.DEFAULT_START_DELAY_MS);
                        }
                    }
                }));
        if (appSession.isSignedIn && !TextUtils.isEmpty(bvid)) {
            long upMid = parseLongSafe(current != null && current.getOwner() != null ? current.getOwner().getMid() : null);
            controller.network().getAiConclusionWbi(bvid, cid, upMid,
                    new com.xx.blbl.network.NetResultCallback<com.xx.blbl.network.response.BaseResponse<com.xx.blbl.network.response.AiConclusionResponse>>() {
                        @Override
                        public void onResponse(com.xx.blbl.network.response.BaseResponse<com.xx.blbl.network.response.AiConclusionResponse> resp) {
                            if (!isAdded() || !sourceKey.equals(VideoPlayerFragment.this.pbpSourceKey)) {
                                return;
                            }
                            if (resp != null && resp.getCode() == -101) {
                                recordAiConclusionResult(sourceKey, null, true);
                            } else if (resp != null && resp.getCode() == 0 && resp.getData() != null) {
                                recordAiConclusionResult(sourceKey, resp.getData(), false);
                            } else {
                                recordAiConclusionResult(sourceKey, null, false);
                            }
                        }

                        @Override
                        public void onFailure(Throwable th) {
                            // Leave aiConclusionFetched false so manual dialog open can retry.
                        }
                    });
        }
    }

    private com.xx.blbl.danmaku.mask.DanmakuMaskController ensureDmMaskController() {
        if (this.dmMaskController == null) {
            this.dmMaskController = new com.xx.blbl.danmaku.mask.DanmakuMaskController();
        }
        return this.dmMaskController;
    }

    private void refreshDanmakuMaskState(com.xx.blbl.network.response.DmMaskInfoModel maskInfo) {
        Context ctx = getContext();
        if (ctx == null || getView() == null || this.controller.playbackType == 2
                || !com.xx.blbl.danmaku.mask.DanmakuMaskPreferences.isEnabled(ctx)
                || maskInfo == null || !maskInfo.hasMaskUrl()) {
            stopDanmakuMask();
            return;
        }
        String url = maskInfo.getMaskUrl();
        if (!url.equals(this.activeMaskUrl)) {
            this.activeMaskUrl = url;
            ensureDmMaskController().load(url);
        }
        syncDanmakuMaskLoop();
    }

    private void syncDanmakuMaskLoop() {
        this.mainHandler.removeCallbacks(this.dmMaskUpdateTask);
        Context ctx = getContext();
        if (!isAdded() || ctx == null || this.player == null || this.playerView == null
                || this.controller.playbackType == 2
                || this.activeMaskUrl == null
                || !com.xx.blbl.danmaku.mask.DanmakuMaskPreferences.isEnabled(ctx)) {
            return;
        }
        this.mainHandler.post(this.dmMaskUpdateTask);
    }

    private void stopDanmakuMask() {
        this.activeMaskUrl = null;
        this.mainHandler.removeCallbacks(this.dmMaskUpdateTask);
        if (this.dmMaskController != null) {
            this.dmMaskController.clear();
        }
        if (this.playerView != null) {
            this.playerView.clearDanmakuMask();
        }
    }

    private void updateDanmakuMaskFrame() {
        Context ctx = getContext();
        if (!isAdded() || ctx == null || this.player == null || this.playerView == null
                || this.controller.playbackType == 2
                || !com.xx.blbl.danmaku.mask.DanmakuMaskPreferences.isEnabled(ctx)
                || this.activeMaskUrl == null || this.dmMaskController == null) {
            if (this.playerView != null) {
                this.playerView.clearDanmakuMask();
            }
            return;
        }
        long posMs = currentTitlePositionMs();
        com.xx.blbl.danmaku.mask.DanmakuMaskParser.MaskFrame frame = this.dmMaskController.frameAt(posMs);
        this.playerView.setDanmakuMaskFrame(frame);
        if (this.player.isPlaying()) {
            this.mainHandler.postDelayed(this.dmMaskUpdateTask, 80L);
        }
    }

    public final boolean tryRecoverBehindLiveWindow() {
        ExoPlayer p = this.player;
        if (p == null || this.liveBehindWindowRecoveries >= 3) {
            return false;
        }
        this.liveBehindWindowRecoveries++;
        Context ctx = getContext();
        if (ctx != null) {
            com.xx.blbl.ui.view.InAppToast.show(ctx,
                    ctx.getString(com.xx.blbl.R.string.live_behind_window_toast), 0);
        }
        p.seekToDefaultPosition();
        p.prepare();
        if (!this.sleepPaused) {
            p.play();
        }
        return true;
    }

    public final boolean tryRecoverLiveStreamError() {
        if (!this.controller.tryNextLiveLine()) {
            return false;
        }
        Context ctx = getContext();
        if (ctx != null) {
            com.xx.blbl.ui.view.InAppToast.show(ctx,
                    ctx.getString(com.xx.blbl.R.string.live_switching_line_toast), 0);
        }
        return true;
    }

    /**
     * Attempts automatic VOD recovery when ExoPlayer reports a fatal playback error
     * (most commonly HTTP 403/410 after Bilibili's ~2h signed URL {@code deadline}
     * expires, or a transient CDN disconnect). Returns {@code true} when recovery
     * has been accepted and the caller should suppress the immediate error toast.
     */
    public final boolean tryRecoverVodPlaybackError(androidx.media3.common.PlaybackException error) {
        ExoPlayer p = this.player;
        VideoModel current = this.controller.currentVideo;
        if (error == null
                || p == null
                || this.controller.playbackType == 2
                || current == null
                || this.sleepPaused
                || !isAdded()) {
            return false;
        }
        int sourceGen = this.installedSourceGeneration;
        long aid = current.getAid();
        long cid = current.getCid();
        long epid = current.getEpid();
        if (!matchesInstalledVodSource(sourceGen, aid, cid, epid)) {
            return false;
        }
        long nowMs = android.os.SystemClock.elapsedRealtime();
        int httpStatus = com.xx.blbl.playback.media3.BbllLoadErrorHandlingPolicy.extractHttpResponseCode(error);
        boolean deadlineExpired = isCurrentSourceDeadlineExpired();
        com.xx.blbl.playback.VodErrorRecoveryPolicy.ErrorKind kind =
                com.xx.blbl.playback.VodErrorRecoveryPolicy.classifyError(
                        error.errorCode, httpStatus, deadlineExpired);
        com.xx.blbl.playback.VodErrorRecoveryPolicy.Decision decision =
                this.vodErrorRecovery.onError(nowMs, kind);
        if (!decision.isActionable()) {
            return false;
        }
        com.xx.blbl.playback.diagnostics.AppFileLog.warn("PLAY",
                "VOD_ERR_RECOVER action=" + decision.action
                        + " kind=" + kind
                        + " code=" + error.getErrorCodeName()
                        + " http=" + httpStatus
                        + " expired=" + deadlineExpired
                        + " delayMs=" + decision.delayMs
                        + " attempt=" + decision.attemptInWindow);
        String fallbackMsg = error.getMessage() != null ? error.getMessage() : error.getErrorCodeName();
        scheduleVodErrorRecovery(sourceGen, aid, cid, epid, decision.action, decision.delayMs, fallbackMsg);
        return true;
    }

    private void scheduleVodErrorRecovery(int sourceGen, long aid, long cid, long epid,
            com.xx.blbl.playback.VodErrorRecoveryPolicy.Action action, long delayMs, String fallbackMsg) {
        this.pendingRecoveryErrorMessage = fallbackMsg;
        this.pendingRecoverySourceGen = sourceGen;
        this.pendingRecoveryAid = aid;
        this.pendingRecoveryCid = cid;
        this.pendingRecoveryEpid = epid;
        this.deferredResumeRecoveryTask = null;
        int gen = ++this.vodRecoveryGeneration;
        if (delayMs <= 0L) {
            executeVodErrorRecovery(gen, sourceGen, aid, cid, epid, action);
        } else {
            Runnable task = () -> {
                this.pendingErrorRecoveryTask = null;
                executeVodErrorRecovery(gen, sourceGen, aid, cid, epid, action);
            };
            this.pendingErrorRecoveryTask = task;
            this.mainHandler.postDelayed(task, delayMs);
        }
    }

    private void executeVodErrorRecovery(int expectedGen, int expectedSourceGen,
            long expectedAid, long expectedCid, long expectedEpid,
            com.xx.blbl.playback.VodErrorRecoveryPolicy.Action action) {
        if (expectedGen != this.vodRecoveryGeneration) {
            return;
        }
        ExoPlayer p = this.player;
        if (!isAdded()
                || this.sleepPaused
                || p == null
                || this.controller.playbackType == 2
                || !matchesInstalledVodSource(expectedSourceGen, expectedAid, expectedCid, expectedEpid)) {
            cancelPendingErrorRecovery();
            this.vodErrorRecovery.onRecoveryFailed();
            return;
        }
        if (!isResumed()) {
            // Brief API 24+ pause (e.g. translucent activity/dialog): defer until onResume()
            // instead of silently stranding an accepted recovery. onStop()/onDestroyView()
            // will cancel this deferred task if the page actually leaves the foreground.
            this.deferredResumeRecoveryTask = () -> executeVodErrorRecovery(
                    expectedGen, expectedSourceGen, expectedAid, expectedCid, expectedEpid, action);
            return;
        }
        long nowMs = android.os.SystemClock.elapsedRealtime();
        if (action == com.xx.blbl.playback.VodErrorRecoveryPolicy.Action.SWITCH_MIRROR) {
            if (switchToNextVodMirror(p, nowMs, false, true)) {
                cancelPendingErrorRecovery();
                return;
            }
            // No remaining mirror (e.g. DURL or single candidate): fall through to fresh play URL.
        }
        this.errorRecoveryReloadPending = true;
        this.autoReloadPending = true;
        if (!reloadCurrentPlaybackInternal(true)) {
            onReloadSessionFailed(false);
        }
    }

    private boolean isCurrentSourceDeadlineExpired() {
        long nowEpochSec = System.currentTimeMillis() / 1000L;
        if (this.currentVideoCandidates != null) {
            for (String url : this.currentVideoCandidates) {
                if (com.xx.blbl.playback.VodErrorRecoveryPolicy.isUrlDeadlineExpired(
                        url, nowEpochSec, com.xx.blbl.playback.VodErrorRecoveryPolicy.DEFAULT_DEADLINE_LEEWAY_SEC)) {
                    return true;
                }
            }
        }
        if (this.currentAudioCandidates != null) {
            for (String url : this.currentAudioCandidates) {
                if (com.xx.blbl.playback.VodErrorRecoveryPolicy.isUrlDeadlineExpired(
                        url, nowEpochSec, com.xx.blbl.playback.VodErrorRecoveryPolicy.DEFAULT_DEADLINE_LEEWAY_SEC)) {
                    return true;
                }
            }
        }
        return false;
    }

    private void handleStallWatchdogTick(ExoPlayer p) {
        if (this.controller.playbackType == 2 || !hasMatchingInstalledVodSource()) {
            return;
        }
        long nowMs = android.os.SystemClock.elapsedRealtime();
        boolean isBuffering = p.getPlaybackState() == androidx.media3.common.Player.STATE_BUFFERING;
        boolean playWhenReady = p.getPlayWhenReady();
        boolean suppressed = this.sleepPaused || !isResumed()
                || (this.playerView != null && this.playerView.isTempSpeedActive());
        this.stallWatchdog.onPlaybackState(
                isBuffering, playWhenReady, suppressed,
                Math.max(0L, p.getContentPosition()),
                Math.max(0L, p.getBufferedPosition()),
                nowMs);
        com.xx.blbl.playback.StallWatchdog.Decision decision = this.stallWatchdog.evaluate(nowMs);
        if (!decision.isActionable()) {
            return;
        }
        if (!isBuffering || !playWhenReady || this.sleepPaused) {
            this.stallWatchdog.markAttemptFailed();
            return;
        }
        if (decision.action == com.xx.blbl.playback.StallWatchdog.Action.SWITCH_MIRROR) {
            if (!switchToNextVodMirror(p, nowMs, true, false)) {
                this.stallWatchdog.markAttemptFailed();
            }
        } else if (decision.action == com.xx.blbl.playback.StallWatchdog.Action.REFRESH_PLAY_URL) {
            Context ctx = getContext();
            if (ctx != null) {
                com.xx.blbl.ui.view.InAppToast.show(ctx,
                        ctx.getString(com.xx.blbl.R.string.stall_refresh_url_toast), 0);
            }
            this.autoReloadUserSeeked = false;
            this.autoReloadPending = true;
            if (!reloadCurrentPlaybackInternal(true)) {
                this.autoReloadPending = false;
                this.stallWatchdog.markAttemptFailed();
            }
        }
    }

    private void handleDecoderHealthTick(ExoPlayer p) {
        if (this.controller.playbackType == 2) {
            return;
        }
        long nowMs = android.os.SystemClock.elapsedRealtime();
        if (!this.decoderHealthWatchdog.shouldSample(nowMs)) {
            return;
        }
        androidx.media3.exoplayer.DecoderCounters counters = p.getVideoDecoderCounters();
        if (counters == null) {
            return;
        }
        counters.ensureUpdated();
        androidx.media3.common.Format videoFormat = p.getVideoFormat();
        float declaredFps = videoFormat != null ? videoFormat.frameRate : -1f;
        boolean playingSteady = p.getPlaybackState() == androidx.media3.common.Player.STATE_READY
                && p.getPlayWhenReady()
                && p.isPlaying();
        boolean suppressed = this.sleepPaused || !isResumed()
                || !hasMatchingInstalledVodSource()
                || this.audioController.isAudioOnly()
                || this.autoReloadPending
                || this.controller.hasPendingReload()
                || (this.playerView != null && this.playerView.isTempSpeedActive());
        com.xx.blbl.playback.DecoderHealthWatchdog.Decision decision =
                this.decoderHealthWatchdog.observe(
                        nowMs, playingSteady, suppressed,
                        Math.max(0L, p.getContentPosition()),
                        p.getPlaybackParameters().speed,
                        declaredFps,
                        counters.renderedOutputBufferCount,
                        Math.max(0L, (long) counters.droppedBufferCount),
                        counters.totalVideoFrameProcessingOffsetUs,
                        Math.max(0L, (long) counters.videoFrameProcessingOffsetCount),
                        BbllMediaSources.hasOverdueVideoSample(p));
        if (!decision.shouldRebuild()) {
            return;
        }
        com.xx.blbl.playback.diagnostics.AppFileLog.info("PLAY",
                String.format(java.util.Locale.US,
                        "DECODER_AUTO_REBUILD fps=%.1f baseline=%.1f drop=%.2f",
                        decision.renderedFps, decision.baselineFps, decision.dropRatio));
        this.autoReloadUserSeeked = false;
        this.seamlessDecoderRebuildPending = true;
        this.autoReloadPending = true;
        // The decoder rebuild replaces the stream; do not credit the old window.
        resetVodRouteTracking();
        if (!reloadCurrentPlaybackInternal(true)) {
            this.autoReloadPending = false;
            this.seamlessDecoderRebuildPending = false;
            this.decoderHealthWatchdog.onRebuildAborted(nowMs);
        }
    }

    /**
     * Stops an active player before installing a replacement {@link MediaSource}.
     *
     * <p>Media3's {@code setMediaSource()} alone resets with {@code resetRenderers=false},
     * which keeps and flushes the existing {@code MediaCodec} instance rather than calling
     * {@code MediaCodecRenderer.onReset() -> releaseCodec()}. Calling {@code stop()} first
     * guarantees a degraded hardware decoder (e.g. MT9655 {@code c2.mtk.avc.decoder}) is
     * genuinely destroyed and recreated fresh on decoder auto-rebuilds, manual reloads, and
     * episode switches.</p>
     */
    private static void stopPlayerToReleaseDecoder(ExoPlayer player) {
        if (player.getPlaybackState() != androidx.media3.common.Player.STATE_IDLE) {
            player.stop();
        }
    }

    private void syncPlayingIndicatorUi() {
        if (!isAdded()) {
            return;
        }
        ExoPlayer p = this.player;
        boolean playing = p != null && p.isPlaying();
        if (this.playerView != null) {
            this.playerView.setKeepScreenOn(playing);
        }
        if (this.clockView != null) {
            this.clockView.setVisibility(playing ? View.GONE : View.VISIBLE);
        }
    }

    // ---- VOD route health -------------------------------------------------

    static com.xx.blbl.playback.VodRouteHealth vodRouteHealthForTesting() {
        return VOD_ROUTE_HEALTH;
    }

    static void resetVodRouteHealthForTesting() {
        VOD_ROUTE_HEALTH.clear();
    }

    private String currentNetworkKey() {
        try {
            Context ctx = getContext();
            if (ctx == null) {
                return "default";
            }
            android.net.ConnectivityManager manager = (android.net.ConnectivityManager)
                    ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (manager == null) {
                return "default";
            }
            android.net.Network network = manager.getActiveNetwork();
            if (network == null) {
                return "offline";
            }
            if (android.os.Build.VERSION.SDK_INT >= 23) {
                return "net:" + network.getNetworkHandle();
            }
            return "net:legacy";
        } catch (Throwable ignored) {
            return "default";
        }
    }

    private com.xx.blbl.playback.media3.FallbackDataSourceFactory.OpenedUrlListener
            vodOpenedListener(final boolean audio, final int expectedGeneration) {
        return url -> {
            if (url == null || expectedGeneration != this.vodOpenGeneration) {
                return;
            }
            if (audio) {
                this.vodRouteObservedAudioUrl = url;
            } else {
                this.vodRouteObservedVideoUrl = url;
            }
        };
    }

    private int nextVodOpenGeneration() {
        return ++this.vodOpenGeneration;
    }

    private java.util.List<String> orderVodCandidates(java.util.List<String> candidates, String peerUrl) {
        if (candidates == null || candidates.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        if (com.xx.blbl.playback.media3.PlaybackRuntimeConfig.useLegacyMirrorHwCdn()) {
            // A pinned CDN must keep the resolver order untouched.
            return new java.util.ArrayList<>(candidates);
        }
        return VOD_ROUTE_HEALTH.orderCandidates(currentNetworkKey(), candidates, peerUrl);
    }

    private void resetVodRouteTracking() {
        this.vodRouteRecoveryFromVideoUrl = null;
        this.vodRouteRecoveryFromAudioUrl = null;
        this.vodRouteConfirmGeneration = -1;
        this.vodRouteConfirmStartPositionMs = -1L;
        this.vodRouteConfirmLastPositionMs = -1L;
    }

    /** Remembers the pair that was playing when a mirror switch is triggered. */
    private void beginVodRouteRecovery() {
        String fromVideo = this.vodRouteObservedVideoUrl;
        String fromAudio = this.vodRouteObservedAudioUrl;
        resetVodRouteTracking();
        this.vodRouteRecoveryFromVideoUrl = fromVideo;
        this.vodRouteRecoveryFromAudioUrl = fromAudio;
    }

    /**
     * Penalizes the failed pair only after the newly opened pair delivered
     * {@link com.xx.blbl.playback.VodRouteHealth#CONFIRM_PLAYBACK_MS} of
     * uninterrupted playhead advance.
     */
    private void maybeConfirmVodRouteRecovery(ExoPlayer player) {
        if (player == null || this.controller.playbackType == 2) {
            resetVodRouteTracking();
            return;
        }
        String video = this.vodRouteObservedVideoUrl;
        String audio = this.vodRouteObservedAudioUrl;
        if (video == null || video.isEmpty()) {
            return;
        }
        long position = Math.max(0L, player.getContentPosition());
        if (this.vodRouteConfirmGeneration != this.installedSourceGeneration
                || this.vodRouteConfirmStartPositionMs < 0L
                || position < this.vodRouteConfirmLastPositionMs - 500L) {
            this.vodRouteConfirmGeneration = this.installedSourceGeneration;
            this.vodRouteConfirmStartPositionMs = position;
            this.vodRouteConfirmLastPositionMs = position;
            return;
        }
        this.vodRouteConfirmLastPositionMs = position;
        if (position - this.vodRouteConfirmStartPositionMs
                < com.xx.blbl.playback.VodRouteHealth.CONFIRM_PLAYBACK_MS) {
            return;
        }
        String fromVideo = this.vodRouteRecoveryFromVideoUrl;
        String fromAudio = this.vodRouteRecoveryFromAudioUrl;
        if ((fromVideo != null && !fromVideo.isEmpty())
                || (fromAudio != null && !fromAudio.isEmpty())) {
            VOD_ROUTE_HEALTH.recordRecovered(currentNetworkKey(), fromVideo, fromAudio, video, audio);
        }
        this.vodRouteRecoveryFromVideoUrl = null;
        this.vodRouteRecoveryFromAudioUrl = null;
        // Start a fresh confirmation window for the pair now playing.
        this.vodRouteConfirmGeneration = this.installedSourceGeneration;
        this.vodRouteConfirmStartPositionMs = position;
        this.vodRouteConfirmLastPositionMs = position;
    }

    private boolean switchToNextVodMirror(ExoPlayer p, long nowMs, boolean showToast, boolean seamless) {
        int videoCount = this.currentVideoCandidates != null ? this.currentVideoCandidates.size() : 0;
        int audioCount = this.currentAudioCandidates != null ? this.currentAudioCandidates.size() : 0;
        int candidateCount = Math.max(videoCount, audioCount);
        if (!hasMatchingInstalledVodSource() || candidateCount <= 1) {
            return false;
        }
        int nextOffset = this.currentMirrorOffset + 1;
        if (nextOffset >= candidateCount) {
            return false;
        }
        beginVodRouteRecovery();
        this.vodRouteObservedVideoUrl = null;
        this.vodRouteObservedAudioUrl = null;
        int expectedGeneration = nextVodOpenGeneration();
        this.currentMirrorOffset = nextOffset;
        java.util.ArrayList<String> rotatedVideo = null;
        if (videoCount > 0) {
            rotatedVideo = new java.util.ArrayList<>(videoCount);
            int vOff = videoCount > 1 ? nextOffset % videoCount : 0;
            for (int i = 0; i < videoCount; i++) {
                rotatedVideo.add(this.currentVideoCandidates.get((vOff + i) % videoCount));
            }
        }
        java.util.ArrayList<String> rotatedAudio = null;
        if (audioCount > 0) {
            rotatedAudio = new java.util.ArrayList<>(audioCount);
            int aOff = audioCount > 1 ? nextOffset % audioCount : 0;
            for (int i = 0; i < audioCount; i++) {
                rotatedAudio.add(this.currentAudioCandidates.get((aOff + i) % audioCount));
            }
        }
        cancelArmedSkipMessage();
        resetSkipPrefetchForTracks(
                rotatedVideo != null && !rotatedVideo.isEmpty() ? this.currentVideoSidxRange : null,
                rotatedAudio != null && !rotatedAudio.isEmpty() ? this.currentAudioSidxRange : null);
        MediaSource videoSource = null;
        if (rotatedVideo != null) {
            videoSource = BbllMediaSources.vodSource(videoRequestHeaders(), rotatedVideo,
                    vodOpenedListener(false, expectedGeneration),
                    this.skipPrefetchCache, this.currentVideoPrefetchKey);
        }
        MediaSource nextSource = videoSource;
        if (rotatedAudio != null) {
            MediaSource audioSource = BbllMediaSources.vodSource(videoRequestHeaders(), rotatedAudio,
                    vodOpenedListener(true, expectedGeneration),
                    this.skipPrefetchCache, this.currentAudioPrefetchKey);
            nextSource = videoSource != null
                    ? BbllMediaSources.merge(videoSource, audioSource)
                    : audioSource;
        }
        if (nextSource == null) {
            return false;
        }
        long posMs = Math.max(0L, p.getContentPosition());
        float speed = p.getPlaybackParameters().speed;
        float pitch = p.getPlaybackParameters().pitch;
        boolean shouldPlay = p.getPlayWhenReady() && !this.sleepPaused;
        if (seamless && this.playerView != null) {
            this.playerView.setSeamlessRebuildActive(true);
        }
        p.setMediaSource(nextSource, posMs);
        p.prepare();
        p.setPlaybackParameters(new PlaybackParameters(speed, pitch));
        if (shouldPlay) {
            p.play();
        } else {
            p.setPlayWhenReady(false);
        }
        int remaining = Math.max(0, candidateCount - nextOffset - 1);
        this.installedSourceGeneration++;
        this.stallWatchdog.onAutoRebuildInstalled(nowMs, remaining);
        this.vodErrorRecovery.onSourceInstalled(nowMs, remaining);
        if (showToast) {
            Context ctx = getContext();
            if (ctx != null) {
                com.xx.blbl.ui.view.InAppToast.show(ctx,
                        ctx.getString(com.xx.blbl.R.string.stall_switch_mirror_toast), 0);
            }
        }
        return true;
    }

    public static final void switchAudioTrack(VideoPlayerFragment uVar, int i4) {
        com.xx.blbl.player.PlaybackController eVar = uVar.controller;
        if (eVar.dashAudios == null || eVar.availableAudioQualities.isEmpty() || i4 < 0 || i4 >= eVar.availableAudioQualities.size()) {
            return;
        }
        if (eVar.playbackType != 2 && !uVar.hasMatchingInstalledVodSource()) {
            return;
        }
        Object obj = eVar.availableAudioQualities.get(i4);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(obj, "get(...)");
        String videoUrl = eVar.selectDashVideoUrl();
        if (videoUrl.isEmpty()) {
            // No playable DASH video track: keep the current source (and any in-flight reload)
            // untouched rather than installing an empty source or stranding reload state.
            return;
        }
        AudioQuality previousAudio = eVar.selectedAudioQuality;
        eVar.selectedAudioQuality = (AudioQuality) obj;
        String strE = eVar.selectDashAudioUrl();
        if (strE == null) {
            eVar.selectedAudioQuality = previousAudio;
            return;
        }
        // A manual track choice wins over a reload that is still in flight: the
        // pending answer was captured with the previous track and would restore it.
        eVar.reloadSlot.cancel();
        ExoPlayer f7 = uVar.player;
        long jH = f7 != null ? f7.getCurrentPosition() : 0L;
        java.util.List<String> vidCands = eVar.lastSelectedVideoMedia != null
                ? com.xx.blbl.playback.PlaybackCdn.candidateUrls(eVar.lastSelectedVideoMedia)
                : java.util.Collections.singletonList(videoUrl);
        if (vidCands.isEmpty()) {
            vidCands = java.util.Collections.singletonList(videoUrl);
        }
        uVar.resetVodRouteTracking();
        uVar.vodRouteObservedVideoUrl = null;
        uVar.vodRouteObservedAudioUrl = null;
        int expectedGeneration = uVar.nextVodOpenGeneration();
        java.util.List<String> orderedVid = uVar.orderVodCandidates(vidCands, strE);
        java.util.List<String> audCands = eVar.audioCandidateUrls(strE);
        if (audCands.isEmpty()) {
            audCands = java.util.Collections.singletonList(strE);
        }
        java.util.List<String> orderedAud = uVar.orderVodCandidates(audCands,
                orderedVid.isEmpty() ? videoUrl : orderedVid.get(0));
        uVar.cancelArmedSkipMessage();
        uVar.resetSkipPrefetchForTracks(
                sidxRangeOf(eVar.lastSelectedVideoMedia),
                sidxRangeOf(eVar.findDashAudioModel(strE)));
        MediaSource abstractC0942aB = BbllMediaSources.vodSource(uVar.videoRequestHeaders(),
                orderedVid, uVar.vodOpenedListener(false, expectedGeneration),
                uVar.skipPrefetchCache, uVar.currentVideoPrefetchKey);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(abstractC0942aB, "createMediaSource(...)");
        uVar.currentVideoCandidates = orderedVid;
        uVar.currentAudioCandidates = orderedAud;
        uVar.currentMirrorOffset = 0;
        uVar.onManualReloadSettled();
        long switchNow = android.os.SystemClock.elapsedRealtime();
        uVar.installedSourceGeneration++;
        uVar.stallWatchdog.onNewTitleInstalled(switchNow, false, vidCands.size());
        uVar.vodErrorRecovery.onNewTitleInstalled(switchNow, false, vidCands.size());
        MediaSource abstractC0942aB2 = BbllMediaSources.vodSource(uVar.videoRequestHeaders(),
                orderedAud, uVar.vodOpenedListener(true, expectedGeneration),
                uVar.skipPrefetchCache, uVar.currentAudioPrefetchKey);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(abstractC0942aB2, "createMediaSource(...)");
        ExoPlayer f8 = uVar.player;
        if (f8 != null) {
            f8.setMediaSource(BbllMediaSources.merge(abstractC0942aB, abstractC0942aB2));
        }
        ExoPlayer f9 = uVar.player;
        if (f9 != null) {
            f9.seekTo(jH);
        }
        ExoPlayer f10 = uVar.player;
        if (f10 != null) {
            f10.prepare();
        }
        ExoPlayer f11 = uVar.player;
        if (f11 != null) {
            f11.play();
        }
    }

    public static final void switchVideoQuality(VideoPlayerFragment uVar, int i4) {
        MainActivity mainActivityH;
        if (i4 < 0) {
            uVar.getClass();
            return;
        }
        com.xx.blbl.player.PlaybackController eVar = uVar.controller;
        // accept_quality is requestable even for DURL: switching quality re-fetches the stream
        // through g(), so a missing DASH video list must not block the request.
        if (i4 >= eVar.availableVideoQualities.size()) {
            return;
        }
        eVar.selectedQualityIndex = i4;
        ArrayList arrayList = eVar.availableVideoQualities;
        Object obj = arrayList.get(i4);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(obj, "get(...)");
        eVar.selectedVideoQuality = (VideoQuality) obj;
        ExoPlayer f7 = uVar.player;
        if (f7 != null) {
            eVar.resumePositionMs = f7.getCurrentPosition();
        }
        if (((VideoQuality) arrayList.get(i4)).getCode() > 64 && !uVar.appSession.isVip && (mainActivityH = ((MainActivity) uVar.getActivity())) != null) {
            com.xx.blbl.ui.view.InAppToast.show(mainActivityH, uVar.getString(com.xx.blbl.R.string.change_resolution_need_vip), 0);
        }
        Object obj2 = arrayList.get(i4);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(obj2, "get(...)");
        eVar.requestedVideoQuality = (VideoQuality) obj2;
        eVar.requestPlayInfo();
    }

    public static final void switchVideoCodec(VideoPlayerFragment uVar, int i4) {
        if (uVar.player != null && i4 >= 0) {
            com.xx.blbl.player.PlaybackController eVar = uVar.controller;
            if (i4 >= eVar.availableVideoCodecs.size()) {
                return;
            }
            if (eVar.playbackType != 2 && !uVar.hasMatchingInstalledVodSource()) {
                return;
            }
            Object obj = eVar.availableVideoCodecs.get(i4);
            kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(obj, "get(...)");
            if (eVar.dashVideos != null) {
                VideoCodecEnum previousCodec = eVar.preferredVideoCodec;
                eVar.preferredVideoCodec = (VideoCodecEnum) obj;
                String videoUrl = eVar.selectDashVideoUrl();
                if (videoUrl.isEmpty()) {
                    // No playable DASH video track for this codec: keep the current source (and
                    // any in-flight reload) untouched rather than stranding reload state.
                    eVar.preferredVideoCodec = previousCodec;
                    return;
                }
                // Same as the audio menu: a manual codec switch supersedes a pending reload.
                eVar.reloadSlot.cancel();
                // The track about to be installed can fall back to another codec at this tier,
                // so the row follows the actual one (or unknown), not the clicked preference.
                PlaybackVideoState.State installedState = eVar.playbackVideo.current();
                VideoCodecEnum installedCodec = installedState != null ? installedState.codec() : null;
                MyPlayerView codecRowView = uVar.playerView;
                if (codecRowView != null) {
                    codecRowView.selectVideoCodec(installedCodec);
                }
                ExoPlayer f7 = uVar.player;
                kotlin.jvm.internal.Intrinsics.checkNotNull(f7);
                long jH = f7.getCurrentPosition();
                java.util.List<String> vidCands = eVar.lastSelectedVideoMedia != null
                        ? com.xx.blbl.playback.PlaybackCdn.candidateUrls(eVar.lastSelectedVideoMedia)
                        : java.util.Collections.singletonList(videoUrl);
                if (vidCands.isEmpty()) {
                    vidCands = java.util.Collections.singletonList(videoUrl);
                }
                uVar.resetVodRouteTracking();
                uVar.vodRouteObservedVideoUrl = null;
                uVar.vodRouteObservedAudioUrl = null;
                int expectedGeneration = uVar.nextVodOpenGeneration();
                String strE = eVar.selectDashAudioUrl();
                java.util.List<String> audCands = java.util.Collections.emptyList();
                if (strE != null) {
                    audCands = eVar.audioCandidateUrls(strE);
                    if (audCands.isEmpty()) {
                        audCands = java.util.Collections.singletonList(strE);
                    }
                }
                java.util.List<String> orderedVid = uVar.orderVodCandidates(vidCands, strE);
                java.util.List<String> orderedAud = uVar.orderVodCandidates(audCands,
                        orderedVid.isEmpty() ? videoUrl : orderedVid.get(0));
                uVar.cancelArmedSkipMessage();
                uVar.resetSkipPrefetchForTracks(
                        sidxRangeOf(eVar.lastSelectedVideoMedia),
                        strE != null ? sidxRangeOf(eVar.findDashAudioModel(strE)) : null);
                MediaSource abstractC0942aB = BbllMediaSources.vodSource(uVar.videoRequestHeaders(),
                        orderedVid, uVar.vodOpenedListener(false, expectedGeneration),
                        uVar.skipPrefetchCache, uVar.currentVideoPrefetchKey);
                kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(abstractC0942aB, "createMediaSource(...)");
                uVar.currentVideoCandidates = orderedVid;
                uVar.currentAudioCandidates = orderedAud;
                uVar.currentMirrorOffset = 0;
                uVar.onManualReloadSettled();
                long switchNow = android.os.SystemClock.elapsedRealtime();
                uVar.installedSourceGeneration++;
                uVar.stallWatchdog.onNewTitleInstalled(switchNow, false, vidCands.size());
                uVar.vodErrorRecovery.onNewTitleInstalled(switchNow, false, vidCands.size());
                if (strE == null) {
                    ExoPlayer f8 = uVar.player;
                    if (f8 != null) {
                        f8.setMediaSource(abstractC0942aB);
                    }
                    ExoPlayer f9 = uVar.player;
                    if (f9 != null) {
                        f9.prepare();
                    }
                    ExoPlayer f10 = uVar.player;
                    if (f10 != null) {
                        f10.seekTo(jH);
                    }
                    ExoPlayer f11 = uVar.player;
                    if (f11 != null) {
                        f11.play();
                        return;
                    }
                    return;
                }
                MediaSource abstractC0942aB2 = BbllMediaSources.vodSource(uVar.videoRequestHeaders(),
                        orderedAud, uVar.vodOpenedListener(true, expectedGeneration),
                        uVar.skipPrefetchCache, uVar.currentAudioPrefetchKey);
                kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(abstractC0942aB2, "createMediaSource(...)");
                ExoPlayer f12 = uVar.player;
                if (f12 != null) {
                    f12.setMediaSource(BbllMediaSources.merge(abstractC0942aB, abstractC0942aB2));
                }
                ExoPlayer f13 = uVar.player;
                if (f13 != null) {
                    f13.prepare();
                }
                ExoPlayer f14 = uVar.player;
                if (f14 != null) {
                    f14.seekTo(jH);
                }
                ExoPlayer f15 = uVar.player;
                if (f15 != null) {
                    f15.play();
                }
                MyPlayerView myPlayerView = uVar.playerView;
                if (myPlayerView == null) {
                    return;
                }
                myPlayerView.setKeepScreenOn(true);
            }
        }
    }

    public static final void showEpisodeChooser(VideoPlayerFragment uVar) {
        if (uVar.isAdded()) {
            com.xx.blbl.player.PlaybackController eVar = uVar.controller;
            UgcSeriesModel ugcSeriesModel = eVar.ugcSeries;
            if (ugcSeriesModel != null) {
                ExoPlayer f7 = uVar.player;
                if (f7 != null) {
                    f7.pause();
                }
                Context contextJ = uVar.getContext();
                if (contextJ == null) {
                    return;
                }
                List<UgcEpisodeModel> episodes = UgcEpisodes.flatten(ugcSeriesModel);
                if (episodes.isEmpty()) {
                    return;
                }
                if (!(contextJ instanceof MainActivity) || ((MainActivity) contextJ).isFinishing()) {
                    return;
                }
                String seriesTitle = ugcSeriesModel.getTitle();
                kotlin.jvm.internal.Intrinsics.checkNotNullParameter(seriesTitle, "title");
                List parts = eVar.videoPages;
                if (parts != null && parts.size() > 1) {
                    // The video has parts and a collection: one dialog shows both,
                    // so the user does not have to leave the collection to change
                    // the part. A part keeps the playing video; an episode loads
                    // the entry's own pages before it starts.
                    EpisodeChooserDialog.showWithParts(contextJ, parts, episodes, seriesTitle,
                            eVar.currentVideo,
                            new EpisodeChooserDialog.PickListener() {
                                @Override
                                public void onPart(int position) {
                                    VideoModel current = uVar.controller.currentVideo;
                                    if (current != null) {
                                        current.setCid(((VideoPvModel) parts.get(position)).getCid());
                                    }
                                    uVar.controller.requestPlayInfo();
                                    uVar.refreshVideoMetadata();
                                }

                                @Override
                                public void onEpisode(int position) {
                                    UgcEpisodeModel episode = episodes.get(position);
                                    VideoModel current = uVar.controller.currentVideo;
                                    if (current != null) {
                                        current.setCid(episode.getCid());
                                        current.setBvid(episode.getBvid());
                                        current.setAid(episode.getAid());
                                        current.setTitle(episode.getTitle());
                                    }
                                    uVar.controller.currentEpisodeIndex = position;
                                    // The entry owns another part list; the
                                    // previous video's pages must not decide its
                                    // progress. startPlayback refreshes them.
                                    uVar.controller.videoPages = null;
                                    uVar.controller.startPlayback();
                                }
                            },
                            new PlayerDialogActionHandler(uVar, 4));
                    return;
                }
                EpisodeChooserDialog.show(contextJ,
                        EpisodeChooserDialog.MODE_UGC,
                        episodes, seriesTitle, eVar.currentVideo,
                        new PlayerEpisodePickHandler(uVar, episodes, 1),
                        new PlayerDialogActionHandler(uVar, 4));
                return;
            }
            List list = eVar.seasonEpisodes;
            if (list != null) {
                ExoPlayer f8 = uVar.player;
                if (f8 != null) {
                    f8.pause();
                }
                Context contextJ2 = uVar.getContext();
                if (contextJ2 == null || list.isEmpty() || !(uVar.getContext() instanceof MainActivity)) {
                    return;
                }
                Context contextJ3 = uVar.getContext();
                kotlin.jvm.internal.Intrinsics.checkNotNull(contextJ3, "null cannot be cast to non-null type com.xx.blbl.ui.MainActivity");
                if (((MainActivity) contextJ3).isFinishing()) {
                    return;
                }
                VideoModel videoModel = eVar.currentVideo;
                String title2 = videoModel != null ? videoModel.getTitle() : null;
                EpisodeChooserDialog.show(contextJ2,
                        EpisodeChooserDialog.MODE_PGC,
                        list, title2, eVar.currentVideo,
                        new PlayerEpisodePickHandler(uVar, list, 0),
                        new PlayerDialogActionHandler(uVar, 0));
                return;
            }
            List list2 = eVar.videoPages;
            if (list2 != null) {
                ExoPlayer f9 = uVar.player;
                if (f9 != null) {
                    f9.pause();
                }
                Context contextJ4 = uVar.getContext();
                if (contextJ4 == null || list2.isEmpty() || !(uVar.getContext() instanceof MainActivity)) {
                    return;
                }
                Context contextJ5 = uVar.getContext();
                kotlin.jvm.internal.Intrinsics.checkNotNull(contextJ5, "null cannot be cast to non-null type com.xx.blbl.ui.MainActivity");
                if (((MainActivity) contextJ5).isFinishing()) {
                    return;
                }
                EpisodeChooserDialog.show(contextJ4,
                        EpisodeChooserDialog.MODE_MULTIPART,
                        list2, null, eVar.currentVideo,
                        new com.xx.blbl.ui.adapter.OnItemClickListener() {
                            @Override
                            public void onClick(View view, int position) {
                                VideoModel current = uVar.controller.currentVideo;
                                if (current != null) {
                                    current.setCid(((VideoPvModel) list2.get(position)).getCid());
                                }
                                // g() snapshots the new part at the request boundary
                                // and only then drops the previous part's preview.
                                uVar.controller.requestPlayInfo();
                                uVar.refreshVideoMetadata();
                            }
                        },
                        new PlayerDialogActionHandler(uVar, 2));
            }
        }
    }

    public static final void showUploaderVideos(VideoPlayerFragment uVar) {
        VideoModel videoModel;
        OwnerModel owner;
        if (!uVar.isAdded() || (videoModel = uVar.controller.currentVideo) == null || (owner = videoModel.getOwner()) == null || TextUtils.isEmpty(owner.getMid())) {
            return;
        }
        ExoPlayer f7 = uVar.player;
        if (f7 != null) {
            f7.pause();
        }
        Context contextJ = uVar.getContext();
        if (contextJ == null || !(contextJ instanceof MainActivity) || ((MainActivity) contextJ).isFinishing()) {
            return;
        }
        VideoModel current = uVar.controller.currentVideo;
        kotlin.jvm.internal.Intrinsics.checkNotNull(current);
        UploaderVideosDialog.show(contextJ, owner, current, uVar.controller.network(),
                selected -> {
                    if (selected.getOwner() == null && uVar.controller.currentVideo != null) {
                        selected.setOwner(uVar.controller.currentVideo.getOwner());
                    }
                    uVar.controller.currentVideo = selected;
                    // k() compares the new uploader video with the bound identity at
                    // the request boundary; the previous sprites are dropped there.
                    uVar.controller.startPlayback();
                },
                new PlayerDialogActionHandler(uVar, 1));
    }

    @Override // androidx.fragment.app.Fragment
    public final void onPause() {
        super.onPause();
        if (Build.VERSION.SDK_INT <= 23) {
            this.liveViewActive = false;
            this.controller.reloadSlot.cancel();
            onManualReloadSettled();
            this.controller.invalidateLiveSession(false);
            cancelPbpCall();
            cancelArmedSkipMessage();
            cancelSkipAudioFade();
            resetSkipPrefetchForTracks(null, null);
            this.mainHandler.removeCallbacks(this.dmMaskUpdateTask);
            MyPlayerView myPlayerView = this.playerView;
            if (myPlayerView != null) {
                // Release any active temporary speed hold before saving playbackSpeed so a
                // hold-to-2x boost cannot become the persisted base speed after resume.
                myPlayerView.onPause();
                // The control view may stay attached while the player is gone:
                // hide the bubble and invalidate any preview answer in flight.
                myPlayerView.suspendSeekPreview();
            }
            ExoPlayer f7 = this.player;
            if (f7 != null) {
                this.controller.resumePositionMs = f7.getCurrentPosition();
                float currentSpeed = effectiveBasePlaySpeed(f7, this.controller.playbackSpeed);
                if (!Float.isNaN(currentSpeed) && !Float.isInfinite(currentSpeed) && currentSpeed > 0.0f) {
                    this.controller.playbackSpeed = currentSpeed;
                }
            }
            // No request is current while the page is paused: an answer that
            // lands now must not bind, while the already installed part stays
            // bound for the next resume.
            // A request that is still open survives this stop as a stage marker:
            // the token below is dropped, so the foreground has to know it must
            // ask again for the selected part.
            this.controller.markOrdinaryRequestInterrupted();
            this.seekPreviewRequested = null;
            ExoPlayer f8 = this.player;
            if (f8 != null) {
                flushPlayHeartbeatBeforeExitOrSwitch();
                detachPlaybackDiagnostics(f8);
                f8.release();
            }
            this.player = null;
        }
    }

    @Override // androidx.fragment.app.Fragment
    public final void onResume() {
        super.onResume();
        if (Build.VERSION.SDK_INT <= 23) {
            this.liveViewActive = true;
            com.xx.blbl.player.PlaybackController eVar = this.controller;
            eVar.resumeLivePlayback();
            // A stop may have interrupted a request for the part selected now:
            // reissue it once instead of installing the previous part's answer.
            // Only an installed answer for this same part may be resumed; a failed
            // request for a different part must not play that part instead.
            boolean reissued = eVar.resumeInterruptedOrdinaryRequest();
            if (!reissued && eVar.canRestoreInstalledPlayback()) {
                PlayInfoModel playInfoModel = eVar.installedPlayInfo;
                if (playInfoModel != null) {
                    applyPlayInfo(playInfoModel);
                }
            }
            MyPlayerView myPlayerView = this.playerView;
            if (myPlayerView != null) {
                myPlayerView.onResume();
            }
        }
        if (this.pendingExitToList) {
            this.pendingExitToList = false;
            performExitPlayerToList();
            return;
        }
        Runnable deferred = this.deferredResumeRecoveryTask;
        if (deferred != null) {
            this.deferredResumeRecoveryTask = null;
            deferred.run();
        }
    }

    @Override // androidx.fragment.app.Fragment
    public final void onStart() {
        super.onStart();
        if (this.pendingExitToList) {
            return;
        }
        Activity activity = getActivity();
        if (activity != null) {
            Presentation.onPlayerHostStarted(activity);
        }
        if (Build.VERSION.SDK_INT > 23) {
            this.liveViewActive = true;
            com.xx.blbl.player.PlaybackController eVar = this.controller;
            eVar.resumeLivePlayback();
            // A follow stage may have kept this player across the stop (PICO).
            // Then only the local surface is re-bound: re-applying play info
            // would reload the stream from the start.
            boolean followKeptPlayer = this.player != null;
            if (!followKeptPlayer) {
                // A stop may have interrupted a request for the part selected now:
                // reissue it once instead of installing the previous part's answer.
                // Only an installed answer for this same part may be resumed; a failed
                // request for a different part must not play that part instead.
                boolean reissued = eVar.resumeInterruptedOrdinaryRequest();
                if (!reissued && eVar.canRestoreInstalledPlayback()) {
                    PlayInfoModel playInfoModel = eVar.installedPlayInfo;
                    if (playInfoModel != null) {
                        applyPlayInfo(playInfoModel);
                    }
                }
            }
            MyPlayerView myPlayerView = this.playerView;
            if (myPlayerView != null) {
                if (followKeptPlayer) {
                    // PICO may still own the video surface: onPlayerHostStarted
                    // re-pushed an open stage TextureView, and rebindVideoOutput
                    // handles both an active stage and returning to the local
                    // surface even when setPlayer() returns early for the same player.
                    myPlayerView.setPlayer(this.player);
                    myPlayerView.rebindVideoOutput();
                }
                myPlayerView.onResume();
            }
        }
    }

    @Override // androidx.fragment.app.Fragment
    public final void onStop() {
        super.onStop();
        Activity activity = getActivity();
        if (activity != null) {
            Presentation.onPlayerHostStopped(activity);
        }
        // The player is released below; a reload answer that arrives while the page
        // is stopped must not recreate a player and start playback in the background.
        this.controller.reloadSlot.cancel();
        onManualReloadSettled();
        if (Build.VERSION.SDK_INT > 23) {
            this.liveViewActive = false;
            this.controller.invalidateLiveSession(false);
            cancelPbpCall();
            cancelArmedSkipMessage();
            cancelSkipAudioFade();
            resetSkipPrefetchForTracks(null, null);
            this.mainHandler.removeCallbacks(this.dmMaskUpdateTask);
            MyPlayerView myPlayerView = this.playerView;
            if (myPlayerView != null) {
                // Release any active temporary speed hold before saving playbackSpeed so a
                // hold-to-2x boost cannot become the persisted base speed after resume.
                myPlayerView.onPause();
                // A late preview answer must not repaint the bubble over a
                // stopped parent; the bound part is kept for the next resume.
                myPlayerView.suspendSeekPreview();
            }
            ExoPlayer f7 = this.player;
            if (f7 != null) {
                this.controller.resumePositionMs = f7.getCurrentPosition();
                float currentSpeed = effectiveBasePlaySpeed(f7, this.controller.playbackSpeed);
                if (!Float.isNaN(currentSpeed) && !Float.isInfinite(currentSpeed) && currentSpeed > 0.0f) {
                    this.controller.playbackSpeed = currentSpeed;
                }
            }
            // A stop ends this page's request generation: answers that land while
            // it is stopped must not install a part for it.
            // Remember an open request before its token is dropped, so the next
            // start reissues exactly that stage once for the selected part.
            this.controller.markOrdinaryRequestInterrupted();
            this.seekPreviewRequested = null;
            boolean keepPlaybackAlive = Presentation.keepPlaybackAliveOnStop(getActivity());
            ExoPlayer f8 = this.player;
            if (f8 != null) {
                // Progress/speed were saved above. TV and RayNeo always release
                // here; a PICO follow stage may keep the player running while
                // the 2D host is backgrounded.
                flushPlayHeartbeatBeforeExitOrSwitch();
                if (!keepPlaybackAlive) {
                    detachPlaybackDiagnostics(f8);
                    f8.release();
                }
            }
            if (!keepPlaybackAlive) {
                this.player = null;
            }
        }
    }

    @Override // androidx.fragment.app.Fragment
    public final void onViewCreated(View view, Bundle bundle) {
        Context contextJ;
        MyPlayerView myPlayerView;
        MyPlayerView myPlayerView2;
        MyPlayerView myPlayerView3;
        com.xx.blbl.player.PlaybackController eVar = this.controller;
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(view, "view");
        this.liveViewActive = true;
        this.dmMaskController = new com.xx.blbl.danmaku.mask.DanmakuMaskController();
        MyPlayerView myPlayerView4 = (MyPlayerView) view.findViewById(com.xx.blbl.R.id.playerView);
        this.playerView = myPlayerView4;
        if (Build.VERSION.SDK_INT >= 26 && myPlayerView4 != null) {
            myPlayerView4.setDefaultFocusHighlightEnabled(false);
        }
        this.playerListener = new PlayerExoListener(this);
        this.relatedPanel = (ConstraintLayout) view.findViewById(com.xx.blbl.R.id.view_related);
        RecyclerView recyclerView = (RecyclerView) view.findViewById(com.xx.blbl.R.id.recyclerViewRelated);
        this.relatedRecyclerView = recyclerView;
        if (recyclerView != null) {
            recyclerView.setLayoutManager(
                    new GridLayoutManager(view.getContext(), 1, 0, false));
        }
        com.xx.blbl.ui.adapter.video.RelatedVideoAdapter hVar = new com.xx.blbl.ui.adapter.video.RelatedVideoAdapter();
        this.relatedAdapter = hVar;
        RecyclerView recyclerView2 = this.relatedRecyclerView;
        if (recyclerView2 != null) {
            recyclerView2.setAdapter(hVar);
        }
        this.nextEpisodeBanner = (LinearLayoutCompat) view.findViewById(com.xx.blbl.R.id.view_next);
        this.nextEpisodeTitleView = (AppCompatTextView) view.findViewById(com.xx.blbl.R.id.text_next);
        this.nextEpisodeCoverView = (AppCompatImageView) view.findViewById(com.xx.blbl.R.id.imageView_next);
        this.debugOverlayContainer = (LinearLayoutCompat) view.findViewById(com.xx.blbl.R.id.view_debug);
        this.debugTextView = (AppCompatTextView) view.findViewById(com.xx.blbl.R.id.text_debug);
        this.subtitleTextView = (AppCompatTextView) view.findViewById(com.xx.blbl.R.id.text_subtitle);
        if (subtitleTextView != null) com.xx.blbl.ui.view.subtitles.SubtitleAppearance.apply(subtitleTextView);
        this.clockView = (TextClock) view.findViewById(com.xx.blbl.R.id.text_clock);
        this.bottomProgressBar = (ProgressBar) view.findViewById(com.xx.blbl.R.id.bottom_progress_bar);
        AppCompatImageView appCompatImageView = (AppCompatImageView) view.findViewById(com.xx.blbl.R.id.button_close_related);
        if (appCompatImageView != null) {
            appCompatImageView.setOnClickListener(clickedView -> setRelatedVideosVisible(false));
        }
        try {
            eVar.loadPlayerPreferences();
        } catch (Exception e) {
            e.printStackTrace();
        }
        MyPlayerView myPlayerView5 = this.playerView;
        if (myPlayerView5 != null) {
            myPlayerView5.setControllerVisibilityListener(new PlayerControlsVisibilityHandler(this));
        }
        MyPlayerView myPlayerView6 = this.playerView;
        if (myPlayerView6 != null) {
            myPlayerView6.setOnVideoSettingChangeListener(new com.xx.blbl.ui.fragment.PlayerActionListener(this));
        }
        MyPlayerView myPlayerView7 = this.playerView;
        if (myPlayerView7 != null) {
            myPlayerView7.setOnPlayerSettingChange(new com.xx.blbl.ui.fragment.PlayerSettingHandler(this));
            myPlayerView7.setOnTimelineNodeJumpListener(targetMs -> jumpToAbsolutePositionMs(targetMs));
            myPlayerView7.setOnUserPlayListener(this::onUserExplicitPlay);
            myPlayerView7.setOnSeamlessRebuildEndListener(this::syncPlayingIndicatorUi);
        }
        com.xx.blbl.ui.adapter.video.RelatedVideoAdapter hVar2 = this.relatedAdapter;
        if (hVar2 != null) {
            hVar2.itemClickListener = new com.xx.blbl.ui.fragment.PlayerActionListener(this);
        }
        eVar.startPlayback();
        LinearLayoutCompat linearLayoutCompat = this.debugOverlayContainer;
        if (linearLayoutCompat != null) {
            linearLayoutCompat.setVisibility(eVar.showDebugOverlay ? 0 : 8);
        }
        boolean z7 = eVar.showFfRewindButtons;
        if (isAdded() && (myPlayerView3 = this.playerView) != null) {
            myPlayerView3.showHideFfRe(z7);
        }
        boolean z8 = eVar.showNextPrevButtons;
        if (isAdded() && (myPlayerView2 = this.playerView) != null) {
            myPlayerView2.showHideNextPrevious(z8);
        }
        boolean z9 = eVar.showDanmakuSwitch;
        if (isAdded() && (myPlayerView = this.playerView) != null) {
            myPlayerView.showHideDmSwitchButton(z9);
        }
        MyPlayerView myPlayerView8 = this.playerView;
        if (myPlayerView8 != null) {
            myPlayerView8.setSeekSecond(eVar.seekStepSeconds);
        }
        if (com.xx.blbl.player.IncognitoPreferences.isEnabled(getContext())) {
            this.privateSessionTouched = true;
        }
        if (eVar.resumePositionMs > 0 && (contextJ = getContext()) != null) {
            this.resumeRestartDeadlineMs = android.os.SystemClock.elapsedRealtime() + 5000L;
            com.xx.blbl.ui.view.InAppToast.show(contextJ, getString(com.xx.blbl.R.string.resume_restart_hint), 1);
        }
        AppCompatTextView appCompatTextView = this.subtitleTextView;
        if (appCompatTextView != null) {
            appCompatTextView.setTextSize(0, eVar.subtitleTextSizePx);
        }
        ProgressBar progressBar = this.bottomProgressBar;
        if (progressBar != null) {
            progressBar.setVisibility(eVar.showBottomProgressBar ? 0 : 8);
        }
        InteractionVideoHandleView interactionVideoHandleView = (InteractionVideoHandleView) view.findViewById(com.xx.blbl.R.id.interaction_view);
        this.interactionView = interactionVideoHandleView;
        if (interactionVideoHandleView == null) {
            this.attachPresentationPlayer(view);
            return;
        }
        interactionVideoHandleView.setCallback(new com.xx.blbl.ui.fragment.PlayerSettingHandler(this));
        this.attachPresentationPlayer(view);
    }

    /** No-op on TV/RayNeo; the PICO flavour registers its follow-stage bridge here. */
    private void attachPresentationPlayer(View root) {
        Activity activity = getActivity();
        if (activity == null) {
            return;
        }
        this.presentationPlayerHost = createPresentationPlayerHost();
        Presentation.attachPlayer(activity, root, this.presentationPlayerHost);
    }

    private Presentation.PlayerHost createPresentationPlayerHost() {
        return new Presentation.PlayerHost() {
            @Override public String getTitle() {
                VideoModel video = controller.currentVideo;
                String title = video != null ? video.getTitle() : null;
                return title != null ? title : "";
            }

            @Override public boolean isPlaying() {
                ExoPlayer current = player;
                return current != null && current.isPlaying();
            }

            @Override public void togglePlayPause() {
                ExoPlayer current = player;
                if (current == null) {
                    return;
                }
                if (current.isPlaying()) {
                    current.pause();
                } else {
                    current.play();
                }
            }

            @Override public void seekByMs(long deltaMs) {
                ExoPlayer current = player;
                if (current == null) {
                    return;
                }
                long target = current.getCurrentPosition() + deltaMs;
                if (target < 0L) {
                    target = 0L;
                }
                long duration = current.getDuration();
                if (duration > 0L && target > duration) {
                    target = duration;
                }
                current.seekTo(target);
            }

            @Override public void attachExternalTextureView(TextureView textureView) {
                MyPlayerView current = playerView;
                if (current != null) {
                    current.attachExternalTextureView(textureView);
                }
            }

            @Override public void restoreLocalVideoSurface() {
                MyPlayerView current = playerView;
                if (current != null) {
                    current.restoreLocalVideoSurface();
                }
            }

            @Override public void onFollowStageStoppedWhileHostBackgrounded() {
                if (pendingExitToList) {
                    return;
                }
                releasePlayerAfterFollowStageStop();
            }

            @Override public void exitPlayerToList() {
                requestExitPlayerToListFromFollowStage();
            }

            @Override public float videoAspectRatio() {
                MyPlayerView current = playerView;
                return current != null ? current.getVideoAspectRatio() : 0f;
            }
        };
    }

    private void requestExitPlayerToListFromFollowStage() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            this.mainHandler.post(this::requestExitPlayerToListFromFollowStage);
            return;
        }
        this.pendingExitToList = true;
        if (this.player != null) {
            this.player.setPlayWhenReady(false);
        }
        if (isAdded() && isResumed() && !isStateSaved()) {
            this.pendingExitToList = false;
            performExitPlayerToList();
        }
    }

    private void performExitPlayerToList() {
        if (!isAdded()) {
            return;
        }
        this.exitingPlayer = true;
        Activity activity = getActivity();
        if (activity instanceof MainActivity) {
            ((MainActivity) activity).onBackPressed();
        } else if (activity != null) {
            activity.onBackPressed();
        }
    }

    /**
     * Releases the player a follow stage kept alive while this fragment is
     * stopped, after saving the position/heartbeat the normal stop path saves.
     */
    private void releasePlayerAfterFollowStageStop() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            this.mainHandler.post(this::releasePlayerAfterFollowStageStop);
            return;
        }
        ExoPlayer current = this.player;
        if (current != null) {
            this.controller.resumePositionMs = current.getCurrentPosition();
            float speed = effectiveBasePlaySpeed(current, this.controller.playbackSpeed);
            if (!Float.isNaN(speed) && !Float.isInfinite(speed) && speed > 0.0f) {
                this.controller.playbackSpeed = speed;
            }
            flushPlayHeartbeatBeforeExitOrSwitch();
            MyPlayerView currentView = this.playerView;
            if (currentView != null) {
                currentView.restoreLocalVideoSurface();
            }
            detachPlaybackDiagnostics(current);
            current.release();
        }
        this.player = null;
    }

    public final Map<String, String> videoRequestHeaders() {
        return PlaybackHeaders.video(this.controller.currentVideo);
    }

    /* JADX WARN: Code duplicated, block: B:103:0x01bf  */
    /* JADX WARN: Code duplicated, block: B:105:0x01cd  */
    /* JADX WARN: Code duplicated, block: B:107:0x01d9  */
    /* JADX WARN: Code duplicated, block: B:129:0x0223  */
    /* JADX WARN: Code duplicated, block: B:137:0x0247  */
    /* JADX WARN: Code duplicated, block: B:164:0x02db  */
    /* JADX WARN: Code duplicated, block: B:167:0x02e2  */
    /* JADX WARN: Code duplicated, block: B:173:0x02f3  */
    /* JADX WARN: Code duplicated, block: B:197:0x0363  */
    /* JADX WARN: Code duplicated, block: B:205:0x038f  */
    /* JADX WARN: Code duplicated, block: B:213:0x03c3 A[EDGE_INSN: B:213:0x03c3->B:214:0x03ca BREAK  A[LOOP:9: B:195:0x035d->B:361:?]] */
    /* JADX WARN: Code duplicated, block: B:240:0x0452  */
    /* JADX WARN: Code duplicated, block: B:243:0x0459  */
    /* JADX WARN: Code duplicated, block: B:246:0x0462  */
    /* JADX WARN: Code duplicated, block: B:248:0x0466  */
    /* JADX WARN: Code duplicated, block: B:252:0x0471  */
    /* JADX WARN: Code duplicated, block: B:253:0x0475  */
    /* JADX WARN: Code duplicated, block: B:289:0x051d  */
    /* JADX WARN: Code duplicated, block: B:292:0x0525  */
    /* JADX WARN: Code duplicated, block: B:295:0x052c  */
    /* JADX WARN: Code duplicated, block: B:299:0x053f  */
    /* JADX WARN: Code duplicated, block: B:305:0x055a  */
    /* JADX WARN: Code duplicated, block: B:310:0x056a  */
    /* JADX WARN: Code duplicated, block: B:313:0x0594  */
    /* JADX WARN: Code duplicated, block: B:315:0x0598  */
    /* JADX WARN: Code duplicated, block: B:318:0x05b2  */
    /* JADX WARN: Code duplicated, block: B:325:0x05cb  */
    /* JADX WARN: Code duplicated, block: B:332:0x05e0  */
    /* JADX WARN: Code duplicated, block: B:359:0x0385 A[SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:35:0x0090  */
    /* JADX WARN: Code duplicated, block: B:360:0x0379 A[SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:361:? A[LOOP:9: B:195:0x035d->B:361:?, LOOP_END, SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:362:0x03b1 A[SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:363:0x03a5 A[SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:364:? A[LOOP:10: B:203:0x0389->B:364:?, LOOP_END, SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:376:? A[RETURN, SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:377:? A[RETURN, SYNTHETIC] */
    /* JADX WARN: Instruction removed from duplicated block: B:103:0x01bf, please report this as an issue */
    public final void applyPlayInfo(PlayInfoModel info) {
        // Restoring an already applied response (resume) has no request token:
        // it re-binds the part that was installed, never a part still in flight.
        applyPlayInfo(info, null, null);
    }

    /**
     * Applies a normal (non-reload) response, tagged with the request it answers.
     *
     * <p>Named rather than overloaded on {@code applyPlayInfo(PlayInfoModel, ...)} so that an
     * untyped {@code applyPlayInfo(info, null)} keeps meaning the reload entry point and stays
     * unambiguous.</p>
     */
    public final boolean installOrdinaryPlayback(PlayInfoModel info,
            SeekPreviewRequestToken seekPreviewRequest) {
        return applyPlayInfo(info, null, seekPreviewRequest);
    }

    public final void applyPlayInfo(PlayInfoModel info, PlaybackReloadSession reloadSession) {
        applyPlayInfo(info, reloadSession, null);
    }

    /**
     * Applies one play-info response.
     *
     * @param reloadSession the manual reload this exact response was fetched for,
     *        or {@code null} for a normal play/episode/quality load. Only this
     *        explicit association can complete a pending reload: a normal answer
     *        that arrives while a reload is open must not be mistaken for it.
     * @param seekPreviewRequest the preview request this exact response was
     *        fetched for, or {@code null} for a reload/resume rebuild. A response
     *        whose token is no longer current cannot move the preview.
     */
    public final boolean applyPlayInfo(PlayInfoModel info, PlaybackReloadSession reloadSession,
            SeekPreviewRequestToken seekPreviewRequest) {
        boolean z7;
        ArrayList arrayList;
        DashInfoModel dash;
        DashInfoModel dash2;
        DashInfoModel dash3;
        MyPlayerView myPlayerView;
        DashInfoModel dash4;
        List<DashMediaModel> video;
        ArrayList<VideoQuality> videoMenu;
        VideoQuality videoRequested;
        int videoRequestCode;
        ArrayList arrayList2;
        MyPlayerView myPlayerView2;
        List<DashMediaModel> audio;
        boolean z13;
        DashMediaModel dashMediaModel;
        MyPlayerView myPlayerView9;
        OwnerModel owner;
        ExoPlayer f11;
        MyPlayerView myPlayerView10;
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(info, "info");
        PlaybackReloadSnapshot prevalidatedReload = null;
        if (reloadSession != null && this.validatedReloadSession == reloadSession) {
            prevalidatedReload = this.validatedReloadSnapshot;
        }
        this.validatedReloadSession = null;
        this.validatedReloadSnapshot = null;
        if (reloadSession != null) {
            this.reloadCapturedAtEnded = false;
        }
        if (isAdded()) {
            if (isAdded() && (myPlayerView10 = this.playerView) != null) {
                myPlayerView10.showHideLiveSettingButton(false);
            }
            boolean playerJustCreated = this.player == null;
            if (this.player == null) {
                long tPlayer = android.os.SystemClock.elapsedRealtime();
                com.xx.blbl.player.BufferPresetPreferences.applyToRuntime(AppController.accessor.get());
                ExoPlayer f12 = BbllMediaSources.createPlayer(AppController.accessor.get(), videoRequestHeaders());
                this.player = f12;
                DiagnosticsSession.attach(f12);
                attachAudioControllerToPlayer(f12);
                MyPlayerView myPlayerView11 = this.playerView;
                String surfaceKind = "unknown";
                if (myPlayerView11 != null) {
                    android.view.View sv = myPlayerView11.getVideoSurfaceView();
                    surfaceKind = sv != null ? sv.getClass().getSimpleName() : "none";
                    myPlayerView11.setPlayer(f12);
                }
                this.traceListener = com.xx.blbl.playback.media3.PlaybackTraceListener.attach(f12, surfaceKind);
                com.xx.blbl.playback.diagnostics.AppFileLog.info("PLAY",
                        "T3_PLAYER_INIT createMs=" + (android.os.SystemClock.elapsedRealtime() - tPlayer)
                                + " surface=" + surfaceKind
                                + " profile=" + com.xx.blbl.playback.media3.PlaybackRuntimeConfig.getProfile());
            } else if (this.traceListener != null) {
                this.traceListener.resetForNewSource();
            }
            PlayerExoListener oVar = this.playerListener;
            if (oVar != null && (f11 = this.player) != null) {
                f11.addListener(oVar);
            }
            com.xx.blbl.player.PlaybackController eVar = this.controller;
            PlaybackReloadSnapshot reload = null;
            if (reloadSession != null) {
                VideoModel reloadModel = eVar.currentVideo;
                if (matchesActiveReloadSourceGeneration()
                        && eVar.reloadSlot.isCurrent(reloadSession) && reloadModel != null
                        && reloadSession.snapshot().matches(reloadModel.getAid(),
                                reloadModel.getCid(), reloadModel.getEpid())) {
                    reload = prevalidatedReload != null ? prevalidatedReload : reloadSession.snapshot();
                } else {
                    eVar.failReloadSession(reloadSession, false);
                    return false;
                }
            }
            VideoModel videoModel2 = eVar.currentVideo;
            if ((videoModel2 != null ? videoModel2.getOwner() : null) == null) {
                z7 = false;
            } else {
                VideoModel videoModel3 = eVar.currentVideo;
                if (TextUtils.isEmpty((videoModel3 == null || (owner = videoModel3.getOwner()) == null) ? null : owner.getMid())) {
                    z7 = false;
                } else {
                    z7 = true;
                }
            }
            if (isAdded() && (myPlayerView9 = this.playerView) != null) {
                myPlayerView9.setShowHideOwnerInfo(z7);
            }
            ArrayList<Integer> accept_quality = info.getAccept_quality();
            // Rebuild the audio and codec menus from this response only, for every accept_quality
            // shape: an empty list or a DURL response must replace the previous episode's entries
            // instead of leaving tracks on screen that this stream does not carry.
            arrayList = new ArrayList();
            dash = info.getDash();
            audio = dash != null ? dash.getAudio() : null;
            if (audio != null) {
                z13 = false;
                for (DashMediaModel audioTrack : audio) {
                    // A null entry or a track without a base/backup URL is not a
                    // selectable audio quality: offering it would later install an
                    // empty source (or crash in the selector).
                    if (QualitySelection.firstPlayableUrl(audioTrack) == null) {
                        continue;
                    }
                    for (AudioQuality audioQuality : AudioQuality.values()) {
                        if (audioQuality.getCode() == audioTrack.getId()) {
                            arrayList.add(audioQuality);
                        }
                        if (audioQuality.getCode() == eVar.defaultAudioQuality.getCode() && !z13) {
                            eVar.selectedAudioQuality = audioQuality;
                            z13 = true;
                        }
                    }
                }
            }
            dash2 = info.getDash();
            if (dash2 != null && dash2.getDolby() != null
                    && DashAudioSelector.hasPlayableTrack(dash2.getDolby().getAudio())) {
                arrayList.add(AudioQuality.DolbyAtoms);
            }
            dash3 = info.getDash();
            if (dash3 != null && dash3.getFlac() != null
                    && QualitySelection.firstPlayableUrl(dash3.getFlac().getAudio()) != null) {
                arrayList.add(AudioQuality.Lossless);
            }
            eVar.availableAudioQualities = arrayList;
            myPlayerView = this.playerView;
            if (myPlayerView != null) {
                myPlayerView.setAudiosSelect(arrayList);
            }
            dash4 = info.getDash();
            video = dash4 != null ? dash4.getVideo() : null;
            arrayList2 = video != null ? QualitySelection.availableCodecs(video)
                    : new ArrayList<VideoCodecEnum>();
            eVar.availableVideoCodecs = arrayList2;
            myPlayerView2 = this.playerView;
            if (myPlayerView2 != null) {
                myPlayerView2.setVideoCodec(arrayList2);
            }
            // Rebuild the quality menu from this response only. accept_quality is what the server
            // allows requesting, so it stays visible even when this response carried only a
            // lower DASH track; without any tier information the menu is cleared so the previous
            // episode's options cannot linger.
            videoMenu = QualitySelection.menu(accept_quality, video);
            eVar.availableVideoQualities.clear();
            eVar.availableVideoQualities.addAll(videoMenu);
            // The selector below must target the tier this response was fetched for, not the
            // closest entry the accept menu happens to offer. The two can differ: a response
            // fetched for 1080P can carry the 1080P DASH track while accept_quality only lists
            // 720P, and rewriting the request to the menu tier would install the lower track
            // that is also present. A normal response was requested with k0; a manual reload
            // asks for the tier recorded in its snapshot, falling back to k0 only when the
            // snapshot has none.
            VideoQuality requestQuality = reload != null
                    ? PlaybackReloadPolicy.requestQuality(reload, eVar.requestedVideoQuality)
                    : eVar.requestedVideoQuality;
            if (requestQuality == null) {
                requestQuality = eVar.selectedVideoQuality;
            }
            if (requestQuality != null) {
                eVar.selectedVideoQuality = requestQuality;
            }
            if (!videoMenu.isEmpty()) {
                // Menu position only: the nearest offered tier to the request, never a new
                // request. Keeping the two apart is what lets the request stay 1080P while the
                // menu still offers (and highlights) 720P.
                videoRequestCode = requestQuality != null ? requestQuality.getCode() : -1;
                videoRequested = QualitySelection.select(videoMenu, videoRequestCode);
                eVar.selectedQualityIndex = videoRequested != null ? videoMenu.indexOf(videoRequested) : 0;
                if (eVar.selectedQualityIndex < 0) {
                    eVar.selectedQualityIndex = 0;
                }
            } else {
                eVar.selectedQualityIndex = 0;
            }
            myPlayerView = this.playerView;
            if (myPlayerView != null) {
                myPlayerView.setQualities(videoMenu);
            }
            if (reload != null) {
                VideoCodecEnum keepCodec = PlaybackReloadPolicy.codec(eVar.availableVideoCodecs, reload);
                if (keepCodec != null) {
                    eVar.preferredVideoCodec = keepCodec;
                }
                AudioQuality keepAudio = PlaybackReloadPolicy.audio(eVar.availableAudioQualities, reload);
                if (keepAudio != null) {
                    eVar.selectedAudioQuality = keepAudio;
                    eVar.defaultAudioQuality = keepAudio;
                }
            }
            List list = eVar.dashVideos;
            int targetQn = eVar.selectedVideoQuality != null ? eVar.selectedVideoQuality.getCode() : -1;
            DashVideoSelector.Selection selection = DashVideoSelector.select(list, targetQn,
                    eVar.preferredVideoCodec, eVar.fallbackVideoCodec);
            if (selection.codec != null) {
                eVar.preferredVideoCodec = selection.codec;
            }
            VideoCodecEnum actualVideoCodec = selection.actualCodec;
            dashMediaModel = selection.media;
            String selectedVideoUrl = selection.url;
            String str = "";
            String strE = null;
            MediaSource abstractC0942aB = null;
            this.currentVideoCandidates = java.util.Collections.emptyList();
            this.currentAudioCandidates = java.util.Collections.emptyList();
            this.currentMirrorOffset = 0;
            cancelArmedSkipMessage();
            cancelSkipAudioFade();
            if (this.playerView != null) {
                this.playerView.setSeamlessSkipActive(false);
            }
            if (dashMediaModel != null) {
                str = selectedVideoUrl != null
                        ? selectedVideoUrl
                        : QualitySelection.firstPlayableUrl(dashMediaModel);
                kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(str, "get(...)");
                java.util.List<String> videoCandidates = com.xx.blbl.playback.PlaybackCdn.candidateUrls(dashMediaModel);
                if (videoCandidates.isEmpty() || !videoCandidates.get(0).equals(str)) {
                    videoCandidates = new java.util.ArrayList<>(videoCandidates);
                    videoCandidates.remove(str);
                    videoCandidates.add(0, str);
                }
                strE = eVar.selectDashAudioUrl();
                java.util.List<String> audioCandidates = strE != null
                        ? eVar.audioCandidateUrls(strE)
                        : java.util.Collections.<String>emptyList();
                java.util.List<String> orderedVideo = orderVodCandidates(videoCandidates, strE);
                java.util.List<String> orderedAudio = orderVodCandidates(audioCandidates,
                        orderedVideo.isEmpty() ? str : orderedVideo.get(0));
                this.currentVideoCandidates = orderedVideo;
                this.currentAudioCandidates = orderedAudio;
                resetSkipPrefetchForTracks(
                        sidxRangeOf(dashMediaModel),
                        strE != null ? sidxRangeOf(eVar.findDashAudioModel(strE)) : null);
                resetVodRouteTracking();
                this.vodRouteObservedVideoUrl = null;
                this.vodRouteObservedAudioUrl = null;
                int expectedGeneration = nextVodOpenGeneration();
                abstractC0942aB = BbllMediaSources.vodSource(videoRequestHeaders(), orderedVideo,
                        vodOpenedListener(false, expectedGeneration),
                        this.skipPrefetchCache, this.currentVideoPrefetchKey);
                kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(abstractC0942aB, "createMediaSource(...)");
                com.xx.blbl.playback.diagnostics.AppFileLog.info("PLAY",
                        "T4_TRACK_SELECT targetQn=" + targetQn
                                + " actualQn=" + dashMediaModel.getId()
                                + " codec=" + actualVideoCodec
                                + " bwKbps=" + (dashMediaModel.getBandwidth() / 1000)
                                + " size=" + dashMediaModel.getWidth() + "x" + dashMediaModel.getHeight()
                                + " vHost=" + com.xx.blbl.playback.diagnostics.AppFileLog.hostOf(str)
                                + " vCands=" + videoCandidates.size()
                                + " aHost=" + com.xx.blbl.playback.diagnostics.AppFileLog.hostOf(strE));
            } else {
                resetSkipPrefetchForTracks(null, null);
            }
            boolean hasSegments = eVar.durlSegments != null;
            DashPlaybackFlow.Plan plan = DashPlaybackFlow.plan(
                    dashMediaModel != null,
                    strE != null,
                    hasSegments,
                    hasSegments && eVar.durlSegments.isEmpty(),
                    this.player != null,
                    eVar.resumePositionMs != 0,
                    eVar.isInteractiveVideo);
            boolean isAutoRecoveryReload = reload != null && this.autoReloadPending;
            boolean livePlayWhenReadyBeforeSwap = this.player != null && this.player.getPlayWhenReady();
            boolean seamlessRebuild = reload != null && this.seamlessDecoderRebuildPending;
            boolean errorRecoveryRebuild = reload != null && this.errorRecoveryReloadPending;
            PlaybackReloadSnapshot effectiveReload = reload;
            boolean directResumeApplied = false;
            boolean directReloadApplied = false;
            long directStartPosMs = -1L;
            if (isAutoRecoveryReload
                    && plan.source != DashPlaybackFlow.Source.NONE
                    && this.player != null) {
                // Target position and speed were captured once and validated in
                // canSafelyInstallReload() before PlaybackController.applyReload mutated
                // controller tracks; install that exact validated snapshot without a second
                // racy read of the live player.
                if (plan.source == DashPlaybackFlow.Source.MERGED
                        || plan.source == DashPlaybackFlow.Source.VIDEO_ONLY) {
                    long candidateStartPosMs = effectiveReload.absolutePositionMs() >= 0L
                            ? effectiveReload.absolutePositionMs()
                            : (effectiveReload.windowIndex() == 0 ? Math.max(0L, effectiveReload.positionMs()) : -1L);
                    if (candidateStartPosMs >= 0L) {
                        directStartPosMs = candidateStartPosMs;
                        directReloadApplied = true;
                    }
                }
                if ((seamlessRebuild || errorRecoveryRebuild) && this.playerView != null) {
                    this.playerView.setSeamlessRebuildActive(true);
                }
            } else if (reload == null && plan.resume
                    && eVar.resumePositionMs > 0L
                    && com.xx.blbl.playback.media3.PlaybackRuntimeConfig.useDirectStartPosition()) {
                directStartPosMs = eVar.resumePositionMs;
            }
            if (plan.source != DashPlaybackFlow.Source.NONE
                    && this.installedHeartbeatVideo != null
                    && !sameHeartbeatVisit(this.installedHeartbeatVideo, eVar.currentVideo)) {
                flushPlayHeartbeatBeforeExitOrSwitch();
            }
            if (plan.source != DashPlaybackFlow.Source.NONE && this.playerView != null) {
                // Explicitly release any active temporary 2x/3x speed hold at the swap so the
                // view's hold state and pill indicator never remain active after the swapped
                // stream applies the underlying base speed.
                this.playerView.releaseTempSpeed();
            }
            if (plan.source == DashPlaybackFlow.Source.MERGED) {
                MediaSource abstractC0942aB2 = BbllMediaSources.vodSource(
                        videoRequestHeaders(), this.currentAudioCandidates,
                        vodOpenedListener(true, nextVodOpenGeneration()),
                        this.skipPrefetchCache, this.currentAudioPrefetchKey);
                kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(abstractC0942aB2, "createMediaSource(...)");
                ExoPlayer player = this.player;
                if (player != null) {
                    MediaSource merged = BbllMediaSources.merge(abstractC0942aB, abstractC0942aB2);
                    com.xx.blbl.playback.diagnostics.AppFileLog.markPrepareStart(
                            "source=MERGED directStartMs=" + directStartPosMs + " resumeMs=" + eVar.resumePositionMs);
                    stopPlayerToReleaseDecoder(player);
                    if (directStartPosMs >= 0L) {
                        player.setMediaSource(merged, directStartPosMs);
                        directResumeApplied = true;
                    } else {
                        player.setMediaSource(merged);
                    }
                    player.prepare();
                }
            } else if (plan.source == DashPlaybackFlow.Source.VIDEO_ONLY) {
                ExoPlayer player = this.player;
                if (player != null) {
                    com.xx.blbl.playback.diagnostics.AppFileLog.markPrepareStart(
                            "source=VIDEO_ONLY directStartMs=" + directStartPosMs + " resumeMs=" + eVar.resumePositionMs);
                    stopPlayerToReleaseDecoder(player);
                    if (directStartPosMs >= 0L) {
                        player.setMediaSource(abstractC0942aB, directStartPosMs);
                        directResumeApplied = true;
                    } else {
                        player.setMediaSource(abstractC0942aB);
                    }
                    player.prepare();
                }
            } else if (plan.source == DashPlaybackFlow.Source.SEGMENTS) {
                ArrayList arrayList5 = eVar.durlSegments;
                ArrayList arrayList6 = new ArrayList();
                for (Iterator it8 = arrayList5.iterator(); it8.hasNext();) {
                    VideoSegmentModel videoSegmentModel = (VideoSegmentModel) it8.next();
                    java.util.List<String> segUrls = com.xx.blbl.playback.PlaybackCdn.candidateUrls(videoSegmentModel);
                    MediaSource abstractC0942aB3 = segUrls.isEmpty()
                            ? BbllMediaSources.vodSource(videoRequestHeaders(), videoSegmentModel.getUrl())
                            : BbllMediaSources.vodSource(videoRequestHeaders(), segUrls,
                                    vodOpenedListener(false, nextVodOpenGeneration()));
                    kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(abstractC0942aB3, "createMediaSource(...)");
                    arrayList6.add(BbllMediaSources.clipSegment(abstractC0942aB3, videoSegmentModel.getLength()));
                }
                MediaSource[] abstractC0942aArr = (MediaSource[]) arrayList6.toArray(new MediaSource[0]);
                MediaSource c0958q = BbllMediaSources.concatenate(Arrays.asList(abstractC0942aArr));
                ExoPlayer player = this.player;
                if (player != null) {
                    com.xx.blbl.playback.diagnostics.AppFileLog.markPrepareStart(
                            "source=SEGMENTS count=" + arrayList6.size() + " resumeMs=" + eVar.resumePositionMs);
                    stopPlayerToReleaseDecoder(player);
                    player.setMediaSource(c0958q);
                    player.prepare();
                }
                MyPlayerView myPlayerView13 = this.playerView;
                if (myPlayerView13 != null) {
                    myPlayerView13.setShowMultiWindowTimeBar(true);
                }
            }
            // The tier shown must describe the installed source, not the request: a DURL answer can
            // serve a lower tier than the one asked for (or than a stale menu item offered), and a
            // response without a usable tier names none. Reporting the request would claim a tier
            // that is not on screen, so nothing is shown until the response names one.
            boolean installed = plan.source != DashPlaybackFlow.Source.NONE && this.player != null;
            VideoQuality servedQuality = QualitySelection.qualityFor(info.getQuality());
            VideoQuality installedQuality = installed ? QualitySelection.displayedQuality(
                    plan.source, selection.quality, servedQuality) : null;
            if (installed) {
                eVar.playbackVideo.record(selection, servedQuality,
                        plan.source != DashPlaybackFlow.Source.SEGMENTS);
                this.currentSourceHasAudioTrack = plan.source == DashPlaybackFlow.Source.MERGED
                        || plan.source == DashPlaybackFlow.Source.SEGMENTS;
                this.audioController.setVolumeInfo(info.getVolume());
                if (!this.currentSourceHasAudioTrack && this.audioController.isAudioOnly()) {
                    this.audioController.setAudioOnly(false);
                }
                syncAudioOnlyOverlay();
                refreshAudioSummaryOnMenu();
                long installNow = android.os.SystemClock.elapsedRealtime();
                this.installedWindowDurationsMs = installedLayout(plan.source, eVar.durlSegments);
                recordInstalledVodSource(eVar.currentVideo);
                if (this.autoReloadPending && reload != null) {
                    boolean wasSeamless = this.seamlessDecoderRebuildPending;
                    this.activeReloadSourceGeneration = -1;
                    cancelPendingErrorRecovery();
                    this.autoReloadPending = false;
                    this.seamlessDecoderRebuildPending = false;
                    int remainingCandidates = Math.max(0, this.currentVideoCandidates.size() - 1);
                    this.stallWatchdog.onAutoRebuildInstalled(installNow, remainingCandidates);
                    this.vodErrorRecovery.onSourceInstalled(installNow, remainingCandidates);
                    if (wasSeamless) {
                        this.decoderHealthWatchdog.onRebuildInstalled(installNow);
                    } else {
                        this.decoderHealthWatchdog.onDiscontinuity(installNow);
                    }
                } else {
                    if (reload == null) {
                        eVar.settleOrdinaryRequest();
                        eVar.reloadSlot.cancel();
                    }
                    this.activeReloadSourceGeneration = -1;
                    cancelPendingErrorRecovery();
                    this.autoReloadPending = false;
                    this.seamlessDecoderRebuildPending = false;
                    this.stallWatchdog.onNewTitleInstalled(installNow, false,
                            this.currentVideoCandidates.size());
                    this.decoderHealthWatchdog.onNewTitleInstalled(installNow, false);
                    this.vodErrorRecovery.onNewTitleInstalled(installNow, false,
                            this.currentVideoCandidates.size());
                }
            }
            // A manual reload must not seek the old saved position first: its own
            // window+position is applied after the new source is installed, and d0
            // is left for the normal resume path instead of being rewritten here.
            if (reload == null && plan.resume) {
                if (!directResumeApplied) {
                    ExoPlayer resumePlayer = this.player;
                    if (resumePlayer != null) {
                        resumePlayer.seekTo(eVar.resumePositionMs);
                    }
                }
                eVar.resumePositionMs = 1L;
            }
            if (plan.earlyReturn) {
                if (reload != null) {
                    eVar.failReloadSession(reloadSession);
                }
                return false;
            }
            if (plan.source != DashPlaybackFlow.Source.NONE) {
                ExoPlayer startedPlayer = this.player;
                if (startedPlayer != null) {
                    if (reload != null) {
                        // Seek, speed and play/pause are restored in one step: calling
                        // play() first would briefly play a title the user left paused.
                        // The layout is the one this answer installs, so a different
                        // segmentation (or durl <-> DASH) still reaches the same title
                        // position.
                        applyReloadedPlayback(effectiveReload, installedLayout(plan.source, eVar.durlSegments),
                                directReloadApplied && directResumeApplied,
                                isAutoRecoveryReload, livePlayWhenReadyBeforeSwap);
                    } else if (!this.sleepPaused) {
                        startedPlayer.play();
                    }
                }
            }
            MyPlayerView myPlayerView4 = this.playerView;
            if (myPlayerView4 != null) {
                ExoPlayer keepPlayer = this.player;
                boolean keepAwake = keepPlayer != null && keepPlayer.getPlayWhenReady();
                myPlayerView4.setKeepScreenOn(keepAwake);
            }
            MyPlayerView myPlayerView5 = this.playerView;
            if (myPlayerView5 != null) {
                myPlayerView5.requestFocus();
            }
            float activeSpeed;
            if (reload != null) {
                activeSpeed = PlaybackReloadPolicy.speed(effectiveReload);
            } else if (!playerJustCreated && this.player != null) {
                activeSpeed = effectiveBasePlaySpeed(this.player, eVar.playbackSpeed);
            } else {
                activeSpeed = eVar.playbackSpeed;
            }
            if (reload == null && playerJustCreated && this.player != null
                    && !Float.isNaN(activeSpeed) && !Float.isInfinite(activeSpeed) && activeSpeed > 0.0f) {
                PlaybackParameters currentParams = this.player.getPlaybackParameters();
                if (Math.abs(currentParams.speed - activeSpeed) > 0.001f) {
                    this.player.setPlaybackParameters(new PlaybackParameters(activeSpeed, currentParams.pitch));
                }
            }
            eVar.playbackSpeed = activeSpeed;
            MyPlayerView myPlayerView6 = this.playerView;
            if (myPlayerView6 != null) {
                myPlayerView6.setPlaySpeed(activeSpeed);
            }
            // The rows describe the installed source even when it names no tier or codec: null
            // clears the previous episode's value (shown as unknown) instead of presenting the
            // request or the codec preference as applied. A failed install keeps the old rows.
            if (installed) {
                MyPlayerView installedView = this.playerView;
                if (isAdded() && installedView != null) {
                    installedView.selectQuality(installedQuality);
                    installedView.selectVideoCodec(actualVideoCodec);
                    // Preview thumbnails may only follow a part this response really
                    // installed. The identity is the request-time snapshot: o5.e has
                    // already rewritten the mutable VideoModel by the time an answer
                    // arrives, and a failed or superseded answer must never bind it.
                    installedView.setOnDanmakuOptionsChangedListener(() -> refreshDanmakuMaskState(this.controller.dmMaskInfo));
                    bindSeekPreview(installedView, seekPreviewRequest);
                    bindSkipSegmentsForInstalledSource(info, seekPreviewRequest);
                    bindPbpForInstalledSource(info, seekPreviewRequest);
                }
            }
            selectAudioTrackUi(eVar.defaultAudioQuality);
            if (reload != null) {
                if (plan.source != DashPlaybackFlow.Source.NONE) {
                    if (eVar.reloadSlot.complete(reloadSession)) {
                        markPlaybackReload(true);
                    }
                } else {
                    eVar.failReloadSession(reloadSession);
                }
            } else {
                // A fresh play starts the danmaku cursor and progress timer again; a
                // same-episode reload keeps both so it neither refetches segment one
                // at the current position nor drops the already loaded subtitles.
                eVar.danmakuSegmentIndex = 1;
                eVar.danmakuXmlFallbackActive = false;
                VideoModel videoModel = eVar.currentVideo;
                if (videoModel != null) {
                    eVar.network().getVideoCommentWbi(videoModel.getCid(), videoModel.getAid(), eVar.danmakuSegmentIndex, new com.xx.blbl.player.DanmakuSegmentCallback(eVar, videoModel));
                }
                Handler handler = this.mainHandler;
                Runnable cVar = this.progressUpdateTask;
                handler.removeCallbacks(cVar);
                handler.postDelayed(cVar, 100L);
            }
            if (eVar.showDebugOverlay) {
                DebugTextViewHelper debugTextViewHelper = this.debugTextHelper;
                if (debugTextViewHelper != null) {
                    debugTextViewHelper.stop();
                    this.debugTextHelper = null;
                }
                DebugTextViewHelper debugTextViewHelper2 = new DebugTextViewHelper(this.player, this.debugTextView);
                this.debugTextHelper = debugTextViewHelper2;
                String videoHost = TextUtils.isEmpty(str) ? null : Uri.parse(str).getHost();
                if (videoHost != null) {
                    debugTextViewHelper2.setVideoUrl(videoHost);
                }
                String audioHost = TextUtils.isEmpty(strE) ? null : Uri.parse(strE).getHost();
                if (audioHost != null) {
                    debugTextViewHelper2.setAudioUrl(audioHost);
                }
                debugTextViewHelper2.start();
            }
            return installed;
        }
        return false;
    }

    public final void startLivePlayback() {
        MyPlayerView myPlayerView;
        MyPlayerView myPlayerView2;
        OwnerModel owner;
        MyPlayerView myPlayerView3;
        MyPlayerView myPlayerView4;
        MyPlayerView myPlayerView5;
        MyPlayerView myPlayerView6;
        MyPlayerView myPlayerView7;
        MyPlayerView myPlayerView8;
        MyPlayerView myPlayerView9;
        MyPlayerView myPlayerView10;
        boolean z7 = false;
        cancelPbpCall();
        this.pbpSourceKey = null;
        this.currentChapters = java.util.Collections.emptyList();
        clearAiConclusionCache();
        stopDanmakuMask();
        MyPlayerView livePreviewView = this.playerView;
        if (livePreviewView != null) {
            livePreviewView.clearSeekPreview();
            livePreviewView.clearHighEnergyAndChapters();
        }
        if (isLiveViewActive() && this.controller.playbackType == 2) {
            dismissAuxDialogs();
            setRelatedButtonVisible(false);
            if (isAdded() && (myPlayerView10 = this.playerView) != null) {
                myPlayerView10.setShowHideOwnerInfo(false);
            }
            if (isAdded() && (myPlayerView9 = this.playerView) != null) {
                myPlayerView9.showSettingButton(false);
            }
            if (isAdded() && (myPlayerView8 = this.playerView) != null) {
                myPlayerView8.showHideEpisodeButton(false);
            }
            if (isAdded() && (myPlayerView7 = this.playerView) != null) {
                myPlayerView7.showHideActionButton(false);
            }
            hideSubtitleButton(false);
            if (isAdded() && (myPlayerView6 = this.playerView) != null) {
                myPlayerView6.showHideFfRe(false);
            }
            if (isAdded() && (myPlayerView5 = this.playerView) != null) {
                myPlayerView5.showHideNextPrevious(false);
            }
            setRelatedButtonVisible(false);
            if (isAdded() && (myPlayerView4 = this.playerView) != null) {
                myPlayerView4.showHideRepeatButton(false);
            }
            if (isAdded() && (myPlayerView3 = this.playerView) != null) {
                myPlayerView3.showHideLiveSettingButton(true);
                myPlayerView3.setLiveMode(true);
            }
            com.xx.blbl.player.PlaybackController eVar = this.controller;
            VideoModel videoModel = eVar.currentVideo;
            setPlayerTitle(String.valueOf(videoModel != null ? videoModel.getTitle() : null));
            VideoModel videoModel2 = eVar.currentVideo;
            setVideoMetadata(String.valueOf((videoModel2 == null || (owner = videoModel2.getOwner()) == null) ? null : owner.getName()), getString(com.xx.blbl.R.string.living), null, null);
            eVar.showBottomProgressBar = false;
            ProgressBar progressBar = this.bottomProgressBar;
            if (progressBar != null) {
                progressBar.setVisibility(8);
            }
            if (this.player == null) {
                com.xx.blbl.player.BufferPresetPreferences.applyToRuntime(AppController.accessor.get());
                Map<String, String> map = PlaybackHeaders.live(eVar.currentVideo);
                ExoPlayer f7 = BbllMediaSources.createPlayer(AppController.accessor.get(), map);
                this.player = f7;
                DiagnosticsSession.attach(f7);
                attachAudioControllerToPlayer(f7);
                MyPlayerView myPlayerView11 = this.playerView;
                if (myPlayerView11 != null) {
                    myPlayerView11.setPlayer(f7);
                }
                if (eVar.showDebugOverlay) {
                    DebugTextViewHelper debugTextViewHelper = new DebugTextViewHelper(this.player, this.debugTextView);
                    this.debugTextHelper = debugTextViewHelper;
                    debugTextViewHelper.start();
                }
            }
            PlayerExoListener liveExoListener = this.playerListener;
            if (liveExoListener != null && this.player != null) {
                this.player.removeListener(liveExoListener);
                this.player.addListener(liveExoListener);
            }
            this.currentSourceHasAudioTrack = false;
            this.audioController.setVolumeInfo(null);
            this.audioController.setAudioOnly(false);
            syncAudioOnlyOverlay();
            this.liveBehindWindowRecoveries = 0;
            clearInstalledVodSource();
            cancelPendingErrorRecovery();
            long liveNow = android.os.SystemClock.elapsedRealtime();
            this.stallWatchdog.onNewTitleInstalled(liveNow, true, 0);
            this.vodErrorRecovery.onNewTitleInstalled(liveNow, true, 0);
            String liveUrl = null;
            if (eVar.liveStreamPlan != null && eVar.liveStreamPlan.getSelectedLine() != null) {
                liveUrl = eVar.liveStreamPlan.getSelectedLine().getUrl();
            } else if (eVar.liveStreamUrls != null && !eVar.liveStreamUrls.isEmpty()) {
                liveUrl = ((LiveDUrlModel) eVar.liveStreamUrls.get(0)).getUrl();
            }
            if (liveUrl != null && !liveUrl.isEmpty()) {
                MediaSource abstractC0942aB = BbllMediaSources.source(PlaybackHeaders.live(eVar.currentVideo), liveUrl);
                kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(abstractC0942aB, "createMediaSource(...)");
                ExoPlayer f8 = this.player;
                if (f8 != null) {
                    f8.setMediaSource(abstractC0942aB);
                }
                ExoPlayer f9 = this.player;
                if (f9 != null) {
                    f9.prepare();
                }
                ExoPlayer f10 = this.player;
                if (f10 != null && !this.sleepPaused) {
                    f10.play();
                }
                MyPlayerView myPlayerView12 = this.playerView;
                if (myPlayerView12 != null) {
                    myPlayerView12.setKeepScreenOn(true);
                }
            }
            TextClock textClock = this.clockView;
            if (textClock != null) {
                textClock.setVisibility(8);
            }
            if (isAdded() && (myPlayerView2 = this.playerView) != null) {
                myPlayerView2.initDmPlayer();
            }
            if (isAdded() && (myPlayerView = this.playerView) != null) {
                myPlayerView.startDm();
            }
        }
    }

    public final boolean isIncognitoActive() {
        return this.privateSessionTouched || com.xx.blbl.player.IncognitoPreferences.isEnabled(getContext());
    }

    public final void openSkipSettingsDialog() {
        Context ctx = getContext();
        if (ctx == null) {
            return;
        }
        com.xx.blbl.player.skip.SkipSettingsDialog.show(ctx, () -> {
            if (this.playerView != null) {
                this.playerView.setSkipSummary(com.xx.blbl.player.skip.SkipPreferences.formatMenuSummary(ctx));
            }
            if (com.xx.blbl.player.skip.SkipPreferences.getSponsorBlockMode(ctx)
                    == com.xx.blbl.playback.skip.SkipSegmentTracker.MODE_OFF) {
                cancelSponsorBlockCall();
                this.skipTracker.replaceSponsorSegments(this.skipTracker.getSourceKey(),
                        java.util.Collections.emptyList());
                if (this.playerView != null) {
                    this.playerView.hideSkipPrompt();
                }
            } else {
                maybeFetchSponsorBlockForCurrentSource();
            }
            cancelArmedSkipMessage();
            publishVisibleSkipSegments();
            syncAutoSkipSchedulingForCurrentPlayer();
        });
    }

    private void cancelSponsorBlockCall() {
        this.sponsorBlockRequestGeneration++;
        com.xx.blbl.player.skip.SponsorBlockClient.RequestHandle handle = this.sponsorBlockHandle;
        this.sponsorBlockHandle = null;
        if (handle != null) {
            handle.cancel();
        }
    }

    /**
     * Feeds the lower seek bar overlay with the segments the two skip modes
     * currently allow. Official OP/ED only show while the OP/ED mode is on and
     * community kinds only while SponsorBlock is on, so switching a mode off
     * removes its bands immediately.
     */
    private void publishVisibleSkipSegments() {
        com.xx.blbl.ui.view.exoplayer.MyPlayerView view = this.playerView;
        if (view == null) {
            return;
        }
        Context ctx = getContext();
        if (ctx == null || this.controller.playbackType == 2) {
            view.clearSkipSegments();
            return;
        }
        int opEdMode = com.xx.blbl.player.skip.SkipPreferences.getOpEdMode(ctx);
        int sbMode = com.xx.blbl.player.skip.SkipPreferences.getSponsorBlockMode(ctx);
        boolean opEdEnabled = opEdMode != com.xx.blbl.playback.skip.SkipSegmentTracker.MODE_OFF;
        boolean sbEnabled = sbMode != com.xx.blbl.playback.skip.SkipSegmentTracker.MODE_OFF;
        java.util.List<com.xx.blbl.playback.skip.SkipSegment> visible = new java.util.ArrayList<>();
        for (com.xx.blbl.playback.skip.SkipSegment segment : this.skipTracker.segmentsSnapshot()) {
            if (segment == null || segment.kind == null) {
                continue;
            }
            boolean official = segment.kind.isOfficialOpEd();
            if (official ? opEdEnabled : sbEnabled) {
                visible.add(segment);
            }
        }
        long durationMs = currentTitleDurationMs(this.controller.installedPlayInfo);
        if (visible.isEmpty() || durationMs <= 0L) {
            view.clearSkipSegments();
            return;
        }
        view.setSkipSegments(visible, durationMs);
    }

    private void bindSkipSegmentsForInstalledSource(PlayInfoModel info, com.xx.blbl.ui.view.seekpreview.SeekPreviewRequestToken req) {
        VideoModel current = this.controller.currentVideo;
        com.xx.blbl.ui.view.seekpreview.SeekPreviewIdentity ident = req != null ? req.identity() : null;
        long aid = ident != null ? ident.aid() : (current != null ? current.getAid() : 0L);
        long cid = ident != null ? ident.cid() : (current != null ? current.getCid() : 0L);
        long epid = current != null ? current.getEpid() : 0L;
        String bvid = (ident != null && ident.bvid() != null && !ident.bvid().isEmpty())
                ? ident.bvid() : (current != null ? current.getBvid() : "");
        String sourceKey = this.controller.playbackType + ":" + aid + ":" + cid + ":" + epid;
        boolean sameSource = sourceKey.equals(this.skipTracker.getSourceKey());
        java.util.List<com.xx.blbl.playback.skip.SkipSegment> clips =
                com.xx.blbl.player.skip.SkipSegmentParser.fromClipInfoList(
                        info != null ? info.getClip_info_list() : null);
        this.skipTracker.bindSource(sourceKey, clips);
        if (!sameSource) {
            cancelSponsorBlockCall();
            cancelArmedSkipMessage();
            if (this.playerView != null) {
                this.playerView.hideSkipPrompt();
                this.playerView.hideAutoSkipBadge();
            }
        }
        if (this.controller.playbackType == 0 && bvid != null && !bvid.isEmpty()) {
            maybeFetchSponsorBlock(sourceKey, bvid, cid);
        }
        publishVisibleSkipSegments();
        syncAutoSkipSchedulingForCurrentPlayer();
    }

    private void maybeFetchSponsorBlockForCurrentSource() {
        VideoModel current = this.controller.currentVideo;
        if (this.controller.playbackType != 0 || current == null) {
            return;
        }
        String key = this.skipTracker.getSourceKey();
        if (key == null || key.isEmpty()) {
            return;
        }
        maybeFetchSponsorBlock(key, current.getBvid(), current.getCid());
    }

    private void maybeFetchSponsorBlock(final String expectedSourceKey, String bvid, long cid) {
        Context ctx = getContext();
        if (ctx == null || com.xx.blbl.player.skip.SkipPreferences.getSponsorBlockMode(ctx)
                == com.xx.blbl.playback.skip.SkipSegmentTracker.MODE_OFF) {
            return;
        }
        cancelSponsorBlockCall();
        final int generation = this.sponsorBlockRequestGeneration;
        String serverUrl = com.xx.blbl.player.skip.SkipPreferences.getSponsorBlockServerUrl(ctx);
        this.sponsorBlockHandle = com.xx.blbl.player.skip.SponsorBlockClient.fetch(
                bvid, cid, serverUrl, segments -> {
                    this.mainHandler.post(() -> {
                        if (!isAdded()
                                || generation != this.sponsorBlockRequestGeneration
                                || !expectedSourceKey.equals(this.skipTracker.getSourceKey())) {
                            return;
                        }
                        this.sponsorBlockHandle = null;
                        if (this.skipTracker.replaceSponsorSegments(expectedSourceKey, segments)) {
                            cancelArmedSkipMessage();
                            publishVisibleSkipSegments();
                            syncAutoSkipSchedulingForCurrentPlayer();
                        }
                    });
                });
    }

    private static String sidxRangeOf(com.xx.blbl.model.player.DashMediaModel media) {
        if (media == null || media.getSegment_base() == null) {
            return null;
        }
        String range = media.getSegment_base().getIndex_range();
        return (range == null || range.trim().isEmpty()) ? null : range.trim();
    }

    private void resetSkipPrefetchForTracks(String videoSidxRange, String audioSidxRange) {
        this.skipPrefetchTrackGeneration = this.skipSegmentPrefetcher.resetForNewSource();
        this.currentVideoSidxRange = (videoSidxRange != null && !videoSidxRange.isEmpty())
                ? videoSidxRange : null;
        this.currentAudioSidxRange = (audioSidxRange != null && !audioSidxRange.isEmpty())
                ? audioSidxRange : null;
        this.currentVideoPrefetchKey = this.currentVideoSidxRange != null
                ? ("v:" + this.skipPrefetchTrackGeneration) : null;
        this.currentAudioPrefetchKey = this.currentAudioSidxRange != null
                ? ("a:" + this.skipPrefetchTrackGeneration) : null;
    }

    private void cancelArmedSkipMessage() {
        this.skipMessageGeneration++;
        androidx.media3.exoplayer.PlayerMessage msg = this.armedSkipMessage;
        this.armedSkipMessage = null;
        this.armedSkipSegmentId = null;
        this.armedSkipTriggerMs = -1L;
        if (msg != null) {
            try {
                msg.cancel();
            } catch (Throwable ignored) {
            }
        }
    }

    private void cancelSkipAudioFade() {
        this.seamlessSkipPending = false;
        this.seamlessSkipSawBuffering = false;
        this.mainHandler.removeCallbacks(this.skipAudioFadeSettleTask);
        this.mainHandler.removeCallbacks(this.skipAudioFadeStep2);
        this.mainHandler.removeCallbacks(this.skipAudioFadeStep3);
        this.mainHandler.removeCallbacks(this.skipAudioFadeSafetyTask);
        this.audioController.setTransientGainScale(1.0f);
    }

    private void finishSeamlessSkipTransition() {
        if (!this.seamlessSkipPending) {
            return;
        }
        this.seamlessSkipPending = false;
        this.seamlessSkipSawBuffering = false;
        this.mainHandler.removeCallbacks(this.skipAudioFadeSettleTask);
        this.mainHandler.removeCallbacks(this.skipAudioFadeSafetyTask);
        if (this.playerView != null) {
            this.playerView.setSeamlessSkipActive(false);
        }
        this.mainHandler.removeCallbacks(this.skipAudioFadeStep2);
        this.mainHandler.removeCallbacks(this.skipAudioFadeStep3);
        this.audioController.setTransientGainScale(0.25f);
        this.mainHandler.postDelayed(this.skipAudioFadeStep2, 25L);
        this.mainHandler.postDelayed(this.skipAudioFadeStep3, 55L);
    }

    private void performSeamlessAutoSkip(
            ExoPlayer player,
            long[] durations,
            com.xx.blbl.playback.skip.SkipSegment seg,
            Context ctx) {
        cancelArmedSkipMessage();
        this.mainHandler.removeCallbacks(this.skipAudioFadeSettleTask);
        this.mainHandler.removeCallbacks(this.skipAudioFadeStep2);
        this.mainHandler.removeCallbacks(this.skipAudioFadeStep3);
        this.mainHandler.removeCallbacks(this.skipAudioFadeSafetyTask);
        this.seamlessSkipPending = true;
        this.seamlessSkipSawBuffering = false;
        if (this.playerView != null) {
            this.playerView.hideSkipPrompt();
            this.playerView.setSeamlessSkipActive(true);
        }
        this.audioController.setTransientGainScale(0.0f);
        this.mainHandler.postDelayed(this.skipAudioFadeSettleTask, SKIP_AUDIO_FADE_SETTLE_MS);
        this.mainHandler.postDelayed(this.skipAudioFadeSafetyTask, SKIP_AUDIO_FADE_SAFETY_MS);
        this.performingSeamlessAutoSkip = true;
        try {
            seekToTitlePosition(player, durations, seg.endMs);
        } finally {
            this.performingSeamlessAutoSkip = false;
        }
        if (this.playerView != null) {
            this.playerView.showAutoSkipBadge(
                    getString(com.xx.blbl.R.string.skip_auto_toast, skipKindLabel(ctx, seg.kind)));
        }
        syncAutoSkipSchedulingForCurrentPlayer();
    }

    private void syncAutoSkipSchedulingForCurrentPlayer() {
        ExoPlayer player = this.player;
        Context ctx = getContext();
        if (player == null || ctx == null
                || this.controller.playbackType == 2
                || this.controller.isInteractiveVideo) {
            cancelArmedSkipMessage();
            return;
        }
        int opEdMode = com.xx.blbl.player.skip.SkipPreferences.getOpEdMode(ctx);
        int sbMode = com.xx.blbl.player.skip.SkipPreferences.getSponsorBlockMode(ctx);
        if (opEdMode != com.xx.blbl.playback.skip.SkipSegmentTracker.MODE_AUTO
                && sbMode != com.xx.blbl.playback.skip.SkipSegmentTracker.MODE_AUTO) {
            cancelArmedSkipMessage();
            return;
        }
        long[] durations = windowDurations(player.getCurrentTimeline());
        long titlePosMs = PlaybackReloadPolicy.absolutePosition(
                durations, player.getCurrentMediaItemIndex(), Math.max(0L, player.getContentPosition()));
        long totalDurationMs = totalDurationFromWindows(durations, player);
        syncArmedAutoSkipMessage(player, durations, titlePosMs, totalDurationMs, opEdMode, sbMode);
        maybePrefetchUpcomingAutoSkip(player, titlePosMs, totalDurationMs, opEdMode, sbMode);
    }

    private static long totalDurationFromWindows(long[] durations, ExoPlayer player) {
        long totalDurationMs = 0L;
        if (durations != null) {
            for (long d : durations) {
                if (d > 0L) {
                    totalDurationMs += d;
                }
            }
        }
        if (totalDurationMs <= 0L && player != null) {
            totalDurationMs = Math.max(0L, player.getDuration());
        }
        return totalDurationMs;
    }

    private void syncArmedAutoSkipMessage(
            ExoPlayer player,
            long[] durations,
            long titlePosMs,
            long totalDurationMs,
            int opEdMode,
            int sbMode) {
        com.xx.blbl.playback.skip.SkipSegment next =
                this.skipTracker.findNextAutoSkip(titlePosMs, totalDurationMs, opEdMode, sbMode);
        if (next == null) {
            cancelArmedSkipMessage();
            return;
        }
        long triggerTitleMs = Math.max(titlePosMs + 1L, next.startMs - SKIP_PRE_TRIGGER_LEAD_MS);
        if (next.id.equals(this.armedSkipSegmentId)
                && this.armedSkipMessage != null
                && this.armedSkipTriggerMs >= next.startMs - SKIP_PRE_TRIGGER_LEAD_MS
                && titlePosMs <= this.armedSkipTriggerMs + 500L) {
            return;
        }
        int mediaItemCount = player.getMediaItemCount();
        int targetWindow = 0;
        long targetWindowPosMs = triggerTitleMs;
        if (mediaItemCount > 1) {
            if (durations == null || durations.length != mediaItemCount) {
                cancelArmedSkipMessage();
                return;
            }
            long remaining = triggerTitleMs;
            int idx = 0;
            while (idx < durations.length - 1) {
                if (durations[idx] <= 0L) {
                    cancelArmedSkipMessage();
                    return;
                }
                if (remaining < durations[idx]) {
                    break;
                }
                remaining -= durations[idx];
                idx++;
            }
            targetWindow = idx;
            targetWindowPosMs = Math.max(0L, remaining);
        }
        cancelArmedSkipMessage();
        final int expectedGeneration = this.skipMessageGeneration;
        final String expectedSourceKey = this.skipTracker.getSourceKey();
        final com.xx.blbl.playback.skip.SkipSegment targetSeg = next;
        try {
            androidx.media3.exoplayer.PlayerMessage msg = player.createMessage((messageType, payload) -> {
                Context ctx = getContext();
                ExoPlayer cur = this.player;
                if (!isAdded() || ctx == null || cur == null
                        || this.controller.playbackType == 2
                        || this.controller.isInteractiveVideo
                        || expectedGeneration != this.skipMessageGeneration
                        || !expectedSourceKey.equals(this.skipTracker.getSourceKey())
                        || this.skipTracker.isHandled(targetSeg.id)) {
                    return;
                }
                int curMode = targetSeg.kind.isOfficialOpEd()
                        ? com.xx.blbl.player.skip.SkipPreferences.getOpEdMode(ctx)
                        : com.xx.blbl.player.skip.SkipPreferences.getSponsorBlockMode(ctx);
                if (curMode != com.xx.blbl.playback.skip.SkipSegmentTracker.MODE_AUTO) {
                    return;
                }
                long[] curDurations = windowDurations(cur.getCurrentTimeline());
                long curTitlePosMs = PlaybackReloadPolicy.absolutePosition(
                        curDurations, cur.getCurrentMediaItemIndex(), Math.max(0L, cur.getContentPosition()));
                long curTotalMs = totalDurationFromWindows(curDurations, cur);
                long effectiveEnd = curTotalMs > 0L ? Math.min(targetSeg.endMs, curTotalMs) : targetSeg.endMs;
                if (curTitlePosMs < targetSeg.startMs - 500L || curTitlePosMs >= effectiveEnd - 300L) {
                    syncAutoSkipSchedulingForCurrentPlayer();
                    return;
                }
                this.armedSkipMessage = null;
                this.armedSkipSegmentId = null;
                this.armedSkipTriggerMs = -1L;
                this.skipTracker.markHandled(targetSeg.id);
                performSeamlessAutoSkip(cur, curDurations, targetSeg, ctx);
            });
            if (msg == null) {
                return;
            }
            msg.setLooper(Looper.getMainLooper());
            msg.setPosition(targetWindow, targetWindowPosMs);
            msg.setDeleteAfterDelivery(true);
            msg.send();
            this.armedSkipMessage = msg;
            this.armedSkipSegmentId = next.id;
            this.armedSkipTriggerMs = triggerTitleMs;
        } catch (Throwable ignored) {
            this.armedSkipMessage = null;
            this.armedSkipSegmentId = null;
            this.armedSkipTriggerMs = -1L;
        }
    }

    private void maybePrefetchUpcomingAutoSkip(
            ExoPlayer player,
            long titlePosMs,
            long totalDurationMs,
            int opEdMode,
            int sbMode) {
        if (this.currentVideoPrefetchKey == null && this.currentAudioPrefetchKey == null) {
            return;
        }
        float speed = 1.0f;
        try {
            if (player.getPlaybackParameters() != null && player.getPlaybackParameters().speed > 0.0f) {
                speed = Math.max(1.0f, player.getPlaybackParameters().speed);
            }
        } catch (Throwable ignored) {
        }
        long leadMs = Math.min(SKIP_PREFETCH_MAX_LEAD_MS, (long) (SKIP_PREFETCH_BASE_LEAD_MS * speed));
        com.xx.blbl.playback.skip.SkipSegment upcoming =
                this.skipTracker.findUpcomingAutoSkipWithin(titlePosMs, totalDurationMs, opEdMode, sbMode, leadMs);
        if (upcoming == null) {
            return;
        }
        java.util.Map<String, String> headers = videoRequestHeaders();
        com.xx.blbl.playback.media3.SkipSegmentPrefetcher.TrackSpec videoSpec =
                (this.currentVideoPrefetchKey != null
                        && this.currentVideoSidxRange != null
                        && this.currentVideoCandidates != null
                        && !this.currentVideoCandidates.isEmpty())
                        ? new com.xx.blbl.playback.media3.SkipSegmentPrefetcher.TrackSpec(
                                this.currentVideoPrefetchKey,
                                this.currentVideoCandidates,
                                this.currentVideoSidxRange,
                                headers,
                                com.xx.blbl.playback.media3.SkipSegmentPrefetcher.DEFAULT_VIDEO_MAX_BYTES)
                        : null;
        com.xx.blbl.playback.media3.SkipSegmentPrefetcher.TrackSpec audioSpec =
                (this.currentAudioPrefetchKey != null
                        && this.currentAudioSidxRange != null
                        && this.currentAudioCandidates != null
                        && !this.currentAudioCandidates.isEmpty())
                        ? new com.xx.blbl.playback.media3.SkipSegmentPrefetcher.TrackSpec(
                                this.currentAudioPrefetchKey,
                                this.currentAudioCandidates,
                                this.currentAudioSidxRange,
                                headers,
                                com.xx.blbl.playback.media3.SkipSegmentPrefetcher.DEFAULT_AUDIO_MAX_BYTES)
                        : null;
        if (videoSpec == null && audioSpec == null) {
            return;
        }
        this.skipSegmentPrefetcher.prefetchSegment(
                this.skipPrefetchTrackGeneration,
                upcoming.id,
                upcoming.endMs,
                com.xx.blbl.playback.media3.SkipSegmentPrefetcher.DEFAULT_PREFETCH_WINDOW_MS,
                videoSpec,
                audioSpec);
    }

    private void evaluateSkipSegments(ExoPlayer player) {
        Context ctx = getContext();
        if (ctx == null || this.controller.playbackType == 2 || this.controller.isInteractiveVideo) {
            // Live/interactive content has no timed skip ranges: hide any bands a
            // previous VOD title left behind.
            cancelArmedSkipMessage();
            if (this.playerView != null) {
                this.playerView.clearSkipSegments();
            }
            return;
        }
        int opEdMode = com.xx.blbl.player.skip.SkipPreferences.getOpEdMode(ctx);
        int sbMode = com.xx.blbl.player.skip.SkipPreferences.getSponsorBlockMode(ctx);
        if (opEdMode == com.xx.blbl.playback.skip.SkipSegmentTracker.MODE_OFF
                && sbMode == com.xx.blbl.playback.skip.SkipSegmentTracker.MODE_OFF) {
            cancelArmedSkipMessage();
            if (this.playerView != null && this.playerView.isSkipPromptVisible()) {
                this.playerView.hideSkipPrompt();
            }
            return;
        }
        long[] durations = windowDurations(player.getCurrentTimeline());
        long titlePosMs = PlaybackReloadPolicy.absolutePosition(
                durations, player.getCurrentMediaItemIndex(), Math.max(0L, player.getContentPosition()));
        long totalDurationMs = totalDurationFromWindows(durations, player);
        com.xx.blbl.playback.skip.SkipSegmentTracker.Decision decision =
                this.skipTracker.evaluate(titlePosMs, totalDurationMs, opEdMode, sbMode);
        if (decision.type == com.xx.blbl.playback.skip.SkipSegmentTracker.DecisionType.AUTO_SKIP && decision.segment != null) {
            performSeamlessAutoSkip(player, durations, decision.segment, ctx);
        } else if (decision.type == com.xx.blbl.playback.skip.SkipSegmentTracker.DecisionType.SHOW_PROMPT && decision.segment != null) {
            final com.xx.blbl.playback.skip.SkipSegment seg = decision.segment;
            final String label = skipKindLabel(ctx, seg.kind);
            if (this.playerView != null) {
                this.playerView.showSkipPrompt(
                        getString(com.xx.blbl.R.string.skip_prompt_action, label),
                        () -> {
                            this.skipTracker.markHandled(seg.id);
                            ExoPlayer cur = this.player;
                            if (cur != null) {
                                seekToTitlePosition(cur, windowDurations(cur.getCurrentTimeline()), seg.endMs);
                            }
                            Context c = getContext();
                            if (c != null) {
                                com.xx.blbl.ui.view.InAppToast.show(c,
                                        getString(com.xx.blbl.R.string.skip_manual_toast, label), 0);
                            }
                        },
                        () -> this.skipTracker.markHandled(seg.id));
            }
        } else if (decision.type == com.xx.blbl.playback.skip.SkipSegmentTracker.DecisionType.HIDE_PROMPT) {
            if (this.playerView != null) {
                this.playerView.hideSkipPrompt();
            }
        }
        syncArmedAutoSkipMessage(player, durations, titlePosMs, totalDurationMs, opEdMode, sbMode);
        maybePrefetchUpcomingAutoSkip(player, titlePosMs, totalDurationMs, opEdMode, sbMode);
    }

    private void seekToTitlePosition(ExoPlayer player, long[] durations, long targetMs) {
        long clamped = Math.max(0L, targetMs);
        // A seek breaks the "sustained advance" window used to confirm a route.
        resetVodRouteTracking();
        if (durations != null && durations.length > 1) {
            int idx = 0;
            long remaining = clamped;
            while (idx < durations.length - 1 && durations[idx] > 0L && remaining >= durations[idx]) {
                remaining -= durations[idx];
                idx++;
            }
            player.seekTo(idx, Math.max(0L, remaining));
        } else {
            player.seekTo(clamped);
        }
        if (this.playerView != null) {
            this.playerView.seekDmTo(clamped);
        }
    }

    private static String skipKindLabel(Context ctx, com.xx.blbl.playback.skip.SkipSegment.Kind kind) {
        switch (kind) {
            case OP: return ctx.getString(com.xx.blbl.R.string.skip_label_op);
            case ED: return ctx.getString(com.xx.blbl.R.string.skip_label_ed);
            case SPONSOR: return ctx.getString(com.xx.blbl.R.string.skip_label_sponsor);
            case INTRO: return ctx.getString(com.xx.blbl.R.string.skip_label_intro);
            case OUTRO: return ctx.getString(com.xx.blbl.R.string.skip_label_outro);
            case SELFPROMO: return ctx.getString(com.xx.blbl.R.string.skip_label_selfpromo);
            case INTERACTION: return ctx.getString(com.xx.blbl.R.string.skip_label_interaction);
            default: return ctx.getString(com.xx.blbl.R.string.skip_label_op);
        }
    }

    public final void openSleepTimerDialog() {
        Context ctx = getContext();
        if (ctx == null) {
            return;
        }
        com.xx.blbl.ui.dialog.SleepTimerDialog.show(ctx, this.sleepTimer.getMode(), mode -> {
            long now = android.os.SystemClock.elapsedRealtime();
            this.sleepPaused = false;
            this.sleepTimer.select(mode, now);
            this.mainHandler.removeCallbacks(this.sleepTimerTickTask);
            if (this.sleepTimer.isTimed()) {
                this.mainHandler.postDelayed(this.sleepTimerTickTask, 1000L);
            }
            updateSleepTimerMenuSummary();
        });
    }

    private void updateSleepTimerMenuSummary() {
        Context ctx = getContext();
        MyPlayerView pv = this.playerView;
        if (ctx != null && pv != null) {
            pv.setSleepTimerSummary(com.xx.blbl.ui.dialog.SleepTimerDialog.formatSummary(
                    ctx, this.sleepTimer, android.os.SystemClock.elapsedRealtime()));
        }
    }

    private void onSleepTimerTick() {
        if (!isAdded()) {
            return;
        }
        com.xx.blbl.playback.SleepTimerController.TickResult result =
                this.sleepTimer.onTick(android.os.SystemClock.elapsedRealtime());
        updateSleepTimerMenuSummary();
        Context ctx = getContext();
        if (result == com.xx.blbl.playback.SleepTimerController.TickResult.WARN_SOON) {
            if (ctx != null) {
                com.xx.blbl.ui.view.InAppToast.show(ctx, getString(com.xx.blbl.R.string.sleep_timer_warn_10s), 0);
            }
        } else if (result == com.xx.blbl.playback.SleepTimerController.TickResult.EXPIRED) {
            this.sleepPaused = true;
            if (this.playerView != null) {
                this.playerView.releaseTempSpeed();
            }
            if (this.player != null) {
                this.player.pause();
            }
            if (ctx != null) {
                com.xx.blbl.ui.view.InAppToast.show(ctx, getString(com.xx.blbl.R.string.sleep_timer_paused), 1);
            }
            return;
        }
        if (this.sleepTimer.isTimed()) {
            this.mainHandler.postDelayed(this.sleepTimerTickTask, 1000L);
        }
    }

    public final void onUserExplicitPlay() {
        this.sleepPaused = false;
    }

    public final boolean consumeSleepAfterEpisode() {
        if (!this.sleepTimer.consumeEpisodeEnd()) {
            return false;
        }
        this.sleepPaused = true;
        this.mainHandler.removeCallbacks(this.sleepTimerTickTask);
        if (this.playerView != null) {
            this.playerView.releaseTempSpeed();
        }
        if (this.player != null) {
            this.player.pause();
        }
        updateSleepTimerMenuSummary();
        Context ctx = getContext();
        if (ctx != null) {
            com.xx.blbl.ui.view.InAppToast.show(ctx, getString(com.xx.blbl.R.string.sleep_timer_episode_paused), 1);
        }
        return true;
    }

    public final void toggleIncognitoMode() {
        Context ctx = getContext();
        if (ctx == null) {
            return;
        }
        boolean enabled = com.xx.blbl.player.IncognitoPreferences.toggle(ctx);
        if (enabled) {
            this.privateSessionTouched = true;
        }
        if (this.playerView != null) {
            this.playerView.refreshDynamicSettingSummaries();
        }
        com.xx.blbl.ui.view.InAppToast.show(ctx, getString(enabled
                ? com.xx.blbl.R.string.incognito_enabled_toast
                : com.xx.blbl.R.string.incognito_disabled_toast), 0);
    }

    public final void replayCurrentFromStart() {
        this.resumeRestartDeadlineMs = 0L;
        if (this.playerView != null) {
            this.playerView.releaseTempSpeed();
            this.playerView.hideSkipPrompt();
        }
        ExoPlayer p = this.player;
        if (p != null) {
            this.stallWatchdog.onSeek(android.os.SystemClock.elapsedRealtime());
            p.seekTo(0, 0L);
            p.play();
        }
        if (this.playerView != null) {
            this.playerView.seekDmTo(0L);
            this.playerView.startDm();
        }
    }

    public final void saveEpisodeHistory() {
        if (isIncognitoActive()) {
            return;
        }
        List list;
        com.xx.blbl.player.PlaybackController eVar = this.controller;
        if (eVar.playbackType == 1 && eVar.currentVideo != null && this.player != null && (list = eVar.seasonEpisodes) != null && eVar.currentEpisodeIndex < list.size()) {
            StringBuilder sb = new StringBuilder("playEpisode|");
            VideoModel videoModel = eVar.currentVideo;
            kotlin.jvm.internal.Intrinsics.checkNotNull(videoModel);
            sb.append(videoModel.getEpid());
            sb.append('|');
            ExoPlayer f7 = this.player;
            kotlin.jvm.internal.Intrinsics.checkNotNull(f7);
            sb.append(f7.getCurrentPosition() + 1);
            sb.append('|');
            List list2 = eVar.seasonEpisodes;
            kotlin.jvm.internal.Intrinsics.checkNotNull(list2);
            sb.append(((EpisodeModel) list2.get(eVar.currentEpisodeIndex)).getTitle());
            EventBus.getDefault().post(sb.toString());
        }
        if (eVar.playbackType == 0 && eVar.currentVideo != null && this.player != null) {
            StringBuilder sb2 = new StringBuilder("playUgc|");
            VideoModel videoModel2 = eVar.currentVideo;
            kotlin.jvm.internal.Intrinsics.checkNotNull(videoModel2);
            sb2.append(videoModel2.getAid());
            sb2.append('|');
            VideoModel videoModel3 = eVar.currentVideo;
            kotlin.jvm.internal.Intrinsics.checkNotNull(videoModel3);
            sb2.append(videoModel3.getCid());
            sb2.append('|');
            ExoPlayer f8 = this.player;
            kotlin.jvm.internal.Intrinsics.checkNotNull(f8);
            sb2.append(f8.getCurrentPosition() + 1);
            EventBus.getDefault().post(sb2.toString());
        }
        flushPlayHeartbeatBeforeExitOrSwitch();
    }

    public final boolean handleBackPress() {
        if (this.exitingPlayer) {
            saveEpisodeHistory();
            return false;
        }
        if (this.playerView != null && this.playerView.dismissSkipPrompt()) {
            return true;
        }
        com.xx.blbl.player.PlaybackController eVar = this.controller;
        long nowElapsed = android.os.SystemClock.elapsedRealtime();
        boolean inResumeWindow = (this.resumeRestartDeadlineMs > 0L && nowElapsed <= this.resumeRestartDeadlineMs)
                || (System.currentTimeMillis() - eVar.playbackStartMs < 3000 && eVar.resumePositionMs > 0);
        if (inResumeWindow) {
            this.resumeRestartDeadlineMs = 0L;
            eVar.resumePositionMs = 0L;
            ExoPlayer f7 = this.player;
            if (f7 != null) {
                this.stallWatchdog.onSeek(android.os.SystemClock.elapsedRealtime());
                f7.seekTo(0, 0L);
            }
            if (this.playerView != null) {
                this.playerView.seekDmTo(0L);
            }
            Context ctx = getContext();
            if (ctx != null) {
                com.xx.blbl.ui.view.InAppToast.show(ctx, getString(com.xx.blbl.R.string.resume_restarted), 0);
            }
            return true;
        }
        ConstraintLayout constraintLayout = this.relatedPanel;
        if (constraintLayout != null && constraintLayout.getVisibility() == 0) {
            setRelatedVideosVisible(false);
            return true;
        }
        MyPlayerView myPlayerView = this.playerView;
        if (myPlayerView != null && myPlayerView.exitChapterNodeRailIfFocused()) {
            return true;
        }
        if (myPlayerView == null || !myPlayerView.isControllerFullyVisible()) {
            saveEpisodeHistory();
            return false;
        }
        MyPlayerView myPlayerView2 = this.playerView;
        if (myPlayerView2 != null) {
            myPlayerView2.hideController();
        }
        return true;
    }

    private boolean canReportPlayHeartbeat() {
        return !isIncognitoActive()
                && this.controller.playbackType != 2
                && this.appSession.isSignedIn;
    }

    private long currentHeartbeatPositionMs(ExoPlayer p) {
        long posMs = Math.max(0L, p.getContentPosition());
        long[] durs = effectiveWindowDurations(p.getCurrentTimeline());
        if (durs.length <= 1) {
            return posMs;
        }
        long abs = PlaybackReloadPolicy.absolutePosition(durs, p.getCurrentMediaItemIndex(), posMs);
        return abs >= 0L ? abs : posMs;
    }

    private static VideoModel copyHeartbeatVideoIdentity(VideoModel source) {
        VideoModel copy = new VideoModel();
        copy.setAid(source.getAid());
        copy.setBvid(source.getBvid() != null ? source.getBvid() : "");
        copy.setCid(source.getCid());
        copy.setEpid(source.getEpid());
        copy.setSid(source.getSid());
        return copy;
    }

    private static String heartbeatVisitKey(VideoModel video) {
        if (video == null || video.getCid() <= 0L) {
            return "";
        }
        return video.getAid() + ":" + video.getCid() + ":" + video.getEpid() + ":" + video.getSid();
    }

    private static boolean sameHeartbeatVisit(VideoModel a, VideoModel b) {
        if (a == null || b == null) {
            return false;
        }
        String keyA = heartbeatVisitKey(a);
        return !keyA.isEmpty() && keyA.equals(heartbeatVisitKey(b));
    }

    private void syncHeartbeatAccountState() {
        long currentMid = this.appSession.isSignedIn ? this.appSession.userMid : -1L;
        if (this.lastHeartbeatUserMid != -1L && this.lastHeartbeatUserMid != currentMid) {
            this.heartbeatPolicy.clear();
            if (this.installedHeartbeatVideo != null && currentMid > 0L) {
                this.heartbeatPolicy.onVisitStarted(
                        heartbeatVisitKey(this.installedHeartbeatVideo),
                        System.currentTimeMillis() / 1000L);
            }
        }
        this.lastHeartbeatUserMid = currentMid;
    }

    private void dispatchPlayHeartbeat(
            VideoModel targetVideo,
            int seasonType,
            com.xx.blbl.playback.PlaybackHeartbeatPolicy.Emission emission) {
        if (targetVideo == null || emission == null || targetVideo.getCid() <= 0L || !canReportPlayHeartbeat()) {
            return;
        }
        this.controller.network().playHeartbeat(
                targetVideo,
                this.appSession.userMid,
                emission.playedTimeSec,
                emission.playType,
                emission.startTsSec,
                seasonType,
                new NetResultCallback<BaseResponse<String>>() {
                    @Override // com.xx.blbl.network.NetResultCallback
                    public void onFailure(Throwable th) {
                    }

                    @Override // com.xx.blbl.network.NetResultCallback
                    public void onResponse(BaseResponse<String> baseResponse) {
                    }
                });
    }

    private void maybeReportPeriodicPlayHeartbeat(ExoPlayer player) {
        if (player == null || !player.isPlaying() || !canReportPlayHeartbeat()) {
            return;
        }
        syncHeartbeatAccountState();
        if (this.installedHeartbeatVideo == null || !hasMatchingInstalledVodSource()) {
            return;
        }
        long nowMs = android.os.SystemClock.elapsedRealtime();
        long posMs = currentHeartbeatPositionMs(player);
        long durMs = currentTitleDurationMs(this.controller.installedPlayInfo);
        dispatchPlayHeartbeat(
                this.installedHeartbeatVideo,
                this.installedHeartbeatSeasonType,
                this.heartbeatPolicy.onPlayingTick(posMs, durMs, nowMs));
    }

    private void flushPlayHeartbeatBeforeExitOrSwitch() {
        ExoPlayer p = this.player;
        VideoModel target = this.installedHeartbeatVideo;
        if (p == null || target == null || !canReportPlayHeartbeat()) {
            return;
        }
        syncHeartbeatAccountState();
        long nowMs = android.os.SystemClock.elapsedRealtime();
        long posMs = currentHeartbeatPositionMs(p);
        long durMs = currentTitleDurationMs(this.controller.installedPlayInfo);
        dispatchPlayHeartbeat(
                target,
                this.installedHeartbeatSeasonType,
                this.heartbeatPolicy.onFlushBeforeExitOrSwitch(posMs, durMs, nowMs));
    }

    public final void reportPlayHeartbeat(int i4) {
        if (!canReportPlayHeartbeat()) {
            return;
        }
        ExoPlayer f7 = this.player;
        VideoModel videoModel = this.installedHeartbeatVideo != null
                ? this.installedHeartbeatVideo
                : this.controller.currentVideo;
        if (f7 == null || videoModel == null || videoModel.getCid() <= 0L) {
            return;
        }
        long durMs = currentTitleDurationMs(this.controller.installedPlayInfo);
        long playedSec = com.xx.blbl.playback.PlaybackHeartbeatPolicy.toWholeSeconds(
                currentHeartbeatPositionMs(f7), durMs);
        long startTsSec = this.heartbeatPolicy.isActive()
                ? this.heartbeatPolicy.getStartTsSec()
                : (this.controller.playbackStartMs > 10_000_000_000L
                        ? this.controller.playbackStartMs / 1000L
                        : this.controller.playbackStartMs);
        int seasonType = this.installedHeartbeatVideo != null
                ? this.installedHeartbeatSeasonType
                : this.controller.seasonType;
        this.controller.network().playHeartbeat(
                videoModel,
                this.appSession.userMid,
                playedSec,
                i4,
                startTsSec,
                seasonType,
                new NetResultCallback<BaseResponse<String>>() {
                    @Override // com.xx.blbl.network.NetResultCallback
                    public void onFailure(Throwable th) {
                    }

                    @Override // com.xx.blbl.network.NetResultCallback
                    public void onResponse(BaseResponse<String> baseResponse) {
                    }
                });
    }

    public final void selectAudioTrackUi(AudioQuality quality) {
        MyPlayerView myPlayerView;
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(quality, "quality");
        if (isAdded() && (myPlayerView = this.playerView) != null) {
            myPlayerView.selectAudio(quality);
        }
    }

    public final void updateDanmakuData(List<DanmakuItemData> data) {
        MyPlayerView myPlayerView;
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(data, "data");
        if (isAdded()) {
            MyPlayerView myPlayerView2 = this.playerView;
            if (myPlayerView2 != null) {
                myPlayerView2.updateDmData(data);
            }
            MyPlayerView myPlayerView3 = this.playerView;
            if (myPlayerView3 != null) {
                myPlayerView3.startDm();
            }
            ExoPlayer f7 = this.player;
            if (f7 == null || (myPlayerView = this.playerView) == null) {
                return;
            }
            myPlayerView.seekDmTo(f7.getCurrentPosition());
        }
    }

    public final void setNextEpisodePreview(String title, String str) {
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(title, "title");
        if (isAdded()) {
            AppCompatTextView appCompatTextView = this.nextEpisodeTitleView;
            if (appCompatTextView != null) {
                appCompatTextView.setText(title);
            }
            AppCompatImageView appCompatImageView = this.nextEpisodeCoverView;
            if (appCompatImageView != null) {
                if (TextUtils.isEmpty(str)) {
                    appCompatImageView.setVisibility(8);
                    return;
                }
                appCompatImageView.setVisibility(0);
                kotlin.jvm.internal.Intrinsics.checkNotNull(str);
                VideoThumbnail.load(str, appCompatImageView);
            }
        }
    }

    public final void setVideoMetadata(String str, String str2, Long l7, Long l8) {
        if (isAdded()) {
            String strH = "";
            if (str != null && !TextUtils.isEmpty(str)) {
                strH = str.concat(" · ");
            }
            if (l7 != null) {
                long jLongValue = l7.longValue();
                if (jLongValue > 0) {
                    StringBuilder sbK = new StringBuilder().append(strH);
                    sbK.append(getResources().getString(com.xx.blbl.R.string.view_, VideoTextFormat.playCount(jLongValue)));
                    strH = sbK.toString() + " · ";
                }
            }
            if (l8 != null) {
                long jLongValue2 = l8.longValue();
                if (jLongValue2 > 0) {
                    StringBuilder sbK2 = new StringBuilder().append(strH);
                    Date date = new Date(jLongValue2 * ((long) 1000));
                    String str3 = (date.getYear() == new Date().getYear() ? new SimpleDateFormat("MM月dd日 HH:mm", Locale.CHINA) : new SimpleDateFormat("yyyy年MM月dd日 HH:mm", Locale.CHINA)).format(date);
                    kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(str3, "format(...)");
                    sbK2.append(getResources().getString(com.xx.blbl.R.string.publish_at, str3));
                    strH = sbK2.toString();
                }
            }
            if (str2 != null) {
                strH = strH + str2;
            }
            MyPlayerView myPlayerView = this.playerView;
            if (myPlayerView != null) {
                myPlayerView.setSubTitle(strH);
            }
        }
    }

    public final void setPlayerTitle(String str) {
        MyPlayerView myPlayerView;
        if (isAdded() && (myPlayerView = this.playerView) != null) {
            myPlayerView.setTitle(str);
        }
    }

    public final void setAvailableSubtitles(ArrayList arrayList) {
        if (isAdded()) {
            SubtitleInfoModel subtitleInfoModel = new SubtitleInfoModel();
            subtitleInfoModel.setId("-1");
            String strN = getString(com.xx.blbl.R.string.off);
            kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN, "getString(...)");
            subtitleInfoModel.setLan_doc(strN);
            String strN2 = getString(com.xx.blbl.R.string.off);
            kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN2, "getString(...)");
            subtitleInfoModel.setLan(strN2);
            arrayList.add(subtitleInfoModel);
            MyPlayerView myPlayerView = this.playerView;
            if (myPlayerView != null) {
                myPlayerView.setSubtitles(arrayList);
            }
        }
    }

    public final void showPlaybackError(String str) {
        MyPlayerView myPlayerView;
        if (isAdded() && (myPlayerView = this.playerView) != null) {
            myPlayerView.setCustomErrorMessage(str);
        }
    }

    public final void setNextEpisodeBannerVisible(boolean z7) {
        Context contextJ;
        if (isAdded() && (contextJ = getContext()) != null) {
            if (!z7) {
                Animation animationLoadAnimation = AnimationUtils.loadAnimation(contextJ, com.xx.blbl.R.anim.slide_out_to_right);
                kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(animationLoadAnimation, "loadAnimation(...)");
                LinearLayoutCompat linearLayoutCompat = this.nextEpisodeBanner;
                if (linearLayoutCompat == null || linearLayoutCompat.getVisibility() != 0) {
                    return;
                }
                LinearLayoutCompat linearLayoutCompat2 = this.nextEpisodeBanner;
                if (linearLayoutCompat2 != null) {
                    linearLayoutCompat2.setVisibility(8);
                }
                LinearLayoutCompat linearLayoutCompat3 = this.nextEpisodeBanner;
                if (linearLayoutCompat3 != null) {
                    linearLayoutCompat3.startAnimation(animationLoadAnimation);
                    return;
                }
                return;
            }
            if (this.nextEpisodeBanner == null) {
                return;
            }
            Animation animationLoadAnimation2 = AnimationUtils.loadAnimation(contextJ, com.xx.blbl.R.anim.slide_in_to_right);
            kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(animationLoadAnimation2, "loadAnimation(...)");
            LinearLayoutCompat linearLayoutCompat4 = this.nextEpisodeBanner;
            if (linearLayoutCompat4 != null && linearLayoutCompat4.getVisibility() == 8) {
                LinearLayoutCompat linearLayoutCompat5 = this.nextEpisodeBanner;
                if (linearLayoutCompat5 != null) {
                    linearLayoutCompat5.setVisibility(0);
                }
                LinearLayoutCompat linearLayoutCompat6 = this.nextEpisodeBanner;
                if (linearLayoutCompat6 != null) {
                    linearLayoutCompat6.startAnimation(animationLoadAnimation2);
                }
            }
            new Handler(Looper.getMainLooper()).postDelayed(() -> setNextEpisodeBannerVisible(false), 5000L);
        }
    }

    public final void setRelatedVideosVisible(boolean z7) {
        Context contextJ;
        List list;
        if (isAdded() && (contextJ = getContext()) != null) {
            if (!z7) {
                Animation animationLoadAnimation = AnimationUtils.loadAnimation(contextJ, com.xx.blbl.R.anim.slide_down);
                kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(animationLoadAnimation, "loadAnimation(...)");
                ConstraintLayout constraintLayout = this.relatedPanel;
                if (constraintLayout == null || constraintLayout.getVisibility() != 0) {
                    return;
                }
                ConstraintLayout constraintLayout2 = this.relatedPanel;
                if (constraintLayout2 != null) {
                    constraintLayout2.setVisibility(8);
                }
                ConstraintLayout constraintLayout3 = this.relatedPanel;
                if (constraintLayout3 != null) {
                    constraintLayout3.startAnimation(animationLoadAnimation);
                    return;
                }
                return;
            }
            if (this.relatedPanel == null || (list = this.controller.relatedVideos) == null || list.isEmpty()) {
                return;
            }
            Animation animationLoadAnimation2 = AnimationUtils.loadAnimation(contextJ, com.xx.blbl.R.anim.slide_up);
            kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(animationLoadAnimation2, "loadAnimation(...)");
            animationLoadAnimation2.setAnimationListener(new NextEpisodeFadeListener(this));
            ConstraintLayout constraintLayout4 = this.relatedPanel;
            if (constraintLayout4 == null || constraintLayout4.getVisibility() != 8) {
                return;
            }
            ConstraintLayout constraintLayout5 = this.relatedPanel;
            if (constraintLayout5 != null) {
                constraintLayout5.setVisibility(0);
            }
            ConstraintLayout constraintLayout6 = this.relatedPanel;
            if (constraintLayout6 != null) {
                constraintLayout6.startAnimation(animationLoadAnimation2);
            }
        }
    }

    public final void setRelatedButtonVisible(boolean z7) {
        MyPlayerView myPlayerView;
        if (isAdded() && (myPlayerView = this.playerView) != null) {
            myPlayerView.showHideRelatedButton(z7);
        }
    }

    public final void hideSubtitleButton(boolean z7) {
        MyPlayerView myPlayerView;
        if (isAdded() && (myPlayerView = this.playerView) != null) {
            myPlayerView.showHideSubtitleButton(false);
        }
    }

    public final void refreshBangumiMetadata() {
        boolean z7;
        VideoModel videoModel;
        com.xx.blbl.player.PlaybackController eVar = this.controller;
        VideoModel videoModel2 = eVar.currentVideo;
        setPlayerTitle(String.valueOf(videoModel2 != null ? videoModel2.getTitle() : null));
        updateVideoMetaRow();
        List list = eVar.seasonEpisodes;
        if (list != null) {
            if (list.isEmpty()) {
                z7 = false;
            } else {
                int size = list.size();
                z7 = false;
                for (int i4 = 0; i4 < size; i4++) {
                    VideoModel videoModel3 = eVar.currentVideo;
                    if (videoModel3 != null && ((EpisodeModel) list.get(i4)).getCid() == videoModel3.getCid()) {
                        if (!TextUtils.isEmpty(((EpisodeModel) list.get(i4)).getLong_title())) {
                            String long_title = ((EpisodeModel) list.get(i4)).getLong_title();
                            VideoModel videoModel4 = eVar.currentVideo;
                            setPlayerTitle(String.format("%s ｜ %s", Arrays.copyOf(new Object[]{long_title, videoModel4 != null ? videoModel4.getTitle() : null}, 2)));
                        } else if (TextUtils.isEmpty(((EpisodeModel) list.get(i4)).getTitle())) {
                            Integer numValueOf = Integer.valueOf(i4 + 1);
                            VideoModel videoModel5 = eVar.currentVideo;
                            setPlayerTitle(String.format("%d ｜ %s", Arrays.copyOf(new Object[]{numValueOf, videoModel5 != null ? videoModel5.getTitle() : null}, 2)));
                        } else {
                            String title = ((EpisodeModel) list.get(i4)).getTitle();
                            VideoModel videoModel6 = eVar.currentVideo;
                            setPlayerTitle(String.format("%s ｜ %s", Arrays.copyOf(new Object[]{title, videoModel6 != null ? videoModel6.getTitle() : null}, 2)));
                        }
                        eVar.currentEpisodeIndex = i4;
                        z7 = true;
                    }
                }
            }
            if (z7 || (videoModel = eVar.currentVideo) == null) {
                return;
            }
            videoModel.setCid(((EpisodeModel) list.get(0)).getCid());
        }
    }

    public final void refreshVideoMetadata() {
        boolean z7;
        boolean z8;
        VideoModel videoModel;
        com.xx.blbl.player.PlaybackController eVar = this.controller;
        VideoModel videoModel2 = eVar.currentVideo;
        setPlayerTitle(String.valueOf(videoModel2 != null ? videoModel2.getTitle() : null));
        updateVideoMetaRow();
        // Every non-empty section is part of the season, so the UGC index is
        // resolved against the flattened list, by the playing CID first.
        List<UgcEpisodeModel> episodes = UgcEpisodes.flatten(eVar.ugcSeries);
        z7 = true;
        if (!episodes.isEmpty()) {
            int current = UgcEpisodes.currentIndex(episodes, -1, eVar.currentVideo);
            if (current >= 0) {
                eVar.currentEpisodeIndex = current;
                z7 = false;
            }
        }
        List list = eVar.videoPages;
        if (list != null) {
            if (list.isEmpty()) {
                z8 = false;
            } else {
                int size2 = list.size();
                z8 = false;
                for (int i7 = 0; i7 < size2; i7++) {
                    VideoModel videoModel4 = eVar.currentVideo;
                    if (videoModel4 != null && ((VideoPvModel) list.get(i7)).getCid() == videoModel4.getCid()) {
                        if (!TextUtils.isEmpty(((VideoPvModel) list.get(i7)).getPart())) {
                            String part = ((VideoPvModel) list.get(i7)).getPart();
                            VideoModel videoModel5 = eVar.currentVideo;
                            if (!kotlin.jvm.internal.Intrinsics.areEqual(part, videoModel5 != null ? videoModel5.getTitle() : null)) {
                                String part2 = ((VideoPvModel) list.get(i7)).getPart();
                                VideoModel videoModel6 = eVar.currentVideo;
                                setPlayerTitle(String.format("%s ｜ %s", Arrays.copyOf(new Object[]{part2, videoModel6 != null ? videoModel6.getTitle() : null}, 2)));
                            }
                        }
                        if (z7) {
                            eVar.currentEpisodeIndex = i7;
                        }
                        z8 = true;
                    }
                }
            }
            if (z8 || !z7 || (videoModel = eVar.currentVideo) == null) {
                return;
            }
            videoModel.setCid(((VideoPvModel) list.get(0)).getCid());
        }
    }

    /**
     * Called at the play-info request boundary ({@code o5.e.g()/k()}) with an
     * immutable snapshot of the part being requested.
     *
     * <p>Switching part or video hides the old frame and aborts its download
     * synchronously, before the request leaves. The same part (quality switch,
     * pause/resume) keeps both. PGC and live playback pass {@code normalUgc ==
     * false} (or an unusable identity) and disable previews instead of showing
     * the previous video's frames.</p>
     */
    /**
     * Called at the play-info request boundary ({@code o5.e.g()/k()}) with an
     * immutable snapshot of the part being requested.
     *
     * <p>Switching part or video hides the old frame and aborts its download
     * synchronously, before the request leaves. The same part (quality switch,
     * pause/resume) keeps both. PGC and live playback pass {@code normalUgc ==
     * false} (or an unusable identity) and disable previews instead of showing
     * the previous video's frames.</p>
     *
     * @return a fresh token for this request; the caller must hand it to the
     *         callbacks of exactly this request (and its ordinary fallback) so a
     *         superseded answer is recognisable when it lands late
     */
    public final SeekPreviewRequestToken beginSeekPreviewRequest(long aid, String bvid, long cid, boolean normalUgc) {
        SeekPreviewIdentity identity = SeekPreviewIdentity.ordinaryUgc(aid, bvid, cid, normalUgc);
        SeekPreviewRequestToken request = new SeekPreviewRequestToken(identity);
        this.seekPreviewRequested = request;
        if (identity == null) {
            if (this.seekPreviewBound != null) {
                this.seekPreviewBound = null;
                clearSeekPreviewNow();
            }
            return request;
        }
        if (!identity.equals(this.seekPreviewBound)) {
            this.seekPreviewBound = null;
            clearSeekPreviewNow();
        }
        return request;
    }

    /**
     * True while {@code request} is the one this page issued last.
     *
     * <p>Callback entries that can change playback state ask this before doing
     * anything, so a superseded answer neither swaps the stream nor reports its
     * error. A {@code null} request belongs to a manual reload/resume path and is
     * handled by that path's own session checks.</p>
     */
    public final boolean isSeekPreviewRequestCurrent(SeekPreviewRequestToken request) {
        return request != null && request == this.seekPreviewRequested;
    }

    /**
     * Records that one exact request failed before installing anything.
     *
     * <p>Only the request that is still current may be aborted: an older A that
     * fails after B was issued must not clear B's preview or let the persisted
     * A image stand in for B.</p>
     */
    public final void abortSeekPreviewRequest(SeekPreviewRequestToken request) {
        if (request == null || request != this.seekPreviewRequested) {
            return;
        }
        this.seekPreviewRequested = null;
    }

    /**
     * Called only after a play-info answer installed its source. Binds the
     * request-time snapshot, so an answer that arrives after the model moved on
     * cannot attach a newer part's frames to the old stream.
     */
    private void bindSeekPreview(MyPlayerView view, SeekPreviewRequestToken request) {
        if (request != null) {
            if (request != this.seekPreviewRequested) {
                // This answer belongs to a request that is no longer current:
                // its part's frames must not be attached to whatever stream the
                // player has now, and it must not disturb the current request.
                return;
            }
            SeekPreviewIdentity requested = request.identity();
            if (requested == null) {
                if (this.seekPreviewBound != null) {
                    this.seekPreviewBound = null;
                    view.clearSeekPreview();
                }
                return;
            }
            this.seekPreviewBound = requested;
            view.setSeekPreviewMedia(requested.aid(), requested.bvid(), requested.cid());
            return;
        }
        // A reload or resume rebuild has no request token of its own: it keeps
        // the part that was last installed and never revives an aborted request.
        SeekPreviewIdentity bound = this.seekPreviewBound;
        if (bound == null) {
            view.clearSeekPreview();
            return;
        }
        view.setSeekPreviewMedia(bound.aid(), bound.bvid(), bound.cid());
    }

    private void clearSeekPreviewNow() {
        MyPlayerView view = this.playerView;
        if (view != null) {
            view.clearSeekPreview();
        }
    }


    /*
     * Port of the shipped A4.c case 19 runnable: progress bar, comment-segment
     * prefetch, continuation-play preview and subtitle rendering. Posted on
     * M0 every 500 ms from applyPlayInfo(...).
     */
    private void updatePlaybackProgress() {
        ExoPlayer player = this.player;
        if (player != null) {
            handleStallWatchdogTick(player);
            handleDecoderHealthTick(player);
        }
        if (player == null || !player.isPlaying()) {
            resetVodRouteTracking();
            this.mainHandler.postDelayed(this.progressUpdateTask, 500L);
            return;
        }
        com.xx.blbl.player.PlaybackController eVar = this.controller;
        if (eVar.playbackType != 2) {
            this.vodErrorRecovery.onPlaybackProgressObserved(Math.max(0L, player.getContentPosition()));
            maybeConfirmVodRouteRecovery(player);
            maybeReportPeriodicPlayHeartbeat(player);
        }
        if (eVar.showBottomProgressBar) {
            ProgressBar progressBar = this.bottomProgressBar;
            if (progressBar != null) {
                progressBar.setMax((int) player.getDuration());
            }
            ProgressBar progressBar2 = this.bottomProgressBar;
            if (progressBar2 != null) {
                progressBar2.setProgress((int) player.getCurrentPosition());
            }
        }
        if (!eVar.danmakuXmlFallbackActive) {
            long jH = (player.getCurrentPosition() + 1000L) / 360000L;
            int i8 = eVar.danmakuSegmentIndex;
            if (jH >= i8) {
                eVar.danmakuSegmentIndex = i8 + 1;
                VideoModel videoModel = eVar.currentVideo;
                if (videoModel != null) {
                    eVar.network().getVideoCommentWbi(videoModel.getCid(), videoModel.getAid(), eVar.danmakuSegmentIndex, new com.xx.blbl.player.DanmakuSegmentCallback(eVar, videoModel));
                }
            }
        }
        evaluateSkipSegments(player);
        long remaining = player.getDuration() - player.getCurrentPosition();
        int contMode = this.appSession.continuationPlayType;
        if (remaining < 12000L && !eVar.nextBannerShown && !eVar.isInteractiveVideo
                && contMode != ContinuationPlayEnum.Disable.getOrder()
                && contMode != ContinuationPlayEnum.SingleLoop.getOrder()) {
            int continuationMode = eVar.playbackType;
            WeakReference weakReference = eVar.fragmentRef;
            if (continuationMode == 0) {
                // The preview shares its decision with the next-episode action:
                // a multipart page previews the next page instead of borrowing
                // the season index, and the last page does not jump through the
                // season either.
                List<UgcEpisodeModel> episodes = UgcEpisodes.flatten(eVar.ugcSeries);
                UgcEpisodes.Next nextItem = UgcEpisodes.next(episodes, eVar.videoPages, eVar.currentVideo, eVar.currentEpisodeIndex);
                if (nextItem.kind == UgcEpisodes.Next.EPISODE) {
                    UgcEpisodeModel episode = episodes.get(nextItem.index);
                    VideoModel arc = episode.getArc();
                    boolean shown = false;
                    if (arc != null) {
                        VideoPlayerFragment target = (VideoPlayerFragment) weakReference.get();
                        if (target != null) {
                            target.setNextEpisodePreview(arc.getTitle(), arc.getPic());
                            shown = true;
                        }
                    }
                    if (!shown) {
                        VideoPlayerFragment target = (VideoPlayerFragment) weakReference.get();
                        if (target != null) {
                            target.setNextEpisodePreview(episode.getTitle(), null);
                        }
                    }
                    setNextEpisodeBannerVisible(true);
                } else if (nextItem.kind == UgcEpisodes.Next.PAGE) {
                    VideoPvModel page = (VideoPvModel) eVar.videoPages.get(nextItem.index);
                    String part = page.getPart();
                    if (TextUtils.isEmpty(part)) {
                        part = String.valueOf(nextItem.index + 1);
                    }
                    VideoPlayerFragment target = (VideoPlayerFragment) weakReference.get();
                    if (target != null) {
                        target.setNextEpisodePreview(part, null);
                    }
                    setNextEpisodeBannerVisible(true);
                } else if (nextItem.kind == UgcEpisodes.Next.PAGE_END) {
                    // A list that ends with the collection must not advertise a
                    // recommendation; list loop only previews its own playlist.
                    continuePlaybackRecommendation(weakReference,
                            contMode != ContinuationPlayEnum.ListLoop.getOrder());
                } else {
                    continuePlaybackFallback(weakReference);
                }
            } else if (continuationMode == 1 && eVar.seasonEpisodes != null && !eVar.seasonEpisodes.isEmpty()) {
                List<EpisodeModel> episodes = eVar.seasonEpisodes;
                kotlin.jvm.internal.Intrinsics.checkNotNull(episodes);
                int next = eVar.currentEpisodeIndex + 1;
                if (next < episodes.size()) {
                    EpisodeModel episode = episodes.get(next);
                    String title = episode.getLong_title();
                    if (TextUtils.isEmpty(title)) {
                        title = episode.getTitle();
                    }
                    VideoPlayerFragment target = (VideoPlayerFragment) weakReference.get();
                    if (target != null) {
                        target.setNextEpisodePreview(title, null);
                    }
                    setNextEpisodeBannerVisible(true);
                }
            }
            eVar.nextBannerShown = true;
        }
        long position = player.getCurrentPosition();
        if (isAdded()) {
            List<SubtitleModel> subtitles = eVar.subtitleCues;
            if (subtitles != null) {
                ArrayList<SubtitleModel> active = new ArrayList<>();
                for (SubtitleModel subtitle : subtitles) {
                    if (subtitle.getFrom() * 1000.0d < position && subtitle.getTo() * 1000.0d >= position) {
                        active.add(subtitle);
                    }
                }
                if (active.isEmpty()) {
                    AppCompatTextView subtitleView = this.subtitleTextView;
                    if (subtitleView != null) {
                        subtitleView.setVisibility(8);
                    }
                } else {
                    AppCompatTextView subtitleView = this.subtitleTextView;
                    if (subtitleView != null) {
                        subtitleView.setVisibility(0);
                    }
                    AppCompatTextView subtitleView2 = this.subtitleTextView;
                    if (!kotlin.jvm.internal.Intrinsics.areEqual(subtitleView2 != null ? subtitleView2.getText() : null, active.get(0).getContent())) {
                        AppCompatTextView target = this.subtitleTextView;
                        if (target != null) {
                            target.setText(active.get(0).getContent());
                        }
                    }
                }
            } else {
                AppCompatTextView subtitleView = this.subtitleTextView;
                if (subtitleView != null) {
                    subtitleView.setVisibility(8);
                }
            }
        }
        if (eVar.isInteractiveVideo) {
            InteractionVideoHandleView handleView = this.interactionView;
            if (handleView != null) {
                handleView.onPlaybackPosition(player.getCurrentPosition());
            }
        }
        this.mainHandler.postDelayed(this.progressUpdateTask, 500L);
    }

    private void continuePlaybackFallback(WeakReference weakReference) {
        com.xx.blbl.player.PlaybackController eVar = this.controller;
        List list = eVar.videoPages;
        // A season index is not a page index: when the playing CID is also a
        // page, the preview advances from that page's position.
        int page = UgcEpisodes.pageCursor(list, eVar.currentVideo, eVar.currentEpisodeIndex);
        if (list != null && !list.isEmpty() && page >= 0 && page + 1 < list.size()) {
            String part = ((VideoPvModel) list.get(page + 1)).getPart();
            if (TextUtils.isEmpty(part)) {
                part = String.valueOf(page + 1);
            }
            VideoPlayerFragment target = (VideoPlayerFragment) weakReference.get();
            if (target != null) {
                target.setNextEpisodePreview(part, null);
            }
            setNextEpisodeBannerVisible(true);
            return;
        }
        continuePlaybackRecommendation(weakReference,
                this.appSession.continuationPlayType != ContinuationPlayEnum.ListLoop.getOrder());
    }

    /**
     * Playlist/recommended preview only, without the multipart page fallback.
     * The recommended queue is skipped in list-loop mode: that list ends with
     * its own entries instead of opening a recommendation.
     */
    private void continuePlaybackRecommendation(WeakReference weakReference, boolean allowRelated) {
        com.xx.blbl.player.PlaybackController eVar = this.controller;
        List list2 = eVar.playlistVideos;
        if (list2 != null && !list2.isEmpty() && eVar.autoContinueEnabled) {
            VideoModel videoModel = (VideoModel) list2.get(0);
            VideoPlayerFragment target = (VideoPlayerFragment) weakReference.get();
            if (target != null) {
                target.setNextEpisodePreview(videoModel.getTitle(), videoModel.getPic());
            }
            setNextEpisodeBannerVisible(true);
            return;
        }
        if (!allowRelated) {
            return;
        }
        List list3 = eVar.relatedVideos;
        if (list3 != null && !list3.isEmpty() && eVar.autoContinueEnabled) {
            VideoModel videoModel = (VideoModel) list3.get(0);
            VideoPlayerFragment target = (VideoPlayerFragment) weakReference.get();
            if (target != null) {
                target.setNextEpisodePreview(videoModel.getTitle(), videoModel.getPic());
            }
            setNextEpisodeBannerVisible(true);
        }
    }

    /* JADX WARN: Code duplicated, block: B:52:0x00bd  */
    public final void updateVideoMetaRow() {
        long pubdate;
        Long lValueOf;
        VideoStatModel stat;
        OwnerModel owner;
        long pubdate2;
        VideoStatModel stat2;
        OwnerModel owner2;
        com.xx.blbl.player.PlaybackController eVar = this.controller;
        Long lValueOf2 = null;
        if (TextUtils.isEmpty(eVar.watchingCountText) || getContext() == null) {
            VideoModel videoModel = eVar.currentVideo;
            String name = (videoModel == null || (owner = videoModel.getOwner()) == null) ? null : owner.getName();
            VideoModel videoModel2 = eVar.currentVideo;
            Long lValueOf3 = (videoModel2 == null || (stat = videoModel2.getStat()) == null) ? null : Long.valueOf(stat.getView());
            VideoModel videoModel3 = eVar.currentVideo;
            if (videoModel3 == null || videoModel3.getPubdate() != 0) {
                VideoModel videoModel4 = eVar.currentVideo;
                if (videoModel4 != null) {
                    pubdate = videoModel4.getPubdate();
                    lValueOf = Long.valueOf(pubdate);
                } else {
                    lValueOf = null;
                }
            } else {
                VideoModel videoModel5 = eVar.currentVideo;
                if (videoModel5 != null) {
                    pubdate = videoModel5.getPub_time();
                    lValueOf = Long.valueOf(pubdate);
                } else {
                    lValueOf = null;
                }
            }
            setVideoMetadata(name, null, lValueOf3, lValueOf);
            return;
        }
        Context contextJ = getContext();
        if (contextJ != null) {
            VideoModel videoModel6 = eVar.currentVideo;
            String name2 = (videoModel6 == null || (owner2 = videoModel6.getOwner()) == null) ? null : owner2.getName();
            VideoModel videoModel7 = eVar.currentVideo;
            Long lValueOf4 = (videoModel7 == null || (stat2 = videoModel7.getStat()) == null) ? null : Long.valueOf(stat2.getView());
            VideoModel videoModel8 = eVar.currentVideo;
            if (videoModel8 == null || videoModel8.getPubdate() != 0) {
                VideoModel videoModel9 = eVar.currentVideo;
                if (videoModel9 != null) {
                    pubdate2 = videoModel9.getPubdate();
                    lValueOf2 = Long.valueOf(pubdate2);
                }
            } else {
                VideoModel videoModel10 = eVar.currentVideo;
                if (videoModel10 != null) {
                    pubdate2 = videoModel10.getPub_time();
                    lValueOf2 = Long.valueOf(pubdate2);
                }
            }
            setVideoMetadata(name2, String.format(" · %s", Arrays.copyOf(new Object[]{contextJ.getString(com.xx.blbl.R.string.watching_, eVar.watchingCountText)}, 1)), lValueOf4, lValueOf2);
        }
    }

    @Override // androidx.fragment.app.Fragment
    public final void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        Bundle bundle2 = getArguments();
        com.xx.blbl.player.PlaybackController eVar = this.controller;
        if (bundle2 != null) {
            Serializable serializable = bundle2.getSerializable("model");
            kotlin.jvm.internal.Intrinsics.checkNotNull(serializable, "null cannot be cast to non-null type com.xx.blbl.model.video.VideoModel");
            eVar.currentVideo = (VideoModel) serializable;
            eVar.resumePositionMs = bundle2.getLong("progress", 0L);
            eVar.startEpisodeIndex = bundle2.getInt("startEpisode", 0);
            Serializable serializable2 = bundle2.getSerializable("list");
            List list = serializable2 instanceof List ? (List) serializable2 : null;
            if (list != null) {
                eVar.playlistVideos = list;
            }
            VideoModel videoModel = eVar.currentVideo;
            if (videoModel != null && videoModel.getProgress() != 0) {
                VideoModel videoModel2 = eVar.currentVideo;
                Long lValueOf = videoModel2 != null ? Long.valueOf(videoModel2.getProgress()) : null;
                kotlin.jvm.internal.Intrinsics.checkNotNull(lValueOf);
                eVar.resumePositionMs = lValueOf.longValue();
            }
        }
        eVar.context = getContext();
        VideoQuality videoQuality = this.appSession.isSignedIn ? VideoQuality.Q480P : VideoQuality.Q480P;
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(videoQuality, "<set-?>");
        eVar.selectedVideoQuality = videoQuality;
    }

    @Override // androidx.fragment.app.Fragment
    public final View onCreateView(LayoutInflater inflater, ViewGroup viewGroup, Bundle bundle) {
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(inflater, "inflater");
        return inflater.inflate(com.xx.blbl.R.layout.fragment_video_player, viewGroup, false);
    }

    @Override // androidx.fragment.app.Fragment
    public final void onDestroyView() {
        ExoPlayer f7;
        com.xx.blbl.platform.Presentation.detachPlayer(getActivity(), getView());
        this.presentationPlayerHost = null;
        // detachPlayer closes an open PICO follow stage, but before this view
        // goes away nothing else would release a player the stage kept alive.
        if (this.player != null) {
            releasePlayerAfterFollowStageStop();
        }
        super.onDestroyView();
        flushPlayHeartbeatBeforeExitOrSwitch();
        this.heartbeatPolicy.clear();
        this.installedHeartbeatVideo = null;
        this.installedHeartbeatSeasonType = 0;
        com.xx.blbl.player.PlaybackController eVar = this.controller;
        // A late play-url answer must not touch a destroyed view/player.
        eVar.reloadSlot.cancel();
        // The view is going away: answers for requests issued before this point
        // are no longer current and must not install a stream or a preview.
        this.seekPreviewRequested = null;
        // Nothing this view asked for is still owed: a later view creation starts
        // its own request instead of replaying an interrupted one.
        eVar.cancelInterruptedOrdinaryRequest();
        this.liveViewActive = false;
        onManualReloadSettled();
        eVar.invalidateLiveSession(true);
        eVar.clearSubtitleStateForNewSource();
        dismissAuxDialogs();
        PlayerExoListener oVar = this.playerListener;
        if (oVar != null && (f7 = this.player) != null) {
            f7.removeListener(oVar);
        }
        this.mainHandler.removeCallbacks(this.progressUpdateTask);
        this.mainHandler.removeCallbacks(this.sleepTimerTickTask);
        this.sleepTimer.cancel();
        this.resumeRestartDeadlineMs = 0L;
        cancelSponsorBlockCall();
        cancelArmedSkipMessage();
        cancelSkipAudioFade();
        this.skipSegmentPrefetcher.shutdown();
        this.currentVideoPrefetchKey = null;
        this.currentAudioPrefetchKey = null;
        this.currentVideoSidxRange = null;
        this.currentAudioSidxRange = null;
        this.skipTracker.clear();
        resetVodRouteTracking();
        this.vodRouteObservedVideoUrl = null;
        this.vodRouteObservedAudioUrl = null;
        if (this.playerView != null) {
            this.playerView.clearSkipSegments();
            this.playerView.setSeamlessSkipActive(false);
            this.playerView.hideAutoSkipBadge();
        }
        com.xx.blbl.ui.adapter.video.RelatedVideoAdapter hVar = this.relatedAdapter;
        if (hVar != null) {
            hVar.items.clear();
            hVar.notifyDataSetChanged();
        }
        LinearLayoutCompat linearLayoutCompat = this.nextEpisodeBanner;
        if (linearLayoutCompat != null) {
            linearLayoutCompat.removeAllViews();
        }
        ConstraintLayout constraintLayout = this.relatedPanel;
        if (constraintLayout != null) {
            constraintLayout.removeAllViews();
        }
        this.pbpSourceKey = null;
        this.currentChapters = java.util.Collections.emptyList();
        clearAiConclusionCache();
        cancelPbpCall();
        stopDanmakuMask();
        if (this.dmMaskController != null) {
            this.dmMaskController.release();
            this.dmMaskController = null;
        }
        MyPlayerView myPlayerView = this.playerView;
        if (myPlayerView != null) {
            myPlayerView.clearSeekPreview();
            myPlayerView.clearHighEnergyAndChapters();
            myPlayerView.destroy();
        }
        ExoPlayer f8 = this.player;
        if (f8 != null) {
            detachPlaybackDiagnostics(f8);
            f8.release();
        }
        this.relatedRecyclerView = null;
        this.nextEpisodeTitleView = null;
        this.nextEpisodeCoverView = null;
        this.relatedAdapter = null;
        this.nextEpisodeBanner = null;
        this.relatedPanel = null;
        this.playerView = null;
        this.player = null;
        this.subtitleTextView = null;
        this.bottomProgressBar = null;
        EventBus.getDefault().post("exitVideoPlayer");
    }
}
