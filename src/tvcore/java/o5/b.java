package o5;

import android.content.Context;
import android.text.TextUtils;
import com.xx.blbl.playback.reload.PlaybackReloadSession;
import com.xx.blbl.model.player.DashInfoModel;
import com.xx.blbl.model.player.PlayInfoModel;
import com.xx.blbl.model.player.WatchingTotalNumberModel;
import com.xx.blbl.model.series.UgcSectionModel;
import com.xx.blbl.model.series.UgcSeriesModel;
import com.xx.blbl.model.user.OwnerModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.model.video.detail.VideoDetailModel;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.response.Base2Response;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.network.response.PlayerInfoDataWrapper;
import com.xx.blbl.ui.fragment.u;
import com.xx.blbl.ui.view.exoplayer.MyPlayerView;
import com.xx.blbl.ui.view.seekpreview.SeekPreviewRequestToken;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import e5.h;

/* JADX INFO: loaded from: classes.dex */
public final class b implements NetResultCallback {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ int a;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final /* synthetic */ e b;

    private final PlaybackReloadSession reloadSession;

    /**
     * The preview request this callback answers, carried from the fetch so a
     * superseded answer cannot bind or abort the newer request's preview.
     */
    private final SeekPreviewRequestToken seekPreviewRequest;

    public /* synthetic */ b(e eVar, int i4) {
        this(eVar, i4, (PlaybackReloadSession) null);
    }

    public b(e eVar, int i4, PlaybackReloadSession reloadSession) {
        this.a = i4;
        this.b = eVar;
        this.reloadSession = reloadSession;
        this.seekPreviewRequest = null;
    }

    public b(e eVar, int i4, SeekPreviewRequestToken seekPreviewRequest) {
        this.a = i4;
        this.b = eVar;
        this.reloadSession = null;
        this.seekPreviewRequest = seekPreviewRequest;
    }

