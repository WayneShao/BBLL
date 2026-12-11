package com.xx.blbl.player;

import com.xx.blbl.analytics.AppAnalytics;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import android.view.View;
import com.xx.blbl.session.SessionState;
import com.xx.blbl.AppController;
import com.xx.blbl.model.ContinuationPlayEnum;
import com.xx.blbl.model.episode.EpisodeModel;
import com.xx.blbl.model.interaction.InteractionModel;
import com.xx.blbl.model.interaction.InteractionInfo;
import com.xx.blbl.model.live.LiveQuality;
import com.xx.blbl.model.player.DashInfoModel;
import com.xx.blbl.model.player.DashMediaModel;
import com.xx.blbl.model.player.PlayInfoModel;
import com.xx.blbl.model.player.VideoCodecEnum;
import com.xx.blbl.model.player.VideoSegmentModel;
import com.xx.blbl.model.series.UgcEpisodeModel;
import com.xx.blbl.model.series.UgcSeriesModel;
import com.xx.blbl.model.subtitle.SubtitleInfoModel;
import com.xx.blbl.model.subtitle.SubtitleWrapper;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.model.video.VideoPvModel;
import com.xx.blbl.model.video.quality.AudioQuality;
import com.xx.blbl.model.video.quality.FnvalGenerator;
import com.xx.blbl.model.video.quality.VideoQuality;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.network.chat.WebSocketEcho;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.network.response.PlayerInfoDataWrapper;
import com.xx.blbl.playback.DashAudioSelector;
import com.xx.blbl.playback.DashVideoSelector;
import com.xx.blbl.playback.PlaybackVideoState;
import com.xx.blbl.playback.UgcEpisodes;
import com.xx.blbl.playback.VideoId;
import com.xx.blbl.playback.reload.PlaybackReloadPolicy;
import com.xx.blbl.playback.reload.PlaybackReloadSession;
import com.xx.blbl.playback.reload.PlaybackReloadSlot;
import com.xx.blbl.playback.reload.PlaybackReloadSnapshot;
import com.xx.blbl.playback.reload.PlaybackReloadSources;
import com.xx.blbl.ui.MainActivity;
import com.xx.blbl.ui.fragment.VideoPlayerFragment;
import com.xx.blbl.ui.view.exoplayer.MyPlayerView;
import com.xx.blbl.ui.view.interaction.InteractionVideoHandleView;
import com.xx.blbl.ui.view.seekpreview.SeekPreviewRequestToken;
import java.lang.ref.WeakReference;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import kotlin.Lazy;
import org.koin.java.KoinJavaComponent;

/* renamed from: o5.e, reason: case insensitive filesystem */
/* loaded from: classes.dex */
public final class PlaybackController {

    /* renamed from: G, reason: collision with root package name */
    public int selectedSubtitleIndex;
    public int subtitleSourceToken;
    public int subtitleFetchToken;

    /* renamed from: H, reason: collision with root package name */
    public final ArrayList availableVideoQualities = new ArrayList();

    /* renamed from: I, reason: collision with root package name */
    public ArrayList availableAudioQualities = new ArrayList();

    /* renamed from: J, reason: collision with root package name */
    public ArrayList availableVideoCodecs = new ArrayList();

    /* renamed from: K, reason: collision with root package name */
    public VideoQuality selectedVideoQuality;

    /* renamed from: L, reason: collision with root package name */
    public AudioQuality defaultAudioQuality;
    public VideoCodecEnum fallbackVideoCodec;

    /* renamed from: N, reason: collision with root package name */
    public LiveQuality selectedLiveQuality;
    public com.xx.blbl.playback.live.LiveStreamPlan liveStreamPlan;
    public long activeLiveChatRoomId = 0L;
    public final java.util.Set<String> triedLiveLineUrls = new java.util.LinkedHashSet<>();
    public int liveStreamRequestGen = 0;
    public int liveChatRequestGen = 0;
    public int liveRequestedQn = 10000;
    public DashMediaModel lastSelectedVideoMedia;

    /* renamed from: O, reason: collision with root package name */
    public float playbackSpeed;

    /* renamed from: P, reason: collision with root package name */
    public List relatedVideos;

    /* renamed from: Q, reason: collision with root package name */
    public List playlistVideos;

    /* renamed from: R, reason: collision with root package name */
    public final Lazy<NetworkManager> networkManagerLazy;

    /* renamed from: S, reason: collision with root package name */
    public final SessionState appSession;

    /* renamed from: T, reason: collision with root package name */
    public final WeakReference fragmentRef;

    /* renamed from: U, reason: collision with root package name */
    public int danmakuSegmentIndex;

    /* renamed from: V, reason: collision with root package name */
    public int playbackType;

    /* renamed from: W, reason: collision with root package name */
    public int seasonType;

    /* renamed from: X, reason: collision with root package name */
    public int currentEpisodeIndex;

    /* renamed from: Y, reason: collision with root package name */
    public boolean nextBannerShown;

    /* renamed from: Z, reason: collision with root package name */
    public boolean autoContinueEnabled;

    /* renamed from: a, reason: collision with root package name */
    public Context context;

    /* renamed from: a0, reason: collision with root package name */
    public boolean exitAfterPlay;

    /* renamed from: b, reason: collision with root package name */
    public VideoModel currentVideo;

    /* renamed from: b0, reason: collision with root package name */
    public VideoCodecEnum preferredVideoCodec;

    /**
     * The video track this player instance actually installed, for the in-place reload.
     *
     * <p>Kept per player and apart from {@link #K}/{@link #b0}: those are the request and the
     * stored preference, while the applied tier and codec can be lower (or another codec) after
     * the selector falls back. Written by {@code ui.fragment.u.Y} and {@code selectDashVideoUrl()} from the
     * selection that reached {@code setMediaSource}.
     */
    public final PlaybackVideoState playbackVideo = new PlaybackVideoState();

    /* renamed from: c, reason: collision with root package name */
    public List videoPages;

    /* renamed from: c0, reason: collision with root package name */
    public AudioQuality selectedAudioQuality;
    public UgcSeriesModel ugcSeries;

    /* renamed from: d0, reason: collision with root package name */
    public long resumePositionMs;
    public List seasonEpisodes;

    /* renamed from: e0, reason: collision with root package name */
    public int startEpisodeIndex;

    /* renamed from: f, reason: collision with root package name */
    public List subtitles;
    public List<com.xx.blbl.network.response.ViewPointModel> viewPoints;
    public com.xx.blbl.network.response.DmMaskInfoModel dmMaskInfo;

    /* renamed from: f0, reason: collision with root package name */
    public boolean showBottomProgressBar;

    /* renamed from: g0, reason: collision with root package name */
    public boolean showDanmakuSwitch;

    /* renamed from: h0, reason: collision with root package name */
    public int danmakuFilterWeight;

    /* renamed from: i0, reason: collision with root package name */
    public boolean danmakuVipColorEnabled;

    /* renamed from: j0, reason: collision with root package name */
    public int seekStepSeconds;

    /* renamed from: k0, reason: collision with root package name */
    public VideoQuality requestedVideoQuality;

    /* renamed from: l0, reason: collision with root package name */
    public boolean danmakuEnabled;

    /* renamed from: m0, reason: collision with root package name */
    public boolean subtitleEnabled;

    /* renamed from: n0, reason: collision with root package name */
    public boolean showDebugOverlay;
    public boolean showFfRewindButtons;

    /* renamed from: p, reason: collision with root package name */
    public ArrayList durlSegments;

    /* renamed from: p0, reason: collision with root package name */
    public boolean showNextPrevButtons;

    /* renamed from: q0, reason: collision with root package name */
    public String watchingCountText;

    /* renamed from: r0, reason: collision with root package name */
    public final long playbackStartMs;

    /* renamed from: s0, reason: collision with root package name */
    public float subtitleTextSizePx;

    /* renamed from: t0, reason: collision with root package name */
    public boolean isInteractiveVideo;

    /* renamed from: u0, reason: collision with root package name */
    public String interactionGraphVersion;

    /* renamed from: v, reason: collision with root package name */
    public List dashVideos;

    /* renamed from: v0, reason: collision with root package name */
    public long interactionEdgeId;

    /* renamed from: w, reason: collision with root package name */
    public ArrayList dashAudios;

    /* renamed from: w0, reason: collision with root package name */
    public WebSocketEcho liveChatClient;

    /* renamed from: x, reason: collision with root package name */
    public List subtitleCues;

