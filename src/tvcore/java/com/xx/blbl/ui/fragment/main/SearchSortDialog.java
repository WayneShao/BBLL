package com.xx.blbl.ui.fragment.main;

import android.content.Context;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import com.xx.blbl.R;
import com.xx.blbl.model.search.SearchVideoOrder;
import com.xx.blbl.platform.Presentation;

/** The regular and T9 search screens offer the same video ordering. */
final class SearchSortDialog {
    interface OnSelect { void select(SearchVideoOrder order); }

    private SearchSortDialog() { }

    static void show(Context context, TextView currentOrderLabel, OnSelect onSelect) {
        SearchVideoOrder[] orders = SearchVideoOrder.values();
        String[] labels = new String[orders.length];
        for (int i = 0; i < orders.length; i++) labels[i] = orders[i].getShowName();
        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(R.string.video_order)
                .setItems(labels, (window, index) -> {
                    onSelect.select(orders[index]);
                    if (currentOrderLabel != null) currentOrderLabel.setText(labels[index]);
                    window.dismiss();
                }).create();
        Presentation.show(dialog);
    }
}
