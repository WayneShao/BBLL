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
public final class B extends com.xx.blbl.ui.BaseFragment implements View.OnClickListener {

    /* JADX INFO: renamed from: G0, reason: collision with root package name */
    public RecyclerView G0;

    /* JADX INFO: renamed from: H0, reason: collision with root package name */
    public RecyclerView H0;

    /* JADX INFO: renamed from: I0, reason: collision with root package name */
    public AppCompatImageView I0;
    public AppCompatEditText J0;

    /* JADX INFO: renamed from: K0, reason: collision with root package name */
    public AppCompatImageView K0;

    /* JADX INFO: renamed from: L0, reason: collision with root package name */
    public LinearLayoutCompat L0;
    public AppCompatTextView M0;

    /* JADX INFO: renamed from: N0, reason: collision with root package name */
    public FlexboxLayout N0;
    public ConstraintLayout O0;

    /* JADX INFO: renamed from: P0, reason: collision with root package name */
    public TabLayout P0;

    /* JADX INFO: renamed from: Q0, reason: collision with root package name */
    public ViewPager2 Q0;

    /* JADX INFO: renamed from: R0, reason: collision with root package name */
    public LinearLayoutCompat R0;

    /* JADX INFO: renamed from: S0, reason: collision with root package name */
    public AppCompatTextView S0;
    public com.xx.blbl.ui.adapter.search.SearchKeywordAdapter T0;

    /* JADX INFO: renamed from: U0, reason: collision with root package name */
    public com.xx.blbl.ui.adapter.search.SearchKeywordAdapter U0;

    /* JADX INFO: renamed from: V0, reason: collision with root package name */
    public SearchResultsPager V0;

    /* JADX INFO: renamed from: W0, reason: collision with root package name */
    public final Lazy<NetworkManager> W0;

    /* JADX INFO: renamed from: X0, reason: collision with root package name */
    public final Lazy<com.xx.blbl.session.SessionState> X0;

    private TabLayoutMediator tabs;
    private final ViewPager2.OnPageChangeCallback showSortOnFirstPage = new ViewPager2.OnPageChangeCallback() {
        @Override public void onPageSelected(int position) {
            if (R0 != null) R0.setVisibility(position == 0 ? View.VISIBLE : View.GONE);
        }
    };

    /* JADX INFO: renamed from: Z0, reason: collision with root package name */
    public String Z0;

    /* JADX INFO: renamed from: a1, reason: collision with root package name */
    public final ArrayList<String> a1;

    /* JADX INFO: renamed from: b1, reason: collision with root package name */
    public int b1;

    public B() {
        this.W0 = KoinJavaComponent.inject(NetworkManager.class, null, null);
        this.X0 = KoinJavaComponent.inject(com.xx.blbl.session.SessionState.class, null, null);
        this.Z0 = "";
        this.a1 = new ArrayList<>();
    }

    @Override // com.xx.blbl.ui.j
    public final int contentLayoutRes() {
        return com.xx.blbl.R.layout.fragment_search;
    }

