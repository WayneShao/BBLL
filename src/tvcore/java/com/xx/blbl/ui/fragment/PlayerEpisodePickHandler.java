package com.xx.blbl.ui.fragment;

import android.view.View;
import com.xx.blbl.model.episode.EpisodeModel;
import com.xx.blbl.model.series.UgcEpisodeModel;
import com.xx.blbl.model.video.VideoModel;
import java.util.List;

/* JADX INFO: loaded from: classes.dex */
public final class PlayerEpisodePickHandler implements com.xx.blbl.ui.adapter.OnItemClickListener {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ int mode;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final /* synthetic */ VideoPlayerFragment fragment;

    /* JADX INFO: renamed from: c, reason: collision with root package name */
    public final /* synthetic */ List episodes;

    public /* synthetic */ PlayerEpisodePickHandler(VideoPlayerFragment uVar, List list, int i4) {
        this.mode = i4;
        this.fragment = uVar;
        this.episodes = list;
    }

    @Override // a5.c
    public final void onClick(View view, int i4) {
        switch (this.mode) {
            case 0:
                VideoPlayerFragment uVar = this.fragment;
                VideoModel videoModel = uVar.controller.currentVideo;
                List list = this.episodes;
                if (videoModel != null) {
                    videoModel.setCid(((EpisodeModel) list.get(i4)).getCid());
                }
                VideoModel videoModel2 = uVar.controller.currentVideo;
                if (videoModel2 != null) {
                    videoModel2.setBvid(((EpisodeModel) list.get(i4)).getBvid());
                }
                VideoModel videoModel3 = uVar.controller.currentVideo;
                if (videoModel3 != null) {
                    videoModel3.setAid(((EpisodeModel) list.get(i4)).getAid());
                }
                VideoModel videoModel4 = uVar.controller.currentVideo;
                if (videoModel4 != null) {
                    videoModel4.setEpid(((EpisodeModel) list.get(i4)).getId());
                }
                uVar.controller.requestPlayInfo();
                uVar.refreshBangumiMetadata();
                break;
            default:
                VideoPlayerFragment uVar2 = this.fragment;
                VideoModel videoModel5 = uVar2.controller.currentVideo;
                List list2 = this.episodes;
                if (videoModel5 != null) {
                    videoModel5.setCid(((UgcEpisodeModel) list2.get(i4)).getCid());
                }
                VideoModel videoModel6 = uVar2.controller.currentVideo;
                if (videoModel6 != null) {
                    videoModel6.setBvid(((UgcEpisodeModel) list2.get(i4)).getBvid());
                }
                VideoModel videoModel7 = uVar2.controller.currentVideo;
                if (videoModel7 != null) {
                    videoModel7.setAid(((UgcEpisodeModel) list2.get(i4)).getAid());
                }
                VideoModel videoModel8 = uVar2.controller.currentVideo;
                if (videoModel8 != null) {
                    videoModel8.setTitle(((UgcEpisodeModel) list2.get(i4)).getTitle());
                }
                uVar2.controller.startPlayback();
                break;
        }
    }
}
