package com.xx.blbl.ui.fragment.live;

import android.view.View;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.ui.BaseFragment;
import com.xx.blbl.ui.adapter.live.LiveHomeLaneAdapter;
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

    private final Lazy<NetworkManager> network = KoinJavaComponent.inject(NetworkManager.class, null, null);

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
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public final void onMessageEvent(String str) {
        if ((Intrinsics.areEqual(str, "clickTab3")
                || Intrinsics.areEqual(str, "clickLiveTopTab0")
                || Intrinsics.areEqual(str, "keyMenuPress")) && !isHidden()) {
            setLoading(true);
            network.getValue().getLiveList(new LiveListReloadCallback(this, 26));
        }
    }
}
