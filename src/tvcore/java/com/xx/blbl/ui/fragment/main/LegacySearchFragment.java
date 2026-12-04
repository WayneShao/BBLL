package com.xx.blbl.ui.fragment.main;

import android.app.Activity;
import android.content.Context;
import android.text.Editable;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import androidx.appcompat.widget.AppCompatEditText;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.appcompat.widget.LinearLayoutCompat;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;
import com.google.android.flexbox.FlexboxLayout;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.ui.MainActivity;
import com.xx.blbl.ui.adapter.search.SearchResultsPager;
import java.util.ArrayList;
import kotlin.Lazy;
import kotlin.jvm.internal.Intrinsics;
import org.koin.java.KoinJavaComponent;

/* JADX INFO: loaded from: classes.dex */
public final class LegacySearchFragment extends com.xx.blbl.ui.BaseFragment implements View.OnClickListener {

    /* JADX INFO: renamed from: G0, reason: collision with root package name */
    public RecyclerView hotSearchRecyclerView;

    /* JADX INFO: renamed from: H0, reason: collision with root package name */
    public RecyclerView suggestRecyclerView;

    /* JADX INFO: renamed from: I0, reason: collision with root package name */
    public AppCompatImageView backButton;
    public AppCompatEditText searchEditText;

    /* JADX INFO: renamed from: K0, reason: collision with root package name */
    public AppCompatImageView clearButton;

    /* JADX INFO: renamed from: L0, reason: collision with root package name */
    public LinearLayoutCompat hotSearchPanel;
    public AppCompatTextView recentTitleView;

    /* JADX INFO: renamed from: N0, reason: collision with root package name */
    public FlexboxLayout recentFlexLayout;
    public ConstraintLayout resultContainer;

    /* JADX INFO: renamed from: P0, reason: collision with root package name */
    public TabLayout resultTabLayout;

    /* JADX INFO: renamed from: Q0, reason: collision with root package name */
    public ViewPager2 resultViewPager;

    /* JADX INFO: renamed from: R0, reason: collision with root package name */
    public LinearLayoutCompat orderButton;

    /* JADX INFO: renamed from: S0, reason: collision with root package name */
    public AppCompatTextView orderTextView;
    public LinearLayoutCompat filterButton;
    public AppCompatTextView filterTextView;
    public com.xx.blbl.ui.adapter.search.SearchKeywordAdapter hotSearchAdapter;

    /* JADX INFO: renamed from: U0, reason: collision with root package name */
    public com.xx.blbl.ui.adapter.search.SearchKeywordAdapter suggestAdapter;

    /* JADX INFO: renamed from: V0, reason: collision with root package name */
    public SearchResultsPager resultsPager;

    /* JADX INFO: renamed from: W0, reason: collision with root package name */
    public final Lazy<NetworkManager> networkManager;

    /* JADX INFO: renamed from: X0, reason: collision with root package name */
    public final Lazy<com.xx.blbl.session.SessionState> session;

    private TabLayoutMediator tabs;
    private final ViewPager2.OnPageChangeCallback showSortOnFirstPage = new ViewPager2.OnPageChangeCallback() {
        @Override public void onPageSelected(int position) {
            int vis = (resultsPager != null && resultsPager.isVideoTab(position)) ? View.VISIBLE : View.GONE;
            if (orderButton != null) orderButton.setVisibility(vis);
            if (filterButton != null) filterButton.setVisibility(vis);
        }
    };

    /* JADX INFO: renamed from: Z0, reason: collision with root package name */
    public String currentKeyword;

    /* JADX INFO: renamed from: a1, reason: collision with root package name */
    public final ArrayList<String> recentKeywords;

    /* JADX INFO: renamed from: b1, reason: collision with root package name */
    public int currentOrderIndex;

    /**
     * Generation of the in-flight "search all" request. A response whose
     * captured generation no longer matches must not touch history or the
     * result pager (for example after the view was destroyed or a newer
     * keyword was submitted).
     */
    public int searchAllGen;

    public LegacySearchFragment() {
        this.networkManager = KoinJavaComponent.inject(NetworkManager.class, null, null);
        this.session = KoinJavaComponent.inject(com.xx.blbl.session.SessionState.class, null, null);
        this.currentKeyword = "";
        this.recentKeywords = new ArrayList<>();
    }

    @Override // com.xx.blbl.ui.j
    public final int contentLayoutRes() {
        return com.xx.blbl.R.layout.fragment_search;
    }

