package com.xx.blbl.ui.adapter.search;

import android.content.Context;
import android.view.View;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.search.SearchItemModel;
import com.xx.blbl.model.search.SearchType;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.network.response.SearchResponseWrapper;
import com.xx.blbl.ui.view.InAppToast;
import com.xx.blbl.ui.view.WrapContentGirdLayoutManager;
import java.util.List;
import kotlin.Lazy;
import org.koin.java.KoinJavaComponent;

/**
 * One search result tab: a grid plus its own paginated {@code search/type}
 * request.
 *
 * <p>Direct port of the shipped {@code p153y5.d}. The initial state is the
 * video tab (span 4, page 1, order {@code totalrank}, keyword empty, page size
 * 12). The pager binds a tab by calling one of the three bind methods, which
 * choose the shipped child adapter:</p>
 *
 * <ul>
 *   <li>{@link #bindVideoResults} – span 4, {@code e5.b(2)} (video/live)</li>
 *   <li>{@link #bindMovieResults} – span 6, {@code e5.a(3)} (animation/film)</li>
 *   <li>{@link #bindUserResults} – span 6, {@code e5.a(4)} (user)</li>
 * </ul>
 *
 * <p>Each bind resets the page to 1, installs the child adapter, optionally
 * seeds it with the aggregate result slice, and immediately issues the
 * type-specific search. Responses replace the list on page 1 and append on
 * later pages. A response with fewer than 20 items disables further pagination
 * (and the child adapter's footer); the scroll listener requests the next page
 * only when the grid is within 12 items of the end.</p>
 *
 * <p>Empty-result feedback: the shipped class used a system {@code Toast}
 * ({@code p076m3.b.r}); this port uses {@link InAppToast}, the canonical
 * maintained in-app toast of the restored TV code.</p>
 */
public final class SearchPageHolder extends RecyclerView.ViewHolder {

    private static final int PAGE_SIZE = 12;

    private static final int RESULT_PAGE_SIZE = 20;

    private SearchType type = SearchType.Video;

    private String order = "totalrank";

    private String keyword = "";

    private int duration = 0;

    private int tids = 0;

    private int requestGen = 0;

    private final Lazy<NetworkManager> network;

    private final RecyclerView recyclerView;

    private WrapContentGirdLayoutManager layoutManager;

    private com.xx.blbl.ui.adapter.video.VideoCardAdapter videoAdapter;

    private com.xx.blbl.ui.adapter.video.SeriesCardAdapter movieAdapter;

    private com.xx.blbl.ui.adapter.video.SeriesCardAdapter userAdapter;

    /** Last page whose response was committed; starts at 0 so the first request is page 1. */
    private int loadedPage = 0;

    private boolean canLoadMore = true;

    private int lastVisible;

    private boolean loading;

