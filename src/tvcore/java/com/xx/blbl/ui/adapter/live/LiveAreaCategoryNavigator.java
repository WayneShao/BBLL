package com.xx.blbl.ui.adapter.live;

import android.content.Context;
import android.os.Bundle;
import android.text.TextUtils;
import com.xx.blbl.model.live.LiveAreaCategory;
import com.xx.blbl.ui.MainActivity;

/**
 * Click target of a live sub-category tile.
 *
 * <p>Direct port of the shipped {@code p031e5.i} case {@code 6}. The newer
 * {@code area_v2_*} identifiers win over the legacy {@code id}/{@code parent_id}
 * pair when they are present, and the display name wins over the title when it
 * is not empty. The destination is the shipped {@code p084n5.b} fragment,
 * opened on the canonical {@link MainActivity} with the original
 * {@code liveCategoryDetail} tag and bundle keys.</p>
 */
public final class LiveAreaCategoryNavigator {

    private LiveAreaCategoryNavigator() {
    }

    /** Opens the live category detail list for {@code category}. */
    public static void open(Context context, LiveAreaCategory category) {
        if (category == null || !(context instanceof MainActivity)) {
            return;
        }
        com.xx.blbl.ui.fragment.live.LiveCategoryDetailFragment fragment = new com.xx.blbl.ui.fragment.live.LiveCategoryDetailFragment();
        fragment.setArguments(arguments(category));
        ((MainActivity) context).pushFragment(fragment, "liveCategoryDetail");
    }

    /** Shipped identifier/title selection of {@code p031e5.i} case {@code 6}. */
    private static Bundle arguments(LiveAreaCategory category) {
        long areaId = category.getId();
        if (category.getArea_v2_id() != 0) {
            areaId = category.getArea_v2_id();
        }
        long areaParentId = category.getParent_id();
        if (category.getArea_v2_parent_id() != 0) {
            areaParentId = category.getArea_v2_parent_id();
        }
        String title = category.getTitle();
        if (!TextUtils.isEmpty(category.getName())) {
            title = category.getName();
        }
        Bundle bundle = new Bundle();
        bundle.putLong("areaId", areaId);
        bundle.putLong("areaParentId", areaParentId);
        bundle.putString("title", title);
        return bundle;
    }
}
