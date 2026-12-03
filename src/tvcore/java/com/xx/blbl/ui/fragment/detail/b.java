package com.xx.blbl.ui.fragment.detail;

import android.content.DialogInterface;
import com.xx.blbl.ui.adapter.series.SeriesFilterAdapter;

/* JADX INFO: loaded from: classes.dex */
public final class b implements DialogInterface.OnClickListener {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ c a;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final /* synthetic */ int b;

    public b(c cVar, int i4) {
        this.a = cVar;
        this.b = i4;
    }

    @Override // android.content.DialogInterface.OnClickListener
    public final void onClick(DialogInterface dialogInterface, int i4) {
        c cVar = this.a;
        SeriesFilterAdapter adapter = cVar.L0;
        if (adapter == null) {
            kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("adapterFilter");
            throw null;
        }
        adapter.select(this.b, i4);
        if (dialogInterface != null) {
            dialogInterface.dismiss();
        }
        cVar.U0 = 1;
        cVar.k0();
    }
}