    /* renamed from: x0, reason: collision with root package name */
    public PlayInfoModel installedPlayInfo;

    /*
     * Normal (non-reload) request bookkeeping. The lifecycle drops the preview
     * token on pause/stop, so the stage is kept here to tell the resumed page
     * whether the currently selected part still needs an answer.
     */
    private static final int ORDINARY_STAGE_NONE = 0;
    private static final int ORDINARY_STAGE_PREFETCH = 1;
    private static final int ORDINARY_STAGE_STREAM = 2;

    /** Stage of the normal request the current target is still waiting for. */
    private int ordinaryStage = ORDINARY_STAGE_NONE;

    /** Stage that was in flight when this page stopped, if any. */
    private int interruptedOrdinaryStage = ORDINARY_STAGE_NONE;

    /** Target of the last installed normal answer, to tell parts apart on resume. */
    private boolean hasInstalledTarget;
    private long installedAid;
    private long installedCid;
    private long installedEpid;

    /* renamed from: y, reason: collision with root package name */
    public List liveStreamUrls;

    /* renamed from: y0, reason: collision with root package name */
    public boolean danmakuXmlFallbackActive;

    /* renamed from: z, reason: collision with root package name */
    public int selectedQualityIndex;

    /* renamed from: z0, reason: collision with root package name */
    public final StreamAndSubtitleCallback liveDanmakuCallback;

    /** The single pending manual play-url reload, if any. */
    public final PlaybackReloadSlot reloadSlot = new PlaybackReloadSlot();

    /** {@code NetResultCallback} cases for the manual play-url reload fetch. */
    public static final int RELOAD_WBI = 6;
    public static final int RELOAD_PGC = 7;
    public static final int RELOAD_ORDINARY = 8;

    public PlaybackController(VideoPlayerFragment uVar) {
        VideoQuality videoQuality = VideoQuality.Q480P;
        this.selectedVideoQuality = videoQuality;
        this.defaultAudioQuality = AudioQuality.Q192K;
        this.fallbackVideoCodec = VideoCodecEnum.AVC;
        this.selectedLiveQuality = LiveQuality.HighDefinition;
        this.playbackSpeed = 1.0f;
        this.networkManagerLazy = KoinJavaComponent.inject(NetworkManager.class, null, null);
        this.appSession = KoinJavaComponent.get(SessionState.class);
        this.fragmentRef = new WeakReference(uVar);
        this.danmakuSegmentIndex = 1;
        this.autoContinueEnabled = true;
        this.preferredVideoCodec = VideoCodecEnum.AVC;
        this.selectedAudioQuality = this.defaultAudioQuality;
        this.danmakuFilterWeight = 12;
        this.seekStepSeconds = 10;
        this.requestedVideoQuality = videoQuality;
        this.danmakuEnabled = true;
        this.showDebugOverlay = true;
        this.watchingCountText = "";
        this.playbackStartMs = System.currentTimeMillis();
        this.subtitleTextSizePx = 45.0f;
        this.interactionGraphVersion = "";
        this.liveDanmakuCallback = new StreamAndSubtitleCallback(this, 5);
    }

    public static final void fetchInteractionVideoInfo(final PlaybackController c1123e) {
        final VideoModel videoModel = c1123e.currentVideo;
        if (videoModel != null) {
            c1123e.network().getInteractionVideoInfo(Long.valueOf(videoModel.getAid()), videoModel.getBvid(), c1123e.interactionGraphVersion, c1123e.interactionEdgeId,
                    new NetResultCallback<BaseResponse<InteractionModel>>() {
                        @Override // com.xx.blbl.network.NetResultCallback
                        public void onFailure(Throwable th) {
                        }

                        @Override // com.xx.blbl.network.NetResultCallback
                        public void onResponse(BaseResponse<InteractionModel> baseResponse) {
                            InteractionModel interactionModel = baseResponse != null ? baseResponse.getData() : null;
                            if (interactionModel == null) {
                                return;
                            }
                            c1123e.isInteractiveVideo = true;
                            VideoPlayerFragment uVar = (VideoPlayerFragment) c1123e.fragmentRef.get();
                            if (uVar != null) {
                                long cid = videoModel.getCid();
                                InteractionVideoHandleView interactionVideoHandleView = uVar.interactionView;
                                if (interactionVideoHandleView != null) {
                                    interactionVideoHandleView.setVisibility(View.VISIBLE);
                                }
                                InteractionVideoHandleView interactionVideoHandleView2 = uVar.interactionView;
                                if (interactionVideoHandleView2 != null) {
                                    interactionVideoHandleView2.setCurrentCid(cid);
                                }
                                InteractionVideoHandleView interactionVideoHandleView3 = uVar.interactionView;
                                if (interactionVideoHandleView3 != null) {
                                    interactionVideoHandleView3.setModel(interactionModel);
                                }
                            }
                        }
                    });
        }
    }

    public static final void fetchOrdinaryPlayInfo(PlaybackController c1123e, SeekPreviewRequestToken seekPreviewRequest) {
        VideoModel videoModel = c1123e.currentVideo;
        if (videoModel != null) {
            c1123e.enterOrdinaryStage(ORDINARY_STAGE_STREAM);
            NetworkManager f7 = c1123e.network();
            Long valueOf = Long.valueOf(videoModel.getAid());
            String bvid = videoModel.getBvid();
            long cid = videoModel.getCid();
            int code = c1123e.requestedVideoQuality.getCode();
            FnvalGenerator fnvalGenerator = FnvalGenerator.INSTANCE;
            f7.getVideoPlayInfo(valueOf, bvid, cid, code, fnvalGenerator.getFnval(c1123e.requestedVideoQuality), fnvalGenerator.getFourk(c1123e.requestedVideoQuality), new StreamAndSubtitleCallback(c1123e, 1, seekPreviewRequest));
        }
    }

    public final void installPlayInfo(PlayInfoModel playInfoModel) {
        installPlayInfo(playInfoModel, null);
    }

    public final void installPlayInfo(PlayInfoModel playInfoModel, SeekPreviewRequestToken seekPreviewRequest) {
        // The request is terminal here even when the answer cannot install: a later
        // lifecycle stop must not replay it as if it were still pending.
        settleOrdinaryRequest();
        // The trial install below must read the candidate's own tracks, but a
        // candidate that installs nothing has to leave the playing source exactly
        // as it was: these fields are also what a same-part resume rebuilds from.
        List previousVideo = this.dashVideos;
        ArrayList previousAudio = this.dashAudios;
        ArrayList previousDurl = this.durlSegments;
        DashInfoModel dash = playInfoModel.getDash();
        com.xx.blbl.playback.diagnostics.AppFileLog.info("PLAY",
                "T2_PLAYINFO_RESP quality=" + playInfoModel.getQuality()
                        + " dashV=" + (dash != null && dash.getVideo() != null ? dash.getVideo().size() : 0)
                        + " dashA=" + (dash != null && dash.getAudio() != null ? dash.getAudio().size() : 0)
                        + " durl=" + (playInfoModel.getDurl() != null ? playInfoModel.getDurl().size() : 0)
                        + " resumeMs=" + this.resumePositionMs);
        this.dashVideos = dash != null ? dash.getVideo() : null;
        this.dashAudios = DashAudioSelector.collectTracks(playInfoModel);
        this.durlSegments = playInfoModel.getDurl();
        WeakReference weakReference = this.fragmentRef;
        VideoPlayerFragment uVar = (VideoPlayerFragment) weakReference.get();
        boolean installed = false;
        if (uVar != null) {
            installed = uVar.installOrdinaryPlayback(playInfoModel, seekPreviewRequest);
        }
        if (!installed) {
            // Nothing was installed, so this answer must not replace the fields a
            // later resume rebuilds from: x0 still describes the old stream, and
            // the old tracks must stay paired with it. The follow-up refreshes
            // below belong to an answer that never became the source, so they are
            // skipped instead of describing a part that is not playing.
            this.dashVideos = previousVideo;
            this.dashAudios = previousAudio;
            this.durlSegments = previousDurl;
            return;
        }
        this.reloadSlot.cancel();
        // Only the answer a page really installed is recoverable, and only for
        // the part the mutable model names at install time.
        this.installedPlayInfo = playInfoModel;
        recordInstalledTarget();
        if (this.playbackType == 0) {
            VideoPlayerFragment uVar2 = (VideoPlayerFragment) weakReference.get();
            if (uVar2 != null) {
                uVar2.setRelatedButtonVisible(true);
            }
        } else {
            VideoPlayerFragment uVar3 = (VideoPlayerFragment) weakReference.get();
            if (uVar3 != null) {
                uVar3.setRelatedButtonVisible(false);
            }
        }
        VideoModel videoModel = this.currentVideo;
        if (videoModel != null) {
            network().getVideoDetail(Long.valueOf(videoModel.getAid()), videoModel.getBvid(), new PlayInfoResponseCallback(this, 4));
        }
        this.nextBannerShown = false;
        VideoModel videoModel2 = this.currentVideo;
        if (videoModel2 != null) {
            int sourceToken = this.subtitleSourceToken;
            network().getPlayerInfoWbi(Long.valueOf(videoModel2.getAid()), videoModel2.getBvid(), videoModel2.getCid(), new PlayInfoResponseCallback(this, 3, sourceToken));
        }
        VideoModel videoModel3 = this.currentVideo;
        if (videoModel3 != null) {
            network().getWatchingNumber(Long.valueOf(videoModel3.getAid()), videoModel3.getBvid(), videoModel3.getCid(), new PlayInfoResponseCallback(this, 5));
        }
    }

