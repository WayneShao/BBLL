package com.xx.blbl.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;
import kotlin.jvm.internal.Intrinsics;

/* JADX INFO: loaded from: classes.dex */
public abstract class b extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final int a = 123456;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final ArrayList b = new ArrayList();

    /* JADX INFO: renamed from: c, reason: collision with root package name */
    public boolean c = true;
    public View d;

    public final void a(List list) {
        Intrinsics.checkNotNullParameter(list, "list");
        ArrayList arrayList = this.b;
        int size = arrayList.size();
        arrayList.addAll(list);
        if (list.size() == 1) {
            notifyItemInserted(size);
        } else {
            notifyItemRangeInserted(size, arrayList.size());
        }
    }

    public final void b() {
        View view = this.d;
        if (view != null) {
            view.requestFocus();
        }
    }

    public final Object c(int i4) {
        ArrayList arrayList = this.b;
        if (i4 >= arrayList.size() || i4 < 0) {
            return null;
        }
        return arrayList.get(i4);
    }

    public abstract RecyclerView.ViewHolder d(ViewGroup viewGroup, int i4);

    public void e(List data) {
        Intrinsics.checkNotNullParameter(data, "data");
        this.d = null;
        ArrayList arrayList = this.b;
        int size = arrayList.size();
        arrayList.clear();
        notifyItemRangeRemoved(0, size);
        arrayList.addAll(data);
        notifyItemRangeChanged(0, data.size());
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public final int getItemCount() {
        boolean z7 = this.c;
        ArrayList arrayList = this.b;
        return z7 ? arrayList.size() + 1 : arrayList.size();
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public int getItemViewType(int i4) {
        return (i4 == this.b.size() && this.c) ? this.a : super.getItemViewType(i4);
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public final RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int i4) {
        Intrinsics.checkNotNullParameter(parent, "parent");
        if (i4 != this.a) {
            return d(parent, i4);
        }
        View viewInflate = LayoutInflater.from(parent.getContext())
                .inflate(com.xx.blbl.R.layout.view_load_more, parent, false);
        Intrinsics.checkNotNull(viewInflate);
        return new a(viewInflate);
    }
}
