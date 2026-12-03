package com.xx.blbl.ui.view.youtubeTapView.youtube;

import kotlin.Unit;
import kotlin.jvm.functions.Function0;
import kotlin.jvm.internal.Lambda;

/* JADX INFO: loaded from: classes.dex */
public final class YouTubeOverlayForwardSeekAction extends Lambda<Unit> implements Function0<Unit> {
    final /* synthetic */ float $posX;
    final /* synthetic */ float $posY;
    final /* synthetic */ YouTubeOverlay this$0;

    /* JADX WARN: 'super' call moved to the top of the method (can break code semantics) */
    public YouTubeOverlayForwardSeekAction(YouTubeOverlay youTubeOverlay, float f7, float f8) {
        super(0);
        this.this$0 = youTubeOverlay;
        this.$posX = f7;
        this.$posY = f8;
    }

    @Override // kotlin.jvm.functions.Function0
    public Unit invoke() {
        this.this$0.circleClipTapView.updatePosition(this.$posX, this.$posY);
        return Unit.INSTANCE;
    }
}
