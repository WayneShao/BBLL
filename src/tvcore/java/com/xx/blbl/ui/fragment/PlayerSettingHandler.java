package com.xx.blbl.ui.fragment;

import com.xx.blbl.model.interaction.InteractionEdgeQuestionChoiceModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.ui.dialog.DiagnosticsDialog;
import com.xx.blbl.ui.view.exoplayer.MyPlayerView;
import com.xx.blbl.ui.view.exoplayer.OnPlayerSettingChange;
import com.xx.blbl.ui.view.interaction.InteractionVideoHandleCallback;
import com.xx.blbl.ui.view.subtitles.SubtitleStyleDialog;
import com.xx.blbl.player.PlaybackController;

/* JADX INFO: loaded from: classes.dex */
public final class PlayerSettingHandler implements OnPlayerSettingChange, InteractionVideoHandleCallback {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ VideoPlayerFragment a;

    public /* synthetic */ PlayerSettingHandler(VideoPlayerFragment uVar) {
        this.a = uVar;
    }

    @Override
    public void onReloadPlayback() {
        if (a.playerView != null) {
            a.playerView.showHideSettingView(false);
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
        if (a.subtitleTextView != null) {
            SubtitleStyleDialog.show(a.subtitleTextView.getContext(), a.subtitleTextView);
        }
    }

    @Override
    public void onDanmakuDisplayOptions() {
        if (a.playerView != null) {
            a.playerView.showDanmakuDisplayOptions();
        }
    }

    @Override // com.xx.blbl.ui.view.interaction.InteractionVideoHandleCallback
    public void pauseVideo() {
        MyPlayerView myPlayerView = this.a.playerView;
        if (myPlayerView != null) {
            myPlayerView.pause();
        }
    }

    @Override // com.xx.blbl.ui.view.interaction.InteractionVideoHandleCallback
    public void onChoiceSelected(InteractionEdgeQuestionChoiceModel choice) {
        PlaybackController eVar = this.a.controller;
        if (choice.getCid() != 0) {
            VideoModel videoModel = eVar.currentVideo;
            if (videoModel != null) {
                videoModel.setCid(choice.getCid());
            }
            eVar.interactionEdgeId = choice.getId();
            eVar.requestWbiPlayInfo();
        }
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnPlayerSettingChange
    public void onAudioChange(int i4) {
        VideoPlayerFragment uVar = this.a;
        VideoPlayerFragment.switchAudioTrack(uVar, i4);
        MyPlayerView myPlayerView = uVar.playerView;
        if (myPlayerView != null) {
            myPlayerView.showHideSettingView(false);
        }
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnPlayerSettingChange
    public void onSubtitleChange(int i4) {
        VideoPlayerFragment uVar = this.a;
        com.xx.blbl.player.PlaybackController eVar = uVar.controller;
        eVar.selectedSubtitleIndex = i4;
        eVar.fetchSelectedSubtitle();
        MyPlayerView myPlayerView = uVar.playerView;
        if (myPlayerView != null) {
            myPlayerView.showHideSettingView(false);
        }
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnPlayerSettingChange
    public void onVideoCodecChange(int i4) {
        VideoPlayerFragment uVar = this.a;
        VideoPlayerFragment.switchVideoCodec(uVar, i4);
        MyPlayerView myPlayerView = uVar.playerView;
        if (myPlayerView != null) {
            myPlayerView.showHideSettingView(false);
        }
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnPlayerSettingChange
    public void onVideoQualityChange(int i4) {
        VideoPlayerFragment uVar = this.a;
        VideoPlayerFragment.switchVideoQuality(uVar, i4);
        MyPlayerView myPlayerView = uVar.playerView;
        if (myPlayerView != null) {
            myPlayerView.showHideSettingView(false);
        }
    }
}
