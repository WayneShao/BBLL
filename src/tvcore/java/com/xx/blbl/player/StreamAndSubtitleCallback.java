package com.xx.blbl.player;

import android.content.Context;
import com.kuaishou.akdanmaku.data.DanmakuItemData;
import com.xx.blbl.danmaku.DanmakuItems;
import com.xx.blbl.model.dm.DmModel;
import com.xx.blbl.model.live.LiveDUrlModel;
import com.xx.blbl.model.live.LivePlayUrlDataModel;
import com.xx.blbl.model.player.PlayInfoModel;
import com.xx.blbl.playback.reload.PlaybackReloadSession;
import com.xx.blbl.model.subtitle.SubtitleModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.network.response.PlayerInfoDataWrapper;
import com.xx.blbl.network.response.SubtitleResponse;
import com.xx.blbl.ui.MainActivity;
import com.xx.blbl.ui.fragment.VideoPlayerFragment;
import com.xx.blbl.ui.view.exoplayer.MyPlayerView;
import com.xx.blbl.ui.view.seekpreview.SeekPreviewRequestToken;
import java.util.List;

/* JADX INFO: loaded from: classes.dex */
public final class StreamAndSubtitleCallback implements NetResultCallback {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ int requestType;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final /* synthetic */ PlaybackController controller;

    private final PlaybackReloadSession reloadSession;
    private final int subtitleSourceToken;
    private final int subtitleFetchToken;
    private final int liveRequestGen;
    private final long liveRoomId;
    private final int liveRequestedQn;

    /**
     * The preview request this fallback answers. It is the same token as the WBI
     * attempt it continues, so an ordinary answer that lands after a newer
     * request was issued can be recognised and dropped.
     */
    private final SeekPreviewRequestToken seekPreviewRequest;

    public /* synthetic */ StreamAndSubtitleCallback(PlaybackController eVar, int i4) {
        this(eVar, i4, (PlaybackReloadSession) null, null);
    }

    public StreamAndSubtitleCallback(PlaybackController eVar, int i4, PlaybackReloadSession reloadSession) {
        this(eVar, i4, reloadSession, null);
    }

    public StreamAndSubtitleCallback(PlaybackController eVar, int i4, SeekPreviewRequestToken seekPreviewRequest) {
        this(eVar, i4, null, seekPreviewRequest);
    }

    public StreamAndSubtitleCallback(PlaybackController eVar, int i4, int subtitleSourceToken, int subtitleFetchToken) {
        this.requestType = i4;
        this.controller = eVar;
        this.reloadSession = null;
        this.seekPreviewRequest = null;
        this.subtitleSourceToken = subtitleSourceToken;
        this.subtitleFetchToken = subtitleFetchToken;
        this.liveRequestGen = -1;
        this.liveRoomId = 0L;
        this.liveRequestedQn = 0;
    }

    private StreamAndSubtitleCallback(PlaybackController eVar, int i4, PlaybackReloadSession reloadSession,
            SeekPreviewRequestToken seekPreviewRequest) {
        this.requestType = i4;
        this.controller = eVar;
        this.reloadSession = reloadSession;
        this.seekPreviewRequest = seekPreviewRequest;
        this.subtitleSourceToken = -1;
        this.subtitleFetchToken = -1;
        this.liveRequestGen = -1;
        this.liveRoomId = 0L;
        this.liveRequestedQn = 0;
    }

    private StreamAndSubtitleCallback(PlaybackController eVar, int requestType,
            int liveRequestGen, long liveRoomId, int liveRequestedQn) {
        this.requestType = requestType;
        this.controller = eVar;
        this.reloadSession = null;
        this.seekPreviewRequest = null;
        this.subtitleSourceToken = -1;
        this.subtitleFetchToken = -1;
        this.liveRequestGen = liveRequestGen;
        this.liveRoomId = liveRoomId;
        this.liveRequestedQn = liveRequestedQn;
    }

    public static StreamAndSubtitleCallback forLiveV2(PlaybackController eVar,
            int liveRequestGen, long liveRoomId, int liveRequestedQn) {
        return new StreamAndSubtitleCallback(eVar, 9, liveRequestGen, liveRoomId, liveRequestedQn);
    }

    public static StreamAndSubtitleCallback forLiveV1(PlaybackController eVar,
            int liveRequestGen, long liveRoomId) {
        return new StreamAndSubtitleCallback(eVar, 0, liveRequestGen, liveRoomId, 0);
    }

