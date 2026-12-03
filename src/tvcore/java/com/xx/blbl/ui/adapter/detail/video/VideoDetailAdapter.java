package com.xx.blbl.ui.adapter.detail.video;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.series.UgcEpisodeModel;
import com.xx.blbl.model.series.UgcSectionModel;
import com.xx.blbl.model.series.UgcSeriesModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.model.video.VideoPvModel;
import com.xx.blbl.model.video.detail.VideoDetailModel;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.ui.adapter.video.ItemFocus;
import java.util.ArrayList;
import java.util.List;

/**
 * Detail adapter for the video page.
 *
 * <p>Direct port of the shipped {@code p031e5.j} mode {@code 3}. The page is a
 * vertical list of independent rows: one header, the multipart (pages) rail,
 * the UGC-season rail and the related-video rail. Every row owns its own
 * horizontal adapter, so the outer adapter only decides how many rows exist and
 * which model each row receives.</p>
 *
 * <p>The public surface matches the shipped adapter's mode-3 contract:
 * {@link #setDetail(VideoDetailModel)}, {@link #setVideo(VideoModel)},
 * {@link #setPlaylist(List)} and {@link #setItemFocus(ItemFocus)}. The setters
 * only assign; the caller owns change notifications, as the detail fragment
 * does.</p>
 */
