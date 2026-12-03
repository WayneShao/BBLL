package com.xx.blbl.ui.fragment.main;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.ui.view.WrapContentGirdLayoutManager;
import kotlin.jvm.internal.Intrinsics;

/* JADX INFO: loaded from: classes.dex */
public final class k extends RecyclerView.OnScrollListener {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ int a;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final /* synthetic */ l b;

    public /* synthetic */ k(l lVar, int i4) {
        this.a = i4;
        this.b = lVar;
    }

    @Override // androidx.recyclerview.widget.RecyclerView.OnScrollListener
    public final void onScrolled(RecyclerView recyclerView, int i4, int i7) {
        switch (this.a) {
            case 0:
                Intrinsics.checkNotNullParameter(recyclerView, "recyclerView");
                l lVar = this.b;
                LinearLayoutManager linearLayoutManager = lVar.L0;
                if (linearLayoutManager != null) {
                    lVar.W0 = linearLayoutManager.getItemCount();
                    int iA1 = linearLayoutManager.findLastVisibleItemPosition();
                    if (!lVar.Y0 && lVar.W0 <= iA1 + lVar.X0 && lVar.Z0) {
                        lVar.a1++;
                        lVar.Y0 = true;
                        lVar.M0.getValue().getFollowing(String.valueOf(lVar.N0.userMid), lVar.a1, new FollowingPageCallback(lVar, 1));
                        break;
                    }
                }
                break;
            default:
                Intrinsics.checkNotNullParameter(recyclerView, "recyclerView");
                l lVar2 = this.b;
                WrapContentGirdLayoutManager wrapContentGirdLayoutManager = lVar2.K0;
                if (wrapContentGirdLayoutManager != null) {
                    lVar2.R0 = wrapContentGirdLayoutManager.getItemCount();
                    int iA2 = wrapContentGirdLayoutManager.findLastVisibleItemPosition();
                    if (!lVar2.T0 && lVar2.R0 <= iA2 + lVar2.S0 && lVar2.Q0) {
                        lVar2.O0++;
                        l.j0(lVar2);
                        break;
                    }
                }
                break;
        }
    }
}
