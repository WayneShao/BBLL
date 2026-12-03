package com.xx.blbl.ui.view.exoplayer;

import android.view.View;

/* JADX INFO: loaded from: classes.dex */
public final /* synthetic */ class ControlViewLayoutChangeDispatcher implements View.OnLayoutChangeListener {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ int actionType;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final /* synthetic */ Object target;

    public /* synthetic */ ControlViewLayoutChangeDispatcher(Object obj, int i4) {
        this.actionType = i4;
        this.target = obj;
    }

    @Override // android.view.View.OnLayoutChangeListener
    public final void onLayoutChange(View view, int i4, int i7, int i8, int i9, int i10, int i11, int i12, int i13) {
        switch (this.actionType) {
            case 0:
                MyPlayerControlView._init_$lambda$1((MyPlayerControlView) this.target, view, i4, i7, i8, i9, i10, i11, i12, i13);
                break;
            default:
                MyPlayerControlViewLayoutManager._init_$lambda$5((MyPlayerControlViewLayoutManager) this.target, view, i4, i7, i8, i9, i10, i11, i12, i13);
                break;
        }
    }
}
