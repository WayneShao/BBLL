package com.xx.blbl.ui.adapter.detail.series;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.series.SeriesModel;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.ui.adapter.video.ItemClick;
import com.xx.blbl.ui.adapter.video.MovieCardHolder;
import com.xx.blbl.ui.view.InAppToast;
import java.util.ArrayList;
import java.util.List;

/**
 * Horizontal adapter of the "other series" rail.
 *
 * <p>Direct port of the shipped {@code p055i5.c}. The cards are the shared
 * portrait series cards ({@code p138v5.g}); selecting a different season opens
 * that series page, while the season already on screen only shows the
 * {@code series_already_open} toast.</p>
 */
final class SeriesSeasonRailAdapter extends RecyclerView.Adapter<MovieCardHolder>
        implements ItemClick {

    private final ArrayList<SeriesModel> items = new ArrayList<>();

    private long currentSeasonId;

    @Override
    public int getItemCount() {
        return this.items.size();
    }

    @Override
    public MovieCardHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.cell_series, parent, false);
        return new MovieCardHolder(view, this, null);
    }

    @Override
    public void onBindViewHolder(MovieCardHolder holder, int position) {
        Presentation.bound(holder.itemView);
        holder.bindSeries(this.items.get(position));
    }

    /** Shipped sequence: replace the list, notify, then remember the season. */
    void submit(List<SeriesModel> list, long currentSeasonId) {
        this.items.clear();
        this.items.addAll(list);
        notifyDataSetChanged();
        this.currentSeasonId = currentSeasonId;
    }

    @Override
    public void onClick(View view, int position) {
        SeriesModel series = this.items.get(position);
        if (series.getSeason_id() != this.currentSeasonId) {
            SeriesDetailNavigator.openSeason(
                    view.getContext(), series.getSeason_id(), series.getSeason_title());
            return;
        }
        Context context = view.getContext();
        if (context != null) {
            InAppToast.show(context, context.getString(R.string.series_already_open), 0);
        }
    }
}
