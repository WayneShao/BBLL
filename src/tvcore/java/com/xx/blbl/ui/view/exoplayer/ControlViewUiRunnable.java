package com.xx.blbl.ui.view.exoplayer;

/* JADX INFO: loaded from: classes.dex */
public final /* synthetic */ class ControlViewUiRunnable implements Runnable {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ int actionType;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final /* synthetic */ Object target;

    public /* synthetic */ ControlViewUiRunnable(Object obj, int i4) {
        this.actionType = i4;
        this.target = obj;
    }

    @Override // java.lang.Runnable
    public final void run() {
        switch (this.actionType) {
            case 0:
                MyPlayerView.DoubleTapGestureListener.mRunnable$lambda$0((MyPlayerView.DoubleTapGestureListener) this.target);
                break;
            default:
                MyPlayerControlView._init_$lambda$0((MyPlayerControlView) this.target);
                break;
        }
    }
}
