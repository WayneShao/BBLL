package com.xx.blbl.ui.fragment;

import android.widget.ProgressBar;
import android.widget.TextClock;
import androidx.appcompat.widget.AppCompatTextView;
import com.xx.blbl.ui.view.exoplayer.MyPlayerView;
import com.xx.blbl.ui.view.subtitles.SubtitleAppearance;

/* JADX INFO: loaded from: classes.dex */
public final class r implements MyPlayerView.ControllerVisibilityListener {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ u a;

    public r(u uVar) {
        this.a = uVar;
    }

    @Override // com.xx.blbl.ui.view.exoplayer.MyPlayerView.ControllerVisibilityListener
    public final void onVisibilityChanged(int i4) {
        ProgressBar progressBar;
        u uVar = this.a;
        AppCompatTextView appCompatTextView = uVar.E0;
        if (appCompatTextView != null) {
            SubtitleAppearance.onControllerVisibilityChanged(appCompatTextView, i4 == android.view.View.VISIBLE);
        }
        if (uVar.G0.f0 && (progressBar = uVar.u0) != null) {
            progressBar.setVisibility(i4 == 0 ? 8 : 0);
        }
        TextClock textClock = uVar.t0;
        if (textClock == null) {
            return;
        }
        textClock.setVisibility(i4);
    }
}
