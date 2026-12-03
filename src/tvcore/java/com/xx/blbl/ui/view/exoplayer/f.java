package com.xx.blbl.ui.view.exoplayer;

/* JADX INFO: loaded from: classes.dex */
public final /* synthetic */ class f implements Runnable {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ int a;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final /* synthetic */ Object b;

    public /* synthetic */ f(Object obj, int i4) {
        this.a = i4;
        this.b = obj;
    }

    @Override // java.lang.Runnable
    public final void run() {
        switch (this.a) {
            case 0:
                MyPlayerView.DoubleTapGestureListener.mRunnable$lambda$0((MyPlayerView.DoubleTapGestureListener) this.b);
                break;
            default:
                MyPlayerControlView._init_$lambda$0((MyPlayerControlView) this.b);
                break;
        }
    }
}
