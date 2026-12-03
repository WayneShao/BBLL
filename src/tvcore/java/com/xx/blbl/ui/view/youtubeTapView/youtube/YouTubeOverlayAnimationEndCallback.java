package com.xx.blbl.ui.view.youtubeTapView.youtube;

import kotlin.Unit;
import kotlin.jvm.functions.Function0;
import kotlin.jvm.internal.Lambda;

/* JADX INFO: loaded from: classes.dex */
public final class YouTubeOverlayAnimationEndCallback extends Lambda<Unit> implements Function0<Unit> {
    final /* synthetic */ YouTubeOverlay this$0;

    /* JADX WARN: 'super' call moved to the top of the method (can break code semantics) */
    public YouTubeOverlayAnimationEndCallback(YouTubeOverlay youTubeOverlay) {
        super(0);
        this.this$0 = youTubeOverlay;
    }

    @Override // kotlin.jvm.functions.Function0
    public Unit invoke() {
        YouTubeOverlayPerformListener bVar = this.this$0.performListener;
        if (bVar != null) {
            bVar.onAnimationEnd();
        }
        this.this$0.secondsView.setVisibility(4);
        this.this$0.secondsView.setSeconds(0);
        this.this$0.secondsView.stopAnimation();
        return Unit.INSTANCE;
    }
}
