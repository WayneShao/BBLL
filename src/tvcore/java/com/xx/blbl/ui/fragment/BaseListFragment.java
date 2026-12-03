package com.xx.blbl.ui.fragment;

import android.view.View;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.ui.view.WrapContentGirdLayoutManager;
import java.util.ArrayList;

/* JADX INFO: loaded from: classes.dex */
public abstract class BaseListFragment<MODEL> extends com.xx.blbl.ui.BaseFragment {

    /* JADX INFO: renamed from: G0, reason: collision with root package name */
    public RecyclerView recyclerView;

    /* JADX INFO: renamed from: H0, reason: collision with root package name */
    public LinearLayoutManager layoutManager;

    /* JADX INFO: renamed from: I0, reason: collision with root package name */
    public com.xx.blbl.ui.BaseListAdapter listAdapter;

    /* JADX INFO: renamed from: L0, reason: collision with root package name */
    public int totalItemCount;

    /* JADX INFO: renamed from: N0, reason: collision with root package name */
    public boolean isLoadingMore;
    public int currentPage = 1;

    /* JADX INFO: renamed from: K0, reason: collision with root package name */
    public boolean hasMorePages = true;
    public final int loadMoreThreshold = 12;

    @Override // androidx.fragment.app.Fragment
    public void onHiddenChanged(boolean z7) {
        com.xx.blbl.ui.BaseListAdapter bVar;
        if (z7 || (bVar = this.listAdapter) == null) {
            return;
        }
        bVar.restoreLastFocus();
    }

    @Override // com.xx.blbl.ui.j
    public final int contentLayoutRes() {
        return com.xx.blbl.R.layout.fragment_base_list;
    }

    @Override // com.xx.blbl.ui.j
    public void onRetryLoad() {
        reloadFirstPage();
    }

    @Override // com.xx.blbl.ui.j
    public void bindContentView(View view) {
        this.recyclerView = (RecyclerView) view.findViewById(com.xx.blbl.R.id.recyclerView);
        com.xx.blbl.ui.BaseListAdapter bVarJ0 = createAdapter();
        this.listAdapter = bVarJ0;
        RecyclerView recyclerView = this.recyclerView;
        if (recyclerView != null) {
            recyclerView.setAdapter(bVarJ0);
        }
        LinearLayoutManager linearLayoutManagerL0 = createLayoutManager();
        this.layoutManager = linearLayoutManagerL0;
        if (linearLayoutManagerL0 instanceof WrapContentGirdLayoutManager) {
            ((WrapContentGirdLayoutManager) linearLayoutManagerL0).setSpanSizeLookup(new BaseListSpanSizeLookup(this));
        }
        RecyclerView recyclerView2 = this.recyclerView;
        if (recyclerView2 != null) {
            recyclerView2.setLayoutManager(this.layoutManager);
        }
        RecyclerView recyclerView3 = this.recyclerView;
        if (recyclerView3 != null) {
            recyclerView3.addOnScrollListener(new RecyclerView.OnScrollListener() { // from class: com.xx.blbl.ui.fragment.b.1
                @Override // androidx.recyclerview.widget.RecyclerView.OnScrollListener
                public void onScrolled(RecyclerView rv, int i4, int i7) {
                    kotlin.jvm.internal.Intrinsics.checkNotNullParameter(rv, "recyclerView");
                    LinearLayoutManager linearLayoutManager = BaseListFragment.this.layoutManager;
                    if (linearLayoutManager != null) {
                        BaseListFragment.this.totalItemCount = linearLayoutManager.getItemCount();
                        int iFindLastVisibleItemPosition = linearLayoutManager.findLastVisibleItemPosition();
                        if (!BaseListFragment.this.isLoadingMore && BaseListFragment.this.totalItemCount <= iFindLastVisibleItemPosition + BaseListFragment.this.loadMoreThreshold && BaseListFragment.this.hasMorePages) {
                            BaseListFragment.this.currentPage++;
                            BaseListFragment.this.loadPage(BaseListFragment.this.currentPage);
                        }
                    }
                }
            });
        }
        reloadFirstPage();
    }

    public abstract com.xx.blbl.ui.BaseListAdapter createAdapter();

    public int spanCount() {
        return 4;
    }

    public LinearLayoutManager createLayoutManager() {
        return new WrapContentGirdLayoutManager(requireContext(), spanCount());
    }

    public final void reloadFirstPage() {
        this.currentPage = 1;
        loadPage(1);
    }

    public abstract void loadPage(int i4);

    public final void scrollToTop() {
        RecyclerView recyclerView = this.recyclerView;
        if (recyclerView != null) {
            recyclerView.smoothScrollToPosition(0);
        }
    }

    public final void setHasMorePages(boolean z7) {
        com.xx.blbl.ui.BaseListAdapter bVar = this.listAdapter;
        if (bVar != null) {
            bVar.hasMore = z7;
        }
        this.hasMorePages = z7;
    }

    @Override // com.xx.blbl.ui.j, androidx.fragment.app.Fragment
    public void onDestroyView() {
        super.onDestroyView();
        com.xx.blbl.ui.BaseListAdapter bVar = this.listAdapter;
        if (bVar != null) {
            bVar.lastFocusedView = null;
            ArrayList arrayList = bVar.items;
            int size = arrayList.size();
            arrayList.clear();
            bVar.notifyItemRangeRemoved(0, size);
        }
        this.listAdapter = null;
        this.layoutManager = null;
        this.recyclerView = null;
    }
}
