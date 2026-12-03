package com.xx.blbl.ui.adapter.video;

import android.content.Context;
import android.os.Bundle;
import com.xx.blbl.ui.MainActivity;
import com.xx.blbl.ui.fragment.detail.SeriesDetailFragment;
import com.xx.blbl.ui.fragment.detail.UserSpaceFragment;

/**
 * Series and user-space targets of the card grids.
 *
 * <p>Direct port of the shipped {@code C5.g.f} and {@code C5.g.g}. The two
 * helpers live in their own class because the video navigator only carries the
 * video/detail routes; bundle keys, fragment tags and the
 * {@link MainActivity} guard are unchanged.</p>
 */
public final class CardNavigator {

    private static final String TAG_SERIES = "seriesDetail";
    private static final String TAG_USER_SPACE = "userSpace";

    private CardNavigator() {
    }

    /** Shipped {@code C5.g.f(Context, Long, Long, String)}. */
    public static void openSeries(Context context, long seasonId, Long episodeId, String title) {
        if (!(context instanceof MainActivity)) {
            return;
        }
        MainActivity activity = (MainActivity) context;
        SeriesDetailFragment fragment = new SeriesDetailFragment();
        Bundle bundle = new Bundle();
        bundle.putLong("seasonId", seasonId);
        if (episodeId != null) {
            bundle.putLong("episodeId", episodeId.longValue());
        }
        bundle.putSerializable("title", title);
        fragment.setArguments(bundle);
        activity.pushFragment(fragment, TAG_SERIES);
    }

    /** Shipped {@code C5.g.g(Context, String, String, String)}. */
    public static void openUserSpace(Context context, String mid, String name, String avatar) {
        if (!(context instanceof MainActivity)) {
            return;
        }
        MainActivity activity = (MainActivity) context;
        UserSpaceFragment fragment = new UserSpaceFragment();
        Bundle bundle = new Bundle();
        bundle.putString("mid", mid);
        bundle.putString("name", name);
        bundle.putString("avatar", avatar);
        fragment.setArguments(bundle);
        activity.pushFragment(fragment, TAG_USER_SPACE);
    }
}
