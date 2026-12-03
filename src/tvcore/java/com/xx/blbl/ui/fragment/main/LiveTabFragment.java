package com.xx.blbl.ui.fragment.main;

import android.view.View;
import androidx.fragment.app.FragmentManager;
import androidx.viewpager.widget.ViewPager;
import com.google.android.material.tabs.TabLayout;
import com.xx.blbl.model.live.LiveAreaCategoryParent;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.network.response.BaseResponse;
import java.util.ArrayList;
import java.util.List;
import kotlin.Lazy;
import org.koin.java.KoinJavaComponent;

/* JADX INFO: loaded from: classes.dex */
public final class LiveTabFragment extends com.xx.blbl.ui.fragment.BaseTabFragment {

    private final Lazy<NetworkManager> network = KoinJavaComponent.inject(NetworkManager.class, null, null);

    /* JADX INFO: renamed from: H0, reason: collision with root package name */
    public TabLayout tabLayout;

    /* JADX INFO: renamed from: I0, reason: collision with root package name */
    public ViewPager viewPager;
    public com.xx.blbl.ui.adapter.MainTabPagerAdapter pagerAdapter;

    @Override // com.xx.blbl.ui.j
    public final int contentLayoutRes() {
        return com.xx.blbl.R.layout.fragment_category;
    }

    @Override // com.xx.blbl.ui.j
    public final void bindContentView(View view) {
        this.tabLayout = (TabLayout) view.findViewById(com.xx.blbl.R.id.tabLayout);
        this.viewPager = (ViewPager) view.findViewById(com.xx.blbl.R.id.viewPager);
        FragmentManager qI = getChildFragmentManager();
        com.xx.blbl.ui.adapter.MainTabPagerAdapter aVar = new com.xx.blbl.ui.adapter.MainTabPagerAdapter(qI, 2);
        aVar.pageModels = new ArrayList();
        this.pagerAdapter = aVar;
        ViewPager viewPager = this.viewPager;
        if (viewPager != null) {
            viewPager.setAdapter(aVar);
        }
        TabLayout tabLayout = this.tabLayout;
        if (tabLayout != null) {
            tabLayout.setupWithViewPager(this.viewPager);
        }
        ViewPager viewPager2 = this.viewPager;
        if (viewPager2 != null) {
            viewPager2.setOffscreenPageLimit(1);
        }
        List<LiveAreaCategoryParent> categories = new ArrayList<>();
        LiveAreaCategoryParent recommended = new LiveAreaCategoryParent();
        recommended.setName(getString(com.xx.blbl.R.string.recommend));
        categories.add(recommended);
        setLoading(true);
        network.getValue().getLiveArea(new NetResultCallback<BaseResponse<List<LiveAreaCategoryParent>>>() {
            @Override public void onResponse(BaseResponse<List<LiveAreaCategoryParent>> response) {
                setLoading(false);
                if (response != null && response.getData() != null) {
                    categories.addAll(response.getData());
                }
                com.xx.blbl.ui.adapter.MainTabPagerAdapter pager = pagerAdapter;
                if (pager != null) {
                    pager.pageModels.clear();
                    pager.pageModels.addAll(categories);
                    pager.notifyDataSetChanged();
                }
            }

            @Override public void onFailure(Throwable failure) {
                setLoading(false);
                showError(failure == null ? null : failure.getMessage());
            }
        });
        TabLayout tabLayout2 = this.tabLayout;
        if (tabLayout2 != null) {
            tabLayout2.addOnTabSelectedListener(new MainTabSelectedListener(1));
        }
    }
}