    public final void loadPlayerPreferences() {
        MyPlayerView myPlayerView;
        SharedPreferences prefs = AppController.accessor.get().getSharedPreferences("BLBL", 0);
        this.danmakuEnabled = prefs.getInt("dmSwitch", 1) == 1;
        SessionState c0457d = this.appSession;
        this.autoContinueEnabled = c0457d.continuationPlayType == ContinuationPlayEnum.Recommend.getOrder() || c0457d.continuationPlayType == ContinuationPlayEnum.CurrentList.getOrder() || c0457d.continuationPlayType == ContinuationPlayEnum.PlayEpisode.getOrder() || c0457d.continuationPlayType == ContinuationPlayEnum.ListLoop.getOrder();
        this.exitAfterPlay = prefs.getBoolean("exitPlayerAfterPlay", false);
        this.showDebugOverlay = prefs.getBoolean("showDebug", false);
        this.subtitleEnabled = prefs.getInt("showSubtitle", 0) == 1;
        this.showFfRewindButtons = prefs.getBoolean("showFfRe", false);
        this.showNextPrevButtons = prefs.getBoolean("showNextPrevious", false);
        this.playbackSpeed = prefs.getFloat("defaultPlaySpeed", 1.0f);
        this.showBottomProgressBar = prefs.getBoolean("showBottomProgressBar", false);
        this.showDanmakuSwitch = prefs.getBoolean("showDmSwitch", false);
        this.danmakuFilterWeight = prefs.getInt("dmFilterWeight", 12);
        this.danmakuVipColorEnabled = prefs.getBoolean("allowVipColorfulDm", false);
        this.seekStepSeconds = prefs.getInt("ffSeekSecond", 10);
        // Repaired defaults: the shipped 1.5.2 APK falls back to 1/80 here, which the
        // port replaced with 0/64 so an unset preference keeps AVC and 480P.
        int C7 = prefs.getInt("videoCodec", 0);
        for (VideoCodecEnum videoCodecEnum : VideoCodecEnum.values()) {
            if (videoCodecEnum.getCode() == C7) {
                this.preferredVideoCodec = videoCodecEnum;
                this.fallbackVideoCodec = videoCodecEnum;
            }
        }
        int i4 = prefs.getInt("defaultResolution", 64);
        for (VideoQuality videoQuality : VideoQuality.values()) {
            if (videoQuality.getCode() == i4) {
                this.selectedVideoQuality = videoQuality;
            }
        }
        VideoPlayerFragment uVar = (VideoPlayerFragment) this.fragmentRef.get();
        if (uVar != null) {
            VideoCodecEnum videoCodec = this.preferredVideoCodec;
            Objects.requireNonNull(videoCodec, "videoCodec");
            if (uVar.isAdded() && (myPlayerView = uVar.playerView) != null) {
                myPlayerView.selectVideoCodec(videoCodec);
            }
        }
        int i7 = prefs.getInt("defaultAudioTrack", 30280);
        for (AudioQuality audioQuality : AudioQuality.values()) {
            if (audioQuality.getCode() == i7) {
                this.defaultAudioQuality = audioQuality;
            }
        }
        this.requestedVideoQuality = this.selectedVideoQuality;
        this.subtitleTextSizePx = (c0457d.videoWidth / 1920.0f) * prefs.getInt("subtitleTextSize", 45);
    }

    public final String selectDashAudioUrl() {
        ArrayList<DashMediaModel> arrayList = this.dashAudios;
        if (arrayList == null || arrayList.isEmpty()) {
            return null;
        }
        DashAudioSelector.Selection selection = DashAudioSelector.select(arrayList, this.preferredVideoCodec, this.selectedAudioQuality);
        if (selection == null) {
            return null;
        }
        AudioQuality quality = selection.getQuality();
        WeakReference weakReference = this.fragmentRef;
        if (selection.getSource() == DashAudioSelector.Source.DOLBY) {
            VideoPlayerFragment uVar = (VideoPlayerFragment) weakReference.get();
            if (uVar != null) {
                uVar.selectAudioTrackUi(quality);
            }
            this.defaultAudioQuality = quality;
        } else if (selection.getSource() == DashAudioSelector.Source.HIGHEST_ID) {
            if (quality != null) {
                this.selectedAudioQuality = quality;
                this.defaultAudioQuality = quality;
                VideoPlayerFragment uVar2 = (VideoPlayerFragment) weakReference.get();
                if (uVar2 != null) {
                    uVar2.selectAudioTrackUi(quality);
                }
            }
        } else {
            VideoPlayerFragment uVar3 = (VideoPlayerFragment) weakReference.get();
            if (uVar3 != null) {
                uVar3.selectAudioTrackUi(quality);
            }
        }
        return selection.getUrl();
    }

    public final java.util.List<String> audioCandidateUrls(String selectedUrl) {
        if (selectedUrl == null) {
            return java.util.Collections.emptyList();
        }
        DashMediaModel match = findDashAudioModel(selectedUrl);
        if (match != null) {
            return com.xx.blbl.playback.PlaybackCdn.candidateUrls(match);
        }
        return java.util.Collections.singletonList(selectedUrl);
    }

    public final DashMediaModel findDashAudioModel(String selectedUrl) {
        if (selectedUrl == null) {
            return null;
        }
        ArrayList<DashMediaModel> tracks = this.dashAudios;
        if (tracks != null) {
            for (DashMediaModel track : tracks) {
                if (track == null) continue;
                java.util.List<String> urls = com.xx.blbl.playback.PlaybackCdn.candidateUrls(track);
                if (urls.contains(selectedUrl)) {
                    return track;
                }
            }
        }
        return null;
    }

    public final NetworkManager network() {
        return this.networkManagerLazy.getValue();
    }

    /**
     * Snapshots the part a play-info request is about to fetch and hands it to
     * the fragment before any call leaves.
     *
     * <p>{@code requestPlayInfo()} and {@code startPlayback()} both run after callers rewrote the mutable
     * {@code VideoModel} (episode/page switch), so the fragment cannot read it
     * later and still know what the request was for. PGC and live playback pass
     * an ineligible identity, which disables previews instead of leaving the
     * previous video's frames bound.</p>
     */
    private SeekPreviewRequestToken beginSeekPreviewRequest(boolean normalUgc) {
        VideoModel model = this.currentVideo;
        VideoPlayerFragment owner = (VideoPlayerFragment) this.fragmentRef.get();
        this.reloadSlot.cancel();
        if (owner == null) {
            return null;
        }
        owner.onNewPlaybackSelectionRequested();
        boolean eligible = normalUgc && model != null
                && model.getEpid() == 0 && model.getSid() == 0;
        return owner.beginSeekPreviewRequest(
                model != null ? model.getAid() : 0L,
                model != null ? model.getBvid() : null,
                model != null ? model.getCid() : 0L,
                eligible);
    }

    /**
     * Records the stage a normal (non-reload) request is about to enter.
     *
     * <p>A fresh request also supersedes whatever a previous stop left
     * unfinished: that interrupted target is no longer what the page wants.</p>
     */
    private void enterOrdinaryStage(int stage) {
        this.ordinaryStage = stage;
        this.interruptedOrdinaryStage = ORDINARY_STAGE_NONE;
    }

