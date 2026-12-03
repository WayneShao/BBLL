package com.xx.blbl.ui.fragment.main;

import android.text.Html;
import android.view.View;
import androidx.appcompat.widget.AppCompatEditText;
import androidx.appcompat.widget.LinearLayoutCompat;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.model.search.SearchSuggestModel;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.response.Base2Response;
import com.xx.blbl.network.response.SearchSuggestWrapper;
import java.util.ArrayList;
import java.util.List;

/* JADX INFO: loaded from: classes.dex */
public final class LegacyHotWordCallback implements NetResultCallback, com.xx.blbl.ui.adapter.OnItemClickListener {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ LegacySearchFragment fragment;

    public /* synthetic */ LegacyHotWordCallback(LegacySearchFragment b5) {
        this.fragment = b5;
    }

    @Override // a5.c
    public void onClick(View view, int i4) {
        Object tag;
        if (view == null || (tag = view.getTag()) == null || !(tag instanceof String)) {
            return;
        }
        LegacySearchFragment b5 = this.fragment;
        b5.currentOrderIndex = 1;
        b5.currentKeyword = (String) tag;
        AppCompatEditText appCompatEditText = b5.searchEditText;
        if (appCompatEditText != null) {
            appCompatEditText.setText((CharSequence) tag);
        }
        b5.submitSearch();
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public void onFailure(Throwable th) {
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public void onResponse(Object obj) {
        SearchSuggestWrapper searchSuggestWrapper;
        List<SearchSuggestModel> tag;
        Base2Response base2Response = (Base2Response) obj;
        if (base2Response == null || (searchSuggestWrapper = (SearchSuggestWrapper) base2Response.getResult()) == null || (tag = searchSuggestWrapper.getTag()) == null) {
            return;
        }
        LegacySearchFragment b5 = this.fragment;
        RecyclerView recyclerView = b5.suggestRecyclerView;
        if (recyclerView != null) {
            recyclerView.setVisibility(0);
        }
        LinearLayoutCompat linearLayoutCompat = b5.hotSearchPanel;
        if (linearLayoutCompat != null) {
            linearLayoutCompat.setVisibility(8);
        }
        ConstraintLayout constraintLayout = b5.resultContainer;
        if (constraintLayout != null) {
            constraintLayout.setVisibility(8);
        }
        for (SearchSuggestModel searchSuggestModel : tag) {
            searchSuggestModel.setName(Html.fromHtml(searchSuggestModel.getName()).toString());
        }
        com.xx.blbl.ui.adapter.search.SearchKeywordAdapter aVar = b5.suggestAdapter;
        if (aVar != null) {
            ArrayList arrayList = aVar.items;
            int size = arrayList.size();
            arrayList.clear();
            aVar.notifyItemRangeRemoved(0, size);
            arrayList.addAll(tag);
            aVar.notifyItemRangeChanged(0, arrayList.size());
        }
    }
}
