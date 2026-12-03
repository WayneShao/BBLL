package com.xx.blbl.ui.view.exoplayer;

/* JADX INFO: loaded from: classes.dex */
public final /* synthetic */ class c implements Runnable {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ int a;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final /* synthetic */ MyPlayerControlViewLayoutManager b;

    public /* synthetic */ c(MyPlayerControlViewLayoutManager myPlayerControlViewLayoutManager, int i4) {
        this.a = i4;
        this.b = myPlayerControlViewLayoutManager;
    }

    @Override // java.lang.Runnable
    public final void run() {
        switch (this.a) {
            case 0:
                MyPlayerControlViewLayoutManager._init_$lambda$0(this.b);
                break;
            case 1:
                MyPlayerControlViewLayoutManager.onLayoutChange$lambda$12(this.b);
                break;
            case 2:
                MyPlayerControlViewLayoutManager.onLayoutChange$lambda$13(this.b);
                break;
            case 3:
                MyPlayerControlViewLayoutManager._init_$lambda$1(this.b);
                break;
            case 4:
                MyPlayerControlViewLayoutManager._init_$lambda$2(this.b);
                break;
            case 5:
                MyPlayerControlViewLayoutManager._init_$lambda$3(this.b);
                break;
            default:
                MyPlayerControlViewLayoutManager._init_$lambda$4(this.b);
                break;
        }
    }
}
