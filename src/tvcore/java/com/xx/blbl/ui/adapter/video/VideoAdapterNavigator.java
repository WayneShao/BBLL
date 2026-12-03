package com.xx.blbl.ui.adapter.video;

import android.content.Context;
import android.os.Bundle;
import android.text.TextUtils;
import com.xx.blbl.model.video.HistoryVideoModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.ui.MainActivity;
import com.xx.blbl.ui.fragment.detail.SeriesDetailFragment;
import com.xx.blbl.ui.fragment.detail.VideoDetailFragment;
import com.xx.blbl.ui.fragment.VideoPlayerFragment;
import java.io.Serializable;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * Click targets of the video cards.
 *
 * <p>Direct port of the shipped {@code C5.g.a/b/d/e}. The shipped class resolved
 * the detail-panel flag through Koin; the canonical {@link MainActivity} exposes
 * the same session object through {@link MainActivity#l()}, which is the only
 * context these cards are created in. Bundle keys, fragment tags and the
 * {@code ss}/{@code live} URI routing are unchanged.</p>
 */
public final class VideoAdapterNavigator {

    private static final String TAG_DETAIL = "videoDetail";
    private static final String TAG_PLAYER = "videoPlayer";
    private static final String TAG_SERIES = "seriesDetail";

    private VideoAdapterNavigator() {
    }

    /** Shipped {@code C5.g.a(Context, VideoModel, List, boolean)}. */
    public static void openVideoDetailOrPlayer(Context context, VideoModel model, List<VideoModel> list,
            boolean detailAllowed) {
        if (!(context instanceof MainActivity)) {
            return;
        }
        MainActivity activity = (MainActivity) context;
        if (activity.getSession().showVideoDetail && detailAllowed) {
            VideoDetailFragment fragment = new VideoDetailFragment();
            Bundle bundle = new Bundle();
            bundle.putSerializable("model", model);
            bundle.putSerializable("list", (Serializable) list);
            fragment.setArguments(bundle);
            activity.pushFragment(fragment, TAG_DETAIL);
            return;
        }
        VideoPlayerFragment fragment2 = new VideoPlayerFragment();
        Bundle bundle2 = new Bundle();
        bundle2.putSerializable("model", model);
        bundle2.putSerializable("list", (Serializable) list);
        fragment2.setArguments(bundle2);
        activity.pushFragment(fragment2, TAG_PLAYER);
    }

    /** Shipped {@code C5.g.b(Context, VideoModel, boolean)}. */
    public static void openVideoDetailOrPlayer(Context context, VideoModel model, boolean detailAllowed) {
        if (!(context instanceof MainActivity)) {
            return;
        }
        MainActivity activity = (MainActivity) context;
        if (activity.getSession().showVideoDetail && detailAllowed) {
            VideoDetailFragment fragment = new VideoDetailFragment();
            Bundle bundle = new Bundle();
            bundle.putSerializable("model", model);
            fragment.setArguments(bundle);
            activity.pushFragment(fragment, TAG_DETAIL);
            return;
        }
        VideoPlayerFragment fragment2 = new VideoPlayerFragment();
        Bundle bundle2 = new Bundle();
        bundle2.putSerializable("model", model);
        fragment2.setArguments(bundle2);
        activity.pushFragment(fragment2, TAG_PLAYER);
    }

    /** Shipped {@code C5.g.d(Context, HistoryVideoModel)}. */
    public static void openHistoryDetailOrPlayer(Context context, HistoryVideoModel historyVideoModel) {
        if (!(context instanceof MainActivity)) {
            return;
        }
        MainActivity activity = (MainActivity) context;
        if (openSeriesIfSeason(activity, historyVideoModel)) {
            return;
        }
        boolean live = isLive(historyVideoModel);
        if (activity.getSession().showVideoDetail && !live) {
            VideoDetailFragment fragment = new VideoDetailFragment();
            Bundle bundle = new Bundle();
            bundle.putSerializable("model", VideoModels.fromHistory(historyVideoModel));
            fragment.setArguments(bundle);
            activity.pushFragment(fragment, TAG_DETAIL);
            return;
        }
        VideoPlayerFragment fragment2 = new VideoPlayerFragment();
        Bundle bundle2 = new Bundle();
        bundle2.putSerializable("model", VideoModels.fromHistory(historyVideoModel));
        bundle2.putLong("progress", historyVideoModel.getProgress() * ((long) 1000));
        fragment2.setArguments(bundle2);
        activity.pushFragment(fragment2, TAG_PLAYER);
    }

    /** Shipped {@code C5.g.e(Context, HistoryVideoModel, ArrayList)}. */
    public static void openHistoryWithList(Context context, HistoryVideoModel historyVideoModel,
            ArrayList<HistoryVideoModel> list) {
        if (!(context instanceof MainActivity)) {
            return;
        }
        MainActivity activity = (MainActivity) context;
        if (openSeriesIfSeason(activity, historyVideoModel)) {
            return;
        }
        boolean live = isLive(historyVideoModel);
        if (!activity.getSession().showVideoDetail || live) {
            VideoPlayerFragment fragment = new VideoPlayerFragment();
            Bundle bundle = new Bundle();
            bundle.putSerializable("model", VideoModels.fromHistory(historyVideoModel));
            bundle.putSerializable("list", (Serializable) VideoModels.fromHistoryList(list));
            fragment.setArguments(bundle);
            activity.pushFragment(fragment, TAG_PLAYER);
            return;
        }
        VideoDetailFragment fragment2 = new VideoDetailFragment();
        Bundle bundle2 = new Bundle();
        bundle2.putSerializable("model", VideoModels.fromHistory(historyVideoModel));
        bundle2.putSerializable("list", (Serializable) VideoModels.fromHistoryList(list));
        fragment2.setArguments(bundle2);
        activity.pushFragment(fragment2, TAG_DETAIL);
    }

    /**
     * Shipped season branch of {@code C5.g.d}/{@code C5.g.e}: a {@code .../ss<id>}
     * path opens the series page instead of the video page.
     */
    private static boolean openSeriesIfSeason(MainActivity activity, HistoryVideoModel historyVideoModel) {
        String uri = historyVideoModel.getUri();
        if (TextUtils.isEmpty(uri)) {
            return false;
        }
        try {
            URL url = new URL(uri);
            String path = url.getPath();
            String last = lastSegment(path);
            if (isSeason(last)) {
                long seasonId = Long.parseLong(last.replace("ss", ""));
                String title = historyVideoModel.getTitle();
                SeriesDetailFragment fragment = new SeriesDetailFragment();
                Bundle bundle = new Bundle();
                bundle.putLong("seasonId", seasonId);
                bundle.putSerializable("title", title);
                fragment.setArguments(bundle);
                activity.pushFragment(fragment, TAG_SERIES);
                return true;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return false;
    }

    /** Shipped {@code live} host check from {@code C5.g.d}/{@code C5.g.e}. */
    private static boolean isLive(HistoryVideoModel historyVideoModel) {
        String uri = historyVideoModel.getUri();
        if (TextUtils.isEmpty(uri)) {
            return false;
        }
        try {
            URL url = new URL(uri);
            return url.getHost().startsWith("live");
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    /**
     * Shipped {@code kotlin.text.x.u(last, "ss", false)}: the last path segment
     * must <em>start</em> with {@code ss}, and the match is case-sensitive.
     */
    private static boolean isSeason(String last) {
        return last.startsWith("ss");
    }

    /** Shipped {@code last(split(path, "/"))}; Kotlin keeps the trailing empty part. */
    private static String lastSegment(String path) {
        String[] parts = path.split("/", -1);
        return parts.length == 0 ? "" : parts[parts.length - 1];
    }
}
