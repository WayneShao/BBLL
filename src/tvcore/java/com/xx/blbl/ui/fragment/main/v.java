package com.xx.blbl.ui.fragment.main;

import android.content.Context;
import android.view.View;
import androidx.appcompat.widget.AppCompatEditText;
import androidx.appcompat.widget.LinearLayoutCompat;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.model.search.HotWordModel;
import com.xx.blbl.model.search.SearchAllResponseData;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.network.response.HotWordWrapper;
import java.util.ArrayList;
import java.util.List;

/* JADX INFO: loaded from: classes.dex */
public final class v implements NetResultCallback, com.xx.blbl.ui.adapter.OnItemClickListener {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ int a;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final /* synthetic */ B b;

    public /* synthetic */ v(B b5, int i4) {
        this.a = i4;
        this.b = b5;
    }

    private final void a(Throwable th) {
    }

    @Override // a5.c
    public void onClick(View view, int i4) {
        Object tag;
        if (view == null || (tag = view.getTag()) == null || !(tag instanceof String)) {
            return;
        }
        B b5 = this.b;
        b5.b1 = 2;
        b5.Z0 = (String) tag;
        AppCompatEditText appCompatEditText = b5.J0;
        if (appCompatEditText != null) {
            appCompatEditText.setText((CharSequence) tag);
        }
        b5.j0();
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public void onFailure(Throwable th) {
        switch (this.a) {
            case 0:
                break;
            default:
                this.b.setLoading(false);
                break;
        }
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public void onResponse(Object obj) {
        List<HotWordModel> list;
        com.xx.blbl.ui.adapter.search.SearchKeywordAdapter aVar;
        switch (this.a) {
            case 0:
                HotWordWrapper hotWordWrapper = (HotWordWrapper) obj;
                if (hotWordWrapper != null && (list = hotWordWrapper.getList()) != null && (aVar = this.b.T0) != null) {
                    ArrayList arrayList = aVar.items;
                    int size = arrayList.size();
                    arrayList.clear();
                    aVar.notifyItemRangeRemoved(0, size);
                    arrayList.addAll(list);
                    aVar.notifyItemRangeChanged(0, arrayList.size());
                }
                break;
            default:
                BaseResponse baseResponse = (BaseResponse) obj;
                B b5 = this.b;
                b5.setLoading(false);
                b5.b1 = 0;
                SearchHistory.recordRecentSearch(b5.getIoScope(), b5.X0, b5.a1, b5.Z0);
                if (baseResponse != null) {
                    SearchAllResponseData data = (SearchAllResponseData) baseResponse.getData();
                    if (data != null) {
                        Context context = b5.getContext();
                        if (context != null && b5.V0 != null) {
                            b5.V0.submit(context, b5.Z0, data);
                        }
                        LinearLayoutCompat history = b5.L0;
                        if (history != null) {
                            history.setVisibility(View.GONE);
                        }
                        ConstraintLayout results = b5.O0;
                        if (results != null) {
                            results.setVisibility(View.VISIBLE);
                        }
                        RecyclerView hotWords = b5.H0;
                        if (hotWords != null) {
                            hotWords.setVisibility(View.GONE);
                        }
                    }
                }
                break;
        }
    }
}
