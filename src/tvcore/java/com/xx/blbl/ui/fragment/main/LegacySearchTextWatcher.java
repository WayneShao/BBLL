package com.xx.blbl.ui.fragment.main;

import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import androidx.appcompat.widget.AppCompatEditText;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.LinearLayoutCompat;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.network.NetworkManager;

/* JADX INFO: loaded from: classes.dex */
public final class LegacySearchTextWatcher implements TextWatcher {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ LegacySearchFragment fragment;

    public LegacySearchTextWatcher(LegacySearchFragment b5) {
        this.fragment = b5;
    }

    /* JADX WARN: Type inference failed for: r1v4, types: [O5.c, java.lang.Object] */
    @Override // android.text.TextWatcher
    public final void afterTextChanged(Editable editable) {
        int i4;
        LegacySearchFragment b5 = this.fragment;
        AppCompatEditText appCompatEditText = b5.searchEditText;
        String strValueOf = String.valueOf(appCompatEditText != null ? appCompatEditText.getText() : null);
        if (!TextUtils.isEmpty(strValueOf)) {
            AppCompatImageView appCompatImageView = b5.clearButton;
            if (appCompatImageView != null) {
                appCompatImageView.setVisibility(0);
            }
            if (strValueOf.length() <= 1 || (i4 = b5.currentOrderIndex) == 1 || i4 == 2) {
                return;
            }
            ((NetworkManager) b5.networkManager.getValue()).getSearchSuggest(strValueOf, new LegacyHotWordCallback(b5));
            return;
        }
        AppCompatImageView appCompatImageView2 = b5.clearButton;
        if (appCompatImageView2 != null) {
            appCompatImageView2.setVisibility(8);
        }
        LinearLayoutCompat linearLayoutCompat = b5.hotSearchPanel;
        if (linearLayoutCompat != null) {
            linearLayoutCompat.setVisibility(0);
        }
        ConstraintLayout constraintLayout = b5.resultContainer;
        if (constraintLayout != null) {
            constraintLayout.setVisibility(8);
        }
        RecyclerView recyclerView = b5.suggestRecyclerView;
        if (recyclerView == null) {
            return;
        }
        recyclerView.setVisibility(8);
    }

    @Override // android.text.TextWatcher
    public final void beforeTextChanged(CharSequence charSequence, int i4, int i7, int i8) {
    }

    @Override // android.text.TextWatcher
    public final void onTextChanged(CharSequence charSequence, int i4, int i7, int i8) {
    }
}
