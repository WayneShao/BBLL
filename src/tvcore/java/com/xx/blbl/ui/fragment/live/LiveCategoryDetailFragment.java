package com.xx.blbl.ui.fragment.live;

import android.os.Bundle;
import android.view.View;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.model.live.LiveRoomItem;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.network.response.LiveCategoryDetailListWrapper;
import com.xx.blbl.ui.MainActivity;
import com.xx.blbl.ui.adapter.video.SeriesCardAdapter;
import java.util.List;
import kotlin.Lazy;
import org.koin.java.KoinJavaComponent;

/**
 * Paged live-room list for one live sub-category.
 *
 * <p>Direct port of the shipped {@code p084n5.b}. The page receives the
 * {@code areaId}, {@code areaParentId} and {@code title} arguments from the
 * sub-category tile ({@code n5.c}), keeps the shipped twenty-row page size and
 * asks {@link NetworkManager#getLiveCategoryDetailList} for page {@code 1} on
 * create and for the next page when the list scrolls near its end.</p>
 *
 * <p>The shipped request callback was the default branch of {@code C3.a} (case
 * {@code 20}); it is inlined here as {@link Callback}. Page {@code 1} replaces
 * the adapter contents and enables the footer only when a full page came back,
 * later pages append. A null or empty payload is dropped without touching the
 * list, and a failed first page shows the network error panel. Signed-out users
 * are sent to the sign-in screen instead of firing the request.</p>
 */
public final class LiveCategoryDetailFragment extends com.xx.blbl.ui.fragment.BaseListFragment<LiveRoomItem> {

    /** Live-room adapter (shipped {@code p031e5.a} case {@code 2}). */
    public SeriesCardAdapter roomAdapter;

    /** Koin-resolved network manager; resolved on first request, not on create. */
    private final Lazy<NetworkManager> network =
            KoinJavaComponent.inject(NetworkManager.class, null, null);

    /* JADX INFO: renamed from: R0, reason: collision with root package name */
    public long areaId;

    /* JADX INFO: renamed from: S0, reason: collision with root package name */
    public long areaParentId;

    /* JADX INFO: renamed from: T0, reason: collision with root package name */
    public String areaTitle = "";

    @Override // com.xx.blbl.ui.fragment.b, com.xx.blbl.ui.j
    public final void onRetryLoad() {
        if (getSession().isSignedIn) {
            reloadFirstPage();
            return;
        }
        MainActivity host = this.hostActivity;
        if (host != null) {
            host.openSignIn();
        }
    }

    @Override // com.xx.blbl.ui.j
    public final boolean showTopBar() {
        return true;
    }

    @Override // com.xx.blbl.ui.fragment.b, com.xx.blbl.ui.j
    public final void bindContentView(View view) {
        super.bindContentView(view);
        setTitle(this.areaTitle);
        setHasMorePages(false);
    }

    @Override // com.xx.blbl.ui.fragment.b
    public final com.xx.blbl.ui.BaseListAdapter createAdapter() {
        SeriesCardAdapter adapter = new SeriesCardAdapter(2);
        this.roomAdapter = adapter;
        return adapter;
    }

    @Override // com.xx.blbl.ui.fragment.b
    public final void loadPage(int page) {
        this.isLoadingMore = true;
        this.network.getValue().getLiveCategoryDetailList(
                this.areaId, this.areaParentId, page, new Callback(this, page));
    }

    @Override // com.xx.blbl.ui.j, androidx.fragment.app.Fragment
    public final void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        Bundle arguments = getArguments();
        if (arguments == null) {
            return;
        }
        this.areaId = arguments.getLong("areaId");
        this.areaParentId = arguments.getLong("areaParentId");
        this.areaTitle = String.valueOf(arguments.getString("title"));
    }

    /**
     * Shipped {@code C3.a} default branch (case {@code 20}).
     *
     * <p>{@code page} is the request page, so {@code 1} is the replace case and
     * anything later appends. The first page controls the load-more footer with
     * the shipped page size of twenty; later pages always keep it enabled.</p>
     */
    private static final class Callback
            implements NetResultCallback<BaseResponse<LiveCategoryDetailListWrapper>> {

        private final LiveCategoryDetailFragment page;
        private final int index;

        Callback(LiveCategoryDetailFragment page, int index) {
            this.page = page;
            this.index = index;
        }

        @Override // com.xx.blbl.network.NetResultCallback
        public void onFailure(Throwable th) {
            LiveCategoryDetailFragment target = this.page;
            target.isLoadingMore = false;
            target.setLoading(false);
            if (this.index == 1) {
                target.showError(th != null ? th.getMessage() : null);
            }
        }

        @Override // com.xx.blbl.network.NetResultCallback
        public void onResponse(BaseResponse<LiveCategoryDetailListWrapper> response) {
            LiveCategoryDetailFragment target = this.page;
            target.isLoadingMore = false;
            target.setLoading(false);

            if (response == null || response.getCode() != 0) {
                com.xx.blbl.playback.diagnostics.AppFileLog.warn("LIVE",
                        "SUBCAT_ERR page=" + this.index
                                + " code=" + (response != null ? response.getCode() : -999));
                if (this.index == 1) {
                    target.showError(response != null ? response.getMessage() : null);
                }
                return;
            }

            LiveCategoryDetailListWrapper wrapper = response.getData();
            List<LiveRoomItem> list = wrapper != null ? wrapper.getList() : null;
            com.xx.blbl.playback.diagnostics.AppFileLog.info("LIVE",
                    "SUBCAT_OK page=" + this.index
                            + " items=" + (list != null ? list.size() : 0)
                            + " count=" + (wrapper != null ? wrapper.getCount() : 0));
            if (list == null || list.isEmpty()) {
                if (this.index == 1) {
                    target.showEmpty();
                } else {
                    target.setHasMorePages(false);
                }
                return;
            }

            int totalCount = wrapper.getCount();
            boolean hasMore = totalCount > 0
                    ? this.index * 20 < totalCount
                    : (wrapper.getHas_more() == 1 || list.size() >= 20);

            target.showContent();
            if (this.index != 1) {
                target.setHasMorePages(hasMore);
                SeriesCardAdapter adapter = target.roomAdapter;
                if (adapter != null) {
                    adapter.appendItems(list);
                }
                return;
            }

            target.setHasMorePages(hasMore);
            SeriesCardAdapter adapter = target.roomAdapter;
            if (adapter != null) {
                adapter.replaceItems(list);
            }
            RecyclerView recyclerView = target.recyclerView;
            if (recyclerView != null) {
                recyclerView.requestFocus();
            }
        }
    }
}