    /**
     * Drops an answer whose request is no longer current before it can touch any
     * field, report an error or start a fallback. Manual reloads carry no
     * preview token and keep their own reload-session checks.
     */
    private boolean isSeekPreviewRequestCurrent() {
        SeekPreviewRequestToken request = this.seekPreviewRequest;
        if (request == null) {
            return true;
        }
        u owner = (u) this.b.T.get();
        return owner != null && owner.isSeekPreviewRequestCurrent(request);
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public final void onFailure(Throwable th) {
        switch (this.a) {
            case 1:
                if (!isSeekPreviewRequestCurrent()) {
                    break;
                }
                e eVar = this.b;
                u uVar = (u) eVar.T.get();
                if (uVar != null) {
                    uVar.j0(String.valueOf(th != null ? th.getMessage() : null));
                    // A failed play-info answer must not let a later response bind
                    // the part this request was made for. Only this request's own
                    // token can do that: a newer request stays untouched.
                    uVar.abortSeekPreviewRequest(this.seekPreviewRequest);
                }
                eVar.settleOrdinaryRequest();
                Context context = eVar.a;
                if (context != null) {
                    com.xx.blbl.ui.view.InAppToast.show(context, String.valueOf(th != null ? th.getMessage() : null), 0);
                }
                break;
            case 2:
                if (!isSeekPreviewRequestCurrent()) {
                    break;
                }
                e eVar2 = this.b;
                u uVar2 = (u) eVar2.T.get();
                if (uVar2 != null) {
                    uVar2.j0(String.valueOf(th != null ? th.getMessage() : null));
                    // Same as case 1: a request that never installed cannot bind.
                    uVar2.abortSeekPreviewRequest(this.seekPreviewRequest);
                }
                eVar2.settleOrdinaryRequest();
                Context context2 = eVar2.a;
                if (context2 != null) {
                    com.xx.blbl.ui.view.InAppToast.show(context2, th != null ? th.getMessage() : null, 0);
                }
                break;
            case 4:
                u uVar3 = (u) this.b.T.get();
                if (uVar3 != null) {
                    uVar3.m0(false);
                }
                break;
            case 6:
            case 7:
                this.b.reloadSlot.fail(this.reloadSession);
                break;
        }
    }

    /* JADX WARN: Code duplicated, block: B:130:0x01b2  */
    /* JADX WARN: Code duplicated, block: B:132:0x01bc  */
    /* JADX WARN: Code duplicated, block: B:86:0x0121  */
    @Override // com.xx.blbl.network.NetResultCallback
    public final void onResponse(Object obj) {
        MyPlayerView myPlayerView;
        Context context;
        PlayInfoModel playInfoModel;
        VideoModel videoModel;
        VideoDetailModel videoDetailModel;
        boolean z7;
        MyPlayerView myPlayerView3;
        OwnerModel owner;
        List<UgcSectionModel> sections;
        List list;
        h hVar;
        WatchingTotalNumberModel watchingTotalNumberModel;
        String total;
        switch (this.a) {
            case 0:
                List list2 = (List) obj;
                if (list2 != null) {
                    e eVar = this.b;
                    u uVar2 = (u) eVar.T.get();
                    if (uVar2 != null && uVar2.isAdded() && (myPlayerView = uVar2.r0) != null) {
                        myPlayerView.initDmPlayer();
                    }
                    u uVar3 = (u) eVar.T.get();
                    if (uVar3 != null) {
                        uVar3.e0(list2);
                    }
                }
                break;
            case 1:
                if (!isSeekPreviewRequestCurrent()) {
                    break;
                }
                Base2Response base2Response = (Base2Response) obj;
                e eVar2 = this.b;
                boolean playInfoSucceeded = base2Response != null && base2Response.getCode() == 0;
                playInfoModel = playInfoSucceeded
                        ? (PlayInfoModel) base2Response.getResult() : null;
                if (playInfoModel != null) {
                    eVar2.c(playInfoModel, this.seekPreviewRequest);
                } else {
                    // A failed or empty answer is terminal: no stream, no x0.
                    eVar2.settleOrdinaryRequest();
                }
                if (!playInfoSucceeded) {
                    if (!eVar2.S.b && (context = eVar2.a) != null) {
                        com.xx.blbl.ui.view.InAppToast.show(context, context.getString(com.xx.blbl.R.string.play_fail_vip), 0);
                    }
                    u uVar4 = (u) eVar2.T.get();
                    if (uVar4 != null) {
                        uVar4.j0(String.valueOf(base2Response != null ? base2Response.getMessage() : null));
                    }
                }
                break;
            case 2:
                if (!isSeekPreviewRequestCurrent()) {
                    break;
                }
                onWbiPlayInfo((BaseResponse<PlayInfoModel>) obj, this.seekPreviewRequest);
                break;
            case 3:
                BaseResponse<PlayerInfoDataWrapper> baseResponse2 = (BaseResponse<PlayerInfoDataWrapper>) obj;
                e eVar4 = this.b;
                eVar4.applyPlayerInfo(baseResponse2 == null ? null : baseResponse2.getData());
                if ((baseResponse2 == null || baseResponse2.getCode() != 0) && (videoModel = eVar4.b) != null) {
                    eVar4.f().getPlayerInfo(Long.valueOf(videoModel.getAid()), videoModel.getBvid(), videoModel.getCid(), new c(eVar4, 2));
                }
                break;
            case 4:
                BaseResponse baseResponse3 = (BaseResponse) obj;
                e eVar5 = this.b;
                boolean viewUpdated = false;
                String mid = null;
                if (baseResponse3 != null && (videoDetailModel = (VideoDetailModel) baseResponse3.getData()) != null) {
                    List<VideoModel> related = videoDetailModel.getRelated();
                    if (related != null) {
                        if (related.isEmpty()) {
                            u uVar9 = (u) eVar5.T.get();
                            if (uVar9 != null) {
                                uVar9.m0(false);
                            }
                        } else {
                            eVar5.P = related;
                            WeakReference weakReference2 = eVar5.T;
                            u uVar10 = (u) weakReference2.get();
                            if (uVar10 != null && uVar10.isAdded() && (list = uVar10.G0.P) != null && (hVar = uVar10.y0) != null) {
                                ArrayList arrayList = hVar.a;
                                arrayList.clear();
                                arrayList.addAll(list);
                                hVar.notifyDataSetChanged();
                            }
                            u uVar11 = (u) weakReference2.get();
                            if (uVar11 != null) {
                                uVar11.m0(true);
                            }
                        }
                    }
                    VideoModel view = videoDetailModel.getView();
                    if (view != null) {
                        UgcSeriesModel ugc_season = view.getUgc_season();
                        if (ugc_season != null && (sections = ugc_season.getSections()) != null && !sections.isEmpty()) {
                            eVar5.d = ugc_season;
                        }
                        VideoModel videoModel2 = eVar5.b;
                        if (videoModel2 != null) {
                            videoModel2.setOwner(view.getOwner());
                        }
                        VideoModel videoModel3 = eVar5.b;
                        if (videoModel3 != null) {
                            videoModel3.setStat(view.getStat());
                        }
                        VideoModel videoModel4 = eVar5.b;
                        if (videoModel4 != null) {
                            videoModel4.setPubdate(view.getPubdate());
                        }
                        VideoModel videoModel5 = eVar5.b;
                        if (videoModel5 != null) {
                            videoModel5.setDesc(view.getDesc());
                        }
                        int i7 = eVar5.V;
                        WeakReference weakReference3 = eVar5.T;
                        if (i7 == 0) {
                            u uVar12 = (u) weakReference3.get();
                            if (uVar12 != null) {
                                uVar12.p0();
                            }
                        } else {
                            u uVar13 = (u) weakReference3.get();
                            if (uVar13 != null) {
                                uVar13.o0();
                            }
                        }
                        u uVar14 = (u) weakReference3.get();
                        if (uVar14 != null) {
                            z7 = false;
                            VideoModel videoModel6 = eVar5.b;
                            if ((videoModel6 != null ? videoModel6.getOwner() : null) != null) {
                                VideoModel videoModel7 = eVar5.b;
                                if (videoModel7 != null && (owner = videoModel7.getOwner()) != null) {
                                    mid = owner.getMid();
                                }
                                z7 = !TextUtils.isEmpty(mid);
                            }
                            if (uVar14.isAdded() && (myPlayerView3 = uVar14.r0) != null) {
                                myPlayerView3.setShowHideOwnerInfo(z7);
                            }
                            viewUpdated = true;
                        }
                    }
                }
                if (!viewUpdated) {
                    u uVar15 = (u) eVar5.T.get();
                    if (uVar15 != null) {
                        uVar15.m0(false);
                    }
                }
                break;
            case 6:
                onReloadWbi((BaseResponse<PlayInfoModel>) obj);
                break;
            case 7:
                Base2Response reloadResponse = (Base2Response) obj;
                PlayInfoModel reloadInfo = reloadResponse == null ? null : (PlayInfoModel) reloadResponse.getResult();
                if (reloadResponse != null && reloadResponse.getCode() == 0 && reloadInfo != null) {
                    this.b.applyReloadResponse(this.reloadSession, reloadInfo);
                } else {
                    this.b.reloadSlot.fail(this.reloadSession);
                }
                break;
            default:
                BaseResponse baseResponse4 = (BaseResponse) obj;
                if (baseResponse4 != null && (watchingTotalNumberModel = (WatchingTotalNumberModel) baseResponse4.getData()) != null && (total = watchingTotalNumberModel.getTotal()) != null) {
                    e eVar6 = this.b;
                    eVar6.getClass();
                    eVar6.q0 = total;
                    u uVar16 = (u) eVar6.T.get();
                    if (uVar16 != null) {
                        uVar16.q0();
                    }
                    break;
                }
                break;
        }
    }

    /**
     * Takes exactly one outcome from an ordinary WBI answer.
     *
     * <p>{@code WbiPlayInfo.dispatch} reports the API error after selecting a
     * result, which makes a failed answer both install and fall back (and fall
     * back twice when it also has no DASH). Playback chooses here instead: a
     * successful answer with a usable DASH track installs; every other answer
     * reports its API error at most once and falls back at most once. The manual
     * reload path keeps its own {@code WbiPlayInfo}-based decision.</p>
     */
    private void onWbiPlayInfo(BaseResponse<PlayInfoModel> response,
            SeekPreviewRequestToken seekPreviewRequest) {
        e controller = this.b;
        PlayInfoModel info = response == null ? null : response.getData();
        boolean apiSucceeded = response != null && response.getCode() == 0;
        DashInfoModel dash = info == null ? null : info.getDash();
        boolean hasDashVideo = dash != null && dash.getVideo() != null && !dash.getVideo().isEmpty();
        if (apiSucceeded && hasDashVideo) {
            controller.c(info, seekPreviewRequest);
            return;
        }
        if (!apiSucceeded && !controller.S.b && controller.a != null) {
            com.xx.blbl.ui.view.InAppToast.show(controller.a,
                    String.valueOf(response == null ? null : response.getMessage()), 0);
        }
        e.b(controller, seekPreviewRequest);
    }

    /**
     * Applies a reload answer while staying silent on failure.
     *
     * <p>The WBI endpoint may answer without DASH video; that is the case its
     * non-WBI fallback exists for, so the reload asks the plain endpoint instead
     * of reporting an error. A response that failed the API is never applied with
     * this request's result: the reload has to keep playing the old stream.
     */
    private void onReloadWbi(BaseResponse<PlayInfoModel> response) {
        PlayInfoModel info = response == null ? null : response.getData();
        boolean succeeded = response != null && response.getCode() == 0;
        boolean hasDashVideo = false;
        if (info != null) {
            com.xx.blbl.model.player.DashInfoModel dash = info.getDash();
            hasDashVideo = dash != null && dash.getVideo() != null && !dash.getVideo().isEmpty();
        }
        if (succeeded && hasDashVideo) {
            this.b.applyReloadResponse(this.reloadSession, info);
        } else {
            this.b.reloadOrdinary(this.reloadSession);
        }
    }
}
