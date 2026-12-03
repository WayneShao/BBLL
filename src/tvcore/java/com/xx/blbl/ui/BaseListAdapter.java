package com.xx.blbl.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;
import kotlin.jvm.internal.Intrinsics;

/* JADX INFO: loaded from: classes.dex */
public abstract class BaseListAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final int loadMoreViewType = 123456;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final ArrayList items = new ArrayList();

    /* JADX INFO: renamed from: c, reason: collision with root package name */
    public boolean hasMore = true;
    public View lastFocusedView;

    public final void appendItems(List list) {
        Intrinsics.checkNotNullParameter(list, "list");
        ArrayList arrayList = this.items;
        int size = arrayList.size();
        arrayList.addAll(list);
        if (list.size() == 1) {
            notifyItemInserted(size);
        } else {
            notifyItemRangeInserted(size, arrayList.size());
        }
    }

    public final void restoreLastFocus() {
        View view = this.lastFocusedView;
        if (view != null) {
            view.requestFocus();
        }
    }

    public final Object getItem(int i4) {
        ArrayList arrayList = this.items;
        if (i4 >= arrayList.size() || i4 < 0) {
            return null;
        }
        return arrayList.get(i4);
    }

    public abstract RecyclerView.ViewHolder onCreateItemViewHolder(ViewGroup viewGroup, int i4);

    public void replaceItems(List data) {
        Intrinsics.checkNotNullParameter(data, "data");
        this.lastFocusedView = null;
        ArrayList arrayList = this.items;
        int size = arrayList.size();
        arrayList.clear();
        notifyItemRangeRemoved(0, size);
        arrayList.addAll(data);
        notifyItemRangeChanged(0, data.size());
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public final int getItemCount() {
        boolean z7 = this.hasMore;
        ArrayList arrayList = this.items;
        return z7 ? arrayList.size() + 1 : arrayList.size();
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public int getItemViewType(int i4) {
        return (i4 == this.items.size() && this.hasMore) ? this.loadMoreViewType : super.getItemViewType(i4);
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public final RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int i4) {
        Intrinsics.checkNotNullParameter(parent, "parent");
        if (i4 != this.loadMoreViewType) {
            return onCreateItemViewHolder(parent, i4);
        }
        View viewInflate = LayoutInflater.from(parent.getContext())
                .inflate(com.xx.blbl.R.layout.view_load_more, parent, false);
        Intrinsics.checkNotNull(viewInflate);
        return new LoadMoreViewHolder(viewInflate);
    }
}
