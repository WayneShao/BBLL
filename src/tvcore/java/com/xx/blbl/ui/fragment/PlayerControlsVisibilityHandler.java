package com.xx.blbl.ui.fragment;

import android.widget.ProgressBar;
import android.widget.TextClock;
import androidx.appcompat.widget.AppCompatTextView;
import com.xx.blbl.ui.view.exoplayer.MyPlayerView;
import com.xx.blbl.ui.view.subtitles.SubtitleAppearance;

/* JADX INFO: loaded from: classes.dex */
public final class PlayerControlsVisibilityHandler implements MyPlayerView.ControllerVisibilityListener {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ VideoPlayerFragment fragment;

    public PlayerControlsVisibilityHandler(VideoPlayerFragment uVar) {
        this.fragment = uVar;
    }

    @Override // com.xx.blbl.ui.view.exoplayer.MyPlayerView.ControllerVisibilityListener
    public final void onVisibilityChanged(int i4) {
        ProgressBar progressBar;
        VideoPlayerFragment uVar = this.fragment;
        AppCompatTextView appCompatTextView = uVar.subtitleTextView;
        if (appCompatTextView != null) {
            SubtitleAppearance.onControllerVisibilityChanged(appCompatTextView, i4 == android.view.View.VISIBLE);
        }
        if (uVar.controller.showBottomProgressBar && (progressBar = uVar.bottomProgressBar) != null) {
            progressBar.setVisibility(i4 == 0 ? 8 : 0);
        }
        TextClock textClock = uVar.clockView;
        if (textClock == null) {
            return;
        }
        textClock.setVisibility(i4);
    }
}
