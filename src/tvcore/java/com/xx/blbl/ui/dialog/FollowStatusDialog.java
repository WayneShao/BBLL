package com.xx.blbl.ui.dialog;

import android.content.Context;
import androidx.appcompat.app.AlertDialog;
import com.xx.blbl.R;
import com.xx.blbl.model.series.FollowStatusFilter;
import com.xx.blbl.platform.Presentation;

/** Single-choice follow-state picker rendered through {@link Presentation#show}. */
public final class FollowStatusDialog {

    public interface Listener {
        void onStatusSelected(FollowStatusFilter status);
    }

    private static final FollowStatusFilter[] STATUSES = FollowStatusFilter.values();

    private FollowStatusDialog() {
    }

    public static void show(Context context, FollowStatusFilter current, final Listener listener) {
        if (context == null) {
            return;
        }
        String[] labels = new String[STATUSES.length];
        int checked = 0;
        for (int i = 0; i < STATUSES.length; i++) {
            labels[i] = label(context, STATUSES[i]);
            if (current != null && STATUSES[i] == current) {
                checked = i;
            }
        }
        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(R.string.follow_status_title)
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    if (listener != null && which >= 0 && which < STATUSES.length) {
                        listener.onStatusSelected(STATUSES[which]);
                    }
                    d.dismiss();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        Presentation.show(dialog);
    }

    public static String label(Context context, FollowStatusFilter status) {
        if (context == null) {
            return "";
        }
        FollowStatusFilter value = status != null ? status : FollowStatusFilter.ALL;
        switch (value) {
            case WANT:
                return context.getString(R.string.follow_status_want);
            case WATCHING:
                return context.getString(R.string.follow_status_watching);
            case WATCHED:
                return context.getString(R.string.follow_status_watched);
            case ALL:
            default:
                return context.getString(R.string.follow_status_all);
        }
    }
}
