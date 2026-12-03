package com.xx.blbl.ui.fragment.main;

import android.text.TextUtils;
import android.view.View;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.fragment.app.FragmentManager;
import androidx.viewpager.widget.ViewPager;
import com.google.android.material.tabs.TabLayout;
import com.xx.blbl.AppController;
import com.xx.blbl.model.CategoryModel;
import com.xx.blbl.ui.MainActivity;
import com.xx.blbl.ui.view.AccountAvatar;
import com.xx.blbl.ui.view.AccountDialog;
import java.util.ArrayList;
import kotlin.Lazy;
import kotlin.jvm.internal.Intrinsics;
import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;
import org.koin.java.KoinJavaComponent;

/* JADX INFO: loaded from: classes.dex */
public final class MeTabFragment extends com.xx.blbl.ui.fragment.BaseTabFragment implements View.OnClickListener {

    /* JADX INFO: renamed from: G0, reason: collision with root package name */
    public AppCompatImageView avatarImageView;

    /* JADX INFO: renamed from: H0, reason: collision with root package name */
    public final Lazy<com.xx.blbl.session.SessionState> session = KoinJavaComponent.inject(com.xx.blbl.session.SessionState.class, null, null);

    /* JADX INFO: renamed from: I0, reason: collision with root package name */
    public TabLayout tabLayout;
    public ViewPager viewPager;

    /* JADX INFO: renamed from: K0, reason: collision with root package name */
    public com.xx.blbl.ui.adapter.MainTabPagerAdapter pagerAdapter;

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
        return com.xx.blbl.R.layout.fragment_me;
    }

    @Override // com.xx.blbl.ui.j
    public final void bindContentView(View view) {
        AppCompatImageView appCompatImageView = (AppCompatImageView) view.findViewById(com.xx.blbl.R.id.image_avatar);
        this.avatarImageView = appCompatImageView;
        if (appCompatImageView != null) {
            appCompatImageView.setOnClickListener(this);
        }
        this.tabLayout = (TabLayout) view.findViewById(com.xx.blbl.R.id.tabLayout);
        this.viewPager = (ViewPager) view.findViewById(com.xx.blbl.R.id.viewPager);
        FragmentManager qI = getChildFragmentManager();
        com.xx.blbl.ui.adapter.MainTabPagerAdapter aVar = new com.xx.blbl.ui.adapter.MainTabPagerAdapter(qI, 3);
        aVar.pageModels = new ArrayList();
        this.pagerAdapter = aVar;
        ViewPager viewPager = this.viewPager;
        if (viewPager != null) {
            viewPager.setAdapter(aVar);
        }
        ViewPager viewPager2 = this.viewPager;
        if (viewPager2 != null) {
            viewPager2.setOffscreenPageLimit(1);
        }
        TabLayout tabLayout = this.tabLayout;
        if (tabLayout != null) {
            tabLayout.setupWithViewPager(this.viewPager);
        }
        refreshAvatar();
        ArrayList arrayList = new ArrayList();
        String strN = getString(com.xx.blbl.R.string.history);
        int i4 = 0;
        arrayList.add(new CategoryModel(0, strN));
        String strN2 = getString(com.xx.blbl.R.string.collection);
        arrayList.add(new CategoryModel(1, strN2));
        String strN3 = getString(com.xx.blbl.R.string.following_animation);
        arrayList.add(new CategoryModel(2, strN3));
        String strN4 = getString(com.xx.blbl.R.string.following_series);
        arrayList.add(new CategoryModel(3, strN4));
        String strN5 = getString(com.xx.blbl.R.string.later_watch);
        arrayList.add(new CategoryModel(4, strN5));
        com.xx.blbl.ui.adapter.MainTabPagerAdapter aVar2 = this.pagerAdapter;
        if (aVar2 != null) {
            ArrayList arrayList2 = aVar2.pageModels;
            arrayList2.clear();
            arrayList2.addAll(arrayList);
            aVar2.refreshPages();
        }
        try {
            int i7 = AppController.accessor.get().getSharedPreferences("BLBL", 0).getInt("defaultStartPage", 1) - 4;
            if (i7 >= 0) {
                i4 = i7;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        ViewPager viewPager3 = this.viewPager;
        if (viewPager3 != null) {
            viewPager3.setCurrentItem(i4);
        }
        TabLayout tabLayout2 = this.tabLayout;
        if (tabLayout2 != null) {
            tabLayout2.addOnTabSelectedListener(new MainTabSelectedListener(2));
        }
    }

    public final void refreshAvatar() {
        AppCompatImageView appCompatImageView = this.avatarImageView;
        if (appCompatImageView == null) {
            return;
        }
        com.xx.blbl.session.SessionState session = this.session.getValue();
        if (!session.isSignedIn) {
            AccountAvatar.loadDefault(appCompatImageView);
            return;
        }
        String str = session.avatarUrl;
        if (TextUtils.isEmpty(str)) {
            return;
        }
        AccountAvatar.load(str, appCompatImageView, AccountAvatar.SIZE_RAIL);
    }

    @Override // android.view.View.OnClickListener
    public final void onClick(View view) {
        if (view != null && view.equals(this.avatarImageView)) {
            if (this.session.getValue().isSignedIn) {
                AccountDialog.show(view.getContext());
            } else {
                MainActivity mainActivity = this.hostActivity;
                if (mainActivity != null) {
                    mainActivity.openSignIn();
                }
            }
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public final void onMessageEvent(String str) {
        if (Intrinsics.areEqual(str, "signIn") || Intrinsics.areEqual(str, "updateUserInfo")) {
            refreshAvatar();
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
        this.avatarImageView = null;
    }
}
