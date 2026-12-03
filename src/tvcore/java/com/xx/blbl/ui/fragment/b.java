package com.xx.blbl.ui.fragment;

import android.view.View;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.ui.view.WrapContentGirdLayoutManager;
import java.util.ArrayList;

/* JADX INFO: loaded from: classes.dex */
public abstract class b<MODEL> extends com.xx.blbl.ui.j {

    /* JADX INFO: renamed from: G0, reason: collision with root package name */
    public RecyclerView G0;

    /* JADX INFO: renamed from: H0, reason: collision with root package name */
    public LinearLayoutManager H0;

    /* JADX INFO: renamed from: I0, reason: collision with root package name */
    public com.xx.blbl.ui.BaseListAdapter I0;

    /* JADX INFO: renamed from: L0, reason: collision with root package name */
    public int L0;

    /* JADX INFO: renamed from: N0, reason: collision with root package name */
    public boolean N0;
    public int J0 = 1;

    /* JADX INFO: renamed from: K0, reason: collision with root package name */
    public boolean K0 = true;
    public final int M0 = 12;

    @Override // androidx.fragment.app.Fragment
    public void onHiddenChanged(boolean z7) {
        com.xx.blbl.ui.BaseListAdapter bVar;
        if (z7 || (bVar = this.I0) == null) {
            return;
        }
        bVar.restoreLastFocus();
    }

    @Override // com.xx.blbl.ui.j
    public final int U() {
        return com.xx.blbl.R.layout.fragment_base_list;
    }

    @Override // com.xx.blbl.ui.j
    public void Y() {
        m0();
    }

    @Override // com.xx.blbl.ui.j
    public void i0(View view) {
        this.G0 = (RecyclerView) view.findViewById(com.xx.blbl.R.id.recyclerView);
        com.xx.blbl.ui.BaseListAdapter bVarJ0 = j0();
        this.I0 = bVarJ0;
        RecyclerView recyclerView = this.G0;
        if (recyclerView != null) {
            recyclerView.setAdapter(bVarJ0);
        }
        LinearLayoutManager linearLayoutManagerL0 = l0();
        this.H0 = linearLayoutManagerL0;
        if (linearLayoutManagerL0 instanceof WrapContentGirdLayoutManager) {
            ((WrapContentGirdLayoutManager) linearLayoutManagerL0).setSpanSizeLookup(new a(this));
        }
        RecyclerView recyclerView2 = this.G0;
        if (recyclerView2 != null) {
            recyclerView2.setLayoutManager(this.H0);
        }
        RecyclerView recyclerView3 = this.G0;
        if (recyclerView3 != null) {
            recyclerView3.addOnScrollListener(new RecyclerView.OnScrollListener() { // from class: com.xx.blbl.ui.fragment.b.1
                @Override // androidx.recyclerview.widget.RecyclerView.OnScrollListener
                public void onScrolled(RecyclerView rv, int i4, int i7) {
                    kotlin.jvm.internal.Intrinsics.checkNotNullParameter(rv, "recyclerView");
                    LinearLayoutManager linearLayoutManager = b.this.H0;
                    if (linearLayoutManager != null) {
                        b.this.L0 = linearLayoutManager.getItemCount();
                        int iFindLastVisibleItemPosition = linearLayoutManager.findLastVisibleItemPosition();
                        if (!b.this.N0 && b.this.L0 <= iFindLastVisibleItemPosition + b.this.M0 && b.this.K0) {
                            b.this.J0++;
                            b.this.n0(b.this.J0);
                        }
                    }
                }
            });
        }
        m0();
    }

    public abstract com.xx.blbl.ui.BaseListAdapter j0();

    public int k0() {
        return 4;
    }

    public LinearLayoutManager l0() {
        return new WrapContentGirdLayoutManager(requireContext(), k0());
    }

    public final void m0() {
        this.J0 = 1;
        n0(1);
    }

    public abstract void n0(int i4);

    public final void o0() {
        RecyclerView recyclerView = this.G0;
        if (recyclerView != null) {
            recyclerView.smoothScrollToPosition(0);
        }
    }

    public final void p0(boolean z7) {
        com.xx.blbl.ui.BaseListAdapter bVar = this.I0;
        if (bVar != null) {
            bVar.hasMore = z7;
        }
        this.K0 = z7;
    }

    @Override // com.xx.blbl.ui.j, androidx.fragment.app.Fragment
    public void onDestroyView() {
        super.onDestroyView();
        com.xx.blbl.ui.BaseListAdapter bVar = this.I0;
        if (bVar != null) {
            bVar.lastFocusedView = null;
            ArrayList arrayList = bVar.items;
            int size = arrayList.size();
            arrayList.clear();
            bVar.notifyItemRangeRemoved(0, size);
        }
        this.I0 = null;
        this.H0 = null;
        this.G0 = null;
    }
}