    /** Records the target of the normal answer that was just installed. */
    private void recordInstalledTarget() {
        VideoModel model = this.currentVideo;
        if (model == null) {
            return;
        }
        this.installedAid = model.getAid();
        this.installedCid = model.getCid();
        this.installedEpid = model.getEpid();
        this.hasInstalledTarget = true;
    }

    /**
     * Marks that the normal request is no longer in flight: it either installed
     * or failed. A later resume may only rebuild an answer for the same part.
     */
    public final void settleOrdinaryRequest() {
        this.ordinaryStage = ORDINARY_STAGE_NONE;
    }

    /** Returns true while a normal play-info selection (episode, part, quality) is in flight. */
    public final boolean hasPendingNormalSelection() {
        return this.ordinaryStage != ORDINARY_STAGE_NONE;
    }

    /** Returns true while any reload request (manual or automatic) is pending in {@link #reloadSlot}. */
    public final boolean hasPendingReload() {
        return this.reloadSlot.current() != null;
    }

    /**
     * Called by the fragment while it pauses or stops, before the preview token
     * is dropped: remembers that the selected part still needs an answer.
     */
    public final void markOrdinaryRequestInterrupted() {
        if (this.ordinaryStage != ORDINARY_STAGE_NONE) {
            this.interruptedOrdinaryStage = this.ordinaryStage;
        }
    }

    /** Called when the view is destroyed: nothing from this view is still owed. */
    public final void cancelInterruptedOrdinaryRequest() {
        this.ordinaryStage = ORDINARY_STAGE_NONE;
        this.interruptedOrdinaryStage = ORDINARY_STAGE_NONE;
    }

    /**
     * Reissues the normal request a lifecycle stop interrupted.
     *
     * <p>A resumed page must ask again for the part that is selected now. The
     * previous answer ({@code x0}) describes the part that was on screen, so it
     * must not be installed over the newer selection. Its saved position is
     * only dropped when the selection is a different part; a same-part quality
     * switch keeps the position it recorded.</p>
     *
     * @return true when a request was reissued; the caller must then skip x0
     */
    public final boolean resumeInterruptedOrdinaryRequest() {
        int stage = this.interruptedOrdinaryStage;
        this.interruptedOrdinaryStage = ORDINARY_STAGE_NONE;
        if (stage == ORDINARY_STAGE_NONE) {
            return false;
        }
        VideoModel model = this.currentVideo;
        if (model == null) {
            return false;
        }
        boolean sameAsInstalled = !this.hasInstalledTarget
                || (model.getAid() == this.installedAid
                        && model.getCid() == this.installedCid
                        && model.getEpid() == this.installedEpid);
        if (!sameAsInstalled) {
            // d0 still holds the position of the part that was on screen; it must
            // not seek a different part to that position.
            this.resumePositionMs = 0L;
        }
        if (stage == ORDINARY_STAGE_PREFETCH) {
            startPlayback();
        } else {
            requestPlayInfo();
        }
        return true;
    }

    /**
     * True when {@code x0} is the answer for the part selected now.
     *
     * <p>A failed request for a different part leaves {@code x0} describing what
     * was playing before; resuming that answer would play the previous part over
     * the current selection. Only a matching target may be rebuilt.</p>
     */
    public final boolean canRestoreInstalledPlayback() {
        VideoModel model = this.currentVideo;
        if (this.playbackType == 2 || this.ordinaryStage != ORDINARY_STAGE_NONE
                || this.installedPlayInfo == null || model == null || !this.hasInstalledTarget) {
            return false;
        }
        return model.getAid() == this.installedAid
                && model.getCid() == this.installedCid
                && model.getEpid() == this.installedEpid;
    }

    public final void clearSubtitleStateForNewSource() {
        this.subtitleSourceToken++;
        this.subtitleFetchToken++;
        this.subtitles = null;
        this.subtitleCues = null;
        this.viewPoints = null;
        this.dmMaskInfo = null;
        VideoPlayerFragment page = (VideoPlayerFragment) this.fragmentRef.get();
        if (page != null && page.subtitleTextView != null) {
            page.subtitleTextView.setText("");
            page.subtitleTextView.setVisibility(8);
        }
    }

    public final void requestPlayInfo() {
        if (this.playbackType != 2) {
            invalidateLiveSession(true);
        }
        clearSubtitleStateForNewSource();
        // The request boundary is where a part change becomes visible: o5.e has
        // already rewritten VideoModel.cid in place, so the fragment gets an
        // immutable snapshot and hides/cancels the old preview before the
        // request leaves. A quality switch of the same part keeps it. The token
        // travels with this request's callbacks so a late older answer is not
        // mistaken for the current part.
        SeekPreviewRequestToken seekPreviewRequest = beginSeekPreviewRequest(this.playbackType == 0);
        // Any normal (re)load supersedes a manual reload that is still in flight:
        // switching episode, page or quality changes the title/stream the pending
        // answer was requested for, so that answer must not be applied later.
        this.reloadSlot.cancel();
        VideoModel videoModel = this.currentVideo;
        if (videoModel != null) {
            enterOrdinaryStage(ORDINARY_STAGE_STREAM);
            if (videoModel.getEpid() == 0 && videoModel.getSid() == 0) {
                requestWbiPlayInfo(seekPreviewRequest);
                return;
            }
            VideoModel videoModel2 = this.currentVideo;
            if (videoModel2 != null) {
                com.xx.blbl.playback.diagnostics.AppFileLog.info("PLAY",
                        "T1_PLAYINFO_REQ endpoint=PGC cid=" + videoModel2.getCid()
                                + " reqQn=" + this.requestedVideoQuality.getCode());
                NetworkManager f7 = network();
                Long valueOf = Long.valueOf(videoModel2.getAid());
                String bvid = videoModel2.getBvid();
                Long valueOf2 = Long.valueOf(videoModel2.getEpid());
                Long valueOf3 = Long.valueOf(videoModel2.getCid());
                int code = this.requestedVideoQuality.getCode();
                FnvalGenerator fnvalGenerator = FnvalGenerator.INSTANCE;
                f7.getVideoPlayPgcInfo(valueOf, bvid, valueOf2, valueOf3, code, fnvalGenerator.getFnval(this.requestedVideoQuality), fnvalGenerator.getFourk(this.requestedVideoQuality), new PlayInfoResponseCallback(this, 1, seekPreviewRequest));
            }
        }
    }

    /**
     * Sends the ordinary/UGC play-info request.
     *
     * <p>The no-argument form is a direct part change (e.g. the interaction
     * graph selecting another cid): it opens its own request boundary so the old
     * part's preview is dropped before the request leaves.</p>
     */
    public final void requestWbiPlayInfo() {
        requestWbiPlayInfo(beginSeekPreviewRequest(this.playbackType == 0));
    }

    public final void requestWbiPlayInfo(SeekPreviewRequestToken seekPreviewRequest) {
        VideoModel videoModel = this.currentVideo;
        if (videoModel != null) {
            enterOrdinaryStage(ORDINARY_STAGE_STREAM);
            com.xx.blbl.playback.diagnostics.AppFileLog.info("PLAY",
                    "T1_PLAYINFO_REQ endpoint=WBI cid=" + videoModel.getCid()
                            + " reqQn=" + this.requestedVideoQuality.getCode());
            NetworkManager f7 = network();
            Long valueOf = Long.valueOf(videoModel.getAid());
            String bvid = videoModel.getBvid();
            long cid = videoModel.getCid();
            int code = this.requestedVideoQuality.getCode();
            FnvalGenerator fnvalGenerator = FnvalGenerator.INSTANCE;
            f7.getVideoPlayInfoWbi(valueOf, bvid, cid, code, fnvalGenerator.getFnval(this.requestedVideoQuality), fnvalGenerator.getFourk(this.requestedVideoQuality), new PlayInfoResponseCallback(this, 2, seekPreviewRequest));
        }
    }

