package o5;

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
import com.xx.blbl.ui.fragment.u;
import com.xx.blbl.ui.view.exoplayer.MyPlayerView;
import com.xx.blbl.ui.view.seekpreview.SeekPreviewRequestToken;
import java.util.List;

/* JADX INFO: loaded from: classes.dex */
public final class c implements NetResultCallback {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ int a;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final /* synthetic */ e b;

    private final PlaybackReloadSession reloadSession;

    /**
     * The preview request this fallback answers. It is the same token as the WBI
     * attempt it continues, so an ordinary answer that lands after a newer
     * request was issued can be recognised and dropped.
     */
    private final SeekPreviewRequestToken seekPreviewRequest;

    public /* synthetic */ c(e eVar, int i4) {
        this(eVar, i4, (PlaybackReloadSession) null, null);
    }

    public c(e eVar, int i4, PlaybackReloadSession reloadSession) {
        this(eVar, i4, reloadSession, null);
    }

    public c(e eVar, int i4, SeekPreviewRequestToken seekPreviewRequest) {
        this(eVar, i4, null, seekPreviewRequest);
    }

    private c(e eVar, int i4, PlaybackReloadSession reloadSession,
            SeekPreviewRequestToken seekPreviewRequest) {
        this.a = i4;
        this.b = eVar;
        this.reloadSession = reloadSession;
        this.seekPreviewRequest = seekPreviewRequest;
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
        u owner = (u) this.b.T.get();
        return owner != null && owner.isSeekPreviewRequestCurrent(request);
    }

    public void c(DmModel dmModel) {
        u uVar;
        MyPlayerView myPlayerView;
        e eVar = this.b;
        if (!eVar.l0 || (uVar = (u) eVar.T.get()) == null || !uVar.isAdded() || (myPlayerView = uVar.r0) == null) {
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
        switch (this.a) {
            case 0:
                u uVar = (u) this.b.T.get();
                if (uVar != null) {
                    uVar.j0(String.valueOf(th != null ? th.getMessage() : null));
                }
                break;
            case 1:
                if (!isSeekPreviewRequestCurrent()) {
                    break;
                }
                e eVar = this.b;
                u uVar2 = (u) eVar.T.get();
                if (uVar2 != null) {
                    uVar2.j0(String.valueOf(th != null ? th.getMessage() : null));
                    // The ordinary fallback never installed: only this exact
                    // request may be aborted, a newer one must keep its preview.
                    uVar2.abortSeekPreviewRequest(this.seekPreviewRequest);
                }
                eVar.settleOrdinaryRequest();
                Context context = eVar.a;
                if (context != null) {
                    com.xx.blbl.ui.view.InAppToast.show(context, String.valueOf(th != null ? th.getMessage() : null), 0);
                }
                break;
            case 2:
            case 3:
                break;
            case 8:
                this.b.reloadSlot.fail(this.reloadSession);
                break;
            default:
                if (!isSeekPreviewRequestCurrent()) {
                    break;
                }
                e eVar2 = this.b;
                Context context2 = eVar2.a;
                if (context2 != null) {
                    com.xx.blbl.ui.view.InAppToast.show(context2, String.valueOf(th != null ? th.getMessage() : null), 0);
                }
                eVar2.g();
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
        switch (this.a) {
            case 0:
                BaseResponse baseResponse = (BaseResponse) obj;
                e eVar = this.b;
                if (baseResponse != null && (livePlayUrlDataModel = (LivePlayUrlDataModel) baseResponse.getData()) != null && (durl = livePlayUrlDataModel.getDurl()) != null) {
                    eVar.y = durl;
                    u uVar2 = (u) eVar.T.get();
                    if (uVar2 != null) {
                        uVar2.Z();
                    }
                    VideoModel videoModel = eVar.b;
                    if (videoModel != null) {
                        eVar.f().getLiveChatRoomUrl(videoModel.getAid(), new o5.a(eVar, videoModel, 0));
                    }
                }
                if (baseResponse == null || baseResponse.getCode() != 0) {
                    if (!eVar.S.b && (context = eVar.a) != null) {
                        com.xx.blbl.ui.view.InAppToast.show(context, context.getString(com.xx.blbl.R.string.play_fail_vip), 0);
                    }
                    u uVar3 = (u) eVar.T.get();
                    if (uVar3 != null) {
                        uVar3.j0(String.valueOf(baseResponse != null ? baseResponse.getMessage() : null));
                    }
                }
                break;
            case 1:
                if (!isSeekPreviewRequestCurrent()) {
                    break;
                }
                BaseResponse baseResponse2 = (BaseResponse) obj;
                e eVar2 = this.b;
                boolean playInfoSucceeded = baseResponse2 != null && baseResponse2.getCode() == 0;
                playInfoModel = playInfoSucceeded
                        ? (PlayInfoModel) baseResponse2.getData() : null;
                if (playInfoModel != null) {
                    eVar2.c(playInfoModel, this.seekPreviewRequest);
                } else {
                    // A failed or empty answer is terminal: no stream, no x0.
                    eVar2.settleOrdinaryRequest();
                }
                if (!playInfoSucceeded) {
                    if (!eVar2.S.b && (context2 = eVar2.a) != null) {
                        com.xx.blbl.ui.view.InAppToast.show(context2, context2.getString(com.xx.blbl.R.string.play_fail_vip), 0);
                    }
                    u uVar4 = (u) eVar2.T.get();
                    if (uVar4 != null) {
                        uVar4.j0(String.valueOf(baseResponse2 != null ? baseResponse2.getMessage() : null));
                    }
                }
                break;
            case 2:
                BaseResponse<PlayerInfoDataWrapper> info = (BaseResponse<PlayerInfoDataWrapper>) obj;
                this.b.applyPlayerInfo(info == null ? null : info.getData());
                break;
            case 3:
                SubtitleResponse subtitleResponse = (SubtitleResponse) obj;
                if (subtitleResponse != null && (body = subtitleResponse.getBody()) != null) {
                    this.b.x = body;
                    break;
                }
                break;
            case 8:
                BaseResponse reloadOrdinary = (BaseResponse) obj;
                PlayInfoModel reloadOrdinaryInfo = reloadOrdinary == null ? null : (PlayInfoModel) reloadOrdinary.getData();
                if (reloadOrdinary != null && reloadOrdinary.getCode() == 0 && reloadOrdinaryInfo != null) {
                    this.b.applyReloadResponse(this.reloadSession, reloadOrdinaryInfo);
                } else {
                    this.b.reloadSlot.fail(this.reloadSession);
                }
                break;
            default:
                if (!isSeekPreviewRequestCurrent()) {
                    break;
                }
                BaseResponse baseResponse4 = (BaseResponse) obj;
                e eVar4 = this.b;
                if (baseResponse4 == null || baseResponse4.getCode() != 0) {
                    Context context3 = eVar4.a;
                    if (context3 instanceof MainActivity) {
                        if (!((MainActivity) context3).isFinishing()) {
                            com.xx.blbl.ui.view.InAppToast.show(eVar4.a, String.valueOf(baseResponse4 != null ? baseResponse4.getMessage() : null), 0);
                        }
                    }
                }
                if (baseResponse4 != null && (list = (List) baseResponse4.getData()) != null) {
                    eVar4.c = list;
                    u uVar9 = (u) eVar4.T.get();
                    if (uVar9 != null) {
                        uVar9.p0();
                    }
                }
                eVar4.g();
                break;
        }
    }

    private final void a(Throwable th) {
    }

    private final void b(Throwable th) {
    }
}
