package o5;

import com.xx.blbl.analytics.AppAnalytics;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import android.view.View;
import c5.d;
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
import com.xx.blbl.ui.fragment.u;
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
public final class e {

    /* renamed from: G, reason: collision with root package name */
    public int G;

    /* renamed from: H, reason: collision with root package name */
    public final ArrayList H = new ArrayList();

    /* renamed from: I, reason: collision with root package name */
    public ArrayList I = new ArrayList();

    /* renamed from: J, reason: collision with root package name */
    public ArrayList J = new ArrayList();

    /* renamed from: K, reason: collision with root package name */
    public VideoQuality K;

    /* renamed from: L, reason: collision with root package name */
    public AudioQuality L;
    public VideoCodecEnum M;

    /* renamed from: N, reason: collision with root package name */
    public LiveQuality N;

    /* renamed from: O, reason: collision with root package name */
    public float O;

    /* renamed from: P, reason: collision with root package name */
    public List P;

    /* renamed from: Q, reason: collision with root package name */
    public List Q;

    /* renamed from: R, reason: collision with root package name */
    public final Lazy<NetworkManager> R;

    /* renamed from: S, reason: collision with root package name */
    public final d S;

    /* renamed from: T, reason: collision with root package name */
    public final WeakReference T;

    /* renamed from: U, reason: collision with root package name */
    public int U;

    /* renamed from: V, reason: collision with root package name */
    public int V;

    /* renamed from: W, reason: collision with root package name */
    public int W;

    /* renamed from: X, reason: collision with root package name */
    public int X;

    /* renamed from: Y, reason: collision with root package name */
    public boolean Y;

    /* renamed from: Z, reason: collision with root package name */
    public boolean Z;

    /* renamed from: a, reason: collision with root package name */
    public Context a;

    /* renamed from: a0, reason: collision with root package name */
    public boolean a0;

    /* renamed from: b, reason: collision with root package name */
    public VideoModel b;

    /* renamed from: b0, reason: collision with root package name */
    public VideoCodecEnum b0;

    /**
     * The video track this player instance actually installed, for the in-place reload.
     *
     * <p>Kept per player and apart from {@link #K}/{@link #b0}: those are the request and the
     * stored preference, while the applied tier and codec can be lower (or another codec) after
     * the selector falls back. Written by {@code ui.fragment.u.Y} and {@code i()} from the
     * selection that reached {@code setMediaSource}.
     */
    public final PlaybackVideoState playbackVideo = new PlaybackVideoState();

    /* renamed from: c, reason: collision with root package name */
    public List c;

    /* renamed from: c0, reason: collision with root package name */
    public AudioQuality c0;
    public UgcSeriesModel d;

    /* renamed from: d0, reason: collision with root package name */
    public long d0;
    public List e;

    /* renamed from: e0, reason: collision with root package name */
    public int e0;

    /* renamed from: f, reason: collision with root package name */
    public List f;

    /* renamed from: f0, reason: collision with root package name */
    public boolean f0;

    /* renamed from: g0, reason: collision with root package name */
    public boolean g0;

    /* renamed from: h0, reason: collision with root package name */
    public int h0;

    /* renamed from: i0, reason: collision with root package name */
    public boolean i0;

    /* renamed from: j0, reason: collision with root package name */
    public int j0;

    /* renamed from: k0, reason: collision with root package name */
    public VideoQuality k0;

    /* renamed from: l0, reason: collision with root package name */
    public boolean l0;

    /* renamed from: m0, reason: collision with root package name */
    public boolean m0;

    /* renamed from: n0, reason: collision with root package name */
    public boolean n0;
    public boolean o0;

    /* renamed from: p, reason: collision with root package name */
    public ArrayList p;

    /* renamed from: p0, reason: collision with root package name */
    public boolean p0;

    /* renamed from: q0, reason: collision with root package name */
    public String q0;

    /* renamed from: r0, reason: collision with root package name */
    public final long r0;

    /* renamed from: s0, reason: collision with root package name */
    public float s0;

    /* renamed from: t0, reason: collision with root package name */
    public boolean t0;

    /* renamed from: u0, reason: collision with root package name */
    public String u0;

    /* renamed from: v, reason: collision with root package name */
    public List v;

    /* renamed from: v0, reason: collision with root package name */
    public long v0;

    /* renamed from: w, reason: collision with root package name */
    public ArrayList w;

    /* renamed from: w0, reason: collision with root package name */
    public WebSocketEcho w0;