    /**
     * Fetches a new play url for the title that is already playing.
     *
     * <p>The route mirrors {@link #requestPlayInfo()}: PGC titles use the season endpoint and
     * everything else starts with WBI, which may fall back to the plain endpoint.
     * The request asks for the tier the snapshot recorded as playing, not the
     * configured preference ({@code k0}), so the answer can still contain it; the
     * response is tagged with {@code session} so a superseded answer cannot
     * replace the source.
     */
    /**
     * Marks an active reload session as failed and notifies the player fragment so
     * pending auto-recovery / watchdog / seamless-rebuild flags never stay stuck.
     * Superseded sessions are ignored because {@link PlaybackReloadSlot#fail} returns false.
     */
    /**
     * Classifies reload transport/HTTP failures: IO errors and transient HTTP
     * gateway/timeout/rate-limit statuses (408, 429, 5xx) are retryable; HTTP
     * client/entitlement errors (e.g. 400, 401, 403, 404, 410) are terminal.
     */
    static boolean isRetryableReloadFailure(Throwable th) {
        Throwable cur = th;
        for (int depth = 0; cur != null && depth < 8; depth++) {
            if (cur instanceof retrofit2.HttpException) {
                int code = ((retrofit2.HttpException) cur).code();
                return code == 408 || code == 429 || (code >= 500 && code <= 599);
            }
            cur = cur.getCause();
        }
        return true;
    }

    public final void failReloadSession(PlaybackReloadSession session) {
        failReloadSession(session, false);
    }

    public final void failReloadSession(PlaybackReloadSession session, boolean retryable) {
        if (this.reloadSlot.fail(session)) {
            VideoPlayerFragment frag = (VideoPlayerFragment) this.fragmentRef.get();
            if (frag != null) {
                frag.onReloadSessionFailed(retryable);
            }
        }
    }

    public final void reloadCurrent(PlaybackReloadSession session) {
        VideoModel videoModel = this.currentVideo;
        if (session == null || videoModel == null
                || !session.snapshot().matches(videoModel.getAid(), videoModel.getCid(), videoModel.getEpid())) {
            failReloadSession(session);
            return;
        }
        if (videoModel.getEpid() == 0 && videoModel.getSid() == 0) {
            reloadWbi(session);
        } else {
            reloadPgc(session);
        }
    }

    private void reloadPgc(PlaybackReloadSession session) {
        VideoModel videoModel = this.currentVideo;
        if (videoModel == null) {
            failReloadSession(session);
            return;
        }
        VideoQuality requested = PlaybackReloadPolicy.requestQuality(session.snapshot(), this.requestedVideoQuality);
        NetworkManager f7 = network();
        int code = requested.getCode();
        FnvalGenerator fnvalGenerator = FnvalGenerator.INSTANCE;
        f7.getVideoPlayPgcInfo(Long.valueOf(videoModel.getAid()), videoModel.getBvid(),
                Long.valueOf(videoModel.getEpid()), Long.valueOf(videoModel.getCid()), code,
                fnvalGenerator.getFnval(requested), fnvalGenerator.getFourk(requested),
                new PlayInfoResponseCallback(this, RELOAD_PGC, session));
    }

    private void reloadWbi(PlaybackReloadSession session) {
        VideoModel videoModel = this.currentVideo;
        if (videoModel == null) {
            failReloadSession(session);
            return;
        }
        VideoQuality requested = PlaybackReloadPolicy.requestQuality(session.snapshot(), this.requestedVideoQuality);
        NetworkManager f7 = network();
        int code = requested.getCode();
        FnvalGenerator fnvalGenerator = FnvalGenerator.INSTANCE;
        f7.getVideoPlayInfoWbi(Long.valueOf(videoModel.getAid()), videoModel.getBvid(),
                videoModel.getCid(), code, fnvalGenerator.getFnval(requested),
                fnvalGenerator.getFourk(requested), new PlayInfoResponseCallback(this, RELOAD_WBI, session));
    }

    /** Non-WBI fallback when the reload's WBI answer carries no DASH video. */
    final void reloadOrdinary(PlaybackReloadSession session) {
        if (!this.reloadSlot.isCurrent(session)) {
            return;
        }
        VideoModel videoModel = this.currentVideo;
        if (videoModel == null
                || !session.snapshot().matches(videoModel.getAid(), videoModel.getCid(), videoModel.getEpid())) {
            failReloadSession(session, false);
            return;
        }
        VideoQuality requested = PlaybackReloadPolicy.requestQuality(session.snapshot(), this.requestedVideoQuality);
        NetworkManager f7 = network();
        int code = requested.getCode();
        FnvalGenerator fnvalGenerator = FnvalGenerator.INSTANCE;
        f7.getVideoPlayInfo(Long.valueOf(videoModel.getAid()), videoModel.getBvid(),
                videoModel.getCid(), code, fnvalGenerator.getFnval(requested),
                fnvalGenerator.getFourk(requested), new StreamAndSubtitleCallback(this, RELOAD_ORDINARY, session));
    }

    /**
     * Takes one reload response: applies it when it still describes the playing
     * title, otherwise drops it. A failed reload stays silent, matching the
     * manual reload contract instead of the normal play-failure toast.
     */
    public final void applyReloadResponse(PlaybackReloadSession session, PlayInfoModel playInfoModel) {
        if (!this.reloadSlot.isCurrent(session)) {
            return;
        }
        VideoModel videoModel = this.currentVideo;
        if (playInfoModel == null || videoModel == null
                || !session.snapshot().matches(videoModel.getAid(), videoModel.getCid(), videoModel.getEpid())) {
            failReloadSession(session);
            return;
        }
        VideoPlayerFragment frag = (VideoPlayerFragment) this.fragmentRef.get();
        if (frag != null && !frag.matchesActiveReloadSourceGeneration()) {
            failReloadSession(session, false);
            return;
        }
        if (!PlaybackReloadSources.installable(playInfoModel)) {
            // Nothing in this answer can be installed (no playable DASH track, or a
            // durl list with a null/url-less segment). Drop it before x0/v/w/p are
            // replaced: a failed reload must leave the playing stream, its menus
            // and its tracks exactly as they are.
            failReloadSession(session, false);
            return;
        }
        if (frag != null && !frag.canSafelyInstallReload(session, playInfoModel)) {
            failReloadSession(session, false);
            return;
        }
        applyReload(session, playInfoModel);
        if (this.reloadSlot.isCurrent(session)) {
            failReloadSession(session, false);
        }
    }

    /**
     * Refreshes only the stream fields of a reload and rebuilds the player item.
     *
     * <p>{@link #installPlayInfo(PlayInfoModel)} also refetches detail, danmaku and interaction
     * data. Those callbacks may seek the player back to zero (the interaction
     * graph does), which would discard the position a reload must keep. Skipping
     * them is safe because aid, cid and episode did not change.
     */
    private void applyReload(PlaybackReloadSession session, PlayInfoModel playInfoModel) {
        this.installedPlayInfo = playInfoModel;
        DashInfoModel dash = playInfoModel.getDash();
        this.dashVideos = dash != null ? dash.getVideo() : null;
        this.dashAudios = DashAudioSelector.collectTracks(playInfoModel);
        // Replace the segment list wholesale: a failed or DASH-only answer must not
        // leave the previous response's durl list behind as the playback source.
        this.durlSegments = playInfoModel.getDurl();
        VideoPlayerFragment uVar = (VideoPlayerFragment) this.fragmentRef.get();
        if (uVar != null) {
            // The session travels with the response it belongs to. Y must never
            // complete a pending reload just because one happens to be open.
            uVar.applyPlayInfo(playInfoModel, session);
        }
    }

    public final String selectDashVideoUrl() {
        // K is the tier the installed response was fetched for (Y keeps it there instead of
        // rewriting it to the accept-menu entry). This in-place codec/audio switch re-selects
        // inside that same response, so the request tier is also the right target: if the
        // requested track is absent, the normal ladder still falls back to the closest below.
        VideoQuality requested = this.selectedVideoQuality;
        int targetQn = requested != null ? requested.getCode() : -1;
        DashVideoSelector.Selection selection = DashVideoSelector.select(this.dashVideos, targetQn,
                this.preferredVideoCodec, this.fallbackVideoCodec);
        if (selection.media == null) {
            return "";
        }
        if (selection.codec != null) {
            this.preferredVideoCodec = selection.codec;
        }
        // A manual codec or audio switch installs this track too, so the applied state must
        // follow it; otherwise a reload would re-apply the codec that was playing before.
        this.lastSelectedVideoMedia = selection.media;
        this.playbackVideo.record(selection, requested, true);
        String url = selection.url;
        return url == null ? "" : url;
    }

    void applyPlayerInfo(PlayerInfoDataWrapper data) {
        applyPlayerInfo(data, this.subtitleSourceToken);
    }

