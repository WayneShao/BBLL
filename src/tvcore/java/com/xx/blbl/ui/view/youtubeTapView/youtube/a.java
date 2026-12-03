package com.xx.blbl.ui.view.youtubeTapView.youtube;

import kotlin.Unit;
import kotlin.jvm.functions.Function0;
import kotlin.jvm.internal.Lambda;

/* JADX INFO: loaded from: classes.dex */
public final class a extends Lambda<Unit> implements Function0<Unit> {
    final /* synthetic */ YouTubeOverlay this$0;

    /* JADX WARN: 'super' call moved to the top of the method (can break code semantics) */
    public a(YouTubeOverlay youTubeOverlay) {
        super(0);
        this.this$0 = youTubeOverlay;
    }

    @Override // kotlin.jvm.functions.Function0
    public Unit invoke() {
        b bVar = this.this$0.Q;
        if (bVar != null) {
            bVar.onAnimationEnd();
        }
        this.this$0.L.setVisibility(4);
        this.this$0.L.setSeconds(0);
        this.this$0.L.m();
        return Unit.INSTANCE;
    }
}
