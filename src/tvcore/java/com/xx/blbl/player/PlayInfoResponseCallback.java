package com.xx.blbl.player;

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
import com.xx.blbl.ui.fragment.VideoPlayerFragment;
import com.xx.blbl.ui.view.exoplayer.MyPlayerView;
import com.xx.blbl.ui.view.seekpreview.SeekPreviewRequestToken;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import com.xx.blbl.ui.adapter.video.RelatedVideoAdapter;

/* JADX INFO: loaded from: classes.dex */
public final class PlayInfoResponseCallback implements NetResultCallback {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ int requestType;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final /* synthetic */ PlaybackController controller;

    private final PlaybackReloadSession reloadSession;
    private final int subtitleSourceToken;

    /**
     * The preview request this callback answers, carried from the fetch so a
     * superseded answer cannot bind or abort the newer request's preview.
     */
    private final SeekPreviewRequestToken seekPreviewRequest;

    public /* synthetic */ PlayInfoResponseCallback(PlaybackController eVar, int i4) {
        this(eVar, i4, (PlaybackReloadSession) null);
    }

    public PlayInfoResponseCallback(PlaybackController eVar, int i4, int subtitleSourceToken) {
        this.requestType = i4;
        this.controller = eVar;
        this.reloadSession = null;
        this.seekPreviewRequest = null;
        this.subtitleSourceToken = subtitleSourceToken;
    }

    public PlayInfoResponseCallback(PlaybackController eVar, int i4, PlaybackReloadSession reloadSession) {
        this.requestType = i4;
        this.controller = eVar;
        this.reloadSession = reloadSession;
        this.seekPreviewRequest = null;
        this.subtitleSourceToken = -1;
    }

