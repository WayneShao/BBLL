package o5;

import android.content.Context;
import com.xx.blbl.danmaku.DanmakuItems;
import com.xx.blbl.model.dm.DmModel;
import com.xx.blbl.model.live.LiveDUrlModel;
import com.xx.blbl.model.live.LivePlayUrlDataModel;
import com.xx.blbl.model.player.PlayInfoModel;
import com.xx.blbl.model.subtitle.SubtitleModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.network.response.PlayerInfoDataWrapper;
import com.xx.blbl.network.response.SubtitleResponse;
import com.xx.blbl.ui.MainActivity;
import com.xx.blbl.ui.fragment.u;
import com.xx.blbl.ui.view.exoplayer.MyPlayerView;
import java.util.List;

/* JADX INFO: loaded from: classes.dex */
public final class c implements NetResultCallback {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ int a;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final /* synthetic */ e b;

    public /* synthetic */ c(e eVar, int i4) {
        this.a = i4;
        this.b = eVar;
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
        myPlayerView.addOneDm(DanmakuItems.create(jCurrentTimeMillis, progress, content,
                dmModel.getMode(), 25, dmModel.getColor(), 0));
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
                e eVar = this.b;
                u uVar2 = (u) eVar.T.get();
                if (uVar2 != null) {
                    uVar2.j0(String.valueOf(th != null ? th.getMessage() : null));
                }
                Context context = eVar.a;
                if (context != null) {
                    com.xx.blbl.ui.view.InAppToast.show(context, String.valueOf(th != null ? th.getMessage() : null), 0);
                }
                break;
            case 2:
            case 3:
                break;
            default:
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
                BaseResponse baseResponse2 = (BaseResponse) obj;
                e eVar2 = this.b;
                if (baseResponse2 != null && (playInfoModel = (PlayInfoModel) baseResponse2.getData()) != null) {
                    eVar2.x0 = playInfoModel;
                    eVar2.c(playInfoModel);
                }
                if (baseResponse2 == null || baseResponse2.getCode() != 0) {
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
            default:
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
