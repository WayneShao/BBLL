package com.xx.blbl.ui.fragment.main;

import android.view.View;
import androidx.fragment.app.FragmentManager;
import androidx.viewpager.widget.ViewPager;
import com.google.android.material.tabs.TabLayout;
import com.xx.blbl.AppController;
import com.xx.blbl.model.CategoryModel;
import java.util.ArrayList;

/* JADX INFO: loaded from: classes.dex */
public final class HomeTabFragment extends com.xx.blbl.ui.fragment.BaseTabFragment {

    /* JADX INFO: renamed from: G0, reason: collision with root package name */
    public TabLayout tabLayout;

    /* JADX INFO: renamed from: H0, reason: collision with root package name */
    public ViewPager viewPager;

    /* JADX INFO: renamed from: I0, reason: collision with root package name */
    public com.xx.blbl.ui.adapter.MainTabPagerAdapter pagerAdapter;
    public final int defaultTabOffset = -1;

    @Override // com.xx.blbl.ui.j
    public final int contentLayoutRes() {
        return com.xx.blbl.R.layout.fragment_home;
    }

    @Override // com.xx.blbl.ui.j
    public final void bindContentView(View view) {
        this.tabLayout = (TabLayout) view.findViewById(com.xx.blbl.R.id.tabLayout);
        this.viewPager = (ViewPager) view.findViewById(com.xx.blbl.R.id.viewPager);
        FragmentManager qI = getChildFragmentManager();
        com.xx.blbl.ui.adapter.MainTabPagerAdapter aVar = new com.xx.blbl.ui.adapter.MainTabPagerAdapter(qI, 1);
        aVar.pageModels = new ArrayList();
        this.pagerAdapter = aVar;
        ViewPager viewPager = this.viewPager;
        if (viewPager != null) {
            viewPager.setAdapter(aVar);
        }
        ViewPager viewPager2 = this.viewPager;
        int i4 = 1;
        if (viewPager2 != null) {
            viewPager2.setOffscreenPageLimit(1);
        }
        TabLayout tabLayout = this.tabLayout;
        if (tabLayout != null) {
            tabLayout.setupWithViewPager(this.viewPager);
        }
        ArrayList arrayList = new ArrayList();
        String strN = getString(com.xx.blbl.R.string.recommend);
        arrayList.add(new CategoryModel(0, strN));
        String strN2 = getString(com.xx.blbl.R.string.hot);
        arrayList.add(new CategoryModel(1, strN2));
        String strN3 = getString(com.xx.blbl.R.string.animation);
        arrayList.add(new CategoryModel(2, strN3));
        String strN4 = getString(com.xx.blbl.R.string.film_and_television);
        arrayList.add(new CategoryModel(3, strN4));
        com.xx.blbl.ui.adapter.MainTabPagerAdapter aVar2 = this.pagerAdapter;
        if (aVar2 != null) {
            ArrayList arrayList2 = aVar2.pageModels;
            arrayList2.clear();
            arrayList2.addAll(arrayList);
            aVar2.refreshPages();
        }
        try {
            if (AppController.accessor.get().getSharedPreferences("BLBL", 0).getInt("defaultStartPage", 1) == 0) {
                i4 = 0;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        int i7 = this.defaultTabOffset;
        if (i7 != -1) {
            i4 = i7;
        }
        ViewPager viewPager3 = this.viewPager;
        if (viewPager3 != null) {
            viewPager3.setCurrentItem(i4);
        }
        TabLayout tabLayout2 = this.tabLayout;
        if (tabLayout2 != null) {
            tabLayout2.addOnTabSelectedListener(new MainTabSelectedListener(0));
        }
    }

    @Override // com.xx.blbl.ui.j, androidx.fragment.app.Fragment
    public final void onDestroyView() {
        com.xx.blbl.ui.adapter.MainTabPagerAdapter aVar = this.pagerAdapter;
        if (aVar != null) {
            aVar.pageModels.clear();
            aVar.refreshPages();
        }
        ViewPager viewPager = this.viewPager;
        if (viewPager != null) {
            viewPager.setAdapter(null);
        }
        super.onDestroyView();
        this.tabLayout = null;
        this.pagerAdapter = null;
        this.viewPager = null;
    }
}