    /* renamed from: x, reason: collision with root package name */
    public List x;

    /* renamed from: x0, reason: collision with root package name */
    public PlayInfoModel x0;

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
    public List y;

    /* renamed from: y0, reason: collision with root package name */
    public boolean y0;

    /* renamed from: z, reason: collision with root package name */
    public int z;

    /* renamed from: z0, reason: collision with root package name */
    public final c z0;

    /** The single pending manual play-url reload, if any. */
    public final PlaybackReloadSlot reloadSlot = new PlaybackReloadSlot();

    /** {@code NetResultCallback} cases for the manual play-url reload fetch. */
    public static final int RELOAD_WBI = 6;
    public static final int RELOAD_PGC = 7;
    public static final int RELOAD_ORDINARY = 8;

    public e(u uVar) {
        VideoQuality videoQuality = VideoQuality.Q480P;
        this.K = videoQuality;
        this.L = AudioQuality.Q192K;
        this.M = VideoCodecEnum.AVC;
        this.N = LiveQuality.HighDefinition;
        this.O = 1.0f;
        this.R = KoinJavaComponent.inject(NetworkManager.class, null, null);
        this.S = KoinJavaComponent.get(d.class);
        this.T = new WeakReference(uVar);
        this.U = 1;
        this.Z = true;
        this.b0 = VideoCodecEnum.AVC;
        this.c0 = this.L;
        this.h0 = 12;
        this.j0 = 10;
        this.k0 = videoQuality;
        this.l0 = true;
        this.n0 = true;
        this.q0 = "";
        this.r0 = System.currentTimeMillis();
        this.s0 = 45.0f;
        this.u0 = "";
        this.z0 = new c(this, 5);
    }

