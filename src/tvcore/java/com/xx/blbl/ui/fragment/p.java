package com.xx.blbl.ui.fragment;

import android.view.View;
import com.xx.blbl.model.episode.EpisodeModel;
import com.xx.blbl.model.series.UgcEpisodeModel;
import com.xx.blbl.model.video.VideoModel;
import java.util.List;

/* JADX INFO: loaded from: classes.dex */
public final class p implements a5.c {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ int a;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final /* synthetic */ u b;

    /* JADX INFO: renamed from: c, reason: collision with root package name */
    public final /* synthetic */ List c;

    public /* synthetic */ p(u uVar, List list, int i4) {
        this.a = i4;
        this.b = uVar;
        this.c = list;
    }

    @Override // a5.c
    public final void onClick(View view, int i4) {
        switch (this.a) {
            case 0:
                u uVar = this.b;
                VideoModel videoModel = uVar.G0.b;
                List list = this.c;
                if (videoModel != null) {
                    videoModel.setCid(((EpisodeModel) list.get(i4)).getCid());
                }
                VideoModel videoModel2 = uVar.G0.b;
                if (videoModel2 != null) {
                    videoModel2.setBvid(((EpisodeModel) list.get(i4)).getBvid());
                }
                VideoModel videoModel3 = uVar.G0.b;
                if (videoModel3 != null) {
                    videoModel3.setAid(((EpisodeModel) list.get(i4)).getAid());
                }
                VideoModel videoModel4 = uVar.G0.b;
                if (videoModel4 != null) {
                    videoModel4.setEpid(((EpisodeModel) list.get(i4)).getId());
                }
                uVar.G0.g();
                uVar.o0();
                break;
            default:
                u uVar2 = this.b;
                VideoModel videoModel5 = uVar2.G0.b;
                List list2 = this.c;
                if (videoModel5 != null) {
                    videoModel5.setCid(((UgcEpisodeModel) list2.get(i4)).getCid());
                }
                VideoModel videoModel6 = uVar2.G0.b;
                if (videoModel6 != null) {
                    videoModel6.setBvid(((UgcEpisodeModel) list2.get(i4)).getBvid());
                }
                VideoModel videoModel7 = uVar2.G0.b;
                if (videoModel7 != null) {
                    videoModel7.setAid(((UgcEpisodeModel) list2.get(i4)).getAid());
                }
                VideoModel videoModel8 = uVar2.G0.b;
                if (videoModel8 != null) {
                    videoModel8.setTitle(((UgcEpisodeModel) list2.get(i4)).getTitle());
                }
                uVar2.G0.k();
                break;
        }
    }
}
