package com.xx.blbl.ui.adapter.detail.series;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.episode.EpisodeModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.ui.MainActivity;
import com.xx.blbl.ui.adapter.video.ItemClick;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Horizontal adapter of the flat episode rail.
 *
 * <p>Direct port of the shipped {@code p055i5.b}. The page submits
 * {@code kotlin.collections.l.S(episodes)}, i.e. a reversed copy of the raw API
 * list, and the order button of the surrounding lane reverses the bound list in
 * place. This is only the horizontal rail: the header reads the raw API order.
 * The adapter is its own click callback, mirroring the shipped
 * {@code p031e5.i} case 15.</p>
 */
final class SeriesEpisodeRailAdapter extends RecyclerView.Adapter<SeriesEpisodeCellHolder>
        implements ItemClick {

    private final ArrayList<EpisodeModel> items = new ArrayList<>();

    private boolean reversed;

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
        holder.bindEpisode(this.items.get(position));
    }

    /** Shipped bind sequence: clear, remove, append, change. */
    void submit(List<EpisodeModel> list) {
        int oldSize = this.items.size();
        this.items.clear();
        notifyItemRangeRemoved(0, oldSize);
        this.items.addAll(list);
        notifyItemChanged(0, this.items.size());
    }

    /** Shipped order button: flip the flag and reverse the bound list. */
    void reverseItems() {
        this.reversed = !this.reversed;
        Collections.reverse(this.items);
        notifyItemRangeRemoved(0, this.items.size());
    }

    boolean isReversed() {
        return this.reversed;
    }

    @Override
    public void onClick(View view, int position) {
        if (!(view.getContext() instanceof MainActivity)) {
            return;
        }
        EpisodeModel episode = this.items.get(position);
        VideoModel video = new VideoModel();
        video.setTitle(episode.getLong_title());
        video.setPic(episode.getCover());
        video.setAid(episode.getAid());
        video.setBvid(episode.getBvid());
        video.setCid(episode.getCid());
        video.setPubdate(episode.getPub_time());
        video.setRedirect_url(episode.getShare_url());
        SeriesDetailNavigator.openVideo(view.getContext(), video);
    }
}