    public SearchPageHolder(View view) {
        super(view);
        this.network = KoinJavaComponent.inject(NetworkManager.class, null, null);
        View found = view.findViewById(R.id.recyclerView);
        this.recyclerView = (RecyclerView) found;
        this.layoutManager = new WrapContentGirdLayoutManager(view.getContext(), 4);
        this.loadedPage = 0;
        this.canLoadMore = true;
        this.type = SearchType.Video;
        this.order = "totalrank";
        this.keyword = "";
        this.recyclerView.setLayoutManager(this.layoutManager);
        this.recyclerView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(RecyclerView rv, int dx, int dy) {
                int itemCount = layoutManager.getItemCount();
                lastVisible = layoutManager.findLastVisibleItemPosition();
                if (!shouldRequestNextPage(itemCount, lastVisible, PAGE_SIZE, loading,
                        canLoadMore)) {
                    return;
                }
                loadPage(loadedPage + 1);
            }
        });
    }

    /**
     * Shipped {@code p153y5.d.b}: video and live tabs (span 4, adapter 2).
     * Live passes a null list, so the first page comes only from the network.
     */
    public void bindVideoResults(SearchType type, List<SearchItemModel> list, String keyword,
            String order) {
        bindVideoResults(type, list, keyword, order, 0, 0);
    }

    public void bindVideoResults(SearchType type, List<SearchItemModel> list, String keyword,
            String order, int duration, int tids) {
        this.keyword = keyword;
        this.order = order;
        this.type = type;
        this.duration = type == SearchType.Video ? Math.max(0, duration) : 0;
        this.tids = type == SearchType.Video ? Math.max(0, tids) : 0;
        this.loadedPage = 0;
        this.canLoadMore = true;
        this.loading = false;
        this.requestGen++;
        this.layoutManager = new WrapContentGirdLayoutManager(itemView.getContext(), spanFor(type));
        this.videoAdapter = new com.xx.blbl.ui.adapter.video.VideoCardAdapter(adapterModeFor(type));
        this.recyclerView.setAdapter(this.videoAdapter);
        this.recyclerView.setLayoutManager(this.layoutManager);
        if (list != null && this.duration == 0 && this.tids == 0) {
            this.videoAdapter.replaceItems(list);
        }
        loadPage(loadedPage + 1);
    }

    /** Shipped {@code p153y5.d.a}: animation and film tabs (span 6, adapter 3). */
    public void bindMovieResults(SearchType type, String keyword, List<SearchItemModel> list) {
        this.order = "totalrank";
        this.keyword = keyword;
        this.type = type;
        this.duration = 0;
        this.tids = 0;
        this.loadedPage = 0;
        this.canLoadMore = true;
        this.loading = false;
        this.requestGen++;
        this.layoutManager = new WrapContentGirdLayoutManager(itemView.getContext(), spanFor(type));
        this.recyclerView.setLayoutManager(this.layoutManager);
        this.movieAdapter = new com.xx.blbl.ui.adapter.video.SeriesCardAdapter(adapterModeFor(type));
        this.movieAdapter.hasMore = false;
        this.recyclerView.setAdapter(this.movieAdapter);
        this.movieAdapter.replaceItems(list);
        loadPage(loadedPage + 1);
    }

    /** User tab, shipped inline in {@code p031e5.j.onBindViewHolder} (span 6, adapter 4). */
    public void bindUserResults(String keyword) {
        this.order = "totalrank";
        this.keyword = keyword;
        this.type = SearchType.User;
        this.duration = 0;
        this.tids = 0;
        this.loadedPage = 0;
        this.canLoadMore = true;
        this.loading = false;
        this.requestGen++;
        this.layoutManager = new WrapContentGirdLayoutManager(itemView.getContext(),
                spanFor(SearchType.User));
        this.recyclerView.setLayoutManager(this.layoutManager);
        this.userAdapter = new com.xx.blbl.ui.adapter.video.SeriesCardAdapter(adapterModeFor(SearchType.User));
        this.userAdapter.hasMore = false;
        this.recyclerView.setAdapter(this.userAdapter);
        loadPage(loadedPage + 1);
    }

    /** Request a specific page; page counter advances only on successful response. */
    private void loadPage(int requestedPage) {
        this.loading = true;
        final int gen = this.requestGen;
        this.network.getValue().searchByType(this.type, this.keyword, requestedPage, this.order,
                this.duration, this.tids, new SearchPageResponse(gen, requestedPage));
    }

    /** Shipped {@code C0383j} case 5 pagination gate. */
    static boolean shouldRequestNextPage(int itemCount, int lastVisiblePosition, int pageSize,
            boolean loading, boolean canLoadMore) {
        return !loading && canLoadMore && itemCount <= lastVisiblePosition + pageSize;
    }

    /** Shipped pagination cut-off: a short page ends the list. */
    static boolean canLoadMoreAfter(int resultSize) {
        return resultSize >= RESULT_PAGE_SIZE;
    }

    /** Shipped child grid span: 4 for video/live, 6 for animation/film/user. */
    static int spanFor(SearchType type) {
        switch (type) {
            case Video:
            case LiveRoom:
                return 4;
            case Animation:
            case FilmAndTv:
            case User:
                return 6;
            default:
                return 4;
        }
    }

    /** Shipped child adapter mode: 2 video/live, 3 animation/film, 4 user. */
    static int adapterModeFor(SearchType type) {
        switch (type) {
            case Video:
            case LiveRoom:
                return 2;
            case Animation:
            case FilmAndTv:
                return 3;
            case User:
                return 4;
            default:
                return 2;
        }
    }

    private com.xx.blbl.ui.BaseListAdapter adapterForType() {
        switch (this.type) {
            case Video:
            case LiveRoom:
                return this.videoAdapter;
            case Animation:
            case FilmAndTv:
                return this.movieAdapter;
            case User:
                return this.userAdapter;
            default:
                return null;
        }
    }

    /** Shipped {@code p108r2.k} case 14 response handler (empty result via in-app toast). */
    private final class SearchPageResponse
            implements NetResultCallback<BaseResponse<SearchResponseWrapper>> {

        private final int gen;
        private final int requestedPage;

        SearchPageResponse(int gen, int requestedPage) {
            this.gen = gen;
            this.requestedPage = requestedPage;
        }

        @Override
        public void onFailure(Throwable th) {
            if (gen != requestGen) {
                return;
            }
            loading = false;
        }

        @Override
        public void onResponse(BaseResponse<SearchResponseWrapper> response) {
            if (gen != requestGen) {
                return;
            }
            loading = false;
            if (response == null) {
                return;
            }
            SearchResponseWrapper wrapper = response.getData();
            if (wrapper == null) {
                return;
            }
            List<SearchItemModel> result = wrapper.getResult();
            if (result == null) {
                return;
            }
            com.xx.blbl.ui.BaseListAdapter adapter = adapterForType();
            if (result.isEmpty()) {
                canLoadMore = false;
                if (adapter != null) {
                    adapter.hasMore = false;
                    if (requestedPage == 1) {
                        adapter.replaceItems(java.util.Collections.emptyList());
                    }
                }
                Context context = itemView.getContext();
                InAppToast.show(context, context.getString(R.string.search_empty), 0);
                return;
            }
            loadedPage = requestedPage;
            canLoadMore = canLoadMoreAfter(result.size());
            if (adapter == null) {
                return;
            }
            adapter.hasMore = canLoadMore;
            if (requestedPage == 1) {
                adapter.replaceItems(result);
            } else {
                adapter.appendItems(result);
            }
        }
    }
}
