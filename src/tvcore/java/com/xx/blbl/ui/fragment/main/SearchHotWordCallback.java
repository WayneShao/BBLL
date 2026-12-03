package com.xx.blbl.ui.fragment.main;

import android.view.View;
import com.xx.blbl.ui.adapter.OnItemClickListener;
import com.xx.blbl.model.search.HotWordModel;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.response.HotWordWrapper;
import java.util.List;

/* JADX INFO: loaded from: classes.dex */
public final class SearchHotWordCallback implements NetResultCallback<HotWordWrapper>, OnItemClickListener {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ SearchFragment fragment;

    public /* synthetic */ SearchHotWordCallback(SearchFragment j7) {
        this.fragment = j7;
    }

    /**
     * The clicked view is the row's {@code click_view}; {@code h5.a} stores
     * the search keyword on it in {@code onBindViewHolder}. The shipped
     * mode-1 handler ({@code e5.i}) read the same string from
     * {@code h5.a.b.get(position)}, so the row tag is the equivalent source
     * and needs no adapter or parent lookup.
     */
    @Override // a5.c
    public void onClick(View view, int i4) {
        Object tag = view == null ? null : view.getTag();
        if (!(tag instanceof String)) {
            return;
        }
        String keyword = (String) tag;
        SearchFragment j7 = this.fragment;
        j7.currentKeyword = keyword;
        if (j7.searchEditText != null) {
            j7.searchEditText.setText(keyword);
        }
        j7.onSubmitSearch();
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public void onFailure(Throwable th) {
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public void onResponse(HotWordWrapper hotWordWrapper) {
        List<HotWordModel> list;
        com.xx.blbl.ui.adapter.search.SearchKeywordAdapter aVar;
        if (hotWordWrapper == null || (list = hotWordWrapper.getList()) == null || (aVar = this.fragment.hotWordAdapter) == null) {
            return;
        }
        aVar.submitItems(list);
    }
}
