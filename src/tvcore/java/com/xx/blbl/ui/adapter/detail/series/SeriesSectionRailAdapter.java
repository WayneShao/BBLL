package com.xx.blbl.ui.adapter.detail.series;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.ui.adapter.video.ItemClick;
import java.util.ArrayList;
import java.util.List;

/**
 * Horizontal adapter of a section rail.
 *
 * <p>Direct port of the shipped {@code p031e5.f} case 3. Section rows reuse the
 * episode cell but hide the cover overlay, the episode number and the badge, so
 * only the video title remains. Clicking a section item opens the shared video
 * route with the detail flag cleared.</p>
 */
final class SeriesSectionRailAdapter extends RecyclerView.Adapter<SeriesEpisodeCellHolder>
        implements ItemClick {

    private final ArrayList<VideoModel> items = new ArrayList<>();

    @Override
    public int getItemCount() {
        return this.items.size();
    }

    @Override
    public SeriesEpisodeCellHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.cell_episode, parent, false);
        return new SeriesEpisodeCellHolder(view, this);
    }

    @Override
    public void onBindViewHolder(SeriesEpisodeCellHolder holder, int position) {
        Presentation.bound(holder.itemView);
        holder.bindSection(this.items.get(position));
    }

    /** Shipped bind sequence: clear, remove, append, change. */
    void submit(List<VideoModel> list) {
        int oldSize = this.items.size();
        this.items.clear();
        notifyItemRangeRemoved(0, oldSize);
        this.items.addAll(list);
        notifyItemChanged(0, this.items.size());
    }

    @Override
    public void onClick(View view, int position) {
        SeriesDetailNavigator.openVideo(view.getContext(), this.items.get(position));
    }
}
