package o5;

import com.kuaishou.akdanmaku.data.DanmakuItemData;
import com.xx.blbl.danmaku.DanmakuItems;
import com.xx.blbl.model.proto.Dm;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.ui.fragment.u;
import com.xx.blbl.ui.view.exoplayer.MyPlayerView;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

/* JADX INFO: loaded from: classes.dex */
public final class d implements NetResultCallback {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ e a;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final /* synthetic */ VideoModel b;

    public d(e eVar, VideoModel videoModel) {
        this.a = eVar;
        this.b = videoModel;
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public final void onFailure(Throwable th) {
        long cid = this.b.getCid();
        e eVar = this.a;
        eVar.f().getDm(cid, new o5.b(eVar, 0));
        eVar.y0 = true;
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public final void onResponse(Object obj) {
        List<Dm.DanmakuElem> elemsList;
        u uVar;
        MyPlayerView myPlayerView;
        Dm.DmSegMobileReply dmSegMobileReply = (Dm.DmSegMobileReply) obj;
        if (dmSegMobileReply == null || (elemsList = dmSegMobileReply.getElemsList()) == null) {
            return;
        }
        e eVar = this.a;
        int i4 = eVar.U;
        WeakReference weakReference = eVar.T;
        if (i4 == 1 && (uVar = (u) weakReference.get()) != null && uVar.isAdded() && (myPlayerView = uVar.r0) != null) {
            myPlayerView.initDmPlayer();
        }
        u uVar2 = (u) weakReference.get();
        if (uVar2 != null) {
            int i7 = eVar.h0;
            boolean z7 = eVar.i0;
            ArrayList<DanmakuItemData> arrayList = new ArrayList<>();
            for (Dm.DanmakuElem danmakuElem : elemsList) {
                if (1 > i7 || i7 >= 11 || danmakuElem.getWeight() >= i7) {
                    long id = danmakuElem.getId();
                    long progress = danmakuElem.getProgress();
                    String content = danmakuElem.getContent();
                    int rank = danmakuElem.getColorful() == Dm.DmColorfulType.VipGradualColor && z7 ? 1 : 0;
                    DanmakuItemData item = DanmakuItems.create(id, progress, content, danmakuElem.getMode(),
                            danmakuElem.getFontsize(), danmakuElem.getColor(), rank);
                    if (item != null) {
                        arrayList.add(item);
                    }
                }
            }
            uVar2.e0(arrayList);
        }
    }
}