    /* JADX WARN: Type inference failed for: r6v10, types: [O5.c, java.lang.Object] */
    @Override // com.xx.blbl.ui.j
    public final void bindContentView(View view) {
        this.hotSearchRecyclerView = (RecyclerView) view.findViewById(com.xx.blbl.R.id.recyclerViewHotSearch);
        this.suggestRecyclerView = (RecyclerView) view.findViewById(com.xx.blbl.R.id.recyclerViewSuggest);
        this.hotSearchPanel = (LinearLayoutCompat) view.findViewById(com.xx.blbl.R.id.view_hot_search);
        this.resultContainer = (ConstraintLayout) view.findViewById(com.xx.blbl.R.id.view_search_result);
        this.resultTabLayout = (TabLayout) view.findViewById(com.xx.blbl.R.id.tab_search_result);
        this.resultViewPager = (ViewPager2) view.findViewById(com.xx.blbl.R.id.view_pager_result);
        this.orderButton = (LinearLayoutCompat) view.findViewById(com.xx.blbl.R.id.button_order);
        this.orderTextView = (AppCompatTextView) view.findViewById(com.xx.blbl.R.id.text_order);
        this.recentTitleView = (AppCompatTextView) view.findViewById(com.xx.blbl.R.id.title_recent);
        this.recentFlexLayout = (FlexboxLayout) view.findViewById(com.xx.blbl.R.id.view_flex_layout);
        this.hotSearchAdapter = new com.xx.blbl.ui.adapter.search.SearchKeywordAdapter(0);
        com.xx.blbl.ui.adapter.search.SearchKeywordAdapter aVar = new com.xx.blbl.ui.adapter.search.SearchKeywordAdapter(2);
        this.suggestAdapter = aVar;
        RecyclerView recyclerView = this.suggestRecyclerView;
        if (recyclerView != null) {
            recyclerView.setAdapter(aVar);
        }
        RecyclerView recyclerView2 = this.hotSearchRecyclerView;
        if (recyclerView2 != null) {
            recyclerView2.setAdapter(this.hotSearchAdapter);
        }
        RecyclerView recyclerView3 = this.hotSearchRecyclerView;
        if (recyclerView3 != null) {
            recyclerView3.setLayoutManager(new GridLayoutManager(view.getContext(), 2));
        }
        RecyclerView recyclerView4 = this.suggestRecyclerView;
        if (recyclerView4 != null) {
            recyclerView4.setLayoutManager(new LinearLayoutManager(view.getContext()));
        }
        AppCompatImageView appCompatImageView = (AppCompatImageView) view.findViewById(com.xx.blbl.R.id.button_back_1);
        this.backButton = appCompatImageView;
        if (appCompatImageView != null) {
            appCompatImageView.setOnClickListener(this);
        }
        AppCompatImageView appCompatImageView2 = (AppCompatImageView) view.findViewById(com.xx.blbl.R.id.button_clear);
        this.clearButton = appCompatImageView2;
        if (appCompatImageView2 != null) {
            appCompatImageView2.setOnClickListener(this);
        }
        LinearLayoutCompat linearLayoutCompat = (LinearLayoutCompat) view.findViewById(com.xx.blbl.R.id.button_order);
        this.orderButton = linearLayoutCompat;
        if (linearLayoutCompat != null) {
            linearLayoutCompat.setOnClickListener(this);
        }
        this.orderTextView = (AppCompatTextView) view.findViewById(com.xx.blbl.R.id.text_order);
        this.filterButton = (LinearLayoutCompat) view.findViewById(com.xx.blbl.R.id.button_filter);
        if (this.filterButton != null) {
            this.filterButton.setOnClickListener(this);
        }
        this.filterTextView = (AppCompatTextView) view.findViewById(com.xx.blbl.R.id.text_filter);
        this.searchEditText = (AppCompatEditText) view.findViewById(com.xx.blbl.R.id.edit_search);
        AppCompatEditText appCompatEditText = this.searchEditText;
        if (appCompatEditText != null) {
            appCompatEditText.addTextChangedListener(new LegacySearchTextWatcher(this));
        }
        AppCompatEditText appCompatEditText2 = this.searchEditText;
        if (appCompatEditText2 != null) {
            appCompatEditText2.setOnFocusChangeListener(new SearchInputFocusListener());
        }
        AppCompatEditText appCompatEditText3 = this.searchEditText;
        if (appCompatEditText3 != null) {
            appCompatEditText3.setOnEditorActionListener((input, actionId, event) -> {
                submitSearch();
                return false;
            });
        }
        AppCompatEditText appCompatEditText4 = this.searchEditText;
        if (appCompatEditText4 != null) {
            appCompatEditText4.setOnKeyListener(new View.OnKeyListener() { // from class: com.xx.blbl.ui.fragment.main.t
                /* synthetic outer reference (DEX field a) */
                final LegacySearchFragment a = LegacySearchFragment.this;

                @Override // android.view.View.OnKeyListener
                public final boolean onKey(View view2, int i4, KeyEvent keyEvent) {
                    LegacySearchFragment this$0 = this.a;
                    Intrinsics.checkNotNullParameter(this$0, "this$0");
                    if (i4 == 66) {
                        this$0.currentOrderIndex = 0;
                        this$0.submitSearch();
                    }
                    return false;
                }
            });
        }
        com.xx.blbl.ui.adapter.search.SearchKeywordAdapter aVar2 = this.hotSearchAdapter;
        if (aVar2 != null) {
            aVar2.itemClickListener = new LegacyHotWordCallback(this);
        }
        com.xx.blbl.ui.adapter.search.SearchKeywordAdapter aVar3 = this.suggestAdapter;
        if (aVar3 != null) {
            aVar3.itemClickListener = new LegacySearchCallback(this, 2);
        }
        this.networkManager.getValue().getSearchHotWord(new LegacySearchCallback(this, 0));
        RecentSearches.restoreRecentSearches(this);
        Activity activity = requireActivity();
        // The original keyboard observer had no consumer; only this resize requirement affected search.
        if ((activity.getWindow().getAttributes().softInputMode & WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST)
                == WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING) {
            throw new IllegalArgumentException("Parameter:activity window SoftInputMethod is SOFT_INPUT_ADJUST_NOTHING. In this case window will not be resized");
        }
        SearchResultsPager results = new SearchResultsPager();
        this.resultsPager = results;
        if (resultViewPager != null) {
            resultViewPager.setAdapter(results);
            if (resultTabLayout != null) {
                tabs = new TabLayoutMediator(resultTabLayout, resultViewPager, (tab, index) -> tab.setText(results.titleAt(index)));
                tabs.attach();
            }
            resultViewPager.registerOnPageChangeCallback(showSortOnFirstPage);
            resultViewPager.post(openInitialKeyword);
        }
    }

