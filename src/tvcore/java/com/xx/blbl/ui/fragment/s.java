package com.xx.blbl.ui.fragment;

import android.content.Context;
import android.view.View;
import androidx.media3.exoplayer.ExoPlayer;
import com.xx.blbl.model.live.LiveQuality;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.playback.PreviousEpisode;
import com.xx.blbl.ui.MainActivity;
import com.xx.blbl.ui.adapter.video.VideoThumbnail;
import com.xx.blbl.ui.dialog.VideoInfoDialog;
import com.xx.blbl.ui.dialog.videoactions.VideoActionsDialog;
import com.xx.blbl.ui.view.exoplayer.MyPlayerView;
import com.xx.blbl.ui.view.exoplayer.OnVideoSettingChangeListener;
import java.util.List;

/* JADX INFO: loaded from: classes.dex */
public final class s implements OnVideoSettingChangeListener, a5.c {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ u a;

    public /* synthetic */ s(u uVar) {
        this.a = uVar;
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnVideoSettingChangeListener
    public void onAspectRatioChange(int i4) {
        MyPlayerView myPlayerView;
        u uVar = this.a;
        if (uVar.isAdded() && (myPlayerView = uVar.r0) != null) {
            myPlayerView.setResizeMode(i4);
        }
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnVideoSettingChangeListener
    public void onAudioChange(int i4) {
        u.S(this.a, i4);
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnVideoSettingChangeListener
    public void onButtonClick(int i4) {
        VideoModel videoModel;
        Context contextJ;
        u uVar = this.a;
        if (i4 == -1) {
            if (!uVar.isAdded() || (videoModel = uVar.G0.b) == null || (contextJ = uVar.getContext()) == null) {
                return;
            }
            VideoInfoDialog.show(contextJ, videoModel, VideoThumbnail::load);
            return;
        }
        if (i4 == 0) {
            u.V(uVar);
            return;
        }
        if (i4 == 1) {
            u.W(uVar);
            return;
        }
        if (i4 != 2) {
            if (i4 == 3) {
                uVar.l0(true);
                return;
            }
            if (i4 != 4) {
                return;
            }
            uVar.K0 = true;
            MainActivity mainActivityH = ((MainActivity) uVar.getActivity());
            if (mainActivityH != null) {
                mainActivityH.onBackPressed();
                return;
            }
            return;
        }
        if (uVar.isAdded()) {
            ExoPlayer f7 = uVar.s0;
            if (f7 != null) {
                f7.pause();
            }
            Context context = uVar.getContext();
            if (!(context instanceof MainActivity) || ((MainActivity) context).isFinishing()) {
                return;
            }
            VideoActionsDialog.show(context, uVar.G0.b, new n(uVar, 3));
        }
    }

    @Override // a5.c
    public void onClick(View view, int i4) {
        u uVar = this.a;
        List list = uVar.G0.P;
        if (list == null || i4 < 0 || i4 >= list.size()) {
            return;
        }
        uVar.G0.b = (VideoModel) list.get(i4);
        uVar.G0.k();
        uVar.l0(false);
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnVideoSettingChangeListener
    public void onLiveQualityChange(int i4) {
        LiveQuality liveQuality;
        u uVar = this.a;
        if (i4 == 0) {
            liveQuality = LiveQuality.Fluent;
        } else if (i4 == 1) {
            liveQuality = LiveQuality.StandardDefinition;
        } else {
            liveQuality = LiveQuality.HighDefinition;
        }
        o5.e eVar = uVar.G0;
        if (liveQuality != eVar.N) {
            eVar.N = liveQuality;
            VideoModel videoModel = eVar.b;
            if (videoModel != null) {
                eVar.f().getLiveUrl(videoModel.getAid(), eVar.N.getCode(), new o5.c(eVar, 0));
            }
        }
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnVideoSettingChangeListener
    public void onMenuDown() {
        u uVar = this.a;
        o5.e eVar = uVar.G0;
        int i4 = eVar.V;
        if (i4 != 0) {
            if (i4 == 1) {
                u.V(uVar);
            }
        } else if (eVar.d != null) {
            u.V(uVar);
        } else {
            u.W(uVar);
        }
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnVideoSettingChangeListener
    public void onNext() {
        this.a.G0.m(true);
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnVideoSettingChangeListener
    public void onPlaySpeedChange(float f7) {
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnVideoSettingChangeListener
    public void onPrevious() {
        o5.e controller = this.a.G0;
        PreviousEpisode result = PreviousEpisode.select(controller.V, controller.X, controller.b,
                controller.e, controller.d, controller.c);
        if (result == PreviousEpisode.NONE) return;
        controller.g();
        if (result == PreviousEpisode.PAGE) {
            u page = (u) controller.T.get();
            if (page != null) page.p0();
        }
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnVideoSettingChangeListener
    public void onResolutionChange(int i4) {
        u.T(this.a, i4);
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnVideoSettingChangeListener
    public void onSubtitleChange(int i4) {
        o5.e eVar = this.a.G0;
        eVar.G = i4;
        eVar.j();
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnVideoSettingChangeListener
    public void onVideoCodecChange(int i4) {
        u.U(this.a, i4);
    }
}
