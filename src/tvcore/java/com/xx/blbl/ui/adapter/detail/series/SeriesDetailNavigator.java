package com.xx.blbl.ui.adapter.detail.series;

import android.content.Context;
import android.os.Bundle;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.ui.MainActivity;
import com.xx.blbl.ui.adapter.video.CardNavigator;
import com.xx.blbl.ui.adapter.video.VideoAdapterNavigator;
import com.xx.blbl.ui.fragment.VideoPlayerFragment;

/**
 * Navigation targets of the series detail rows.
 *
 * <p>The continue button of the shipped header opens the player directly with
 * the saved progress ({@code C5.g} player route, tag {@code videoPlayer}); it
 * never opens the detail panel. Episode and section cards use the shared video
 * route, and season cards use the series route with a {@code null} episode id.
 * All three keep the shipped {@link MainActivity} guard.</p>
 */
final class SeriesDetailNavigator {

    private static final String TAG_PLAYER = "videoPlayer";

    private SeriesDetailNavigator() {
    }

    /** Shipped header continue button: player with {@code progress} in milliseconds. */
    static void openContinue(Context context, VideoModel model, long progressMillis) {
        if (!(context instanceof MainActivity)) {
            return;
        }
        MainActivity activity = (MainActivity) context;
        VideoPlayerFragment fragment = new VideoPlayerFragment();
        Bundle bundle = new Bundle();
        bundle.putSerializable("model", model);
        bundle.putLong("progress", progressMillis);
        fragment.setArguments(bundle);
        activity.pushFragment(fragment, TAG_PLAYER);
    }

    /** Shipped episode/section card click ({@code C5.g.b}, detail flag false). */
    static void openVideo(Context context, VideoModel model) {
        VideoAdapterNavigator.openVideoDetailOrPlayer(context, model, false);
    }

    /** Shipped season card click ({@code C5.g.f}, no episode id). */
    static void openSeason(Context context, long seasonId, String title) {
        CardNavigator.openSeries(context, seasonId, null, title);
    }
}
