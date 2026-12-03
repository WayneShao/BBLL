package com.xx.blbl.ui.fragment.detail;

import android.content.Context;
import android.os.Bundle;
import android.view.View;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.network.response.UserDynamicResponse;
import com.xx.blbl.ui.adapter.video.ItemFocus;
import com.xx.blbl.ui.view.InAppToast;
import com.xx.blbl.ui.view.WrapContentGirdLayoutManager;
import java.util.ArrayList;
import java.util.List;
import kotlin.Lazy;
import org.koin.java.KoinJavaComponent;

/**
 * User-space detail page: a grid of the user's published videos headed by the
 * {@code cell_user_space_top} banner row.
 *
 * <p>Direct port of the shipped class. The grid uses the shipped
 * {@link WrapContentGirdLayoutManager} with four spans where only the header
 * row (position 0) takes the full width. Scrolling near the end loads the next
 * page of the user dynamic feed through {@code getUserDynamic}; the first page
 * replaces the list, later pages append.</p>
 */
public final class UserSpaceFragment extends com.xx.blbl.ui.BaseFragment {

    /** Shipped {@code G0}: the network manager, resolved from Koin. */
    public final Lazy<NetworkManager> networkManager = KoinJavaComponent.inject(NetworkManager.class, null, null);

    /** Shipped {@code H0}: the video grid. */
    public RecyclerView recyclerView;

    /** Shipped {@code I0}: the header + video adapter. */
    public com.xx.blbl.ui.adapter.user.UserSpaceVideoAdapter videoAdapter;

    /** Shipped {@code J0}: the four-span grid layout manager. */
    public WrapContentGirdLayoutManager layoutManager;

    /** Shipped {@code K0}: the user id of the page. */
    public String userMid = "";

    /** Shipped {@code L0}: the user name shown in the header. */
    public String userName = "";

    /** Shipped {@code M0}: the avatar shown in the header. */
    public String userAvatar = "";

    /** Shipped {@code N0}: the page number, 1-based. */
    public int currentPage = 1;

    /** Shipped {@code O0}: false once the feed reported no more items. */
    public boolean hasMorePages;

    /** Shipped {@code P0}: the item count read on the last scroll event. */
    public int totalItemCount;

    /** Shipped {@code Q0}: the scroll threshold of the next page. */
    public final int loadMoreThreshold = 12;

    /** Shipped {@code R0}: true while a page request is in flight. */
    public boolean isLoadingMore;

    @Override // androidx.fragment.app.Fragment
    public void onHiddenChanged(boolean hidden) {
        com.xx.blbl.ui.adapter.user.UserSpaceVideoAdapter adapter;
        View view;
        if (!hidden && (adapter = this.videoAdapter) != null && (view = adapter.lastFocusedView) != null) {
            view.requestFocus();
        }
    }

    @Override // com.xx.blbl.ui.j
    public int contentLayoutRes() {
        return R.layout.fragment_series_detail;
    }

