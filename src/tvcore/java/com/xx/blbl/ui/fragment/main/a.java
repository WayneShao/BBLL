package com.xx.blbl.ui.fragment.main;

import android.view.View;
import androidx.fragment.app.FragmentManager;
import androidx.viewpager.widget.ViewPager;
import com.google.android.material.tabs.TabLayout;
import com.xx.blbl.model.CategoryModel;
import java.util.ArrayList;

/* JADX INFO: renamed from: com.xx.blbl.ui.fragment.main.a, reason: case insensitive filesystem */
/* JADX INFO: loaded from: classes.dex */
public final class a extends com.xx.blbl.ui.fragment.BaseTabFragment {

    /* JADX INFO: renamed from: G0, reason: collision with root package name */
    public TabLayout G0;

    /* JADX INFO: renamed from: H0, reason: collision with root package name */
    public ViewPager H0;

    /* JADX INFO: renamed from: I0, reason: collision with root package name */
    public com.xx.blbl.ui.adapter.MainTabPagerAdapter I0;

    @Override // com.xx.blbl.ui.j
    public final int contentLayoutRes() {
        return com.xx.blbl.R.layout.fragment_category;
    }

    @Override // com.xx.blbl.ui.j
    public final void bindContentView(View view) {
        this.G0 = (TabLayout) view.findViewById(com.xx.blbl.R.id.tabLayout);
        this.H0 = (ViewPager) view.findViewById(com.xx.blbl.R.id.viewPager);
        FragmentManager qI = getChildFragmentManager();
        com.xx.blbl.ui.adapter.MainTabPagerAdapter aVar = new com.xx.blbl.ui.adapter.MainTabPagerAdapter(qI, 0);
        aVar.pageModels = new ArrayList();
        this.I0 = aVar;
        ViewPager viewPager = this.H0;
        if (viewPager != null) {
            viewPager.setAdapter(aVar);
        }
        TabLayout tabLayout = this.G0;
        if (tabLayout != null) {
            tabLayout.setupWithViewPager(this.H0);
        }
        ViewPager viewPager2 = this.H0;
        if (viewPager2 != null) {
            viewPager2.setOffscreenPageLimit(1);
        }
        ArrayList arrayList = new ArrayList();
        String strN = getString(com.xx.blbl.R.string.allWeb);
        arrayList.add(new CategoryModel(0, strN));
        String strN2 = getString(com.xx.blbl.R.string.cartoon);
        arrayList.add(new CategoryModel(1005, strN2));
        String strN3 = getString(com.xx.blbl.R.string.music);
        arrayList.add(new CategoryModel(1003, strN3));
        String strN4 = getString(com.xx.blbl.R.string.dance);
        arrayList.add(new CategoryModel(1004, strN4));
        String strN5 = getString(com.xx.blbl.R.string.game);
        arrayList.add(new CategoryModel(1008, strN5));
        String strN6 = getString(com.xx.blbl.R.string.knowledge);
        arrayList.add(new CategoryModel(1010, strN6));
        String strN7 = getString(com.xx.blbl.R.string.science);
        arrayList.add(new CategoryModel(1012, strN7));
        String strN8 = getString(com.xx.blbl.R.string.sport);
        arrayList.add(new CategoryModel(1018, strN8));
        String strN9 = getString(com.xx.blbl.R.string.auto);
        arrayList.add(new CategoryModel(1013, strN9));
        String strN10 = getString(com.xx.blbl.R.string.lifestyle);
        arrayList.add(new CategoryModel(160, strN10));
        String strN11 = getString(com.xx.blbl.R.string.food);
        arrayList.add(new CategoryModel(1020, strN11));
        String strN12 = getString(com.xx.blbl.R.string.pet);
        arrayList.add(new CategoryModel(1024, strN12));
        String strN13 = getString(com.xx.blbl.R.string.kichiku);
        arrayList.add(new CategoryModel(1007, strN13));
        String strN14 = getString(com.xx.blbl.R.string.fashion);
        arrayList.add(new CategoryModel(1014, strN14));
        String strN15 = getString(com.xx.blbl.R.string.entainment);
        arrayList.add(new CategoryModel(5, strN15));
        String strN16 = getString(com.xx.blbl.R.string.film_and_television);
        arrayList.add(new CategoryModel(1001, strN16));
        String strN17 = getString(com.xx.blbl.R.string.documentary);
        arrayList.add(new CategoryModel(177, strN17));
        String strN18 = getString(com.xx.blbl.R.string.movie);
        arrayList.add(new CategoryModel(23, strN18));
        String strN19 = getString(com.xx.blbl.R.string.series);
        arrayList.add(new CategoryModel(11, strN19));
        com.xx.blbl.ui.adapter.MainTabPagerAdapter aVar2 = this.I0;
        if (aVar2 != null) {
            ArrayList arrayList2 = aVar2.pageModels;
            arrayList2.clear();
            arrayList2.addAll(arrayList);
            aVar2.refreshPages();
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
            viewPager.removeAllViews();
        }
        ViewPager viewPager2 = this.H0;
        if (viewPager2 != null) {
            viewPager2.setAdapter(null);
        }
        super.onDestroyView();
        this.G0 = null;
        this.I0 = null;
        this.H0 = null;
    }
}
