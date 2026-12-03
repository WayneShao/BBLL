package com.xx.blbl.ui.fragment;

import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.TextClock;
import androidx.appcompat.widget.AppCompatTextView;
import com.xx.blbl.ui.view.exoplayer.MyPlayerView;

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
            float dimension = uVar.getResources().getDimension(i4 == android.view.View.VISIBLE
                    ? com.xx.blbl.R.dimen.px300 : com.xx.blbl.R.dimen.px60);
            ViewGroup.LayoutParams layoutParams = appCompatTextView.getLayoutParams();
            kotlin.jvm.internal.Intrinsics.checkNotNull(layoutParams, "null cannot be cast to non-null type android.widget.FrameLayout.LayoutParams");
            ((FrameLayout.LayoutParams) layoutParams).bottomMargin = kotlin.math.MathKt.roundToInt(dimension);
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
