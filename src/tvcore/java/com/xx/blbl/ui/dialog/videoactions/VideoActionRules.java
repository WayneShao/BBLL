package com.xx.blbl.ui.dialog.videoactions;

import com.xx.blbl.model.common.CheckFavoriteModel;
import com.xx.blbl.model.common.CheckGiveCoinModel;
import com.xx.blbl.model.favorite.FavoriteFolderModel;
import com.xx.blbl.network.response.BaseResponse;
import java.util.List;

/**
 * The decisions behind {@link VideoActionsDialog}, separated from the window.
 *
 * <p>Everything here is a direct transcription of the shipped
 * {@code m5.d}/{@code m5.e}/{@code B5.d}/{@code B5.h} branches, with no
 * Android types, so the response handling can be exercised with synthetic
 * {@link BaseResponse} objects on a plain JVM. The dialog itself only applies
 * the returned values to its views.</p>
 */
final class VideoActionRules {

    private VideoActionRules() {
    }

    /** {@code BaseResponse.code == 0} means the server accepted the call. */
    static boolean succeeded(BaseResponse<?> response) {
        return response != null && response.getCode() == 0;
    }

    /** Read state of the like button: only {@code data == 1} means liked. */
    static boolean readLiked(BaseResponse<Integer> response) {
        Integer data = response == null ? null : response.getData();
        return data != null && data.intValue() == 1;
    }

    /** Read state of the collection button: {@code favoured} means collected. */
    static boolean readCollected(BaseResponse<CheckFavoriteModel> response) {
        CheckFavoriteModel data = response == null ? null : response.getData();
        return data != null && data.getFavoured();
    }

    /**
     * Read state of the coin button: a multiply of 1 or 2 means already coined.
     * Any other value (including a missing body) leaves it un-coined.
     */
    static boolean readCoined(BaseResponse<CheckGiveCoinModel> response) {
        CheckGiveCoinModel data = response == null ? null : response.getData();
        if (data == null) {
            return false;
        }
        int multiply = data.getMultiply();
        return multiply == 1 || multiply == 2;
    }

    /** {@code R.array.give_coin_number}: index 0 is one coin, the rest two. */
    static int coinCountFor(int which) {
        return which == 0 ? 1 : 2;
    }

    /**
     * Joins the selected folder positions into the comma separated id list the
     * collection endpoint expects, skipping positions outside {@code folders}.
     */
    static String joinFolderIds(List<FavoriteFolderModel> folders, List<Integer> selected) {
        StringBuilder ids = new StringBuilder();
        for (int position = 0; position < selected.size(); position++) {
            int index = selected.get(position).intValue();
            if (index >= 0 && index < folders.size()) {
                ids.append(folders.get(index).getId());
                if (position != selected.size() - 1) {
                    ids.append(',');
                }
            }
        }
        return ids.toString();
    }
}
