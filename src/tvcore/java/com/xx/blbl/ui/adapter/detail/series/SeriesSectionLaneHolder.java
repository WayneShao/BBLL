package com.xx.blbl.ui.adapter.detail.series;

import android.view.View;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.video.VideoModel;
import java.util.List;

/**
 * Section rail of the series page.
 *
 * <p>Direct port of the shipped {@code p160z5.c}: a title plus a horizontal
 * list of the section videos.</p>
 */
final class SeriesSectionLaneHolder extends RecyclerView.ViewHolder {

    private final AppCompatTextView topTitle;
    private final SeriesSectionRailAdapter adapter;

    SeriesSectionLaneHolder(View view) {
        super(view);
        this.topTitle = view.findViewById(R.id.top_title);
        RecyclerView recycler = view.findViewById(R.id.recyclerView);
        this.adapter = new SeriesSectionRailAdapter();
        recycler.setLayoutManager(new LinearLayoutManager(view.getContext(), 0, false));
        recycler.setAdapter(this.adapter);
    }

    void bind(String title, List<VideoModel> episodes) {
        this.topTitle.setText(title);
        this.adapter.submit(episodes);
    }
}
