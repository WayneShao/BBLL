package com.xx.blbl.ui.fragment;

import androidx.recyclerview.widget.GridLayoutManager;

/* JADX INFO: loaded from: classes.dex */
public final class BaseListSpanSizeLookup extends GridLayoutManager.SpanSizeLookup {

    /* JADX INFO: renamed from: c, reason: collision with root package name */
    public final /* synthetic */ BaseListFragment fragment;

    public BaseListSpanSizeLookup(BaseListFragment bVar) {
        this.fragment = bVar;
    }

    @Override // androidx.recyclerview.widget.GridLayoutManager.SpanSizeLookup
    public final int getSpanSize(int i4) {
        com.xx.blbl.ui.BaseListAdapter bVar = this.fragment.listAdapter;
        return (bVar == null || bVar.items.size() != i4) ? 1 : 4;
    }
}