    void applyPlayerInfo(PlayerInfoDataWrapper data, int expectedSourceToken) {
        if (expectedSourceToken != this.subtitleSourceToken) {
            return;
        }
        SubtitleWrapper wrapper = data == null ? null : data.getSubtitle();
        List<SubtitleInfoModel> tracks = wrapper == null ? null : wrapper.getSubtitles();
        VideoPlayerFragment page = (VideoPlayerFragment) fragmentRef.get();
        if (tracks == null || tracks.isEmpty()) {
            this.subtitles = null;
            this.subtitleCues = null;
            if (page != null) {
                page.hideSubtitleButton(false);
                if (page.subtitleTextView != null) {
                    page.subtitleTextView.setText("");
                    page.subtitleTextView.setVisibility(8);
                }
            }
        } else {
            // The page appends an Off row. Its index is the original number of tracks.
            ArrayList<SubtitleInfoModel> options = tracks instanceof ArrayList
                    ? (ArrayList<SubtitleInfoModel>) tracks : new ArrayList<>(tracks);
            subtitles = options;
            Context appCtx = AppController.accessor.get();
            int mode = SubtitlePreferences.getMode(appCtx);
            String preferredLan = SubtitlePreferences.getPreferredLan(appCtx);
            selectedSubtitleIndex = com.xx.blbl.playback.SubtitleSelector.chooseIndex(
                    options, mode, preferredLan, subtitleEnabled);
            if (page != null) {
                page.setAvailableSubtitles(options);
                if (page.isAdded() && page.playerView != null) {
                    page.playerView.selectSubtitle(selectedSubtitleIndex);
                }
            }
            fetchSelectedSubtitle();
        }

        this.viewPoints = data == null ? null : data.getViewPoints();
        this.dmMaskInfo = data == null ? null : data.getDmMask();
        if (page != null) {
            page.onPlayerExtraMetadataLoaded(this.viewPoints, this.dmMaskInfo);
        }

        InteractionInfo interaction = data == null ? null : data.getInteraction();
        if (interaction != null && !"".equals(interaction.getGraph_version())) {
            isInteractiveVideo = true;
            interactionGraphVersion = Objects.requireNonNull(interaction.getGraph_version(), "<set-?>");
            if (page != null && page.player != null) {
                page.player.seekTo(0L);
            }
            fetchInteractionVideoInfo(this);
        }
    }

    public final void selectSubtitleByIndex(int index) {
        this.selectedSubtitleIndex = index;
        this.subtitleCues = null;
        this.subtitleFetchToken++;
        List list = this.subtitles;
        Context appCtx = AppController.accessor.get();
        if (list == null || index < 0 || index >= list.size()
                || com.xx.blbl.playback.SubtitleSelector.isOffEntry((SubtitleInfoModel) list.get(index))) {
            SubtitlePreferences.saveExplicitOff(appCtx);
            VideoPlayerFragment page = (VideoPlayerFragment) this.fragmentRef.get();
            if (page != null && page.subtitleTextView != null) {
                page.subtitleTextView.setText("");
                page.subtitleTextView.setVisibility(8);
            }
        } else {
            SubtitleInfoModel chosen = (SubtitleInfoModel) list.get(index);
            SubtitlePreferences.saveExplicitTrack(appCtx, chosen.getLan());
        }
        VideoPlayerFragment page = (VideoPlayerFragment) this.fragmentRef.get();
        if (page != null && page.isAdded() && page.playerView != null) {
            page.playerView.selectSubtitle(index);
        }
        fetchSelectedSubtitle();
    }

    public final void fetchSelectedSubtitle() {
        int sourceToken = this.subtitleSourceToken;
        int fetchToken = ++this.subtitleFetchToken;
        List list = this.subtitles;
        if (list != null) {
            int i4 = this.selectedSubtitleIndex;
            if (i4 < 0 || i4 >= list.size() || TextUtils.isEmpty(((SubtitleInfoModel) list.get(this.selectedSubtitleIndex)).getSubtitle_url())) {
                this.subtitleCues = null;
            } else {
                String url = ((SubtitleInfoModel) list.get(this.selectedSubtitleIndex)).getSubtitle_url();
                if (url.startsWith("//")) {
                    url = "https:" + url;
                }
                network().getSubtitle(url, new StreamAndSubtitleCallback(this, 3, sourceToken, fetchToken));
            }
        }
    }

