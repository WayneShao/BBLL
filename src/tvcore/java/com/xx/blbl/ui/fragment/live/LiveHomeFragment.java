package com.xx.blbl.ui.fragment.live;

import android.view.View;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.live.LiveRoomItem;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.network.response.LiveFollowingResponse;
import com.xx.blbl.player.live.LivePlayInfoParser;
import com.xx.blbl.session.SessionState;
import com.xx.blbl.ui.BaseFragment;
import com.xx.blbl.ui.adapter.live.LiveHomeLaneAdapter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import kotlin.Lazy;
import kotlin.jvm.internal.Intrinsics;
import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;
import org.koin.java.KoinJavaComponent;

/**
 * First page of the "live" tab.
 *
 * <p>Direct port of the shipped {@code n5.d}: a vertical list of horizontal
 * live lanes ({@link a}), reloaded from {@link NetworkManager#getLiveList}
 * whenever the page is created or the tab is (re)selected. The tab
 * notifications are the same strings the rest of the app posts:
 * {@code clickTab3}, {@code clickLiveTopTab0} and {@code keyMenuPress}.</p>
 *
 * <p>The shipped body gates the reload on {@code !isHidden()} (R8 renamed
 * {@code Fragment.isHidden()} to {@code r()}), so a page that is still hidden
 * does not fire a request.</p>
 */
public final class LiveHomeFragment extends BaseFragment {

    /* JADX INFO: renamed from: G0, reason: collision with root package name */
    public RecyclerView recyclerView;

    /* JADX INFO: renamed from: H0, reason: collision with root package name */
    public LiveHomeLaneAdapter laneAdapter;

    private static final int MAX_FOLLOWING_PAGES = 5;
    private static final int FOLLOWING_PAGE_SIZE = 20;

    private final Lazy<NetworkManager> network = KoinJavaComponent.inject(NetworkManager.class, null, null);
    private final SessionState session = KoinJavaComponent.get(SessionState.class);
    private int followingGeneration;

    @Override // androidx.fragment.app.Fragment
    public final void onStart() {
        super.onStart();
        EventBus.getDefault().register(this);
    }

    @Override // androidx.fragment.app.Fragment
    public final void onStop() {
        super.onStop();
        EventBus.getDefault().unregister(this);
    }

    @Override // com.xx.blbl.ui.j
    public final int contentLayoutRes() {
        return R.layout.fragment_base_list;
    }

    @Override // com.xx.blbl.ui.j
    public final void bindContentView(View view) {
        RecyclerView recyclerView = (RecyclerView) view.findViewById(R.id.recyclerView);
        this.recyclerView = recyclerView;
        if (recyclerView != null) {
            recyclerView.setLayoutManager(new LinearLayoutManager(view.getContext()));
        }
        LiveHomeLaneAdapter aVar = new LiveHomeLaneAdapter();
        this.laneAdapter = aVar;
        RecyclerView recyclerView2 = this.recyclerView;
        if (recyclerView2 != null) {
            recyclerView2.setAdapter(aVar);
        }
        setLoading(true);
        network.getValue().getLiveList(new LiveListReloadCallback(this, 26));
        refreshFollowingLive();
    }

    @Override
    public final void onDestroyView() {
        this.followingGeneration++;
        super.onDestroyView();
    }

    private void refreshFollowingLive() {
        final int generation = ++this.followingGeneration;
        if (this.session == null || !this.session.isSignedIn) {
            if (this.laneAdapter != null) {
                this.laneAdapter.setFollowingRooms(null);
            }
            return;
        }
        loadFollowingPage(generation, 1, new ArrayList<LiveRoomItem>(), new HashSet<Long>());
    }

    private void loadFollowingPage(final int generation, final int page,
            final List<LiveRoomItem> collected, final Set<Long> seenRoomIds) {
        network.getValue().getLiveFollowing(page, FOLLOWING_PAGE_SIZE,
                new NetResultCallback<BaseResponse<LiveFollowingResponse>>() {
                    @Override
                    public void onFailure(Throwable th) {
                        // Optional lane: leave main live list intact.
                    }

                    @Override
                    public void onResponse(BaseResponse<LiveFollowingResponse> response) {
                        if (generation != followingGeneration || !isAdded()
                                || session == null || !session.isSignedIn) {
                            return;
                        }
                        LiveFollowingResponse data = response != null && response.getCode() == 0
                                ? response.getData() : null;
                        if (data == null) {
                            if (page == 1 && laneAdapter != null) {
                                laneAdapter.setFollowingRooms(null);
                            }
                            return;
                        }
                        List<LiveRoomItem> pageRooms = LivePlayInfoParser.toFollowingLiveRooms(
                                data.getList(), seenRoomIds);
                        collected.addAll(pageRooms);
                        if (laneAdapter != null) {
                            laneAdapter.setFollowingRooms(collected.isEmpty()
                                    ? null : new ArrayList<LiveRoomItem>(collected));
                        }
                        int totalPage = data.getTotalPage();
                        if (page < totalPage && page < MAX_FOLLOWING_PAGES
                                && !data.getList().isEmpty()) {
                            loadFollowingPage(generation, page + 1, collected, seenRoomIds);
                        }
                    }
                });
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public final void onMessageEvent(String str) {
        if ((Intrinsics.areEqual(str, "clickTab3")
                || Intrinsics.areEqual(str, "clickLiveTopTab0")
                || Intrinsics.areEqual(str, "keyMenuPress")) && !isHidden()) {
            setLoading(true);
            network.getValue().getLiveList(new LiveListReloadCallback(this, 26));
            refreshFollowingLive();
        }
    }
}
