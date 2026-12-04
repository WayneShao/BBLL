package com.xx.blbl.player;

import com.kuaishou.akdanmaku.data.DanmakuItemData;
import com.xx.blbl.danmaku.DanmakuItems;
import com.xx.blbl.model.proto.Dm;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.ui.fragment.VideoPlayerFragment;
import com.xx.blbl.ui.view.exoplayer.MyPlayerView;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

/* JADX INFO: loaded from: classes.dex */
public final class DanmakuSegmentCallback implements NetResultCallback {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ PlaybackController controller;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final /* synthetic */ VideoModel video;

    private final int segmentIndex;

    public DanmakuSegmentCallback(PlaybackController eVar, VideoModel videoModel) {
        this.controller = eVar;
        this.video = videoModel;
        this.segmentIndex = eVar != null ? eVar.danmakuSegmentIndex : 1;
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public final void onFailure(Throwable th) {
        long cid = this.video.getCid();
        PlaybackController eVar = this.controller;
        eVar.network().getDm(cid, new com.xx.blbl.player.PlayInfoResponseCallback(eVar, 0));
        eVar.danmakuXmlFallbackActive = true;
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public final void onResponse(Object obj) {
        List<Dm.DanmakuElem> elemsList;
        VideoPlayerFragment uVar;
        MyPlayerView myPlayerView;
        Dm.DmSegMobileReply dmSegMobileReply = (Dm.DmSegMobileReply) obj;
        if (dmSegMobileReply == null || (elemsList = dmSegMobileReply.getElemsList()) == null) {
            return;
        }
        PlaybackController eVar = this.controller;
        if (this.video != null && eVar.currentVideo != null
                && this.video.getCid() != eVar.currentVideo.getCid()) {
            return;
        }
        int i4 = eVar.danmakuSegmentIndex;
        WeakReference weakReference = eVar.fragmentRef;
        if (i4 == 1 && (uVar = (VideoPlayerFragment) weakReference.get()) != null && uVar.isAdded() && (myPlayerView = uVar.playerView) != null) {
            myPlayerView.initDmPlayer();
        }
        VideoPlayerFragment uVar2 = (VideoPlayerFragment) weakReference.get();
        if (uVar2 != null) {
            boolean z7 = eVar.danmakuVipColorEnabled;
            ArrayList<DanmakuItemData> arrayList = new ArrayList<>();
            for (Dm.DanmakuElem danmakuElem : elemsList) {
                long id = danmakuElem.getId();
                long progress = danmakuElem.getProgress();
                String content = danmakuElem.getContent();
                int rank = danmakuElem.getColorful() == Dm.DmColorfulType.VipGradualColor && z7 ? 1 : 0;
                DanmakuItemData item = DanmakuItems.create(id, progress, content, danmakuElem.getMode(),
                        danmakuElem.getFontsize(), danmakuElem.getColor(), rank, danmakuElem.getWeight());
                if (item != null) {
                    arrayList.add(item);
                }
            }
            uVar2.updateDanmakuData(arrayList);
            if (this.video != null) {
                uVar2.onDanmakuSegmentLoadedForPbp(this.video.getCid(), this.segmentIndex, elemsList);
            }
        }
    }
}
