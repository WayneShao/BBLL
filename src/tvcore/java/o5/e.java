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
import com.xx.blbl.model.series.UgcSectionModel;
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
import com.xx.blbl.playback.VideoId;
import com.xx.blbl.ui.MainActivity;
import com.xx.blbl.ui.fragment.u;
import com.xx.blbl.ui.view.exoplayer.MyPlayerView;
import com.xx.blbl.ui.view.interaction.InteractionVideoHandleView;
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

    /* renamed from: y, reason: collision with root package name */
    public List y;

    /* renamed from: y0, reason: collision with root package name */
    public boolean y0;

    /* renamed from: z, reason: collision with root package name */
    public int z;

    /* renamed from: z0, reason: collision with root package name */
    public final c z0;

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

    public static final void b(e c1123e) {
        VideoModel videoModel = c1123e.b;
        if (videoModel != null) {
            NetworkManager f7 = c1123e.f();
            Long valueOf = Long.valueOf(videoModel.getAid());
            String bvid = videoModel.getBvid();
            long cid = videoModel.getCid();
            int code = c1123e.k0.getCode();
            FnvalGenerator fnvalGenerator = FnvalGenerator.INSTANCE;
            f7.getVideoPlayInfo(valueOf, bvid, cid, code, fnvalGenerator.getFnval(c1123e.k0), fnvalGenerator.getFourk(c1123e.k0), new c(c1123e, 1));
        }
    }

    public final void c(PlayInfoModel playInfoModel) {
        DashInfoModel dash = playInfoModel.getDash();
        this.v = dash != null ? dash.getVideo() : null;
        this.w = DashAudioSelector.collectTracks(playInfoModel);
        ArrayList<VideoSegmentModel> durl = playInfoModel.getDurl();
        if (durl != null && !durl.isEmpty()) {
            this.p = durl;
        }
        WeakReference weakReference = this.T;
        u uVar = (u) weakReference.get();
        if (uVar != null) {
            uVar.Y(playInfoModel);
        }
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

    public final void g() {
        VideoModel videoModel = this.b;
        if (videoModel != null) {
            if (videoModel.getEpid() == 0 && videoModel.getSid() == 0) {
                h();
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
                f7.getVideoPlayPgcInfo(valueOf, bvid, valueOf2, valueOf3, code, fnvalGenerator.getFnval(this.k0), fnvalGenerator.getFourk(this.k0), new b(this, 1));
            }
        }
    }

    public final void h() {
        VideoModel videoModel = this.b;
        if (videoModel != null) {
            NetworkManager f7 = f();
            Long valueOf = Long.valueOf(videoModel.getAid());
            String bvid = videoModel.getBvid();
            long cid = videoModel.getCid();
            int code = this.k0.getCode();
            FnvalGenerator fnvalGenerator = FnvalGenerator.INSTANCE;
            f7.getVideoPlayInfoWbi(valueOf, bvid, cid, code, fnvalGenerator.getFnval(this.k0), fnvalGenerator.getFourk(this.k0), new b(this, 2));
        }
    }

    public final String i() {
        DashVideoSelector.Selection selection = DashVideoSelector.select(this.v, this.K == VideoQuality.Dolby, this.b0, this.M);
        if (selection.media == null) {
            return "";
        }
        if (selection.codec != null) {
            this.b0 = selection.codec;
        }
        String url = selection.media.playableURLs().get(0);
        Objects.requireNonNull(url);
        return url;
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
        if (i7 == 1) {
            VideoModel videoModel5 = this.b;
            if (videoModel5 != null) {
                try {
                    if (videoModel5.getEpid() == 0 && videoModel5.getSid() == 0) {
                        n(videoModel5);
                    }
                    f().getVideoEpisodes(videoModel5.getSid() == 0 ? null : Long.valueOf(videoModel5.getSid()), videoModel5.getEpid() == 0 ? null : Long.valueOf(videoModel5.getEpid()), new a(this, videoModel5, 1));
                } catch (Exception e2) {
                    e2.printStackTrace();
                    VideoModel videoModel6 = this.b;
                    if (videoModel6 != null) {
                        f().getVideoPv(Long.valueOf(videoModel6.getAid()), videoModel6.getBvid(), new c(this, 4));
                    }
                }
            }
            VideoModel videoModel7 = this.b;
            AppAnalytics.event("playPgc", String.valueOf(videoModel7 != null ? videoModel7.getTitle() : null));
        } else if (i7 != 2) {
            VideoModel videoModel8 = this.b;
            if (videoModel8 != null) {
                f().getVideoPv(Long.valueOf(videoModel8.getAid()), videoModel8.getBvid(), new c(this, 4));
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
            UgcSeriesModel ugcSeriesModel = this.d;
            if (ugcSeriesModel != null && ugcSeriesModel.getSections() != null) {
                UgcSeriesModel ugcSeriesModel2 = this.d;
                Objects.requireNonNull(ugcSeriesModel2);
                List<UgcSectionModel> sections = ugcSeriesModel2.getSections();
                Objects.requireNonNull(sections);
                if (!sections.isEmpty()) {
                    UgcSeriesModel ugcSeriesModel3 = this.d;
                    Objects.requireNonNull(ugcSeriesModel3);
                    List<UgcSectionModel> sections2 = ugcSeriesModel3.getSections();
                    Objects.requireNonNull(sections2);
                    if (sections2.get(0).getEpisodes() != null) {
                        UgcSeriesModel ugcSeriesModel4 = this.d;
                        Objects.requireNonNull(ugcSeriesModel4);
                        List<UgcSectionModel> sections3 = ugcSeriesModel4.getSections();
                        Objects.requireNonNull(sections3);
                        List<UgcEpisodeModel> episodes = sections3.get(0).getEpisodes();
                        Objects.requireNonNull(episodes);
                        if (!episodes.isEmpty()) {
                            int i7 = this.X + 1;
                            UgcSeriesModel ugcSeriesModel5 = this.d;
                            Objects.requireNonNull(ugcSeriesModel5);
                            List<UgcSectionModel> sections4 = ugcSeriesModel5.getSections();
                            Objects.requireNonNull(sections4);
                            List<UgcEpisodeModel> episodes2 = sections4.get(0).getEpisodes();
                            Objects.requireNonNull(episodes2);
                            if (i7 < episodes2.size()) {
                                VideoModel videoModel = this.b;
                                if (videoModel != null) {
                                    UgcSeriesModel ugcSeriesModel6 = this.d;
                                    Objects.requireNonNull(ugcSeriesModel6);
                                    List<UgcSectionModel> sections5 = ugcSeriesModel6.getSections();
                                    Objects.requireNonNull(sections5);
                                    List<UgcEpisodeModel> episodes3 = sections5.get(0).getEpisodes();
                                    Objects.requireNonNull(episodes3);
                                    videoModel.setCid(episodes3.get(this.X + 1).getCid());
                                }
                                VideoModel videoModel2 = this.b;
                                if (videoModel2 != null) {
                                    UgcSeriesModel ugcSeriesModel7 = this.d;
                                    Objects.requireNonNull(ugcSeriesModel7);
                                    List<UgcSectionModel> sections6 = ugcSeriesModel7.getSections();
                                    Objects.requireNonNull(sections6);
                                    List<UgcEpisodeModel> episodes4 = sections6.get(0).getEpisodes();
                                    Objects.requireNonNull(episodes4);
                                    videoModel2.setBvid(episodes4.get(this.X + 1).getBvid());
                                }
                                VideoModel videoModel3 = this.b;
                                if (videoModel3 != null) {
                                    UgcSeriesModel ugcSeriesModel8 = this.d;
                                    Objects.requireNonNull(ugcSeriesModel8);
                                    List<UgcSectionModel> sections7 = ugcSeriesModel8.getSections();
                                    Objects.requireNonNull(sections7);
                                    List<UgcEpisodeModel> episodes5 = sections7.get(0).getEpisodes();
                                    Objects.requireNonNull(episodes5);
                                    videoModel3.setAid(episodes5.get(this.X + 1).getAid());
                                }
                                VideoModel videoModel4 = this.b;
                                if (videoModel4 != null) {
                                    UgcSeriesModel ugcSeriesModel9 = this.d;
                                    Objects.requireNonNull(ugcSeriesModel9);
                                    List<UgcSectionModel> sections8 = ugcSeriesModel9.getSections();
                                    Objects.requireNonNull(sections8);
                                    List<UgcEpisodeModel> episodes6 = sections8.get(0).getEpisodes();
                                    Objects.requireNonNull(episodes6);
                                    videoModel4.setTitle(episodes6.get(this.X + 1).getTitle());
                                }
                                g();
                                return;
                            }
                        }
                    }
                }
            }
            List list3 = this.c;
            WeakReference weakReference = this.T;
            if (list3 != null && !list3.isEmpty()) {
                int i8 = this.X + 1;
                List list4 = this.c;
                Objects.requireNonNull(list4);
                if (i8 < list4.size()) {
                    VideoModel videoModel5 = this.b;
                    if (videoModel5 != null) {
                        List list5 = this.c;
                        Objects.requireNonNull(list5);
                        videoModel5.setCid(((VideoPvModel) list5.get(this.X + 1)).getCid());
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
