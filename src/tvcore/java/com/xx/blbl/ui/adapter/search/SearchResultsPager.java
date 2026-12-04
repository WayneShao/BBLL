package com.xx.blbl.ui.adapter.search;

import android.content.Context;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.search.SearchAllCount;
import com.xx.blbl.model.search.SearchAllCountWrapper;
import com.xx.blbl.model.search.SearchAllResponseData;
import com.xx.blbl.model.search.SearchAllResult;
import com.xx.blbl.model.search.SearchCategoryItem;
import com.xx.blbl.model.search.SearchItemModel;
import com.xx.blbl.model.search.SearchType;
import com.xx.blbl.model.search.SearchVideoFilter;
import com.xx.blbl.model.search.SearchVideoOrder;
import com.xx.blbl.platform.Presentation;
import java.util.ArrayList;
import java.util.List;

/**
 * Category pager of the search result screen.
 *
 * <p>Direct port of the shipped {@code p031e5.j} case 1. The aggregate
 * search response decides which tabs exist (video, animation, film, live,
 * user), always in that fixed order, and each tab is only added when its
 * {@code numResults} is positive. {@link #submit} rebuilds that list, and each
 * bound page seeds itself with the matching slice of the response and then
 * loads page 1 of its own category through {@code search/type}.</p>
 *
 * <p>The page itself is {@link SearchPageHolder} (the shipped
 * {@code p153y5.d}): a grid whose adapter is either the search video adapter
 * ({@code e5.b} mode 2, four columns) or the movie/user grid ({@code e5.a}
 * modes 3/4, six columns), with its own pagination.</p>
 */
public final class SearchResultsPager extends RecyclerView.Adapter<SearchPageHolder> {

    private final ArrayList<SearchCategoryItem> categories = new ArrayList<>();

    private String keyword = "";

    private SearchVideoOrder order = SearchVideoOrder.TotalRank;

    private SearchVideoFilter filter = SearchVideoFilter.DEFAULT;

    private SearchAllResponseData response;

    /**
     * Rebuilds the tab list from {@code data}.
     *
     * <p>Shipped {@code p031e5.j.a}: a category is added only when its
     * {@code numResults} is positive, and the labels come from the screen
     * context so the tabs follow the current locale. The removal/changed
     * notifications match the shipped pair exactly.</p>
     *
     * <p>A submission is applied as one snapshot. The shipped method stored the
     * keyword and response before checking the page info, so an unusable
     * submission could leave the old tabs paired with a new keyword; it also
     * dereferenced {@code data} unconditionally. Here a null {@code data} or a
     * null page info is ignored as a whole, so the previous tabs, keyword and
     * response stay mutually consistent.</p>
     */
    public void submit(Context context, String keyword, SearchAllResponseData data) {
        SearchAllCountWrapper pageinfo = data == null ? null : data.getPageinfo();
        if (pageinfo == null) {
            return;
        }
        this.keyword = keyword;
        this.response = data;
        int oldSize = this.categories.size();
        this.categories.clear();
        notifyItemRangeRemoved(0, oldSize);
        add(context, pageinfo.getVideo(), R.string.video, SearchType.Video);
        add(context, pageinfo.getMedia_bangumi(), R.string.animation, SearchType.Animation);
        add(context, pageinfo.getMedia_ft(), R.string.film_and_television,
                SearchType.FilmAndTv);
        add(context, pageinfo.getLive_room(), R.string.live, SearchType.LiveRoom);
        add(context, pageinfo.getBili_user(), R.string.user, SearchType.User);
        notifyItemRangeChanged(0, this.categories.size());
    }

    private void add(Context context, SearchAllCount count, int label, SearchType type) {
        if (count == null || count.getNumResults() <= 0) {
            return;
        }
        SearchCategoryItem item = new SearchCategoryItem();
        item.setShowText(context.getString(label));
        item.setType(type);
        this.categories.add(item);
    }

    /** Tab title of {@code index}; shipped {@code com.xx.blbl.ui.fragment.main.q.a}. */
    public String titleAt(int index) {
        if (index >= 0 && index < this.categories.size()) {
            return this.categories.get(index).getShowText();
        }
        return "";
    }

    /**
     * Shipped {@code p031e5.j.c}: store the order and rebind the first page
     * only, which is the tab that owns the order control.
     */
    public int videoTabIndex() {
        for (int i = 0; i < this.categories.size(); i++) {
            if (this.categories.get(i).getType() == SearchType.Video) {
                return i;
            }
        }
        return -1;
    }

    public boolean isVideoTab(int position) {
        return typeAt(position) == SearchType.Video;
    }

    public SearchVideoFilter getVideoFilter() {
        return this.filter;
    }

    public void setVideoOrder(SearchVideoOrder order) {
        this.order = order;
        int idx = videoTabIndex();
        if (idx >= 0) {
            notifyItemChanged(idx);
        }
    }

    public void setVideoFilter(SearchVideoFilter nextFilter) {
        this.filter = nextFilter == null ? SearchVideoFilter.DEFAULT : nextFilter;
        int idx = videoTabIndex();
        if (idx >= 0) {
            notifyItemChanged(idx);
        }
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public int getItemCount() {
        return this.categories.size();
    }

    /** Category type backing a page, or {@code null} outside the list. */
    SearchType typeAt(int index) {
        if (index < 0 || index >= this.categories.size()) {
            return null;
        }
        return this.categories.get(index).getType();
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public SearchPageHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.view_recycler_view, parent, false);
        return new SearchPageHolder(view);
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public void onBindViewHolder(SearchPageHolder holder, int position) {
        Presentation.bound(holder.itemView);
        SearchAllResponseData data = this.response;
        if (data == null || position < 0 || position >= this.categories.size()) {
            return;
        }
        List<SearchAllResult> results = data.getResult();
        if (results == null || results.isEmpty()) {
            return;
        }
        SearchType type = typeAt(position);
        if (type == null) {
            return;
        }
        switch (type) {
            case Video:
                List<SearchItemModel> video = this.filter.isDefault() ? slice(results, type) : null;
                holder.bindVideoResults(type, video, this.keyword, this.order.getValue(),
                        this.filter.getDuration(), this.filter.getTid());
                return;
            case Animation:
            case FilmAndTv:
                List<SearchItemModel> movie = slice(results, type);
                if (movie != null) {
                    holder.bindMovieResults(type, this.keyword, movie);
                }
                return;
            case LiveRoom:
                holder.bindVideoResults(type, null, this.keyword, "totalrank");
                return;
            case User:
                holder.bindUserResults(this.keyword);
                return;
            default:
                return;
        }
    }

    /** The response slice whose {@code result_type} equals {@code type}. */
    private static List<SearchItemModel> slice(List<SearchAllResult> results, SearchType type) {
        for (SearchAllResult result : results) {
            if (TextUtils.equals(result.getResult_type(), type.getValue())
                    && result.getData() != null) {
                return result.getData();
            }
        }
        return null;
    }
}