    public PlayInfoResponseCallback(PlaybackController eVar, int i4, SeekPreviewRequestToken seekPreviewRequest) {
        this.requestType = i4;
        this.controller = eVar;
        this.reloadSession = null;
        this.seekPreviewRequest = seekPreviewRequest;
        this.subtitleSourceToken = -1;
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
        VideoPlayerFragment owner = (VideoPlayerFragment) this.controller.fragmentRef.get();
        return owner != null && owner.isSeekPreviewRequestCurrent(request);
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public final void onFailure(Throwable th) {
        switch (this.requestType) {
            case 1:
                if (!isSeekPreviewRequestCurrent()) {
                    break;
                }
                PlaybackController eVar = this.controller;
                VideoPlayerFragment uVar = (VideoPlayerFragment) eVar.fragmentRef.get();
                if (uVar != null) {
                    uVar.showPlaybackError(String.valueOf(th != null ? th.getMessage() : null));
                    // A failed play-info answer must not let a later response bind
                    // the part this request was made for. Only this request's own
                    // token can do that: a newer request stays untouched.
                    uVar.abortSeekPreviewRequest(this.seekPreviewRequest);
                }
                eVar.settleOrdinaryRequest();
                Context context = eVar.context;
                if (context != null) {
                    com.xx.blbl.ui.view.InAppToast.show(context, String.valueOf(th != null ? th.getMessage() : null), 0);
                }
                break;
            case 2:
                if (!isSeekPreviewRequestCurrent()) {
                    break;
                }
                if (th instanceof retrofit2.HttpException) {
                    PlaybackController.fetchOrdinaryPlayInfo(this.controller, this.seekPreviewRequest);
                    break;
                }
                PlaybackController eVar2 = this.controller;
                VideoPlayerFragment uVar2 = (VideoPlayerFragment) eVar2.fragmentRef.get();
                if (uVar2 != null) {
                    uVar2.showPlaybackError(String.valueOf(th != null ? th.getMessage() : null));
                    // Same as case 1: a request that never installed cannot bind.
                    uVar2.abortSeekPreviewRequest(this.seekPreviewRequest);
                }
                eVar2.settleOrdinaryRequest();
                Context context2 = eVar2.context;
                if (context2 != null) {
                    com.xx.blbl.ui.view.InAppToast.show(context2, th != null ? th.getMessage() : null, 0);
                }
                break;
            case 4:
                VideoPlayerFragment uVar3 = (VideoPlayerFragment) this.controller.fragmentRef.get();
                if (uVar3 != null) {
                    uVar3.setRelatedButtonVisible(false);
                }
                break;
            case 6:
                if (th instanceof retrofit2.HttpException) {
                    if (this.controller.reloadSlot.isCurrent(this.reloadSession)) {
                        this.controller.reloadOrdinary(this.reloadSession);
                    }
                    break;
                }
                this.controller.failReloadSession(this.reloadSession,
                        PlaybackController.isRetryableReloadFailure(th));
                break;
            case 7:
                this.controller.failReloadSession(this.reloadSession,
                        PlaybackController.isRetryableReloadFailure(th));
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
        RelatedVideoAdapter hVar;
        WatchingTotalNumberModel watchingTotalNumberModel;
        String total;
        switch (this.requestType) {
            case 0:
                List list2 = (List) obj;
                if (list2 != null) {
                    PlaybackController eVar = this.controller;
                    VideoPlayerFragment uVar2 = (VideoPlayerFragment) eVar.fragmentRef.get();
                    if (uVar2 != null && uVar2.isAdded() && (myPlayerView = uVar2.playerView) != null) {
                        myPlayerView.initDmPlayer();
                    }
                    VideoPlayerFragment uVar3 = (VideoPlayerFragment) eVar.fragmentRef.get();
                    if (uVar3 != null) {
                        uVar3.updateDanmakuData(list2);
                        if (eVar.currentVideo != null) {
                            uVar3.onDanmakuXmlLoadedForPbp(eVar.currentVideo.getCid(), list2);
                        }
                    }
                }
                break;
            case 1:
                if (!isSeekPreviewRequestCurrent()) {
                    break;
                }
                Base2Response base2Response = (Base2Response) obj;
                PlaybackController eVar2 = this.controller;
                boolean playInfoSucceeded = base2Response != null && base2Response.getCode() == 0;
                playInfoModel = playInfoSucceeded
                        ? (PlayInfoModel) base2Response.getResult() : null;
                if (playInfoModel != null) {
                    eVar2.installPlayInfo(playInfoModel, this.seekPreviewRequest);
                } else {
                    // A failed or empty answer is terminal: no stream, no x0.
                    eVar2.settleOrdinaryRequest();
                }
                if (!playInfoSucceeded) {
                    if (!eVar2.appSession.isVip && (context = eVar2.context) != null) {
                        com.xx.blbl.ui.view.InAppToast.show(context, context.getString(com.xx.blbl.R.string.play_fail_vip), 0);
                    }
                    VideoPlayerFragment uVar4 = (VideoPlayerFragment) eVar2.fragmentRef.get();
                    if (uVar4 != null) {
                        uVar4.showPlaybackError(String.valueOf(base2Response != null ? base2Response.getMessage() : null));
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
                PlaybackController eVar4 = this.controller;
                int expectedToken = this.subtitleSourceToken >= 0 ? this.subtitleSourceToken : eVar4.subtitleSourceToken;
                if (expectedToken != eVar4.subtitleSourceToken) {
                    break;
                }
                eVar4.applyPlayerInfo(baseResponse2 == null ? null : baseResponse2.getData(), expectedToken);
                if ((baseResponse2 == null || baseResponse2.getCode() != 0) && (videoModel = eVar4.currentVideo) != null) {
                    eVar4.network().getPlayerInfo(Long.valueOf(videoModel.getAid()), videoModel.getBvid(), videoModel.getCid(), new StreamAndSubtitleCallback(eVar4, 2, expectedToken, -1));
                }
                break;
            case 4:
                BaseResponse baseResponse3 = (BaseResponse) obj;
                PlaybackController eVar5 = this.controller;
                boolean viewUpdated = false;
                String mid = null;
                if (baseResponse3 != null && (videoDetailModel = (VideoDetailModel) baseResponse3.getData()) != null) {
                    List<VideoModel> related = videoDetailModel.getRelated();
                    if (related != null) {
                        if (related.isEmpty()) {
                            VideoPlayerFragment uVar9 = (VideoPlayerFragment) eVar5.fragmentRef.get();
                            if (uVar9 != null) {
                                uVar9.setRelatedButtonVisible(false);
                            }
                        } else {
                            eVar5.relatedVideos = related;
                            WeakReference weakReference2 = eVar5.fragmentRef;
                            VideoPlayerFragment uVar10 = (VideoPlayerFragment) weakReference2.get();
                            if (uVar10 != null && uVar10.isAdded() && (list = uVar10.controller.relatedVideos) != null && (hVar = uVar10.relatedAdapter) != null) {
                                ArrayList arrayList = hVar.items;
                                arrayList.clear();
                                arrayList.addAll(list);
                                hVar.notifyDataSetChanged();
                            }
                            VideoPlayerFragment uVar11 = (VideoPlayerFragment) weakReference2.get();
                            if (uVar11 != null) {
                                uVar11.setRelatedButtonVisible(true);
                            }
                        }
                    }
                    VideoModel view = videoDetailModel.getView();
                    if (view != null) {
                        UgcSeriesModel ugc_season = view.getUgc_season();
                        if (ugc_season != null && (sections = ugc_season.getSections()) != null && !sections.isEmpty()) {
                            eVar5.ugcSeries = ugc_season;
                        }
                        VideoModel videoModel2 = eVar5.currentVideo;
                        if (videoModel2 != null) {
                            videoModel2.setOwner(view.getOwner());
                        }
                        VideoModel videoModel3 = eVar5.currentVideo;
                        if (videoModel3 != null) {
                            videoModel3.setStat(view.getStat());
                        }
                        VideoModel videoModel4 = eVar5.currentVideo;
                        if (videoModel4 != null) {
                            videoModel4.setPubdate(view.getPubdate());
                        }
                        VideoModel videoModel5 = eVar5.currentVideo;
                        if (videoModel5 != null) {
                            videoModel5.setDesc(view.getDesc());
                        }
                        int i7 = eVar5.playbackType;
                        WeakReference weakReference3 = eVar5.fragmentRef;
                        if (i7 == 0) {
                            VideoPlayerFragment uVar12 = (VideoPlayerFragment) weakReference3.get();
                            if (uVar12 != null) {
                                uVar12.refreshVideoMetadata();
                            }
                        } else {
                            VideoPlayerFragment uVar13 = (VideoPlayerFragment) weakReference3.get();
                            if (uVar13 != null) {
                                uVar13.refreshBangumiMetadata();
                            }
                        }
                        VideoPlayerFragment uVar14 = (VideoPlayerFragment) weakReference3.get();
                        if (uVar14 != null) {
                            z7 = false;
                            VideoModel videoModel6 = eVar5.currentVideo;
                            if ((videoModel6 != null ? videoModel6.getOwner() : null) != null) {
                                VideoModel videoModel7 = eVar5.currentVideo;
                                if (videoModel7 != null && (owner = videoModel7.getOwner()) != null) {
                                    mid = owner.getMid();
                                }
                                z7 = !TextUtils.isEmpty(mid);
                            }
                            if (uVar14.isAdded() && (myPlayerView3 = uVar14.playerView) != null) {
                                myPlayerView3.setShowHideOwnerInfo(z7);
                            }
                            viewUpdated = true;
                        }
                    }
                }
                if (!viewUpdated) {
                    VideoPlayerFragment uVar15 = (VideoPlayerFragment) eVar5.fragmentRef.get();
                    if (uVar15 != null) {
                        uVar15.setRelatedButtonVisible(false);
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
                    this.controller.applyReloadResponse(this.reloadSession, reloadInfo);
                } else {
                    this.controller.failReloadSession(this.reloadSession, false);
                }
                break;
            default:
                BaseResponse baseResponse4 = (BaseResponse) obj;
                if (baseResponse4 != null && (watchingTotalNumberModel = (WatchingTotalNumberModel) baseResponse4.getData()) != null && (total = watchingTotalNumberModel.getTotal()) != null) {
                    PlaybackController eVar6 = this.controller;
                    eVar6.getClass();
                    eVar6.watchingCountText = total;
                    VideoPlayerFragment uVar16 = (VideoPlayerFragment) eVar6.fragmentRef.get();
                    if (uVar16 != null) {
                        uVar16.updateVideoMetaRow();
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
        PlaybackController controller = this.controller;
        PlayInfoModel info = response == null ? null : response.getData();
        boolean apiSucceeded = response != null && response.getCode() == 0;
        DashInfoModel dash = info == null ? null : info.getDash();
        boolean hasDashVideo = dash != null && dash.getVideo() != null && !dash.getVideo().isEmpty();
        if (apiSucceeded && hasDashVideo) {
            controller.installPlayInfo(info, seekPreviewRequest);
            return;
        }
        if (!apiSucceeded && !controller.appSession.isVip && controller.context != null) {
            com.xx.blbl.ui.view.InAppToast.show(controller.context,
                    String.valueOf(response == null ? null : response.getMessage()), 0);
        }
        PlaybackController.fetchOrdinaryPlayInfo(controller, seekPreviewRequest);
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
        if (!this.controller.reloadSlot.isCurrent(this.reloadSession)) {
            return;
        }
        PlayInfoModel info = response == null ? null : response.getData();
        boolean succeeded = response != null && response.getCode() == 0;
        boolean hasDashVideo = false;
        if (info != null) {
            com.xx.blbl.model.player.DashInfoModel dash = info.getDash();
            hasDashVideo = dash != null && dash.getVideo() != null && !dash.getVideo().isEmpty();
        }
        if (succeeded && hasDashVideo) {
            this.controller.applyReloadResponse(this.reloadSession, info);
        } else {
            this.controller.reloadOrdinary(this.reloadSession);
        }
    }
}
