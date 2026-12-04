package com.xx.blbl.ui.view.exoplayer;

/* JADX INFO: loaded from: classes.dex */
public interface OnPlayerSettingChange {
    void onAudioChange(int i4);

    void onSubtitleChange(int i4);

    void onVideoCodecChange(int i4);

    void onVideoQualityChange(int i4);

    void onReloadPlayback();
    void onPlaybackDiagnostics();
    void onSubtitleAppearance();
    void onDanmakuDisplayOptions();

    default void onSkipSettings() {
    }

    default void onSleepTimer() {
    }

    default void onIncognitoToggle() {
    }

    default void onAudioControl() {
    }

    default void onCommentsSidebar() {
    }

    default void onChaptersAndAiSummary() {
    }
}
