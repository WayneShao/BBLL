package com.xx.blbl.ui.adapter.detail.video;

import android.view.View;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.series.UgcEpisodeModel;
import com.xx.blbl.model.video.VideoModel;
import java.util.List;

/**
 * UGC-season row of the video detail page.
 *
 * <p>Direct port of the shipped {@code B5.m}: a {@code cell_series_lane} whose
 * title is the season title, whose horizontal list is the episode rail and
 * whose order button is always visible. The order button flips the rail and
 * rewrites its own label.</p>
 */
final class VideoDetailUgcHolder extends RecyclerView.ViewHolder {

    private final AppCompatTextView title;
    private final AppCompatTextView order;
    private final VideoUgcRailAdapter adapter;

    VideoDetailUgcHolder(View view) {
        super(view);
        this.title = view.findViewById(R.id.top_title);
        RecyclerView list = view.findViewById(R.id.recyclerView);
        View button = view.findViewById(R.id.button_order);
        this.order = view.findViewById(R.id.text_order);
        this.adapter = new VideoUgcRailAdapter(view);
        list.setLayoutManager(
                new LinearLayoutManager(view.getContext(), RecyclerView.HORIZONTAL, false));
        list.setAdapter(this.adapter);
        button.setVisibility(View.VISIBLE);
        button.setOnClickListener(v -> this.order.setText(
                this.order.getContext().getString(this.adapter.toggleOrder())));
    }

    void bind(VideoModel video, String seasonTitle, List<UgcEpisodeModel> episodes) {
        this.title.setText(seasonTitle);
        this.adapter.submit(video, episodes);
    }
}
