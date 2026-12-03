package com.xx.blbl.ui.adapter.detail.series;

import android.view.View;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.series.SeriesModel;
import java.util.List;

/**
 * "Other series" rail of the series page.
 *
 * <p>Direct port of the shipped {@code p160z5.i}. The season id of the current
 * page is pushed into the child adapter after the list change notification, so
 * a card for the already-open season is recognised at click time.</p>
 */
final class SeriesSeasonLaneHolder extends RecyclerView.ViewHolder {

    private final AppCompatTextView topTitle;
    private final SeriesSeasonRailAdapter adapter;

    SeriesSeasonLaneHolder(View view) {
        super(view);
        this.topTitle = view.findViewById(R.id.top_title);
        RecyclerView recycler = view.findViewById(R.id.recyclerView);
        this.adapter = new SeriesSeasonRailAdapter();
        recycler.setLayoutManager(new LinearLayoutManager(view.getContext(), 0, false));
        recycler.setAdapter(this.adapter);
    }

    void bind(String title, List<SeriesModel> seasons, long currentSeasonId) {
        this.topTitle.setText(title);
        this.adapter.submit(seasons, currentSeasonId);
    }
}