    private final Runnable openInitialKeyword = () -> {
        String keyword = getArguments() == null ? null : getArguments().getString("keyword");
        if (TextUtils.isEmpty(keyword)) return;
        currentOrderIndex = 0;
        currentKeyword = keyword;
        if (searchEditText != null) searchEditText.setText(keyword);
        submitSearch();
    };

    /* JADX WARN: Type inference failed for: r0v5, types: [O5.c, java.lang.Object] */
    public final void submitSearch() {
        AppCompatEditText appCompatEditText = this.searchEditText;
        String strValueOf = String.valueOf(appCompatEditText != null ? appCompatEditText.getText() : null);
        if (!TextUtils.isEmpty(strValueOf)) {
            this.currentKeyword = strValueOf;
            this.searchAllGen++;
            this.networkManager.getValue().searchAll(this.currentKeyword, new LegacySearchCallback(this, 1));
        } else {
            Activity mainActivityH = getActivity();
            if (mainActivityH != null) {
                com.xx.blbl.ui.view.InAppToast.show(mainActivityH, getString(com.xx.blbl.R.string.empty_keyword), 0);
            }
        }
    }

    /* JADX WARN: Type inference failed for: r0v11, types: [java.io.Serializable, java.lang.String[]] */
    @Override // android.view.View.OnClickListener
    public final void onClick(View view) {
        Context contextJ;
        Editable text;
        if (Intrinsics.areEqual(view, this.backButton)) {
            MainActivity mainActivity = this.hostActivity;
            if (mainActivity != null) {
                mainActivity.onBackPressed();
                return;
            }
            return;
        }
        if (Intrinsics.areEqual(view, this.clearButton)) {
            AppCompatEditText appCompatEditText = this.searchEditText;
            if (appCompatEditText == null || (text = appCompatEditText.getText()) == null) {
                return;
            }
            text.clear();
            return;
        }
        contextJ = getContext();
        if (contextJ == null) {
            return;
        }
        if (Intrinsics.areEqual(view, this.orderButton)) {
            SearchSortDialog.show(contextJ, orderTextView, order -> { if (resultsPager != null) resultsPager.setVideoOrder(order); });
        } else if (Intrinsics.areEqual(view, this.filterButton)) {
            com.xx.blbl.model.search.SearchVideoFilter cur = resultsPager != null
                    ? resultsPager.getVideoFilter() : com.xx.blbl.model.search.SearchVideoFilter.DEFAULT;
            SearchFilterDialog.show(contextJ, cur, next -> {
                if (filterTextView != null) filterTextView.setText(next.summaryLabel());
                if (resultsPager != null) resultsPager.setVideoFilter(next);
            });
        }
    }

    @Override // com.xx.blbl.ui.j, androidx.fragment.app.Fragment
    public final void onDestroyView() {
        // Invalidate any in-flight search-all response before its views go away.
        this.searchAllGen++;
        if (resultViewPager != null) {
            resultViewPager.removeCallbacks(openInitialKeyword);
            resultViewPager.unregisterOnPageChangeCallback(showSortOnFirstPage);
        }
        if (tabs != null) { tabs.detach(); tabs = null; }
        this.filterButton = null;
        this.filterTextView = null;
        super.onDestroyView();
    }
}