    /* JADX WARN: Type inference failed for: r6v10, types: [O5.c, java.lang.Object] */
    @Override // com.xx.blbl.ui.j
    public final void bindContentView(View view) {
        this.G0 = (RecyclerView) view.findViewById(com.xx.blbl.R.id.recyclerViewHotSearch);
        this.H0 = (RecyclerView) view.findViewById(com.xx.blbl.R.id.recyclerViewSuggest);
        this.L0 = (LinearLayoutCompat) view.findViewById(com.xx.blbl.R.id.view_hot_search);
        this.O0 = (ConstraintLayout) view.findViewById(com.xx.blbl.R.id.view_search_result);
        this.P0 = (TabLayout) view.findViewById(com.xx.blbl.R.id.tab_search_result);
        this.Q0 = (ViewPager2) view.findViewById(com.xx.blbl.R.id.view_pager_result);
        this.R0 = (LinearLayoutCompat) view.findViewById(com.xx.blbl.R.id.button_order);
        this.S0 = (AppCompatTextView) view.findViewById(com.xx.blbl.R.id.text_order);
        this.M0 = (AppCompatTextView) view.findViewById(com.xx.blbl.R.id.title_recent);
        this.N0 = (FlexboxLayout) view.findViewById(com.xx.blbl.R.id.view_flex_layout);
        this.T0 = new com.xx.blbl.ui.adapter.search.SearchKeywordAdapter(0);
        com.xx.blbl.ui.adapter.search.SearchKeywordAdapter aVar = new com.xx.blbl.ui.adapter.search.SearchKeywordAdapter(2);
        this.U0 = aVar;
        RecyclerView recyclerView = this.H0;
        if (recyclerView != null) {
            recyclerView.setAdapter(aVar);
        }
        RecyclerView recyclerView2 = this.G0;
        if (recyclerView2 != null) {
            recyclerView2.setAdapter(this.T0);
        }
        RecyclerView recyclerView3 = this.G0;
        if (recyclerView3 != null) {
            recyclerView3.setLayoutManager(new GridLayoutManager(view.getContext(), 2));
        }
        RecyclerView recyclerView4 = this.H0;
        if (recyclerView4 != null) {
            recyclerView4.setLayoutManager(new LinearLayoutManager(view.getContext()));
        }
        AppCompatImageView appCompatImageView = (AppCompatImageView) view.findViewById(com.xx.blbl.R.id.button_back_1);
        this.I0 = appCompatImageView;
        if (appCompatImageView != null) {
            appCompatImageView.setOnClickListener(this);
        }
        AppCompatImageView appCompatImageView2 = (AppCompatImageView) view.findViewById(com.xx.blbl.R.id.button_clear);
        this.K0 = appCompatImageView2;
        if (appCompatImageView2 != null) {
            appCompatImageView2.setOnClickListener(this);
        }
        LinearLayoutCompat linearLayoutCompat = (LinearLayoutCompat) view.findViewById(com.xx.blbl.R.id.button_order);
        this.R0 = linearLayoutCompat;
        if (linearLayoutCompat != null) {
            linearLayoutCompat.setOnClickListener(this);
        }
        this.S0 = (AppCompatTextView) view.findViewById(com.xx.blbl.R.id.text_order);
        this.J0 = (AppCompatEditText) view.findViewById(com.xx.blbl.R.id.edit_search);
        AppCompatEditText appCompatEditText = this.J0;
        if (appCompatEditText != null) {
            appCompatEditText.addTextChangedListener(new y(this));
        }
        AppCompatEditText appCompatEditText2 = this.J0;
        if (appCompatEditText2 != null) {
            appCompatEditText2.setOnFocusChangeListener(new r());
        }
        AppCompatEditText appCompatEditText3 = this.J0;
        if (appCompatEditText3 != null) {
            appCompatEditText3.setOnEditorActionListener((input, actionId, event) -> {
                j0();
                return false;
            });
        }
        AppCompatEditText appCompatEditText4 = this.J0;
        if (appCompatEditText4 != null) {
            appCompatEditText4.setOnKeyListener(new View.OnKeyListener() { // from class: com.xx.blbl.ui.fragment.main.t
                /* synthetic outer reference (DEX field a) */
                final B a = B.this;

                @Override // android.view.View.OnKeyListener
                public final boolean onKey(View view2, int i4, KeyEvent keyEvent) {
                    B this$0 = this.a;
                    Intrinsics.checkNotNullParameter(this$0, "this$0");
                    if (i4 == 66) {
                        this$0.b1 = 0;
                        this$0.j0();
                    }
                    return false;
                }
            });
        }
        com.xx.blbl.ui.adapter.search.SearchKeywordAdapter aVar2 = this.T0;
        if (aVar2 != null) {
            aVar2.itemClickListener = new x(this);
        }
        com.xx.blbl.ui.adapter.search.SearchKeywordAdapter aVar3 = this.U0;
        if (aVar3 != null) {
            aVar3.itemClickListener = new v(this, 2);
        }
        this.W0.getValue().getSearchHotWord(new v(this, 0));
        RecentSearches.restoreRecentSearches(this);
        Activity activity = requireActivity();
        // The original keyboard observer had no consumer; only this resize requirement affected search.
        if ((activity.getWindow().getAttributes().softInputMode & WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST)
                == WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING) {
            throw new IllegalArgumentException("Parameter:activity window SoftInputMethod is SOFT_INPUT_ADJUST_NOTHING. In this case window will not be resized");
        }
        SearchResultsPager results = new SearchResultsPager();
        this.V0 = results;
        if (Q0 != null) {
            Q0.setAdapter(results);
            if (P0 != null) {
                tabs = new TabLayoutMediator(P0, Q0, (tab, index) -> tab.setText(results.titleAt(index)));
                tabs.attach();
            }
            Q0.registerOnPageChangeCallback(showSortOnFirstPage);
            Q0.post(openInitialKeyword);
        }
    }

    private final Runnable openInitialKeyword = () -> {
        String keyword = getArguments() == null ? null : getArguments().getString("keyword");
        if (TextUtils.isEmpty(keyword)) return;
        b1 = 0;
        Z0 = keyword;
        if (J0 != null) J0.setText(keyword);
        j0();
    };

    /* JADX WARN: Type inference failed for: r0v5, types: [O5.c, java.lang.Object] */
    public final void j0() {
        AppCompatEditText appCompatEditText = this.J0;
        String strValueOf = String.valueOf(appCompatEditText != null ? appCompatEditText.getText() : null);
        if (!TextUtils.isEmpty(strValueOf)) {
            this.Z0 = strValueOf;
            this.W0.getValue().searchAll(this.Z0, new v(this, 1));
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
        if (Intrinsics.areEqual(view, this.I0)) {
            MainActivity mainActivity = this.hostActivity;
            if (mainActivity != null) {
                mainActivity.onBackPressed();
                return;
            }
            return;
        }
        if (Intrinsics.areEqual(view, this.K0)) {
            AppCompatEditText appCompatEditText = this.J0;
            if (appCompatEditText == null || (text = appCompatEditText.getText()) == null) {
                return;
            }
            text.clear();
            return;
        }
        if (!Intrinsics.areEqual(view, this.R0) || (contextJ = getContext()) == null) {
            return;
        }
        SearchSortDialog.show(contextJ, S0, order -> { if (V0 != null) V0.setVideoOrder(order); });
    }

    @Override // com.xx.blbl.ui.j, androidx.fragment.app.Fragment
    public final void onDestroyView() {
        if (Q0 != null) {
            Q0.removeCallbacks(openInitialKeyword);
            Q0.unregisterOnPageChangeCallback(showSortOnFirstPage);
        }
        if (tabs != null) { tabs.detach(); tabs = null; }
        super.onDestroyView();
    }
}
