package com.xx.blbl.ui.fragment;

import android.content.DialogInterface;
import androidx.media3.exoplayer.ExoPlayer;

/* JADX INFO: loaded from: classes.dex */
public final /* synthetic */ class n implements DialogInterface.OnDismissListener {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ int a;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final /* synthetic */ u b;

    public /* synthetic */ n(u uVar, int i4) {
        this.a = i4;
        this.b = uVar;
    }

    @Override // android.content.DialogInterface.OnDismissListener
    public final void onDismiss(DialogInterface dialogInterface) {
        switch (this.a) {
            case 0:
                u this$0 = this.b;
                kotlin.jvm.internal.Intrinsics.checkNotNullParameter(this$0, "this$0");
                ExoPlayer f7 = this$0.s0;
                if (f7 != null) {
                    f7.play();
                }
                break;
            case 1:
                u this$1 = this.b;
                kotlin.jvm.internal.Intrinsics.checkNotNullParameter(this$1, "this$0");
                ExoPlayer f8 = this$1.s0;
                if (f8 != null) {
                    f8.play();
                }
                break;
            case 2:
                u this$2 = this.b;
                kotlin.jvm.internal.Intrinsics.checkNotNullParameter(this$2, "this$0");
                ExoPlayer f9 = this$2.s0;
                if (f9 != null) {
                    f9.play();
                }
                break;
            case 3:
                u this$3 = this.b;
                kotlin.jvm.internal.Intrinsics.checkNotNullParameter(this$3, "this$0");
                ExoPlayer f10 = this$3.s0;
                if (f10 != null) {
                    f10.play();
                }
                break;
            default:
                u this$4 = this.b;
                kotlin.jvm.internal.Intrinsics.checkNotNullParameter(this$4, "this$0");
                ExoPlayer f11 = this$4.s0;
                if (f11 != null) {
                    f11.play();
                }
                break;
        }
    }
}
