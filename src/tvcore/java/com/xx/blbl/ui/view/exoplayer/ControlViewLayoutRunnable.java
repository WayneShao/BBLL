package com.xx.blbl.ui.view.exoplayer;

/* JADX INFO: loaded from: classes.dex */
public final /* synthetic */ class ControlViewLayoutRunnable implements Runnable {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ int actionType;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final /* synthetic */ MyPlayerControlViewLayoutManager layoutManager;

    public /* synthetic */ ControlViewLayoutRunnable(MyPlayerControlViewLayoutManager myPlayerControlViewLayoutManager, int i4) {
        this.actionType = i4;
        this.layoutManager = myPlayerControlViewLayoutManager;
    }

    @Override // java.lang.Runnable
    public final void run() {
        switch (this.actionType) {
            case 0:
                MyPlayerControlViewLayoutManager._init_$lambda$0(this.layoutManager);
                break;
            case 1:
                MyPlayerControlViewLayoutManager.onLayoutChange$lambda$12(this.layoutManager);
                break;
            case 2:
                MyPlayerControlViewLayoutManager.onLayoutChange$lambda$13(this.layoutManager);
                break;
            case 3:
                MyPlayerControlViewLayoutManager._init_$lambda$1(this.layoutManager);
                break;
            case 4:
                MyPlayerControlViewLayoutManager._init_$lambda$2(this.layoutManager);
                break;
            case 5:
                MyPlayerControlViewLayoutManager._init_$lambda$3(this.layoutManager);
                break;
            default:
                MyPlayerControlViewLayoutManager._init_$lambda$4(this.layoutManager);
                break;
        }
    }
}