    @Override // com.xx.blbl.ui.j
    public void bindContentView(View view) {
        AppCompatImageView back = view.findViewById(R.id.button_back_1);
        if (back != null) {
            back.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (UserSpaceFragment.this.hostActivity != null) {
                        UserSpaceFragment.this.hostActivity.onBackPressed();
                    }
                }
            });
        }
        this.recyclerView = view.findViewById(R.id.recyclerView);
        WrapContentGirdLayoutManager layoutManager =
                new WrapContentGirdLayoutManager(view.getContext(), 4);
        this.layoutManager = layoutManager;
        layoutManager.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override
            public int getSpanSize(int position) {
                return position == 0 ? 4 : 1;
            }
        });
        RecyclerView grid = this.recyclerView;
        if (grid != null) {
            grid.setLayoutManager(this.layoutManager);
        }
        com.xx.blbl.ui.adapter.user.UserSpaceVideoAdapter adapter = new com.xx.blbl.ui.adapter.user.UserSpaceVideoAdapter();
        this.videoAdapter = adapter;
        RecyclerView grid2 = this.recyclerView;
        if (grid2 != null) {
            grid2.setAdapter(adapter);
        }
        com.xx.blbl.ui.adapter.user.UserSpaceVideoAdapter adapter2 = this.videoAdapter;
        if (adapter2 != null) {
            adapter2.userMid = this.userMid;
            adapter2.userName = this.userName;
            adapter2.userAvatar = this.userAvatar;
            adapter2.notifyItemChanged(0);
        }
        RecyclerView grid3 = this.recyclerView;
        if (grid3 != null) {
            grid3.addOnScrollListener(new RecyclerView.OnScrollListener() {
                @Override
                public void onScrolled(RecyclerView recyclerView, int dx, int dy) {
                    WrapContentGirdLayoutManager manager = UserSpaceFragment.this.layoutManager;
                    if (manager == null) {
                        return;
                    }
                    UserSpaceFragment.this.totalItemCount = manager.getItemCount();
                    int lastVisible = manager.findLastVisibleItemPosition();
                    if (!UserSpaceFragment.this.isLoadingMore && UserSpaceFragment.this.totalItemCount <= lastVisible + UserSpaceFragment.this.loadMoreThreshold && UserSpaceFragment.this.hasMorePages) {
                        UserSpaceFragment.this.currentPage++;
                        UserSpaceFragment.this.loadDynamicPage();
                    }
                }
            });
        }
        RecyclerView grid4 = this.recyclerView;
        if (grid4 != null) {
            grid4.post(new Runnable() {
                @Override
                public void run() {
                    UserSpaceFragment.this.currentPage = 1;
                    UserSpaceFragment.this.loadDynamicPage();
                }
            });
        }
        com.xx.blbl.ui.adapter.user.UserSpaceVideoAdapter adapter3 = this.videoAdapter;
        if (adapter3 == null) {
            return;
        }
        adapter3.itemFocusListener = new ItemFocus() {
            @Override
            public void onFocus(View focused, int position) {
                if (!"follow".equals(focused != null ? focused.getTag() : null)) {
                    return;
                }
                if (UserSpaceFragment.this.recyclerView != null) {
                    UserSpaceFragment.this.recyclerView.smoothScrollToPosition(0);
                }
            }
        };
    }

    /** Loads the page {@link #N0} of the user dynamic feed. */
    public void loadDynamicPage() {
        this.isLoadingMore = true;
        if (this.currentPage == 1) {
            setLoading(true);
        }
        this.networkManager.getValue().getUserDynamic(this.userMid, this.currentPage, 20,
                new NetResultCallback<BaseResponse<UserDynamicResponse>>() {
                    @Override
                    public void onFailure(Throwable throwable) {
                        Context context = UserSpaceFragment.this.getContext();
                        if (context != null) {
                            InAppToast.show(context,
                                    String.valueOf(throwable != null ? throwable.getMessage() : null), 0);
                        }
                        UserSpaceFragment.this.isLoadingMore = false;
                        UserSpaceFragment.this.setLoading(false);
                    }

                    @Override
                    public void onResponse(BaseResponse<UserDynamicResponse> response) {
                        UserDynamicResponse data = response != null ? response.getData() : null;
                        List<VideoModel> archives = data != null ? data.getArchives() : null;
                        if (archives != null) {
                            if (archives.isEmpty()) {
                                UserSpaceFragment.this.hasMorePages = false;
                            } else if (UserSpaceFragment.this.currentPage == 1) {
                                UserSpaceFragment.this.hasMorePages = true;
                                com.xx.blbl.ui.adapter.user.UserSpaceVideoAdapter adapter = UserSpaceFragment.this.videoAdapter;
                                if (adapter != null) {
                                    adapter.lastFocusedView = null;
                                    ArrayList<VideoModel> items = adapter.items;
                                    int size = items.size();
                                    items.clear();
                                    adapter.notifyItemRangeRemoved(1, size + 1);
                                    items.addAll(archives);
                                    adapter.notifyItemRangeChanged(1, items.size() + 1);
                                }
                            } else {
                                com.xx.blbl.ui.adapter.user.UserSpaceVideoAdapter adapter = UserSpaceFragment.this.videoAdapter;
                                if (adapter != null) {
                                    ArrayList<VideoModel> items = adapter.items;
                                    int size = items.size();
                                    items.addAll(archives);
                                    if (archives.size() == 1) {
                                        adapter.notifyItemInserted(size + 1);
                                    } else {
                                        adapter.notifyItemRangeInserted(size + 1, items.size() + 1);
                                    }
                                }
                            }
                        }
                        UserSpaceFragment.this.isLoadingMore = false;
                        UserSpaceFragment.this.setLoading(false);
                    }
                });
    }

    @Override // com.xx.blbl.ui.j, androidx.fragment.app.Fragment
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Bundle arguments = getArguments();
        if (arguments != null) {
            String mid = arguments.getString("mid");
            if (mid != null) {
                this.userMid = mid;
            }
            String name = arguments.getString("name");
            if (name != null) {
                this.userName = name;
            }
            String avatar = arguments.getString("avatar");
            if (avatar != null) {
                this.userAvatar = avatar;
            }
        }
    }
}
