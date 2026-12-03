package com.xx.blbl.ui.fragment;

import android.content.DialogInterface;
import androidx.media3.exoplayer.ExoPlayer;

/* JADX INFO: loaded from: classes.dex */
public final /* synthetic */ class PlayerDialogActionHandler implements DialogInterface.OnDismissListener {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ int actionType;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final /* synthetic */ VideoPlayerFragment fragment;

    public /* synthetic */ PlayerDialogActionHandler(VideoPlayerFragment uVar, int i4) {
        this.actionType = i4;
        this.fragment = uVar;
    }

    @Override // android.content.DialogInterface.OnDismissListener
    public final void onDismiss(DialogInterface dialogInterface) {
        switch (this.actionType) {
            case 0:
                VideoPlayerFragment this$0 = this.fragment;
                kotlin.jvm.internal.Intrinsics.checkNotNullParameter(this$0, "this$0");
                ExoPlayer f7 = this$0.player;
                if (f7 != null) {
                    f7.play();
                }
                break;
            case 1:
                VideoPlayerFragment this$1 = this.fragment;
                kotlin.jvm.internal.Intrinsics.checkNotNullParameter(this$1, "this$0");
                ExoPlayer f8 = this$1.player;
                if (f8 != null) {
                    f8.play();
                }
                break;
            case 2:
                VideoPlayerFragment this$2 = this.fragment;
                kotlin.jvm.internal.Intrinsics.checkNotNullParameter(this$2, "this$0");
                ExoPlayer f9 = this$2.player;
                if (f9 != null) {
                    f9.play();
                }
                break;
            case 3:
                VideoPlayerFragment this$3 = this.fragment;
                kotlin.jvm.internal.Intrinsics.checkNotNullParameter(this$3, "this$0");
                ExoPlayer f10 = this$3.player;
                if (f10 != null) {
                    f10.play();
                }
                break;
            default:
                VideoPlayerFragment this$4 = this.fragment;
                kotlin.jvm.internal.Intrinsics.checkNotNullParameter(this$4, "this$0");
                ExoPlayer f11 = this$4.player;
                if (f11 != null) {
                    f11.play();
                }
                break;
        }
    }
}
