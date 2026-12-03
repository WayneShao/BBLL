package com.xx.blbl.ui.adapter.detail.video;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.model.video.VideoPvModel;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.ui.MainActivity;
import com.xx.blbl.ui.adapter.video.ItemClick;
import com.xx.blbl.ui.adapter.video.VideoAdapterNavigator;
import java.util.ArrayList;
import java.util.List;

/**
 * Adapter behind the detail page's multipart (pages) rail.
 *
 * <p>Direct port of the shipped {@code p031e5.j} mode {@code 4}. The shipped
 * adapter kept the page list in its model slot and the current video in its
 * payload slot; the detail page's outer adapter assigns both before the rail is
 * redrawn, and the click listener reads them at click time.</p>
 *
 * <p>Clicking a page switches the current {@code cid} on the page's video (and
 * resets the saved progress) and then re-opens the player, with the playlist
 * overload when the detail page is playing a list. The shipped listener ignored
 * the click outside {@link MainActivity}, so the rail does the same.</p>
 */
final class VideoPageRailAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private final ArrayList<VideoPvModel> pages = new ArrayList<>();
    private final ItemClick click = (view, position) -> openPage(view, position);

    private VideoModel video;
    private List<VideoModel> playlist;

    @Override
    public int getItemCount() {
        return this.pages.size();
    }

    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.cell_episode, parent, false);
        return new VideoPageCellHolder(view, this.click);
    }

    @Override
    public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
        Presentation.bound(holder.itemView);
        if (holder instanceof VideoPageCellHolder) {
            ((VideoPageCellHolder) holder).bind(this.pages.get(position), this.video);
        }
    }

    /**
     * Shipped pages-rail rebind: swap the model, then refill the page list.
     *
     * <p>The shipped adapter always emits {@code notifyItemRangeRemoved(0, old)}
     * followed by {@code notifyItemChanged(0, newSize)} (the size is the change
     * payload), including the zero-length cases, so the rail is redrawn on every
     * assignment.</p>
     */
    void submit(VideoModel video, List<VideoModel> playlist, List<VideoPvModel> newPages) {
        this.video = video;
        this.playlist = playlist;
        int oldSize = this.pages.size();
        this.pages.clear();
        notifyItemRangeRemoved(0, oldSize);
        this.pages.addAll(newPages);
        notifyItemChanged(0, this.pages.size());
    }

    /** Shipped {@code p031e5.k} shared click branch: switch page, then open. */
    private void openPage(View view, int position) {
        Context context = view.getContext();
        if (!(context instanceof MainActivity)) {
            return;
        }
        VideoModel model = this.video;
        if (model == null || position < 0 || position >= this.pages.size()) {
            return;
        }
        VideoPvModel page = this.pages.get(position);
        if (model.getCid() != page.getCid()) {
            model.setCid(page.getCid());
            model.setProgress(0);
        }
        List<VideoModel> list = this.playlist;
        if (list != null) {
            VideoAdapterNavigator.openVideoDetailOrPlayer(context, model, list, false);
        } else {
            VideoAdapterNavigator.openVideoDetailOrPlayer(context, model, false);
        }
    }
}
