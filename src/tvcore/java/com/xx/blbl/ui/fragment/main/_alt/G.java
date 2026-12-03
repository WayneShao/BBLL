package com.xx.blbl.ui.fragment.main;

import android.content.Context;
import android.text.Html;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.model.search.HotWordModel;
import com.xx.blbl.model.search.SearchAllResponseData;
import com.xx.blbl.model.search.SearchSuggestModel;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.response.Base2Response;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.network.response.SearchSuggestWrapper;
import java.util.ArrayList;
import java.util.List;

/* JADX INFO: loaded from: classes.dex */
public final class G implements NetResultCallback {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ int a;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final /* synthetic */ J b;

    public /* synthetic */ G(J j7, int i4) {
        this.a = i4;
        this.b = j7;
    }

    private final void a(Throwable th) {
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public final void onFailure(Throwable th) {
        switch (this.a) {
            case 0:
                break;
            default:
                this.b.setLoading(false);
                break;
        }
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public final void onResponse(Object obj) {
        SearchSuggestWrapper searchSuggestWrapper;
        List<SearchSuggestModel> tag;
        RecyclerView recyclerView;
        switch (this.a) {
            case 0:
                Base2Response base2Response = (Base2Response) obj;
                if (base2Response != null && (searchSuggestWrapper = (SearchSuggestWrapper) base2Response.getResult()) != null && (tag = searchSuggestWrapper.getTag()) != null) {
                    ArrayList arrayList = new ArrayList();
                    for (SearchSuggestModel searchSuggestModel : tag) {
                        HotWordModel hotWordModel = new HotWordModel();
                        hotWordModel.setKeyword(searchSuggestModel.getValue());
                        hotWordModel.setShow_name(Html.fromHtml(searchSuggestModel.getName()).toString());
                        hotWordModel.setHot_id("0");
                        arrayList.add(hotWordModel);
                    }
                    J j7 = this.b;
                    com.xx.blbl.ui.adapter.search.SearchKeywordAdapter aVar = j7.K0;
                    if (aVar != null) {
                        aVar.submitItems(arrayList);
                    }
                    if (arrayList.size() > 0 && (recyclerView = j7.I0) != null) {
                        recyclerView.setVisibility(0);
                    }
                }
                break;
            default:
                BaseResponse baseResponse = (BaseResponse) obj;
                J j8 = this.b;
                j8.setLoading(false);
                SearchHistory.recordRecentSearch(j8.getIoScope(), j8.T0, j8.V0, j8.U0);
                if (baseResponse != null) {
                    SearchAllResponseData data = (SearchAllResponseData) baseResponse.getData();
                    if (data != null) {
                        Context context = j8.getContext();
                        if (context != null && j8.R0 != null) {
                            j8.R0.submit(context, j8.U0, data);
                        }
                        j8.n0(true);
                    }
                }
                break;
        }
    }
}
