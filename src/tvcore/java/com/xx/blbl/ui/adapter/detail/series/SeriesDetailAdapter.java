package com.xx.blbl.ui.adapter.detail.series;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.episode.EpisodeModel;
import com.xx.blbl.model.series.EpisodesDetailModel;
import com.xx.blbl.model.series.SectionModel;
import com.xx.blbl.model.series.SeriesModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.ui.adapter.video.ItemFocus;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Detail adapter for the series/episodes page.
 *
 * <p>Direct port of the shipped {@code p031e5.j} mode {@code 2}. The page is a
 * vertical list of independent rows: one header, the flat episode rail, one
 * rail per non-empty section and the "other series" rail. Every row owns its
 * own horizontal adapter, so the outer adapter only decides how many rows exist
 * and which model each row receives.</p>
 *
 * <p>The public surface matches the shipped adapter's mode-2 contract:
 * {@link #setModel(EpisodesDetailModel)}, {@link #getModel()} and
 * {@link #setItemFocus(ItemFocus)}. The setters only assign; the caller owns
 * change notifications, as the detail fragment does.</p>
 */
public final class SeriesDetailAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int TYPE_HEADER = 0;
    private static final int TYPE_EPISODES = 1;
    private static final int TYPE_SECTION = 2;
    private static final int TYPE_SEASONS = 3;

    private EpisodesDetailModel model;
    private ItemFocus itemFocus;

    public SeriesDetailAdapter() {
    }

    /** Shipped {@code f10356b} assignment. Does not notify. */
    public void setModel(EpisodesDetailModel model) {
        this.model = model;
    }

    /** Shipped {@code f10356b} read. */
    public EpisodesDetailModel getModel() {
        return this.model;
    }

    /** Shipped {@code f10357c} assignment. Does not notify. */
    public void setItemFocus(ItemFocus itemFocus) {
        this.itemFocus = itemFocus;
    }

    /** Current focus callback, read at focus time like the shipped adapter. */
    ItemFocus currentFocus() {
        return this.itemFocus;
    }

    @Override
    public int getItemCount() {
        EpisodesDetailModel detail = this.model;
        if (detail == null) {
            return 0;
        }
        List<EpisodeModel> episodes = detail.getEpisodes();
        int count = (episodes == null || episodes.isEmpty()) ? 1 : 2;
        List<SectionModel> sections = detail.getSection();
        if (sections != null) {
            for (SectionModel section : sections) {
                List<VideoModel> sectionEpisodes = section.getEpisodes();
                if (sectionEpisodes != null && !sectionEpisodes.isEmpty()) {
                    count++;
                }
            }
        }
        List<SeriesModel> seasons = detail.getSeasons();
        return (seasons == null || seasons.isEmpty()) ? count : count + 1;
    }

    @Override
    public int getItemViewType(int position) {
        EpisodesDetailModel detail = this.model;
        if (detail == null) {
            return position == 0 ? TYPE_HEADER : -1;
        }
        int type = position == 0 ? TYPE_HEADER : -1;
        List<EpisodeModel> episodes = detail.getEpisodes();
        if (episodes != null && !episodes.isEmpty() && position == 1) {
            type = TYPE_EPISODES;
        }
        int seasonsRow = 2;
        List<SectionModel> sections = detail.getSection();
        if (sections != null) {
            int row = 2;
            for (SectionModel section : sections) {
                List<VideoModel> sectionEpisodes = section.getEpisodes();
                if (sectionEpisodes != null && !sectionEpisodes.isEmpty()) {
                    if (position >= row) {
                        type = TYPE_SECTION;
                    }
                    row++;
                }
            }
            seasonsRow = row;
        }
        List<SeriesModel> seasons = detail.getSeasons();
        if (seasons == null || position < seasonsRow || seasons.isEmpty()) {
            return type;
        }
        return TYPE_SEASONS;
    }

    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        switch (viewType) {
            case TYPE_HEADER:
                return new SeriesHeaderHolder(
                        inflater.inflate(R.layout.cell_series_head, parent, false), this);
            case TYPE_EPISODES:
                return new SeriesEpisodeLaneHolder(
                        inflater.inflate(R.layout.cell_series_lane, parent, false));
            case TYPE_SECTION:
                return new SeriesSectionLaneHolder(
                        inflater.inflate(R.layout.cell_series_lane, parent, false));
            case TYPE_SEASONS:
            default:
                return new SeriesSeasonLaneHolder(
                        inflater.inflate(R.layout.cell_series_lane, parent, false));
        }
    }

    @Override
    public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
        Presentation.bound(holder.itemView);
        EpisodesDetailModel detail = this.model;
        if (detail == null) {
            return;
        }
        int type = getItemViewType(position);
        if (type == TYPE_HEADER && holder instanceof SeriesHeaderHolder) {
            ((SeriesHeaderHolder) holder).bind(detail);
        } else if (type == TYPE_EPISODES && holder instanceof SeriesEpisodeLaneHolder) {
            bindEpisodes((SeriesEpisodeLaneHolder) holder, detail);
        } else if (type == TYPE_SECTION && holder instanceof SeriesSectionLaneHolder) {
            bindSection((SeriesSectionLaneHolder) holder, detail, position);
        } else if (type == TYPE_SEASONS && holder instanceof SeriesSeasonLaneHolder) {
            bindSeasons((SeriesSeasonLaneHolder) holder, detail);
        }
    }

    /**
     * Shipped {@code p031e5.j} episode-rail branch (row 1). The rail binds
     * {@code kotlin.collections.l.S(episodes)} = a reversed copy of the raw API
     * list; the header keeps the raw order (see
     * {@link SeriesHeaderText#lastEpisode}).
     */
    private void bindEpisodes(SeriesEpisodeLaneHolder holder, EpisodesDetailModel detail) {
        List<EpisodeModel> episodes = detail.getEpisodes();
        if (episodes == null || episodes.isEmpty()) {
            return;
        }
        ArrayList<EpisodeModel> reversed = new ArrayList<>(episodes);
        Collections.reverse(reversed);
        holder.bind(holder.itemView.getContext().getString(R.string.episodes), reversed);
    }

    /** Shipped section-rail branch; the shipped index is {@code position - 2}. */
    private void bindSection(SeriesSectionLaneHolder holder, EpisodesDetailModel detail, int position) {
        List<SectionModel> sections = detail.getSection();
        int index = position - 2;
        if (sections == null || index < 0 || index >= sections.size()) {
            return;
        }
        SectionModel section = sections.get(index);
        List<VideoModel> episodes = section.getEpisodes();
        if (episodes == null) {
            return;
        }
        holder.bind(section.getTitle(), episodes);
    }

    /** Shipped "other series" rail branch. */
    private void bindSeasons(SeriesSeasonLaneHolder holder, EpisodesDetailModel detail) {
        List<SeriesModel> seasons = detail.getSeasons();
        if (seasons == null) {
            return;
        }
        holder.bind(
                holder.itemView.getContext().getString(R.string.other_series_, detail.getTitle()),
                seasons,
                detail.getSeason_id());
    }
}
