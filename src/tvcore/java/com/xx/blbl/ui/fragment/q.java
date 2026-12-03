package com.xx.blbl.ui.fragment;

import com.xx.blbl.model.interaction.InteractionEdgeQuestionChoiceModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.ui.dialog.DiagnosticsDialog;
import com.xx.blbl.ui.view.exoplayer.MyPlayerView;
import com.xx.blbl.ui.view.exoplayer.OnPlayerSettingChange;
import com.xx.blbl.ui.view.interaction.InteractionVideoHandleCallback;
import com.xx.blbl.ui.view.subtitles.SubtitleStyleDialog;
import o5.e;

/* JADX INFO: loaded from: classes.dex */
public final class q implements OnPlayerSettingChange, InteractionVideoHandleCallback {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ u a;

    public /* synthetic */ q(u uVar) {
        this.a = uVar;
    }

    @Override
    public void onReloadPlayback() {
        if (a.r0 != null) {
            a.r0.showHideSettingView(false);
        }
        a.reloadCurrentPlayback();
    }

    @Override
    public void onPlaybackDiagnostics() {
        if (a.getView() != null) {
            DiagnosticsDialog.show(a.requireContext());
        }
    }

    @Override
    public void onSubtitleAppearance() {
        if (a.E0 != null) {
            SubtitleStyleDialog.show(a.E0.getContext(), a.E0);
        }
    }

    @Override
    public void onDanmakuDisplayOptions() {
        if (a.r0 != null) {
            a.r0.showDanmakuDisplayOptions();
        }
    }

    @Override // com.xx.blbl.ui.view.interaction.InteractionVideoHandleCallback
    public void pauseVideo() {
        MyPlayerView myPlayerView = this.a.r0;
        if (myPlayerView != null) {
            myPlayerView.pause();
        }
    }

    @Override // com.xx.blbl.ui.view.interaction.InteractionVideoHandleCallback
    public void onChoiceSelected(InteractionEdgeQuestionChoiceModel choice) {
        e eVar = this.a.G0;
        if (choice.getCid() != 0) {
            VideoModel videoModel = eVar.b;
            if (videoModel != null) {
                videoModel.setCid(choice.getCid());
            }
            eVar.v0 = choice.getId();
            eVar.h();
        }
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnPlayerSettingChange
    public void onAudioChange(int i4) {
        u uVar = this.a;
        u.S(uVar, i4);
        MyPlayerView myPlayerView = uVar.r0;
        if (myPlayerView != null) {
            myPlayerView.showHideSettingView(false);
        }
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnPlayerSettingChange
    public void onSubtitleChange(int i4) {
        u uVar = this.a;
        o5.e eVar = uVar.G0;
        eVar.G = i4;
        eVar.j();
        MyPlayerView myPlayerView = uVar.r0;
        if (myPlayerView != null) {
            myPlayerView.showHideSettingView(false);
        }
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnPlayerSettingChange
    public void onVideoCodecChange(int i4) {
        u uVar = this.a;
        u.U(uVar, i4);
        MyPlayerView myPlayerView = uVar.r0;
        if (myPlayerView != null) {
            myPlayerView.showHideSettingView(false);
        }
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnPlayerSettingChange
    public void onVideoQualityChange(int i4) {
        u uVar = this.a;
        u.T(uVar, i4);
        MyPlayerView myPlayerView = uVar.r0;
        if (myPlayerView != null) {
            myPlayerView.showHideSettingView(false);
        }
    }
}
