package com.xx.blbl.ui.dialog;

import android.content.Context;
import androidx.appcompat.app.AlertDialog;
import com.xx.blbl.R;
import com.xx.blbl.model.dynamic.DynamicTypeFilter;
import com.xx.blbl.platform.Presentation;

/** Single-choice dynamic type picker rendered through {@link Presentation#show}. */
public final class DynamicTypeDialog {

    public interface Listener {
        void onTypeSelected(DynamicTypeFilter type);
    }

    private static final DynamicTypeFilter[] TYPES = DynamicTypeFilter.values();

    private DynamicTypeDialog() {
    }

    public static void show(Context context, DynamicTypeFilter current, final Listener listener) {
        if (context == null) {
            return;
        }
        String[] labels = new String[TYPES.length];
        int checked = 0;
        for (int i = 0; i < TYPES.length; i++) {
            labels[i] = TYPES[i].getLabel();
            if (current != null && TYPES[i] == current) {
                checked = i;
            }
        }
        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(R.string.dynamic_type_title)
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    if (listener != null && which >= 0 && which < TYPES.length) {
                        listener.onTypeSelected(TYPES[which]);
                    }
                    d.dismiss();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        Presentation.show(dialog);
    }
}
