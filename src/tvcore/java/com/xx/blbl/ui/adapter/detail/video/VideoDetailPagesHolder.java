package com.xx.blbl.ui.adapter.detail.video;

import android.view.View;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.model.video.VideoPvModel;
import java.util.List;

/**
 * Multipart (pages) row of the video detail page.
 *
 * <p>Direct port of the shipped {@code B5.k}: a {@code cell_series_lane} whose
 * title reads {@code video_page} and whose horizontal list is the page rail.</p>
 */
final class VideoDetailPagesHolder extends RecyclerView.ViewHolder {

    private final VideoPageRailAdapter adapter;

    VideoDetailPagesHolder(View view) {
        super(view);
        AppCompatTextView title = view.findViewById(R.id.top_title);
        RecyclerView list = view.findViewById(R.id.recyclerView);
        this.adapter = new VideoPageRailAdapter();
        list.setLayoutManager(
                new LinearLayoutManager(view.getContext(), RecyclerView.HORIZONTAL, false));
        list.setAdapter(this.adapter);
        title.setText(title.getContext().getString(R.string.video_page));
    }

    void bind(VideoModel video, List<VideoModel> playlist, List<VideoPvModel> pages) {
        this.adapter.submit(video, playlist, pages);
    }
}
