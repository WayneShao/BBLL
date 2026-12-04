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
public final class SearchResultCallback implements NetResultCallback {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ int requestType;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final /* synthetic */ SearchFragment fragment;

    /** Generation captured when the request was issued. */
    public final int requestGen;

    /** Keyword captured when the request was issued, not the current box text. */
    public final String submittedKeyword;

    public /* synthetic */ SearchResultCallback(SearchFragment j7, int i4) {
        this.requestType = i4;
        this.fragment = j7;
        this.requestGen = j7 == null ? 0 : j7.searchAllGen;
        this.submittedKeyword = j7 == null || j7.currentKeyword == null ? "" : j7.currentKeyword;
    }

    private final void handleError(Throwable th) {
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public final void onFailure(Throwable th) {
        switch (this.requestType) {
            case 0:
                break;
            default:
                SearchFragment failed = this.fragment;
                if (failed != null && this.requestGen == failed.searchAllGen && failed.getView() != null) {
                    failed.setLoading(false);
                }
                break;
        }
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public final void onResponse(Object obj) {
        SearchSuggestWrapper searchSuggestWrapper;
        List<SearchSuggestModel> tag;
        RecyclerView recyclerView;
        switch (this.requestType) {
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
                    SearchFragment j7 = this.fragment;
                    com.xx.blbl.ui.adapter.search.SearchKeywordAdapter aVar = j7.suggestAdapter;
                    if (aVar != null) {
                        aVar.submitItems(arrayList);
                    }
                    if (arrayList.size() > 0 && (recyclerView = j7.suggestRecyclerView) != null) {
                        recyclerView.setVisibility(0);
                    }
                }
                break;
            default:
                BaseResponse baseResponse = (BaseResponse) obj;
                SearchFragment j8 = this.fragment;
                if (j8 == null || this.requestGen != j8.searchAllGen || j8.getView() == null) {
                    return;
                }
                j8.setLoading(false);
                SearchHistory.recordRecentSearch(j8.getIoScope(), j8.session, j8.recentKeywords, this.submittedKeyword);
                if (baseResponse != null) {
                    SearchAllResponseData data = (SearchAllResponseData) baseResponse.getData();
                    if (data != null) {
                        Context context = j8.getContext();
                        if (context != null && j8.resultsPager != null) {
                            j8.resultsPager.submit(context, this.submittedKeyword, data);
                            int curIdx = j8.resultViewPager != null ? j8.resultViewPager.getCurrentItem() : 0;
                            int vis = j8.resultsPager.isVideoTab(curIdx) ? android.view.View.VISIBLE : android.view.View.GONE;
                            if (j8.orderButton != null) j8.orderButton.setVisibility(vis);
                            if (j8.filterButton != null) j8.filterButton.setVisibility(vis);
                        }
                        j8.setResultsVisible(true);
                    }
                }
                break;
        }
    }
}
