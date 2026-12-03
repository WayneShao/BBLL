package com.xx.blbl.ui.fragment;

import android.view.animation.Animation;
import androidx.recyclerview.widget.RecyclerView;

/* JADX INFO: loaded from: classes.dex */
public final class NextEpisodeFadeListener implements Animation.AnimationListener {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ VideoPlayerFragment fragment;

    public NextEpisodeFadeListener(VideoPlayerFragment uVar) {
        this.fragment = uVar;
    }

    @Override // android.view.animation.Animation.AnimationListener
    public final void onAnimationEnd(Animation animation) {
        RecyclerView recyclerView = this.fragment.relatedRecyclerView;
        if (recyclerView != null) {
            recyclerView.requestFocus();
        }
    }

    @Override // android.view.animation.Animation.AnimationListener
    public final void onAnimationRepeat(Animation animation) {
    }

    @Override // android.view.animation.Animation.AnimationListener
    public final void onAnimationStart(Animation animation) {
    }
}
