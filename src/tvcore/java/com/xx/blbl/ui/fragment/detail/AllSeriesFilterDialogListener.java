package com.xx.blbl.ui.fragment.detail;

import android.content.DialogInterface;
import com.xx.blbl.ui.adapter.series.SeriesFilterAdapter;

/* JADX INFO: loaded from: classes.dex */
public final class AllSeriesFilterDialogListener implements DialogInterface.OnClickListener {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ AllSeriesFragment fragment;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final /* synthetic */ int filterIndex;

    public AllSeriesFilterDialogListener(AllSeriesFragment cVar, int i4) {
        this.fragment = cVar;
        this.filterIndex = i4;
    }

    @Override // android.content.DialogInterface.OnClickListener
    public final void onClick(DialogInterface dialogInterface, int i4) {
        AllSeriesFragment cVar = this.fragment;
        SeriesFilterAdapter adapter = cVar.filterAdapter;
        if (adapter == null) {
            kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("adapterFilter");
            throw null;
        }
        adapter.select(this.filterIndex, i4);
        if (dialogInterface != null) {
            dialogInterface.dismiss();
        }
        cVar.currentPage = 1;
        cVar.loadSeriesPage();
    }
}
