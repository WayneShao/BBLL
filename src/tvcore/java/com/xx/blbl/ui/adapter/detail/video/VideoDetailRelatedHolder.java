package com.xx.blbl.ui.adapter.detail.video;

import android.view.View;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.ui.adapter.video.RelatedVideoAdapter;
import java.util.List;

/**
 * Related-video row of the video detail page.
 *
 * <p>Direct port of the shipped {@code B5.l}: a {@code cell_series_lane} whose
 * title reads {@code related_video} and whose horizontal list is the shared
 * related rail {@link h}. The shipped holder cleared the rail's recolour flag
 * and opened the clicked video with the detail page allowed.</p>
 */
final class VideoDetailRelatedHolder extends RecyclerView.ViewHolder {

    private final RelatedVideoAdapter adapter;

    VideoDetailRelatedHolder(View view) {
        super(view);
        AppCompatTextView title = view.findViewById(R.id.top_title);
        RecyclerView list = view.findViewById(R.id.recyclerView);
        this.adapter = new RelatedVideoAdapter();
        list.setLayoutManager(
                new LinearLayoutManager(view.getContext(), RecyclerView.HORIZONTAL, false));
        list.setAdapter(this.adapter);
        this.adapter.useThemeTextColor = false;
        this.adapter.itemClickListener = (clicked, position) ->
                com.xx.blbl.ui.adapter.video.VideoAdapterNavigator
                        .openVideoDetailOrPlayer(clicked.getContext(),
                                this.adapter.items.get(position), true);
        title.setText(title.getContext().getString(R.string.related_video));
    }

    void bind(List<VideoModel> related) {
        this.adapter.items.clear();
        this.adapter.items.addAll(related);
        this.adapter.notifyDataSetChanged();
    }
}
