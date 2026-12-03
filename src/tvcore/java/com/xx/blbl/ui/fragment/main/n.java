package com.xx.blbl.ui.fragment.main;

import android.view.View;
import androidx.fragment.app.FragmentManager;
import androidx.viewpager.widget.ViewPager;
import com.google.android.material.tabs.TabLayout;
import com.xx.blbl.AppController;
import com.xx.blbl.model.CategoryModel;
import java.util.ArrayList;

/* JADX INFO: loaded from: classes.dex */
public final class n extends com.xx.blbl.ui.fragment.BaseTabFragment {

    /* JADX INFO: renamed from: G0, reason: collision with root package name */
    public TabLayout G0;

    /* JADX INFO: renamed from: H0, reason: collision with root package name */
    public ViewPager H0;

    /* JADX INFO: renamed from: I0, reason: collision with root package name */
    public com.xx.blbl.ui.adapter.MainTabPagerAdapter I0;
    public final int J0 = -1;

    @Override // com.xx.blbl.ui.j
    public final int contentLayoutRes() {
        return com.xx.blbl.R.layout.fragment_home;
    }

    @Override // com.xx.blbl.ui.j
    public final void bindContentView(View view) {
        this.G0 = (TabLayout) view.findViewById(com.xx.blbl.R.id.tabLayout);
        this.H0 = (ViewPager) view.findViewById(com.xx.blbl.R.id.viewPager);
        FragmentManager qI = getChildFragmentManager();
        com.xx.blbl.ui.adapter.MainTabPagerAdapter aVar = new com.xx.blbl.ui.adapter.MainTabPagerAdapter(qI, 1);
        aVar.pageModels = new ArrayList();
        this.I0 = aVar;
        ViewPager viewPager = this.H0;
        if (viewPager != null) {
            viewPager.setAdapter(aVar);
        }
        ViewPager viewPager2 = this.H0;
        int i4 = 1;
        if (viewPager2 != null) {
            viewPager2.setOffscreenPageLimit(1);
        }
        TabLayout tabLayout = this.G0;
        if (tabLayout != null) {
            tabLayout.setupWithViewPager(this.H0);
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
        com.xx.blbl.ui.adapter.MainTabPagerAdapter aVar2 = this.I0;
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
        int i7 = this.J0;
        if (i7 != -1) {
            i4 = i7;
        }
        ViewPager viewPager3 = this.H0;
        if (viewPager3 != null) {
            viewPager3.setCurrentItem(i4);
        }
        TabLayout tabLayout2 = this.G0;
        if (tabLayout2 != null) {
            tabLayout2.addOnTabSelectedListener(new m(0));
        }
    }

    @Override // com.xx.blbl.ui.j, androidx.fragment.app.Fragment
    public final void onDestroyView() {
        com.xx.blbl.ui.adapter.MainTabPagerAdapter aVar = this.I0;
        if (aVar != null) {
            aVar.pageModels.clear();
            aVar.refreshPages();
        }
        ViewPager viewPager = this.H0;
        if (viewPager != null) {
            viewPager.setAdapter(null);
        }
        super.onDestroyView();
        this.G0 = null;
        this.I0 = null;
        this.H0 = null;
    }
}
