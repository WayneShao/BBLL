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
public final class LegacySearchCallback implements NetResultCallback, com.xx.blbl.ui.adapter.OnItemClickListener {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ int requestType;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final /* synthetic */ LegacySearchFragment fragment;

    /** Generation captured when the request was issued. */
    public final int requestGen;

    /** Keyword captured when the request was issued, not the current box text. */
    public final String submittedKeyword;

    public /* synthetic */ LegacySearchCallback(LegacySearchFragment b5, int i4) {
        this.requestType = i4;
        this.fragment = b5;
        this.requestGen = b5 == null ? 0 : b5.searchAllGen;
        this.submittedKeyword = b5 == null || b5.currentKeyword == null ? "" : b5.currentKeyword;
    }

    private final void handleError(Throwable th) {
    }

    @Override // a5.c
    public void onClick(View view, int i4) {
        Object tag;
        if (view == null || (tag = view.getTag()) == null || !(tag instanceof String)) {
            return;
        }
        LegacySearchFragment b5 = this.fragment;
        b5.currentOrderIndex = 2;
        b5.currentKeyword = (String) tag;
        AppCompatEditText appCompatEditText = b5.searchEditText;
        if (appCompatEditText != null) {
            appCompatEditText.setText((CharSequence) tag);
        }
        b5.submitSearch();
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public void onFailure(Throwable th) {
        switch (this.requestType) {
            case 0:
                break;
            default:
                LegacySearchFragment failed = this.fragment;
                if (failed != null && this.requestGen == failed.searchAllGen && failed.getView() != null) {
                    failed.setLoading(false);
                }
                break;
        }
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public void onResponse(Object obj) {
        List<HotWordModel> list;
        com.xx.blbl.ui.adapter.search.SearchKeywordAdapter aVar;
        switch (this.requestType) {
            case 0:
                HotWordWrapper hotWordWrapper = (HotWordWrapper) obj;
                if (hotWordWrapper != null && (list = hotWordWrapper.getList()) != null && (aVar = this.fragment.hotSearchAdapter) != null) {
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
                LegacySearchFragment b5 = this.fragment;
                if (b5 == null || this.requestGen != b5.searchAllGen || b5.getView() == null) {
                    return;
                }
                b5.setLoading(false);
                b5.currentOrderIndex = 0;
                SearchHistory.recordRecentSearch(b5.getIoScope(), b5.session, b5.recentKeywords, this.submittedKeyword);
                if (baseResponse != null) {
                    SearchAllResponseData data = (SearchAllResponseData) baseResponse.getData();
                    if (data != null) {
                        Context context = b5.getContext();
                        if (context != null && b5.resultsPager != null) {
                            b5.resultsPager.submit(context, this.submittedKeyword, data);
                        }
                        LinearLayoutCompat history = b5.hotSearchPanel;
                        if (history != null) {
                            history.setVisibility(View.GONE);
                        }
                        ConstraintLayout results = b5.resultContainer;
                        if (results != null) {
                            results.setVisibility(View.VISIBLE);
                        }
                        RecyclerView hotWords = b5.suggestRecyclerView;
                        if (hotWords != null) {
                            hotWords.setVisibility(View.GONE);
                        }
                    }
                }
                break;
        }
    }
}
