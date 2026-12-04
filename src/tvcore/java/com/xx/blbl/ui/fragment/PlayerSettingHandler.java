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
    public final /* synthetic */ VideoPlayerFragment fragment;

    public /* synthetic */ PlayerSettingHandler(VideoPlayerFragment uVar) {
        this.fragment = uVar;
    }

    @Override
    public void onReloadPlayback() {
        if (fragment.playerView != null) {
            fragment.playerView.showHideSettingView(false);
        }
        fragment.reloadCurrentPlayback();
    }

    @Override
    public void onPlaybackDiagnostics() {
        if (fragment.getView() != null) {
            DiagnosticsDialog.show(fragment.requireContext());
        }
    }

    @Override
    public void onSubtitleAppearance() {
        if (fragment.subtitleTextView != null) {
            SubtitleStyleDialog.show(fragment.subtitleTextView.getContext(), fragment.subtitleTextView);
        }
    }

    @Override
    public void onDanmakuDisplayOptions() {
        if (fragment.playerView != null) {
            fragment.playerView.showDanmakuDisplayOptions();
        }
    }

    @Override
    public void onSkipSettings() {
        fragment.openSkipSettingsDialog();
    }

    @Override
    public void onSleepTimer() {
        fragment.openSleepTimerDialog();
    }

    @Override
    public void onIncognitoToggle() {
        fragment.toggleIncognitoMode();
    }

    @Override
    public void onAudioControl() {
        fragment.openAudioControlDialog();
    }

    @Override
    public void onCommentsSidebar() {
        fragment.openCommentsSidebar();
    }

    @Override
    public void onChaptersAndAiSummary() {
        fragment.openChaptersAndAiSummary();
    }

    @Override // com.xx.blbl.ui.view.interaction.InteractionVideoHandleCallback
    public void pauseVideo() {
        MyPlayerView myPlayerView = this.fragment.playerView;
        if (myPlayerView != null) {
            myPlayerView.pause();
        }
    }

    @Override // com.xx.blbl.ui.view.interaction.InteractionVideoHandleCallback
    public void onChoiceSelected(InteractionEdgeQuestionChoiceModel choice) {
        PlaybackController eVar = this.fragment.controller;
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
        VideoPlayerFragment uVar = this.fragment;
        VideoPlayerFragment.switchAudioTrack(uVar, i4);
        MyPlayerView myPlayerView = uVar.playerView;
        if (myPlayerView != null) {
            myPlayerView.showHideSettingView(false);
        }
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnPlayerSettingChange
    public void onSubtitleChange(int i4) {
        VideoPlayerFragment uVar = this.fragment;
        uVar.controller.selectSubtitleByIndex(i4);
        MyPlayerView myPlayerView = uVar.playerView;
        if (myPlayerView != null) {
            myPlayerView.showHideSettingView(false);
        }
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnPlayerSettingChange
    public void onVideoCodecChange(int i4) {
        VideoPlayerFragment uVar = this.fragment;
        VideoPlayerFragment.switchVideoCodec(uVar, i4);
        MyPlayerView myPlayerView = uVar.playerView;
        if (myPlayerView != null) {
            myPlayerView.showHideSettingView(false);
        }
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnPlayerSettingChange
    public void onVideoQualityChange(int i4) {
        VideoPlayerFragment uVar = this.fragment;
        VideoPlayerFragment.switchVideoQuality(uVar, i4);
        MyPlayerView myPlayerView = uVar.playerView;
        if (myPlayerView != null) {
            myPlayerView.showHideSettingView(false);
        }
    }
}
