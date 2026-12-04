package com.xx.blbl.playback;

import com.xx.blbl.model.video.HistoryModel;
import com.xx.blbl.model.video.HistoryVideoModel;

/**
 * Formats the exact {@code kid} parameter required by Bilibili's
 * {@code POST /x/v2/history/delete}: {@code <history.business>_<row.kid>}.
 *
 * <p>Uses the top-level {@code kid} verbatim rather than deriving from aid/oid/epid.</p>
 */
public final class HistoryDeleteKey {

    private HistoryDeleteKey() {
    }

    public static String format(HistoryVideoModel item) {
        if (item == null) {
            return null;
        }
        HistoryModel history = item.getHistory();
        if (history == null) {
            return null;
        }
        return format(history.getBusiness(), item.getKid());
    }

    public static String format(String business, long kid) {
        if (business == null || business.trim().isEmpty() || kid <= 0L) {
            return null;
        }
        return business.trim() + "_" + kid;
    }
}