    public static final void a(final e c1123e) {
        final VideoModel videoModel = c1123e.b;
        if (videoModel != null) {
            c1123e.f().getInteractionVideoInfo(Long.valueOf(videoModel.getAid()), videoModel.getBvid(), c1123e.u0, c1123e.v0,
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
                            c1123e.t0 = true;
                            u uVar = (u) c1123e.T.get();
                            if (uVar != null) {
                                long cid = videoModel.getCid();
                                InteractionVideoHandleView interactionVideoHandleView = uVar.F0;
                                if (interactionVideoHandleView != null) {
                                    interactionVideoHandleView.setVisibility(View.VISIBLE);
                                }
                                InteractionVideoHandleView interactionVideoHandleView2 = uVar.F0;
                                if (interactionVideoHandleView2 != null) {
                                    interactionVideoHandleView2.setCurrentCid(cid);
                                }
                                InteractionVideoHandleView interactionVideoHandleView3 = uVar.F0;
                                if (interactionVideoHandleView3 != null) {
                                    interactionVideoHandleView3.setModel(interactionModel);
                                }
                            }
                        }
                    });
        }
    }

    public static final void b(e c1123e, SeekPreviewRequestToken seekPreviewRequest) {
        VideoModel videoModel = c1123e.b;
        if (videoModel != null) {
            c1123e.enterOrdinaryStage(ORDINARY_STAGE_STREAM);
            NetworkManager f7 = c1123e.f();
            Long valueOf = Long.valueOf(videoModel.getAid());
            String bvid = videoModel.getBvid();
            long cid = videoModel.getCid();
            int code = c1123e.k0.getCode();
            FnvalGenerator fnvalGenerator = FnvalGenerator.INSTANCE;
            f7.getVideoPlayInfo(valueOf, bvid, cid, code, fnvalGenerator.getFnval(c1123e.k0), fnvalGenerator.getFourk(c1123e.k0), new c(c1123e, 1, seekPreviewRequest));
        }
    }

    public final void c(PlayInfoModel playInfoModel) {
        c(playInfoModel, null);
    }

    public final void c(PlayInfoModel playInfoModel, SeekPreviewRequestToken seekPreviewRequest) {
        // The request is terminal here even when the answer cannot install: a later
        // lifecycle stop must not replay it as if it were still pending.
        settleOrdinaryRequest();
        // The trial install below must read the candidate's own tracks, but a
        // candidate that installs nothing has to leave the playing source exactly
        // as it was: these fields are also what a same-part resume rebuilds from.
        List previousVideo = this.v;
        ArrayList previousAudio = this.w;
        ArrayList previousDurl = this.p;
        DashInfoModel dash = playInfoModel.getDash();
        this.v = dash != null ? dash.getVideo() : null;
        this.w = DashAudioSelector.collectTracks(playInfoModel);
        this.p = playInfoModel.getDurl();
        WeakReference weakReference = this.T;
        u uVar = (u) weakReference.get();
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
            this.v = previousVideo;
            this.w = previousAudio;
            this.p = previousDurl;
            return;
        }
        // Only the answer a page really installed is recoverable, and only for
        // the part the mutable model names at install time.
        this.x0 = playInfoModel;
        recordInstalledTarget();
        if (this.V == 0) {
            u uVar2 = (u) weakReference.get();
            if (uVar2 != null) {
                uVar2.m0(true);
            }
        } else {
            u uVar3 = (u) weakReference.get();
            if (uVar3 != null) {
                uVar3.m0(false);
            }
        }
        VideoModel videoModel = this.b;
        if (videoModel != null) {
            f().getVideoDetail(Long.valueOf(videoModel.getAid()), videoModel.getBvid(), new b(this, 4));
        }
        this.Y = false;
        VideoModel videoModel2 = this.b;
        if (videoModel2 != null) {
            f().getPlayerInfoWbi(Long.valueOf(videoModel2.getAid()), videoModel2.getBvid(), videoModel2.getCid(), new b(this, 3));
        }
        VideoModel videoModel3 = this.b;
        if (videoModel3 != null) {
            f().getWatchingNumber(Long.valueOf(videoModel3.getAid()), videoModel3.getBvid(), videoModel3.getCid(), new b(this, 5));
        }
    }

    public final void d() {
        MyPlayerView myPlayerView;
        SharedPreferences prefs = AppController.a.a().getSharedPreferences("BLBL", 0);
        this.l0 = prefs.getInt("dmSwitch", 1) == 1;
        d c0457d = this.S;
        this.Z = c0457d.l == ContinuationPlayEnum.Recommend.getOrder() || c0457d.l == ContinuationPlayEnum.CurrentList.getOrder() || c0457d.l == ContinuationPlayEnum.PlayEpisode.getOrder();
        this.a0 = prefs.getBoolean("exitPlayerAfterPlay", false);
        this.n0 = prefs.getBoolean("showDebug", false);
        this.m0 = prefs.getInt("showSubtitle", 0) == 1;
        this.o0 = prefs.getBoolean("showFfRe", false);
        this.p0 = prefs.getBoolean("showNextPrevious", false);
        this.O = prefs.getFloat("defaultPlaySpeed", 1.0f);
        this.f0 = prefs.getBoolean("showBottomProgressBar", false);
        this.g0 = prefs.getBoolean("showDmSwitch", false);
        this.h0 = prefs.getInt("dmFilterWeight", 12);
        this.i0 = prefs.getBoolean("allowVipColorfulDm", false);
        this.j0 = prefs.getInt("ffSeekSecond", 10);
        // Repaired defaults: the shipped 1.5.2 APK falls back to 1/80 here, which the
        // port replaced with 0/64 so an unset preference keeps AVC and 480P.
        int C7 = prefs.getInt("videoCodec", 0);
        for (VideoCodecEnum videoCodecEnum : VideoCodecEnum.values()) {
            if (videoCodecEnum.getCode() == C7) {
                this.b0 = videoCodecEnum;
                this.M = videoCodecEnum;
            }
        }
        int i4 = prefs.getInt("defaultResolution", 64);
        for (VideoQuality videoQuality : VideoQuality.values()) {
            if (videoQuality.getCode() == i4) {
                this.K = videoQuality;
            }
        }
        u uVar = (u) this.T.get();
        if (uVar != null) {
            VideoCodecEnum videoCodec = this.b0;
            Objects.requireNonNull(videoCodec, "videoCodec");
            if (uVar.isAdded() && (myPlayerView = uVar.r0) != null) {
                myPlayerView.selectVideoCodec(videoCodec);
            }
        }
        int i7 = prefs.getInt("defaultAudioTrack", 30280);
        for (AudioQuality audioQuality : AudioQuality.values()) {
            if (audioQuality.getCode() == i7) {
                this.L = audioQuality;
            }
        }
        this.k0 = this.K;
        this.s0 = (c0457d.j / 1920.0f) * prefs.getInt("subtitleTextSize", 45);
    }

    public final String e() {
        ArrayList<DashMediaModel> arrayList = this.w;
        if (arrayList == null || arrayList.isEmpty()) {
            return null;
        }
        DashAudioSelector.Selection selection = DashAudioSelector.select(arrayList, this.b0, this.c0);
        if (selection == null) {
            return null;
        }
        AudioQuality quality = selection.getQuality();
        WeakReference weakReference = this.T;
        if (selection.getSource() == DashAudioSelector.Source.DOLBY) {
            u uVar = (u) weakReference.get();
            if (uVar != null) {
                uVar.d0(quality);
            }
            this.L = quality;
        } else if (selection.getSource() == DashAudioSelector.Source.HIGHEST_ID) {
            if (quality != null) {
                this.c0 = quality;
                this.L = quality;
                u uVar2 = (u) weakReference.get();
                if (uVar2 != null) {
                    uVar2.d0(quality);
                }
            }
        } else {
            u uVar3 = (u) weakReference.get();
            if (uVar3 != null) {
                uVar3.d0(quality);
            }
        }
        return selection.getUrl();
    }

    public final NetworkManager f() {
        return this.R.getValue();
    }

    /**
     * Snapshots the part a play-info request is about to fetch and hands it to
     * the fragment before any call leaves.
     *
     * <p>{@code g()} and {@code k()} both run after callers rewrote the mutable
     * {@code VideoModel} (episode/page switch), so the fragment cannot read it
     * later and still know what the request was for. PGC and live playback pass
     * an ineligible identity, which disables previews instead of leaving the
     * previous video's frames bound.</p>
     */
    private SeekPreviewRequestToken beginSeekPreviewRequest(boolean normalUgc) {
        VideoModel model = this.b;
        u owner = (u) this.T.get();
        if (owner == null) {
            return null;
        }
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
        VideoModel model = this.b;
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
        VideoModel model = this.b;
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
            this.d0 = 0L;
        }
        if (stage == ORDINARY_STAGE_PREFETCH) {
            k();
        } else {
            g();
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
        VideoModel model = this.b;
        if (this.V == 2 || this.ordinaryStage != ORDINARY_STAGE_NONE
                || this.x0 == null || model == null || !this.hasInstalledTarget) {
            return false;
        }
        return model.getAid() == this.installedAid
                && model.getCid() == this.installedCid
                && model.getEpid() == this.installedEpid;
    }

    public final void g() {
        // The request boundary is where a part change becomes visible: o5.e has
        // already rewritten VideoModel.cid in place, so the fragment gets an
        // immutable snapshot and hides/cancels the old preview before the
        // request leaves. A quality switch of the same part keeps it. The token
        // travels with this request's callbacks so a late older answer is not
        // mistaken for the current part.
        SeekPreviewRequestToken seekPreviewRequest = beginSeekPreviewRequest(this.V == 0);
        // Any normal (re)load supersedes a manual reload that is still in flight:
        // switching episode, page or quality changes the title/stream the pending
        // answer was requested for, so that answer must not be applied later.
        this.reloadSlot.cancel();
        VideoModel videoModel = this.b;
        if (videoModel != null) {
            enterOrdinaryStage(ORDINARY_STAGE_STREAM);
            if (videoModel.getEpid() == 0 && videoModel.getSid() == 0) {
                h(seekPreviewRequest);
                return;
            }
            VideoModel videoModel2 = this.b;
            if (videoModel2 != null) {
                NetworkManager f7 = f();
                Long valueOf = Long.valueOf(videoModel2.getAid());
                String bvid = videoModel2.getBvid();
                Long valueOf2 = Long.valueOf(videoModel2.getEpid());
                Long valueOf3 = Long.valueOf(videoModel2.getCid());
                int code = this.k0.getCode();
                FnvalGenerator fnvalGenerator = FnvalGenerator.INSTANCE;
                f7.getVideoPlayPgcInfo(valueOf, bvid, valueOf2, valueOf3, code, fnvalGenerator.getFnval(this.k0), fnvalGenerator.getFourk(this.k0), new b(this, 1, seekPreviewRequest));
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
    public final void h() {
        h(beginSeekPreviewRequest(this.V == 0));
    }

    public final void h(SeekPreviewRequestToken seekPreviewRequest) {
        VideoModel videoModel = this.b;
        if (videoModel != null) {
            enterOrdinaryStage(ORDINARY_STAGE_STREAM);
            NetworkManager f7 = f();
            Long valueOf = Long.valueOf(videoModel.getAid());
            String bvid = videoModel.getBvid();
            long cid = videoModel.getCid();
            int code = this.k0.getCode();
            FnvalGenerator fnvalGenerator = FnvalGenerator.INSTANCE;
            f7.getVideoPlayInfoWbi(valueOf, bvid, cid, code, fnvalGenerator.getFnval(this.k0), fnvalGenerator.getFourk(this.k0), new b(this, 2, seekPreviewRequest));
        }
    }

    /**
     * Fetches a new play url for the title that is already playing.
     *
     * <p>The route mirrors {@link #g()}: PGC titles use the season endpoint and
     * everything else starts with WBI, which may fall back to the plain endpoint.
     * The request asks for the tier the snapshot recorded as playing, not the
     * configured preference ({@code k0}), so the answer can still contain it; the
     * response is tagged with {@code session} so a superseded answer cannot
     * replace the source.
     */
    public final void reloadCurrent(PlaybackReloadSession session) {
        VideoModel videoModel = this.b;
        if (session == null || videoModel == null
                || !session.snapshot().matches(videoModel.getAid(), videoModel.getCid(), videoModel.getEpid())) {
            this.reloadSlot.fail(session);
            return;
        }
        if (videoModel.getEpid() == 0 && videoModel.getSid() == 0) {
            reloadWbi(session);
        } else {
            reloadPgc(session);
        }
    }

    private void reloadPgc(PlaybackReloadSession session) {
        VideoModel videoModel = this.b;
        if (videoModel == null) {
            this.reloadSlot.fail(session);
            return;
        }
        VideoQuality requested = PlaybackReloadPolicy.requestQuality(session.snapshot(), this.k0);
        NetworkManager f7 = f();
        int code = requested.getCode();
        FnvalGenerator fnvalGenerator = FnvalGenerator.INSTANCE;
        f7.getVideoPlayPgcInfo(Long.valueOf(videoModel.getAid()), videoModel.getBvid(),
                Long.valueOf(videoModel.getEpid()), Long.valueOf(videoModel.getCid()), code,
                fnvalGenerator.getFnval(requested), fnvalGenerator.getFourk(requested),
                new b(this, RELOAD_PGC, session));
    }

    private void reloadWbi(PlaybackReloadSession session) {
        VideoModel videoModel = this.b;
        if (videoModel == null) {
            this.reloadSlot.fail(session);
            return;
        }
        VideoQuality requested = PlaybackReloadPolicy.requestQuality(session.snapshot(), this.k0);
        NetworkManager f7 = f();
        int code = requested.getCode();
        FnvalGenerator fnvalGenerator = FnvalGenerator.INSTANCE;
        f7.getVideoPlayInfoWbi(Long.valueOf(videoModel.getAid()), videoModel.getBvid(),
                videoModel.getCid(), code, fnvalGenerator.getFnval(requested),
                fnvalGenerator.getFourk(requested), new b(this, RELOAD_WBI, session));
    }

    /** Non-WBI fallback when the reload's WBI answer carries no DASH video. */
    final void reloadOrdinary(PlaybackReloadSession session) {
        VideoModel videoModel = this.b;
        if (videoModel == null) {
            this.reloadSlot.fail(session);
            return;
        }
        VideoQuality requested = PlaybackReloadPolicy.requestQuality(session.snapshot(), this.k0);
        NetworkManager f7 = f();
        int code = requested.getCode();
        FnvalGenerator fnvalGenerator = FnvalGenerator.INSTANCE;
        f7.getVideoPlayInfo(Long.valueOf(videoModel.getAid()), videoModel.getBvid(),
                videoModel.getCid(), code, fnvalGenerator.getFnval(requested),
                fnvalGenerator.getFourk(requested), new c(this, RELOAD_ORDINARY, session));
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
        VideoModel videoModel = this.b;
        if (playInfoModel == null || videoModel == null
                || !session.snapshot().matches(videoModel.getAid(), videoModel.getCid(), videoModel.getEpid())) {
            this.reloadSlot.fail(session);
            return;
        }
        if (!PlaybackReloadSources.installable(playInfoModel)) {
            // Nothing in this answer can be installed (no playable DASH track, or a
            // durl list with a null/url-less segment). Drop it before x0/v/w/p are
            // replaced: a failed reload must leave the playing stream, its menus
            // and its tracks exactly as they are.
            this.reloadSlot.fail(session);
            return;
        }
        applyReload(session, playInfoModel);
        if (this.reloadSlot.isCurrent(session)) {
            this.reloadSlot.fail(session);
        }
    }

    /**
     * Refreshes only the stream fields of a reload and rebuilds the player item.
     *
     * <p>{@link #c(PlayInfoModel)} also refetches detail, danmaku and interaction
     * data. Those callbacks may seek the player back to zero (the interaction
     * graph does), which would discard the position a reload must keep. Skipping
     * them is safe because aid, cid and episode did not change.
     */
    private void applyReload(PlaybackReloadSession session, PlayInfoModel playInfoModel) {
        this.x0 = playInfoModel;
        DashInfoModel dash = playInfoModel.getDash();
        this.v = dash != null ? dash.getVideo() : null;
        this.w = DashAudioSelector.collectTracks(playInfoModel);
        // Replace the segment list wholesale: a failed or DASH-only answer must not
        // leave the previous response's durl list behind as the playback source.
        this.p = playInfoModel.getDurl();
        u uVar = (u) this.T.get();
        if (uVar != null) {
            // The session travels with the response it belongs to. Y must never
            // complete a pending reload just because one happens to be open.
            uVar.Y(playInfoModel, session);
        }
    }

    public final String i() {
        // K is the tier the installed response was fetched for (Y keeps it there instead of
        // rewriting it to the accept-menu entry). This in-place codec/audio switch re-selects
        // inside that same response, so the request tier is also the right target: if the
        // requested track is absent, the normal ladder still falls back to the closest below.
        VideoQuality requested = this.K;
        int targetQn = requested != null ? requested.getCode() : -1;
        DashVideoSelector.Selection selection = DashVideoSelector.select(this.v, targetQn,
                this.b0, this.M);
        if (selection.media == null) {
            return "";
        }
        if (selection.codec != null) {
            this.b0 = selection.codec;
        }
        // A manual codec or audio switch installs this track too, so the applied state must
        // follow it; otherwise a reload would re-apply the codec that was playing before.
        this.playbackVideo.record(selection, requested, true);
        String url = selection.url;
        return url == null ? "" : url;
    }

    void applyPlayerInfo(PlayerInfoDataWrapper data) {
        SubtitleWrapper wrapper = data == null ? null : data.getSubtitle();
        List<SubtitleInfoModel> tracks = wrapper == null ? null : wrapper.getSubtitles();
        u page = (u) T.get();
        if (tracks == null || tracks.isEmpty()) {
            if (page != null) {
                page.n0(false);
            }
        } else {
            // The page appends an Off row. Its index is the original number of tracks.
            ArrayList<SubtitleInfoModel> options = tracks instanceof ArrayList
                    ? (ArrayList<SubtitleInfoModel>) tracks : new ArrayList<>(tracks);
            f = options;
            G = m0 ? 0 : options.size();
            if (page != null) {
                page.i0(options);
                if (page.isAdded() && page.r0 != null) {
                    page.r0.selectSubtitle(G);
                }
            }
            j();
        }

        InteractionInfo interaction = data == null ? null : data.getInteraction();
        if (interaction != null && !"".equals(interaction.getGraph_version())) {
            t0 = true;
            u0 = Objects.requireNonNull(interaction.getGraph_version(), "<set-?>");
            if (page != null && page.s0 != null) {
                page.s0.seekTo(0L);
            }
            a(this);
        }
    }

    public final void j() {
        List list = this.f;
        if (list != null) {
            int i4 = this.G;
            if (i4 < 0 || i4 >= list.size() || TextUtils.isEmpty(((SubtitleInfoModel) list.get(this.G)).getSubtitle_url())) {
                this.x = null;
            } else {
                f().getSubtitle(((SubtitleInfoModel) list.get(this.G)).getSubtitle_url(), new c(this, 3));
            }
        }
    }

    public final void k() {
        VideoModel videoModel;
        String bvid;
        VideoModel videoModel2;
        VideoModel videoModel3;
        int i4 = 0;
        this.V = 0;
        VideoModel videoModel4 = this.b;
        if (videoModel4 != null) {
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
                    this.V = i4;
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
            if (videoModel4.getEpid() != 0 || videoModel4.getSid() != 0) {
                this.V = 1;
            }
        }
        int i7 = this.V;
        // Play kind is settled here: a switch to PGC/live must disable previews
        // before their own requests are issued; a UGC switch snapshots its part.
        // The token stays with the pre-requests below so their answers cannot
        // rewrite the page/episode model and rebuild the player for a newer page.
        SeekPreviewRequestToken seekPreviewRequest = beginSeekPreviewRequest(i7 == 0);
        // Live playback has no ordinary play-info request; UGC and PGC start by
        // prefetching their page/episode list before the stream is fetched.
        enterOrdinaryStage(i7 == 2 ? ORDINARY_STAGE_NONE : ORDINARY_STAGE_PREFETCH);
        if (i7 == 1) {
            VideoModel videoModel5 = this.b;
            if (videoModel5 != null) {
                try {
                    if (videoModel5.getEpid() == 0 && videoModel5.getSid() == 0) {
                        n(videoModel5);
                    }
                    f().getVideoEpisodes(videoModel5.getSid() == 0 ? null : Long.valueOf(videoModel5.getSid()), videoModel5.getEpid() == 0 ? null : Long.valueOf(videoModel5.getEpid()), new a(this, videoModel5, 1, seekPreviewRequest));
                } catch (Exception e2) {
                    e2.printStackTrace();
                    VideoModel videoModel6 = this.b;
                    if (videoModel6 != null) {
                        f().getVideoPv(Long.valueOf(videoModel6.getAid()), videoModel6.getBvid(), new c(this, 4, seekPreviewRequest));
                    }
                }
            }
            VideoModel videoModel7 = this.b;
            AppAnalytics.event("playPgc", String.valueOf(videoModel7 != null ? videoModel7.getTitle() : null));
        } else if (i7 != 2) {
            VideoModel videoModel8 = this.b;
            if (videoModel8 != null) {
                f().getVideoPv(Long.valueOf(videoModel8.getAid()), videoModel8.getBvid(), new c(this, 4, seekPreviewRequest));
            }
            VideoModel videoModel9 = this.b;
            AppAnalytics.event("playUgc", String.valueOf(videoModel9 != null ? videoModel9.getTitle() : null));
        } else {
            VideoModel videoModel10 = this.b;
            if (videoModel10 != null) {
                f().getLiveUrl(videoModel10.getAid(), this.N.getCode(), new c(this, 0));
            }
            VideoModel videoModel11 = this.b;
            AppAnalytics.event("playLive", String.valueOf(videoModel11 != null ? videoModel11.getTitle() : null));
        }
        this.x = null;
        VideoModel videoModel12 = this.b;
        if (videoModel12 != null && (bvid = videoModel12.getBvid()) != null && (videoModel2 = this.b) != null && videoModel2.getAid() == 0 && !TextUtils.isEmpty(bvid) && (videoModel3 = this.b) != null) {
            videoModel3.setAid(VideoId.toAid(bvid));
        }
        VideoModel videoModel13 = this.b;
        if (videoModel13 != null) {
            long aid = videoModel13.getAid();
            if (aid != 0) {
                VideoModel videoModel14 = this.b;
                if (!TextUtils.isEmpty(videoModel14 != null ? videoModel14.getBvid() : null) || (videoModel = this.b) == null) {
                    return;
                }
                videoModel.setBvid(VideoId.toBvid(aid));
            }
        }
    }

    public final void l() {
        u uVar;
        if (!this.a0 || (uVar = (u) this.T.get()) == null) {
            return;
        }
        uVar.K0 = true;
        MainActivity h7 = ((MainActivity) uVar.getActivity());
        if (h7 != null) {
            h7.onBackPressed();
        }
    }

    public final void m(boolean z7) {
        List list;
        List list2;
        d c0457d = this.S;
        if (!z7 && c0457d.l == ContinuationPlayEnum.Disable.getOrder()) {
            l();
            return;
        }
        if (this.t0) {
            return;
        }
        int i4 = this.V;
        if (i4 == 0) {
            List<UgcEpisodeModel> episodes = UgcEpisodes.flatten(this.d);
            VideoModel playing = this.b;
            UgcEpisodes.Next nextItem = UgcEpisodes.next(episodes, this.c, playing, this.X);
            if (nextItem.kind == UgcEpisodes.Next.EPISODE) {
                UgcEpisodeModel episode = episodes.get(nextItem.index);
                if (playing != null) {
                    playing.setCid(episode.getCid());
                    playing.setBvid(episode.getBvid());
                    playing.setAid(episode.getAid());
                    playing.setTitle(episode.getTitle());
                }
                g();
                return;
            }
            if (nextItem.kind == UgcEpisodes.Next.PAGE) {
                VideoPvModel page = (VideoPvModel) this.c.get(nextItem.index);
                if (playing != null) {
                    playing.setCid(page.getCid());
                }
                g();
                u target = (u) this.T.get();
                if (target != null) {
                    target.p0();
                    return;
                }
                return;
            }
            List list3 = this.c;
            WeakReference weakReference = this.T;
            // On the last page the season index is not a second cursor, so the
            // shipped multipart advance is skipped and only the playlists below
            // may continue.
            if (nextItem.kind != UgcEpisodes.Next.PAGE_END
                    && list3 != null && !list3.isEmpty()) {
                // The page that holds the playing CID decides the cursor; the
                // stored index may still be the season index.
                int page = UgcEpisodes.pageCursor(list3, this.b, this.X);
                List list4 = this.c;
                Objects.requireNonNull(list4);
                if (page >= 0 && page + 1 < list4.size()) {
                    VideoModel videoModel5 = this.b;
                    if (videoModel5 != null) {
                        List list5 = this.c;
                        Objects.requireNonNull(list5);
                        videoModel5.setCid(((VideoPvModel) list5.get(page + 1)).getCid());
                    }
                    g();
                    u uVar = (u) weakReference.get();
                    if (uVar != null) {
                        uVar.p0();
                        return;
                    }
                    return;
                }
            }
            if (!z7 && c0457d.l == ContinuationPlayEnum.PlayEpisode.getOrder()) {
                l();
                return;
            }
            List list6 = this.Q;
            if (list6 != null && !list6.isEmpty() && this.Z) {
                List list7 = this.Q;
                Objects.requireNonNull(list7);
                this.b = (VideoModel) list7.get(0);
                k();
                u uVar2 = (u) weakReference.get();
                if (uVar2 != null) {
                    uVar2.l0(false);
                }
                List list8 = this.Q;
                Objects.requireNonNull(list8);
                if (list8.size() > 1) {
                    List list9 = this.Q;
                    Objects.requireNonNull(list9);
                    List list10 = this.Q;
                    Objects.requireNonNull(list10);
                    list2 = list9.subList(1, list10.size());
                } else {
                    list2 = null;
                }
                this.Q = list2;
                return;
            }
            List list11 = this.P;
            if (list11 != null && !list11.isEmpty() && this.Z) {
                List list12 = this.P;
                Objects.requireNonNull(list12);
                this.b = (VideoModel) list12.get(0);
                k();
                u uVar3 = (u) weakReference.get();
                if (uVar3 != null) {
                    uVar3.l0(false);
                    return;
                }
                return;
            }
        } else if (i4 == 1 && (list = this.e) != null && !list.isEmpty()) {
            int i9 = this.X + 1;
            List list13 = this.e;
            Objects.requireNonNull(list13);
            if (i9 < list13.size()) {
                VideoModel videoModel6 = this.b;
                if (videoModel6 != null) {
                    List list14 = this.e;
                    Objects.requireNonNull(list14);
                    videoModel6.setCid(((EpisodeModel) list14.get(this.X + 1)).getCid());
                }
                VideoModel videoModel7 = this.b;
                if (videoModel7 != null) {
                    List list15 = this.e;
                    Objects.requireNonNull(list15);
                    videoModel7.setBvid(((EpisodeModel) list15.get(this.X + 1)).getBvid());
                }
                VideoModel videoModel8 = this.b;
                if (videoModel8 != null) {
                    List list16 = this.e;
                    Objects.requireNonNull(list16);
                    videoModel8.setAid(((EpisodeModel) list16.get(this.X + 1)).getAid());
                }
                VideoModel videoModel9 = this.b;
                if (videoModel9 != null) {
                    List list17 = this.e;
                    Objects.requireNonNull(list17);
                    videoModel9.setEpid(((EpisodeModel) list17.get(this.X + 1)).getId());
                }
                g();
            }
        }
        l();
    }

    public final void n(VideoModel videoModel) {
        VideoModel videoModel2;
        VideoModel videoModel3;
        try {
            String path = new URL(videoModel.getRedirect_url()).getPath();
            Objects.requireNonNull(path, "getPath(...)");
            String str = path.substring(path.lastIndexOf('/') + 1);
            if (str.startsWith("ss") && (videoModel3 = this.b) != null) {
                videoModel3.setSid(Long.parseLong(str.replace("ss", "")));
            }
            if (str.startsWith("ep") && (videoModel2 = this.b) != null) {
                videoModel2.setEpid(Long.parseLong(str.replace("ep", "")));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