    /**
     * Drops an answer whose request is no longer current before it can write a
     * page list, report an error or rebuild the player. Manual reloads carry no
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

    public void appendLiveDanmaku(DmModel dmModel) {
        VideoPlayerFragment uVar;
        MyPlayerView myPlayerView;
        PlaybackController eVar = this.controller;
        if (!eVar.danmakuEnabled || (uVar = (VideoPlayerFragment) eVar.fragmentRef.get()) == null || !uVar.isAdded() || (myPlayerView = uVar.playerView) == null) {
            return;
        }
        dmModel.setProgress((int) (myPlayerView.getCurrentDmTimeMs() + ((long) 500)));
        long jCurrentTimeMillis = System.currentTimeMillis();
        long progress = dmModel.getProgress();
        String content = dmModel.getContent();
        DanmakuItemData item = DanmakuItems.create(jCurrentTimeMillis, progress, content,
                dmModel.getMode(), 25, dmModel.getColor(), 0);
        if (item != null) {
            myPlayerView.addOneDm(item);
        }
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public void onFailure(Throwable th) {
        switch (this.requestType) {
            case 0:
                if (this.liveRequestGen >= 0 && !this.controller.isLiveSessionCurrent(this.liveRequestGen, this.liveRoomId)) {
                    break;
                }
                VideoPlayerFragment uVar = (VideoPlayerFragment) this.controller.fragmentRef.get();
                if (uVar != null && uVar.isLiveViewActive() && this.controller.playbackType == 2) {
                    uVar.showPlaybackError(String.valueOf(th != null ? th.getMessage() : null));
                }
                break;
            case 1:
                if (!isSeekPreviewRequestCurrent()) {
                    break;
                }
                PlaybackController eVar = this.controller;
                VideoPlayerFragment uVar2 = (VideoPlayerFragment) eVar.fragmentRef.get();
                if (uVar2 != null) {
                    uVar2.showPlaybackError(String.valueOf(th != null ? th.getMessage() : null));
                    // The ordinary fallback never installed: only this exact
                    // request may be aborted, a newer one must keep its preview.
                    uVar2.abortSeekPreviewRequest(this.seekPreviewRequest);
                }
                eVar.settleOrdinaryRequest();
                Context context = eVar.context;
                if (context != null) {
                    com.xx.blbl.ui.view.InAppToast.show(context, String.valueOf(th != null ? th.getMessage() : null), 0);
                }
                break;
            case 2:
            case 3:
                break;
            case 8:
                this.controller.reloadSlot.fail(this.reloadSession);
                VideoPlayerFragment reloadFrag = (VideoPlayerFragment) this.controller.fragmentRef.get();
                if (reloadFrag != null) {
                    reloadFrag.onManualReloadSettled();
                }
                break;
            case 9:
                if (this.controller.isLiveSessionCurrent(this.liveRequestGen, this.liveRoomId)) {
                    this.controller.requestLiveFallbackV1(this.liveRoomId, this.liveRequestGen);
                }
                break;
            default:
                if (!isSeekPreviewRequestCurrent()) {
                    break;
                }
                PlaybackController eVar2 = this.controller;
                Context context2 = eVar2.context;
                if (context2 != null) {
                    com.xx.blbl.ui.view.InAppToast.show(context2, String.valueOf(th != null ? th.getMessage() : null), 0);
                }
                eVar2.requestPlayInfo();
                break;
        }
    }

    /* JADX WARN: Code duplicated, block: B:63:0x00d3  */
    /* JADX WARN: Code duplicated, block: B:65:0x00dd  */
    @Override // com.xx.blbl.network.NetResultCallback
    public void onResponse(Object obj) {
        Context context;
        LivePlayUrlDataModel livePlayUrlDataModel;
        List<LiveDUrlModel> durl;
        Context context2;
        PlayInfoModel playInfoModel;
        List<SubtitleModel> body;
        List list;
        switch (this.requestType) {
            case 0:
                BaseResponse baseResponse = (BaseResponse) obj;
                PlaybackController eVar = this.controller;
                if (this.liveRequestGen >= 0) {
                    if (!eVar.isLiveSessionCurrent(this.liveRequestGen, this.liveRoomId)) {
                        break;
                    }
                } else if (eVar.playbackType != 2 || !eVar.isLivePageForeground()) {
                    break;
                }
                if (baseResponse != null && (livePlayUrlDataModel = (LivePlayUrlDataModel) baseResponse.getData()) != null && (durl = livePlayUrlDataModel.getDurl()) != null && !durl.isEmpty()) {
                    eVar.liveStreamUrls = durl;
                    java.util.ArrayList<com.xx.blbl.playback.live.LiveStreamPlan.LineOption> fallbackLines = new java.util.ArrayList<>();
                    for (int idx = 0; idx < durl.size(); idx++) {
                        String u = durl.get(idx) != null ? durl.get(idx).getUrl() : null;
                        if (!android.text.TextUtils.isEmpty(u)) {
                            fallbackLines.add(new com.xx.blbl.playback.live.LiveStreamPlan.LineOption("线路 " + (fallbackLines.size() + 1), "", u));
                        }
                    }
                    int actualQn = livePlayUrlDataModel.getCurrent_qn() > 0
                            ? livePlayUrlDataModel.getCurrent_qn()
                            : (livePlayUrlDataModel.getCurrent_quality() > 0
                                    ? livePlayUrlDataModel.getCurrent_quality()
                                    : eVar.liveRequestedQn);
                    java.util.ArrayList<com.xx.blbl.playback.live.LiveStreamPlan.QualityOption> fallbackQualities = new java.util.ArrayList<>();
                    List<com.xx.blbl.model.live.LiveQualityModel> qDesc = livePlayUrlDataModel.getQuality_description();
                    if (qDesc != null) {
                        for (com.xx.blbl.model.live.LiveQualityModel qm : qDesc) {
                            if (qm != null && qm.getQn() > 0) {
                                String label = !android.text.TextUtils.isEmpty(qm.getDesc())
                                        ? qm.getDesc()
                                        : com.xx.blbl.player.live.LivePlayInfoParser.qualityLabel(qm.getQn());
                                fallbackQualities.add(new com.xx.blbl.playback.live.LiveStreamPlan.QualityOption(qm.getQn(), label));
                            }
                        }
                    }
                    if (fallbackQualities.isEmpty() && actualQn > 0) {
                        fallbackQualities.add(new com.xx.blbl.playback.live.LiveStreamPlan.QualityOption(
                                actualQn, com.xx.blbl.player.live.LivePlayInfoParser.qualityLabel(actualQn)));
                    }
                    long fallbackRoom = this.liveRoomId > 0L ? this.liveRoomId : (eVar.currentVideo != null ? eVar.currentVideo.getAid() : 0L);
                    eVar.liveStreamPlan = new com.xx.blbl.playback.live.LiveStreamPlan(
                            fallbackRoom, 1, actualQn, fallbackQualities, fallbackLines, 0);
                    com.xx.blbl.playback.live.LiveStreamPlan.LineOption firstLine = eVar.liveStreamPlan.getSelectedLine();
                    if (firstLine != null) {
                        eVar.triedLiveLineUrls.add(firstLine.getUrl());
                    }
                    VideoPlayerFragment uVar2 = (VideoPlayerFragment) eVar.fragmentRef.get();
                    if (uVar2 != null) {
                        uVar2.startLivePlayback();
                    }
                    eVar.ensureLiveChatConnected(fallbackRoom);
                }
                if (baseResponse == null || baseResponse.getCode() != 0) {
                    if (!eVar.appSession.isVip && (context = eVar.context) != null) {
                        com.xx.blbl.ui.view.InAppToast.show(context, context.getString(com.xx.blbl.R.string.play_fail_vip), 0);
                    }
                    VideoPlayerFragment uVar3 = (VideoPlayerFragment) eVar.fragmentRef.get();
                    if (uVar3 != null) {
                        uVar3.showPlaybackError(String.valueOf(baseResponse != null ? baseResponse.getMessage() : null));
                    }
                }
                break;
            case 9:
                BaseResponse v2Resp = (BaseResponse) obj;
                PlaybackController ctrlV2 = this.controller;
                if (!ctrlV2.isLiveSessionCurrent(this.liveRequestGen, this.liveRoomId)) {
                    break;
                }
                if (v2Resp != null && v2Resp.getCode() == 0
                        && v2Resp.getData() instanceof com.xx.blbl.network.response.LiveRoomPlayInfoV2Response) {
                    com.xx.blbl.network.response.LiveRoomPlayInfoV2Response v2Data =
                            (com.xx.blbl.network.response.LiveRoomPlayInfoV2Response) v2Resp.getData();
                    com.xx.blbl.playback.live.LiveStreamPlan plan =
                            com.xx.blbl.player.live.LivePlayInfoParser.parse(v2Data, this.liveRequestedQn);
                    if (plan != null && plan.getLiveStatus() != 1) {
                        Context ctxOff = ctrlV2.context;
                        if (ctxOff != null) {
                            com.xx.blbl.ui.view.InAppToast.show(ctxOff,
                                    ctxOff.getString(com.xx.blbl.R.string.live_offline_toast), 1);
                        }
                        VideoPlayerFragment fragOff = (VideoPlayerFragment) ctrlV2.fragmentRef.get();
                        if (fragOff != null && ctxOff != null) {
                            fragOff.showPlaybackError(ctxOff.getString(com.xx.blbl.R.string.live_offline_toast));
                        }
                        break;
                    }
                    if (plan != null && plan.hasPlayableLine()) {
                        ctrlV2.liveStreamPlan = plan;
                        com.xx.blbl.playback.live.LiveStreamPlan.LineOption sel = plan.getSelectedLine();
                        if (sel != null) {
                            ctrlV2.triedLiveLineUrls.add(sel.getUrl());
                        }
                        VideoPlayerFragment fragLive = (VideoPlayerFragment) ctrlV2.fragmentRef.get();
                        if (fragLive != null) {
                            fragLive.startLivePlayback();
                        }
                        ctrlV2.ensureLiveChatConnected(plan.getCanonicalRoomId() > 0L ? plan.getCanonicalRoomId() : this.liveRoomId);
                        break;
                    }
                }
                ctrlV2.requestLiveFallbackV1(this.liveRoomId, this.liveRequestGen);
                break;
            case 1:
                if (!isSeekPreviewRequestCurrent()) {
                    break;
                }
                BaseResponse baseResponse2 = (BaseResponse) obj;
                PlaybackController eVar2 = this.controller;
                boolean playInfoSucceeded = baseResponse2 != null && baseResponse2.getCode() == 0;
                playInfoModel = playInfoSucceeded
                        ? (PlayInfoModel) baseResponse2.getData() : null;
                if (playInfoModel != null) {
                    eVar2.installPlayInfo(playInfoModel, this.seekPreviewRequest);
                } else {
                    // A failed or empty answer is terminal: no stream, no x0.
                    eVar2.settleOrdinaryRequest();
                }
                if (!playInfoSucceeded) {
                    if (!eVar2.appSession.isVip && (context2 = eVar2.context) != null) {
                        com.xx.blbl.ui.view.InAppToast.show(context2, context2.getString(com.xx.blbl.R.string.play_fail_vip), 0);
                    }
                    VideoPlayerFragment uVar4 = (VideoPlayerFragment) eVar2.fragmentRef.get();
                    if (uVar4 != null) {
                        uVar4.showPlaybackError(String.valueOf(baseResponse2 != null ? baseResponse2.getMessage() : null));
                    }
                }
                break;
            case 2:
                BaseResponse<PlayerInfoDataWrapper> info = (BaseResponse<PlayerInfoDataWrapper>) obj;
                int expectedSrc = this.subtitleSourceToken >= 0 ? this.subtitleSourceToken : this.controller.subtitleSourceToken;
                this.controller.applyPlayerInfo(info == null ? null : info.getData(), expectedSrc);
                break;
            case 3:
                if (this.subtitleSourceToken >= 0 && this.subtitleSourceToken != this.controller.subtitleSourceToken) {
                    break;
                }
                if (this.subtitleFetchToken >= 0 && this.subtitleFetchToken != this.controller.subtitleFetchToken) {
                    break;
                }
                SubtitleResponse subtitleResponse = (SubtitleResponse) obj;
                if (subtitleResponse != null && (body = subtitleResponse.getBody()) != null) {
                    this.controller.subtitleCues = body;
                    break;
                }
                break;
            case 8:
                BaseResponse reloadOrdinary = (BaseResponse) obj;
                PlayInfoModel reloadOrdinaryInfo = reloadOrdinary == null ? null : (PlayInfoModel) reloadOrdinary.getData();
                if (reloadOrdinary != null && reloadOrdinary.getCode() == 0 && reloadOrdinaryInfo != null) {
                    this.controller.applyReloadResponse(this.reloadSession, reloadOrdinaryInfo);
                } else {
                    this.controller.reloadSlot.fail(this.reloadSession);
                }
                break;
            default:
                if (!isSeekPreviewRequestCurrent()) {
                    break;
                }
                BaseResponse baseResponse4 = (BaseResponse) obj;
                PlaybackController eVar4 = this.controller;
                if (baseResponse4 == null || baseResponse4.getCode() != 0) {
                    Context context3 = eVar4.context;
                    if (context3 instanceof MainActivity) {
                        if (!((MainActivity) context3).isFinishing()) {
                            com.xx.blbl.ui.view.InAppToast.show(eVar4.context, String.valueOf(baseResponse4 != null ? baseResponse4.getMessage() : null), 0);
                        }
                    }
                }
                if (baseResponse4 != null && (list = (List) baseResponse4.getData()) != null) {
                    eVar4.videoPages = list;
                    VideoPlayerFragment uVar9 = (VideoPlayerFragment) eVar4.fragmentRef.get();
                    if (uVar9 != null) {
                        uVar9.refreshVideoMetadata();
                    }
                }
                eVar4.requestPlayInfo();
                break;
        }
    }

    private final void ignoreFailure(Throwable th) {
    }

    private final void ignoreSubtitleFailure(Throwable th) {
    }
}