public final class VideoDetailAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int TYPE_HEADER = 0;
    private static final int TYPE_PAGES = 1;
    private static final int TYPE_UGC = 2;
    private static final int TYPE_RELATED = 3;

    private VideoDetailModel detail;
    private VideoModel video;
    private List<VideoModel> playlist;
    private ItemFocus itemFocus;

    public VideoDetailAdapter() {
    }

    /** Shipped {@code f10356b} assignment. Does not notify. */
    public void setDetail(VideoDetailModel detail) {
        this.detail = detail;
    }

    /** Shipped {@code f10356b} read. */
    public VideoDetailModel getDetail() {
        return this.detail;
    }

    /** Shipped {@code f10357c} assignment. Does not notify. */
    public void setVideo(VideoModel video) {
        this.video = video;
    }

    /** Shipped {@code f10357c} read. */
    public VideoModel getVideo() {
        return this.video;
    }

    /** Shipped {@code d} assignment. Does not notify. */
    public void setPlaylist(List<VideoModel> playlist) {
        this.playlist = playlist;
    }

    /** Shipped {@code d} read. */
    public List<VideoModel> getPlaylist() {
        return this.playlist;
    }

    /** Focus callback assignment. Does not notify. */
    public void setItemFocus(ItemFocus itemFocus) {
        this.itemFocus = itemFocus;
    }

    /** Current focus callback, read at focus time like the shipped adapter. */
    ItemFocus currentFocus() {
        return this.itemFocus;
    }

    @Override
    public int getItemCount() {
        VideoDetailModel model = this.detail;
        if (model == null) {
            return 0;
        }
        int count = 0;
        VideoModel view = model.getView();
        if (view != null) {
            count++;
            if (hasPages(view)) {
                count++;
            }
            if (hasUgc(view)) {
                count++;
            }
        }
        List<VideoModel> related = model.getRelated();
        if (related != null && !related.isEmpty()) {
            count++;
        }
        return count;
    }

    /**
     * Shipped row cascade: header, pages, UGC season, related.
     *
     * <p>This is the shipped cascade, not a decompiler artefact: the header row
     * is only counted when {@code detail.getView()} is non-null, so with a view
     * present position {@code 1} is the pages row, {@code 2} the UGC row and
     * {@code 3} the related row.</p>
     *
     * <p>The cascade also reproduces the shipped {@code -1}: a detail without a
     * view but with related videos counts one row and answers {@code -1} for
     * position {@code 0}. The shipped {@code onCreateViewHolder} creates the
     * empty {@code z5.i} lane for that type and the bind branch matches no
     * holder, so the row still renders, as an empty lane with the layout's
     * default title. Keeping the type and the blank holder is part of the
     * restore; the related lane is not substituted for it.</p>
     */
    @Override
    public int getItemViewType(int position) {
        VideoDetailModel model = this.detail;
        int type = -1;
        if (model == null) {
            return type;
        }
        int next = 1;
        int row = 0;
        VideoModel view = model.getView();
        if (position == 0 && view != null) {
            type = TYPE_HEADER;
            row = 1;
        }
        if (position > row && view != null && hasPages(view)) {
            row++;
        } else {
            next = type;
        }
        if (position > row && view != null && hasUgc(view)) {
            row++;
            next = TYPE_UGC;
        }
        List<VideoModel> related = model.getRelated();
        if (position > row && related != null && !related.isEmpty()) {
            type = TYPE_RELATED;
        } else {
            type = next;
        }
        return type;
    }

    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        switch (viewType) {
            case TYPE_HEADER:
                return new VideoDetailHeaderHolder(
                        inflater.inflate(R.layout.cell_video_detail_head, parent, false), this);
            case TYPE_PAGES:
                return new VideoDetailPagesHolder(
                        inflater.inflate(R.layout.cell_series_lane, parent, false));
            case TYPE_UGC:
                return new VideoDetailUgcHolder(
                        inflater.inflate(R.layout.cell_series_lane, parent, false));
            case TYPE_RELATED:
                return new VideoDetailRelatedHolder(
                        inflater.inflate(R.layout.cell_series_lane, parent, false));
            default:
                // Shipped default branch: the empty z5.i lane for type -1.
                return new VideoDetailBlankHolder(
                        inflater.inflate(R.layout.cell_series_lane, parent, false));
        }
    }

    @Override
    public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
        Presentation.bound(holder.itemView);
        VideoDetailModel model = this.detail;
        if (model == null) {
            return;
        }
        // Shipped dispatch: the bind branch matches the holder class, so the
        // blank -1 lane falls through without binding anything.
        if (holder instanceof VideoDetailHeaderHolder) {
            ((VideoDetailHeaderHolder) holder).bind(model, this.video, this.playlist);
        } else if (holder instanceof VideoDetailPagesHolder) {
            bindPages((VideoDetailPagesHolder) holder, model);
        } else if (holder instanceof VideoDetailUgcHolder) {
            bindUgc((VideoDetailUgcHolder) holder, model);
        } else if (holder instanceof VideoDetailRelatedHolder) {
            bindRelated((VideoDetailRelatedHolder) holder, model);
        }
    }

    private static boolean hasPages(VideoModel view) {
        ArrayList<VideoPvModel> pages = view.getPages();
        return pages != null && !pages.isEmpty();
    }

    private static boolean hasUgc(VideoModel view) {
        UgcSeriesModel season = view.getUgc_season();
        if (season == null) {
            return false;
        }
        List<UgcSectionModel> sections = season.getSections();
        return sections != null && !sections.isEmpty();
    }

    /** Shipped pages-rail branch: the rail receives the adapter's current video and playlist. */
    private void bindPages(VideoDetailPagesHolder holder, VideoDetailModel model) {
        VideoModel view = model.getView();
        if (view == null || view.getPages() == null) {
            return;
        }
        holder.bind(this.video, this.playlist, view.getPages());
    }

    /** Shipped UGC-rail branch: only the first section's episodes are shown. */
    private void bindUgc(VideoDetailUgcHolder holder, VideoDetailModel model) {
        VideoModel view = model.getView();
        if (view == null) {
            return;
        }
        UgcSeriesModel season = view.getUgc_season();
        if (season == null) {
            return;
        }
        List<UgcSectionModel> sections = season.getSections();
        if (sections == null || sections.isEmpty()) {
            return;
        }
        List<UgcEpisodeModel> episodes = sections.get(0).getEpisodes();
        if (episodes == null) {
            return;
        }
        holder.bind(this.video, season.getTitle(), episodes);
    }

    /** Shipped related-rail branch. */
    private void bindRelated(VideoDetailRelatedHolder holder, VideoDetailModel model) {
        List<VideoModel> related = model.getRelated();
        if (related == null) {
            return;
        }
        holder.bind(related);
    }
}