    public final void startPlayback() {
        VideoModel videoModel;
        String bvid;
        VideoModel videoModel2;
        VideoModel videoModel3;
        int i4 = 0;
        this.playbackType = 0;
        VideoModel videoModel4 = this.currentVideo;
        if (videoModel4 != null) {
            com.xx.blbl.playback.diagnostics.AppFileLog.beginPlaybackTrace(
                    "profile=" + com.xx.blbl.playback.media3.PlaybackRuntimeConfig.getProfile()
                            + " bvid=" + videoModel4.getBvid()
                            + " aid=" + videoModel4.getAid()
                            + " cid=" + videoModel4.getCid()
                            + " epid=" + videoModel4.getEpid()
                            + " resumeMs=" + this.resumePositionMs
                            + " reqQn=" + (this.requestedVideoQuality != null ? this.requestedVideoQuality.getCode() : -1));
            String redirect_url = videoModel4.getRedirect_url();
            if (!TextUtils.isEmpty(redirect_url)) {
                try {
                    URL url = new URL(redirect_url);
                    String path = url.getPath();
                    Objects.requireNonNull(path, "getPath(...)");
                    String str = path.substring(path.lastIndexOf('/') + 1);
                    if (str.startsWith("ss") || str.startsWith("ep")) {
                        i4 = 1;
                    } else {
                        String host = url.getHost();
                        Objects.requireNonNull(host, "getHost(...)");
                        if (host.startsWith("live")) {
                            i4 = 2;
                        }
                    }
                    this.playbackType = i4;
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
            if (videoModel4.getEpid() != 0 || videoModel4.getSid() != 0) {
                this.playbackType = 1;
            }
        }
        int i7 = this.playbackType;
        // Play kind is settled here: a switch to PGC/live must disable previews
        // before their own requests are issued; a UGC switch snapshots its part.
        // The token stays with the pre-requests below so their answers cannot
        // rewrite the page/episode model and rebuild the player for a newer page.
        SeekPreviewRequestToken seekPreviewRequest = beginSeekPreviewRequest(i7 == 0);
        invalidateLiveSession(true);
        // Live playback has no ordinary play-info request; UGC and PGC start by
        // prefetching their page/episode list before the stream is fetched.
        enterOrdinaryStage(i7 == 2 ? ORDINARY_STAGE_NONE : ORDINARY_STAGE_PREFETCH);
        if (i7 == 1) {
            VideoModel videoModel5 = this.currentVideo;
            if (videoModel5 != null) {
                try {
                    if (videoModel5.getEpid() == 0 && videoModel5.getSid() == 0) {
                        parseRedirectSeasonIds(videoModel5);
                    }
                    network().getVideoEpisodes(videoModel5.getSid() == 0 ? null : Long.valueOf(videoModel5.getSid()), videoModel5.getEpid() == 0 ? null : Long.valueOf(videoModel5.getEpid()), new EpisodeAndChatCallback(this, videoModel5, 1, seekPreviewRequest));
                } catch (Exception e2) {
                    e2.printStackTrace();
                    VideoModel videoModel6 = this.currentVideo;
                    if (videoModel6 != null) {
                        network().getVideoPv(Long.valueOf(videoModel6.getAid()), videoModel6.getBvid(), new StreamAndSubtitleCallback(this, 4, seekPreviewRequest));
                    }
                }
            }
            VideoModel videoModel7 = this.currentVideo;
            if (!isIncognitoEnabled()) {
                AppAnalytics.event("playPgc", String.valueOf(videoModel7 != null ? videoModel7.getTitle() : null));
            }
        } else if (i7 != 2) {
            VideoModel videoModel8 = this.currentVideo;
            if (videoModel8 != null) {
                network().getVideoPv(Long.valueOf(videoModel8.getAid()), videoModel8.getBvid(), new StreamAndSubtitleCallback(this, 4, seekPreviewRequest));
            }
            VideoModel videoModel9 = this.currentVideo;
            if (!isIncognitoEnabled()) {
                AppAnalytics.event("playUgc", String.valueOf(videoModel9 != null ? videoModel9.getTitle() : null));
            }
        } else {
            VideoModel videoModel10 = this.currentVideo;
            if (videoModel10 != null) {
                this.triedLiveLineUrls.clear();
                this.liveStreamPlan = null;
                requestLivePlayInfoV2(videoModel10.getAid(), this.liveRequestedQn);
            }
            VideoModel videoModel11 = this.currentVideo;
            if (!isIncognitoEnabled()) {
                AppAnalytics.event("playLive", String.valueOf(videoModel11 != null ? videoModel11.getTitle() : null));
            }
        }
        clearSubtitleStateForNewSource();
        VideoModel videoModel12 = this.currentVideo;
        if (videoModel12 != null && (bvid = videoModel12.getBvid()) != null && (videoModel2 = this.currentVideo) != null && videoModel2.getAid() == 0 && !TextUtils.isEmpty(bvid) && (videoModel3 = this.currentVideo) != null) {
            videoModel3.setAid(VideoId.toAid(bvid));
        }
        VideoModel videoModel13 = this.currentVideo;
        if (videoModel13 != null) {
            long aid = videoModel13.getAid();
            if (aid != 0) {
                VideoModel videoModel14 = this.currentVideo;
                if (!TextUtils.isEmpty(videoModel14 != null ? videoModel14.getBvid() : null) || (videoModel = this.currentVideo) == null) {
                    return;
                }
                videoModel.setBvid(VideoId.toBvid(aid));
            }
        }
    }

    public final void invalidateLiveSession(boolean clearPlan) {
        this.liveStreamRequestGen++;
        this.liveChatRequestGen++;
        WebSocketEcho socket = this.liveChatClient;
        this.liveChatClient = null;
        this.activeLiveChatRoomId = 0L;
        if (socket != null) {
            socket.release();
        }
        if (clearPlan) {
            this.liveStreamPlan = null;
            this.liveStreamUrls = null;
            this.triedLiveLineUrls.clear();
        }
    }

    public final boolean isLivePageForeground() {
        VideoPlayerFragment frag = (VideoPlayerFragment) this.fragmentRef.get();
        return frag != null && frag.isLiveViewActive();
    }

    public final boolean isLiveSessionCurrent(int expectedGen, long expectedRoomId) {
        if (this.playbackType != 2 || expectedGen != this.liveStreamRequestGen || !isLivePageForeground()) {
            return false;
        }
        VideoModel vm = this.currentVideo;
        if (vm == null) {
            return false;
        }
        if (expectedRoomId <= 0L || vm.getAid() == expectedRoomId) {
            return true;
        }
        return this.liveStreamPlan != null && this.liveStreamPlan.getCanonicalRoomId() == expectedRoomId;
    }

    public final boolean isLiveChatSessionCurrent(int expectedChatGen, long expectedRoomId) {
        return this.playbackType == 2
                && expectedChatGen == this.liveChatRequestGen
                && this.activeLiveChatRoomId > 0L
                && this.activeLiveChatRoomId == expectedRoomId
                && isLivePageForeground();
    }

    public final boolean resumeLivePlayback() {
        if (this.playbackType != 2 || this.currentVideo == null || !isLivePageForeground()) {
            return false;
        }
        VideoPlayerFragment frag = (VideoPlayerFragment) this.fragmentRef.get();
        if (frag == null) {
            return false;
        }
        long roomId = this.currentVideo.getAid();
        if (this.liveStreamPlan != null && this.liveStreamPlan.hasPlayableLine()) {
            long planRoom = this.liveStreamPlan.getCanonicalRoomId();
            if (planRoom <= 0L || planRoom == roomId || roomId <= 0L) {
                frag.startLivePlayback();
                ensureLiveChatConnected(planRoom > 0L ? planRoom : roomId);
                return true;
            }
        }
        if (this.liveStreamUrls != null && !this.liveStreamUrls.isEmpty()) {
            frag.startLivePlayback();
            ensureLiveChatConnected(roomId);
            return true;
        }
        if (roomId > 0L) {
            requestLivePlayInfoV2(roomId, this.liveRequestedQn);
            return true;
        }
        return false;
    }

    public static int mapLiveQnToV1Quality(int qn, int fallbackCode) {
        if (qn <= 0) {
            return fallbackCode > 0 ? fallbackCode : 4;
        }
        if (qn >= 10000) return 4;
        if (qn >= 400) return 3;
        if (qn >= 250) return 2;
        return 1;
    }

    public final void requestLivePlayInfoV2(long roomId, int qn) {
        if (this.playbackType != 2 || roomId <= 0L) {
            return;
        }
        int gen = ++this.liveStreamRequestGen;
        this.liveRequestedQn = qn > 0 ? qn : 10000;
        network().getLiveRoomPlayInfoV2(roomId, this.liveRequestedQn,
                StreamAndSubtitleCallback.forLiveV2(this, gen, roomId, this.liveRequestedQn));
    }

    public final void requestLiveFallbackV1(long roomId, int expectedGen) {
        if (!isLiveSessionCurrent(expectedGen, roomId) || roomId <= 0L) {
            return;
        }
        int v1Quality = mapLiveQnToV1Quality(this.liveRequestedQn,
                this.selectedLiveQuality != null ? this.selectedLiveQuality.getCode() : 4);
        network().getLiveUrl(roomId, v1Quality,
                StreamAndSubtitleCallback.forLiveV1(this, expectedGen, roomId));
    }

    public final void ensureLiveChatConnected(long canonicalRoomId) {
        if (this.playbackType != 2 || !isLivePageForeground()) {
            return;
        }
        long targetRoom = canonicalRoomId > 0L
                ? canonicalRoomId
                : (this.currentVideo != null ? this.currentVideo.getAid() : 0L);
        if (targetRoom <= 0L) {
            return;
        }
        if (this.liveChatClient != null && this.activeLiveChatRoomId == targetRoom) {
            return;
        }
        int chatGen = ++this.liveChatRequestGen;
        this.activeLiveChatRoomId = targetRoom;
        VideoModel chatModel = new VideoModel();
        chatModel.setAid(targetRoom);
        network().getLiveChatRoomUrl(targetRoom,
                EpisodeAndChatCallback.forLiveChat(this, chatModel, chatGen));
    }

    public final void switchLiveQuality(int qn) {
        if (qn <= 0) {
            return;
        }
        VideoModel vm = this.currentVideo;
        if (vm == null) {
            return;
        }
        long roomId = (this.liveStreamPlan != null && this.liveStreamPlan.getCanonicalRoomId() > 0L)
                ? this.liveStreamPlan.getCanonicalRoomId()
                : vm.getAid();
        this.triedLiveLineUrls.clear();
        requestLivePlayInfoV2(roomId, qn);
    }

    public final boolean switchLiveLine(int lineIndex) {
        com.xx.blbl.playback.live.LiveStreamPlan plan = this.liveStreamPlan;
        if (plan == null || lineIndex < 0 || lineIndex >= plan.getLines().size()) {
            return false;
        }
        this.liveStreamPlan = plan.withLine(lineIndex);
        com.xx.blbl.playback.live.LiveStreamPlan.LineOption selected = this.liveStreamPlan.getSelectedLine();
        if (selected != null) {
            this.triedLiveLineUrls.add(selected.getUrl());
        }
        VideoPlayerFragment frag = (VideoPlayerFragment) this.fragmentRef.get();
        if (frag != null) {
            frag.startLivePlayback();
        }
        return true;
    }

    public final boolean tryNextLiveLine() {
        com.xx.blbl.playback.live.LiveStreamPlan plan = this.liveStreamPlan;
        if (plan == null) {
            return false;
        }
        com.xx.blbl.playback.live.LiveStreamPlan.LineOption current = plan.getSelectedLine();
        if (current != null) {
            this.triedLiveLineUrls.add(current.getUrl());
        }
        com.xx.blbl.playback.live.LiveStreamPlan.LineOption next = plan.nextUntriedLine(this.triedLiveLineUrls);
        if (next == null) {
            return false;
        }
        int nextIdx = plan.getLines().indexOf(next);
        if (nextIdx < 0) {
            return false;
        }
        return switchLiveLine(nextIdx);
    }

    public final void exitPlayerIfConfigured() {
        VideoPlayerFragment uVar;
        if (!this.exitAfterPlay || (uVar = (VideoPlayerFragment) this.fragmentRef.get()) == null) {
            return;
        }
        uVar.exitingPlayer = true;
        MainActivity h7 = ((MainActivity) uVar.getActivity());
        if (h7 != null) {
            h7.onBackPressed();
        }
    }

    private boolean isIncognitoEnabled() {
        VideoPlayerFragment f = (VideoPlayerFragment) this.fragmentRef.get();
        return (f != null && f.isIncognitoActive())
                || IncognitoPreferences.isEnabled(AppController.accessor.get());
    }

    public final void playNext(boolean z7) {
        List list;
        List list2;
        SessionState c0457d = this.appSession;
        boolean listLoop = !z7 && c0457d.continuationPlayType == ContinuationPlayEnum.ListLoop.getOrder();
        if (!z7 && c0457d.continuationPlayType == ContinuationPlayEnum.Disable.getOrder()) {
            exitPlayerIfConfigured();
            return;
        }
        if (!z7 && c0457d.continuationPlayType == ContinuationPlayEnum.SingleLoop.getOrder()) {
            VideoPlayerFragment f = (VideoPlayerFragment) this.fragmentRef.get();
            if (f != null) {
                f.replayCurrentFromStart();
            }
            return;
        }
        if (this.isInteractiveVideo) {
            return;
        }
        int i4 = this.playbackType;
        if (i4 == 0) {
            List<UgcEpisodeModel> episodes = UgcEpisodes.flatten(this.ugcSeries);
            VideoModel playing = this.currentVideo;
            UgcEpisodes.Next nextItem = UgcEpisodes.next(episodes, this.videoPages, playing, this.currentEpisodeIndex);
            if (nextItem.kind == UgcEpisodes.Next.EPISODE) {
                UgcEpisodeModel episode = episodes.get(nextItem.index);
                VideoModel playing2 = playing;
                boolean changedVideo = playing2 == null
                        || playing2.getAid() != episode.getAid()
                        || !TextUtils.equals(playing2.getBvid(), episode.getBvid());
                if (playing != null) {
                    playing.setCid(episode.getCid());
                    playing.setBvid(episode.getBvid());
                    playing.setAid(episode.getAid());
                    playing.setTitle(episode.getTitle());
                }
                this.currentEpisodeIndex = nextItem.index;
                if (changedVideo) {
                    // The next entry is another video and owns another part
                    // list. The previous video's pages must not decide this
                    // video's progress, so fetch the entry's pages first; the
                    // answer starts the stream (a failed fetch falls back to
                    // the play-info request inside the callback).
                    this.videoPages = null;
                    SeekPreviewRequestToken partsRequest =
                            beginSeekPreviewRequest(this.playbackType == 0);
                    enterOrdinaryStage(ORDINARY_STAGE_PREFETCH);
                    network().getVideoPv(Long.valueOf(episode.getAid()), episode.getBvid(),
                            new StreamAndSubtitleCallback(this, 4, partsRequest));
                    return;
                }
                requestPlayInfo();
                return;
            }
            if (nextItem.kind == UgcEpisodes.Next.PAGE) {
                VideoPvModel page = (VideoPvModel) this.videoPages.get(nextItem.index);
                if (playing != null) {
                    playing.setCid(page.getCid());
                }
                requestPlayInfo();
                VideoPlayerFragment target = (VideoPlayerFragment) this.fragmentRef.get();
                if (target != null) {
                    target.refreshVideoMetadata();
                    return;
                }
                return;
            }
            List list3 = this.videoPages;
            WeakReference weakReference = this.fragmentRef;
            // On the last page the season index is not a second cursor, so the
            // shipped multipart advance is skipped and only the playlists below
            // may continue.
            if (nextItem.kind != UgcEpisodes.Next.PAGE_END
                    && list3 != null && !list3.isEmpty()
                    // A season episode that has no next episode must not use a
                    // leftover page list of an earlier video as its cursor.
                    && UgcEpisodes.owner(episodes, list3, this.currentVideo)
                            != UgcEpisodes.OWNER_EPISODES) {
                // The page that holds the playing CID decides the cursor; the
                // stored index may still be the season index.
                int page = UgcEpisodes.pageCursor(list3, this.currentVideo, this.currentEpisodeIndex);
                List list4 = this.videoPages;
                Objects.requireNonNull(list4);
                if (page >= 0 && page + 1 < list4.size()) {
                    VideoModel videoModel5 = this.currentVideo;
                    if (videoModel5 != null) {
                        List list5 = this.videoPages;
                        Objects.requireNonNull(list5);
                        videoModel5.setCid(((VideoPvModel) list5.get(page + 1)).getCid());
                    }
                    requestPlayInfo();
                    VideoPlayerFragment uVar = (VideoPlayerFragment) weakReference.get();
                    if (uVar != null) {
                        uVar.refreshVideoMetadata();
                        return;
                    }
                    return;
                }
            }
            if (!z7 && c0457d.continuationPlayType == ContinuationPlayEnum.PlayEpisode.getOrder()) {
                exitPlayerIfConfigured();
                return;
            }
            List list6 = this.playlistVideos;
            if (list6 != null && !list6.isEmpty() && (this.autoContinueEnabled || listLoop)) {
                ArrayList<VideoModel> remaining = new ArrayList<>(list6);
                this.currentVideo = remaining.remove(0);
                this.playlistVideos = remaining.isEmpty() ? null : remaining;
                startPlayback();
                VideoPlayerFragment uVar2 = (VideoPlayerFragment) weakReference.get();
                if (uVar2 != null) {
                    uVar2.setRelatedVideosVisible(false);
                }
                return;
            }
            if (listLoop) {
                // List loop ends with the list: no wrap back to the first
                // entry and no recommendation after the last one.
                exitPlayerIfConfigured();
                return;
            }
            List list11 = this.relatedVideos;
            if (list11 != null && !list11.isEmpty() && this.autoContinueEnabled) {
                List list12 = this.relatedVideos;
                Objects.requireNonNull(list12);
                this.currentVideo = (VideoModel) list12.get(0);
                startPlayback();
                VideoPlayerFragment uVar3 = (VideoPlayerFragment) weakReference.get();
                if (uVar3 != null) {
                    uVar3.setRelatedVideosVisible(false);
                    return;
                }
                return;
            }
        } else if (i4 == 1 && (list = this.seasonEpisodes) != null && !list.isEmpty()) {
            int i9 = this.currentEpisodeIndex + 1;
            List list13 = this.seasonEpisodes;
            Objects.requireNonNull(list13);
            if (i9 < list13.size()) {
                VideoModel videoModel6 = this.currentVideo;
                if (videoModel6 != null) {
                    List list14 = this.seasonEpisodes;
                    Objects.requireNonNull(list14);
                    videoModel6.setCid(((EpisodeModel) list14.get(this.currentEpisodeIndex + 1)).getCid());
                }
                VideoModel videoModel7 = this.currentVideo;
                if (videoModel7 != null) {
                    List list15 = this.seasonEpisodes;
                    Objects.requireNonNull(list15);
                    videoModel7.setBvid(((EpisodeModel) list15.get(this.currentEpisodeIndex + 1)).getBvid());
                }
                VideoModel videoModel8 = this.currentVideo;
                if (videoModel8 != null) {
                    List list16 = this.seasonEpisodes;
                    Objects.requireNonNull(list16);
                    videoModel8.setAid(((EpisodeModel) list16.get(this.currentEpisodeIndex + 1)).getAid());
                }
                VideoModel videoModel9 = this.currentVideo;
                if (videoModel9 != null) {
                    List list17 = this.seasonEpisodes;
                    Objects.requireNonNull(list17);
                    videoModel9.setEpid(((EpisodeModel) list17.get(this.currentEpisodeIndex + 1)).getId());
                }
                requestPlayInfo();
                return;
            } else if (listLoop) {
                EpisodeModel first = (EpisodeModel) list13.get(0);
                VideoModel videoModel6 = this.currentVideo;
                if (videoModel6 != null) {
                    videoModel6.setCid(first.getCid());
                    videoModel6.setBvid(first.getBvid());
                    videoModel6.setAid(first.getAid());
                    videoModel6.setEpid(first.getId());
                }
                this.currentEpisodeIndex = 0;
                requestPlayInfo();
                return;
            }
        }
        exitPlayerIfConfigured();
    }

    public final void parseRedirectSeasonIds(VideoModel videoModel) {
        VideoModel videoModel2;
        VideoModel videoModel3;
        try {
            String path = new URL(videoModel.getRedirect_url()).getPath();
            Objects.requireNonNull(path, "getPath(...)");
            String str = path.substring(path.lastIndexOf('/') + 1);
            if (str.startsWith("ss") && (videoModel3 = this.currentVideo) != null) {
                videoModel3.setSid(Long.parseLong(str.replace("ss", "")));
            }
            if (str.startsWith("ep") && (videoModel2 = this.currentVideo) != null) {
                videoModel2.setEpid(Long.parseLong(str.replace("ep", "")));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
