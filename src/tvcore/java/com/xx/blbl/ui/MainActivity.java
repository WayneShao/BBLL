package com.xx.blbl.ui;

import android.graphics.Point;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.AppCompatEditText;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.LinearLayoutCompat;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import androidx.recyclerview.widget.RecyclerView;
import com.microsoft.appcenter.analytics.Analytics;
import com.microsoft.appcenter.crashes.Crashes;
import com.xx.blbl.AppController;
import com.xx.blbl.analytics.AppAnalytics;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.update.AppUpdater;
import com.xx.blbl.ui.fragment.main.LegacySearchFragment;
import com.xx.blbl.ui.fragment.main.SearchFragment;
import com.xx.blbl.ui.fragment.main.RecentSearches;
import com.xx.blbl.ui.fragment.VideoPlayerFragment;
import com.xx.blbl.ui.view.TabBarView;
import java.io.PrintStream;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import kotlin.Lazy;
import kotlin.collections.CollectionsKt;
import kotlin.jvm.internal.Intrinsics;
import org.koin.java.KoinJavaComponent;
import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

/* JADX INFO: loaded from: classes.dex */
public final class MainActivity extends FragmentActivity {

    /* JADX INFO: renamed from: S, reason: collision with root package name */
    public TabBarView leftTabView;

    /* JADX INFO: renamed from: T, reason: collision with root package name */
    public View tabDivider;

    /* JADX INFO: renamed from: U, reason: collision with root package name */
    public final ArrayList<Fragment> tabFragments;

    /* JADX INFO: renamed from: V, reason: collision with root package name */
    public int currentTabIndex;

    /* JADX INFO: renamed from: W, reason: collision with root package name */
    public long lastBackPressTimeMs;

    /* JADX INFO: renamed from: X, reason: collision with root package name */
    public final Lazy<NetworkManager> networkManager;

    /* JADX INFO: renamed from: Y, reason: collision with root package name */
    private final Lazy<com.xx.blbl.session.SessionState> session;

    private int themePreference;

    /* JADX INFO: renamed from: a0, reason: collision with root package name */
    public final WeakReference<MainActivity> selfRef;

    private AppUpdater appUpdater;

    public MainActivity() {
        this.tabFragments = new ArrayList<>();
        this.networkManager = KoinJavaComponent.inject(NetworkManager.class, null, null);
        this.session = KoinJavaComponent.inject(com.xx.blbl.session.SessionState.class, null, null);
        this.themePreference = AppController.getInstance().getSharedPreferences("BLBL", MODE_PRIVATE).getInt("theme", 1);
        this.selfRef = new WeakReference<>(this);
    }

    /* JADX WARN: Type inference failed for: r0v0, types: [O5.c, java.lang.Object] */
    public final com.xx.blbl.session.SessionState getSession() {
        return session.getValue();
    }

    public void selectTheme(int theme) {
        if (theme != themePreference) {
            themePreference = theme;
            getSharedPreferences("BLBL", MODE_PRIVATE).edit().putInt("theme", theme).apply();
            recreate();
        }
    }

    @Override // androidx.activity.ComponentActivity, android.app.Activity
    public final void onBackPressed() {
        View view;
        Fragment componentCallbacksC0311xF = getSupportFragmentManager().findFragmentByTag("videoPlayer");
        if (componentCallbacksC0311xF != null && (componentCallbacksC0311xF instanceof VideoPlayerFragment) && ((VideoPlayerFragment) componentCallbacksC0311xF).isVisible()) {
            try {
                if (((VideoPlayerFragment) componentCallbacksC0311xF).handleBackPress()) {
                    return;
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        Fragment componentCallbacksC0311xF2 = getSupportFragmentManager().findFragmentByTag("search");
        if (componentCallbacksC0311xF2 != null && (componentCallbacksC0311xF2 instanceof LegacySearchFragment)) {
            LegacySearchFragment b5 = (LegacySearchFragment) componentCallbacksC0311xF2;
            if (b5.isVisible()) {
                ConstraintLayout constraintLayout = b5.resultContainer;
                if (constraintLayout != null && constraintLayout.getVisibility() == 0) {
                    ConstraintLayout constraintLayout2 = b5.resultContainer;
                    if (constraintLayout2 != null) {
                        constraintLayout2.setVisibility(8);
                    }
                    LinearLayoutCompat linearLayoutCompat = b5.hotSearchPanel;
                    if (linearLayoutCompat != null) {
                        linearLayoutCompat.setVisibility(0);
                    }
                    RecentSearches.restoreRecentSearches(b5);
                    return;
                }
                RecyclerView recyclerView = b5.suggestRecyclerView;
                if (recyclerView != null && recyclerView.getVisibility() == 0) {
                    RecyclerView recyclerView2 = b5.suggestRecyclerView;
                    if (recyclerView2 != null) {
                        recyclerView2.setVisibility(8);
                    }
                    LinearLayoutCompat linearLayoutCompat2 = b5.hotSearchPanel;
                    if (linearLayoutCompat2 == null) {
                        return;
                    }
                    linearLayoutCompat2.setVisibility(0);
                    return;
                }
            }
        }
        Fragment componentCallbacksC0311xF3 = getSupportFragmentManager().findFragmentByTag("tab5");
        if (componentCallbacksC0311xF3 != null && (componentCallbacksC0311xF3 instanceof SearchFragment)) {
            SearchFragment j7 = (SearchFragment) componentCallbacksC0311xF3;
            if (j7.isVisible()) {
                ConstraintLayout constraintLayout3 = j7.resultContainer;
                if (constraintLayout3 != null && constraintLayout3.getVisibility() == 0) {
                    j7.setResultsVisible(false);
                    AppCompatEditText appCompatEditText = j7.searchEditText;
                    if (appCompatEditText != null) {
                        appCompatEditText.setText("");
                    }
                    j7.onClearInput();
                    return;
                }
                TabBarView tabBarView = this.leftTabView;
                if (tabBarView == null) {
                    Intrinsics.throwUninitializedPropertyAccessException("leftTabView");
                    throw null;
                }
                tabBarView.selectTab(0);
                switchTab(0);
                return;
            }
        }
        Fragment componentCallbacksC0311xF4 = getSupportFragmentManager().findFragmentByTag("allSeries");
        if (componentCallbacksC0311xF4 != null && (componentCallbacksC0311xF4 instanceof com.xx.blbl.ui.fragment.detail.AllSeriesFragment)) {
            com.xx.blbl.ui.fragment.detail.AllSeriesFragment cVar = (com.xx.blbl.ui.fragment.detail.AllSeriesFragment) componentCallbacksC0311xF4;
            if (cVar.isVisible() && cVar.isFilterVisible) {
                cVar.setFilterPanelVisible(false);
                return;
            }
        }
        List listP = getSupportFragmentManager().getFragments();
        Intrinsics.checkNotNullExpressionValue(listP, "getFragments(...)");
        Fragment componentCallbacksC0311x = (Fragment) CollectionsKt.last(listP);
        BaseFragment jVar = componentCallbacksC0311x instanceof BaseFragment ? (BaseFragment) componentCallbacksC0311x : null;
        if (jVar != null && (view = jVar.rootView) != null) {
            view.requestFocus();
        }
        if (getSupportFragmentManager().getBackStackEntryCount() <= 1) {
            setLeftTabVisible(true);
        }
        if (getSupportFragmentManager().getBackStackEntryCount() > 0) {
            super.onBackPressed();
        } else {
            if (System.currentTimeMillis() - this.lastBackPressTimeMs <= 2000) {
                finish();
                return;
            }
            if (!isFinishing()) {
                com.xx.blbl.ui.view.InAppToast.show(this, getString(com.xx.blbl.R.string.app_exit), 0);
            }
            this.lastBackPressTimeMs = System.currentTimeMillis();
        }
    }

    /* JADX WARN: Code duplicated, block: B:5:0x0027  */
    /* JADX WARN: Code duplicated, block: B:67:0x0181  */
    /* JADX WARN: Type inference failed for: r13v8, types: [O5.c, java.lang.Object] */
    @Override // androidx.fragment.app.FragmentActivity, androidx.activity.ComponentActivity, android.app.Activity
    public final void onCreate(Bundle bundle) {
        // The DEX falls through to the shared :cond_181 label (index 0) when the
        // SharedPreferences read throws, so the default for both paths is 0.
        int i4 = 0;
        PrintStream printStream = System.out;
        printStream.println((Object) ("onCreate:" + bundle));
        int i9 = themePreference;
        int i10 = com.xx.blbl.R.style.LightTheme;
        if (i9 != 0) {
            switch (i9) {
                case 2:
                    break;
                case 3:
                    i10 = com.xx.blbl.R.style.ClassicsTheme;
                    break;
                case 4:
                    i10 = com.xx.blbl.R.style.PinkTheme;
                    break;
                case 5:
                    i10 = com.xx.blbl.R.style.BlueTheme;
                    break;
                case 6:
                    i10 = com.xx.blbl.R.style.PurpleTheme;
                    break;
                case 7:
                    i10 = com.xx.blbl.R.style.RedTheme;
                    break;
                case 8:
                    i10 = com.xx.blbl.R.style.PureBlackTheme;
                    break;
                default:
                    i10 = com.xx.blbl.R.style.DarkTheme;
                    break;
            }
        } else {
            int i11 = Calendar.getInstance().get(11);
            if (6 > i11 || i11 >= 18) {
                i10 = com.xx.blbl.R.style.DarkTheme;
            }
        }
        setTheme(i10);
        super.onCreate(bundle);
        setContentView(com.xx.blbl.R.layout.activity_main);
        Presentation.attach(this);
        boolean fullscreen = getSharedPreferences("BLBL", 0).getBoolean("fullscreenEnable", true);
        if (fullscreen) {
            WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        }
        View viewFindViewById = findViewById(com.xx.blbl.R.id.myTabView);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById, "findViewById(...)");
        TabBarView tabBarView = (TabBarView) viewFindViewById;
        this.leftTabView = tabBarView;
        tabBarView.setOnTabClick(new MainTabClickListener(this));
        View viewFindViewById2 = findViewById(com.xx.blbl.R.id.divide);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById2, "findViewById(...)");
        this.tabDivider = viewFindViewById2;
        View viewFindViewById3 = findViewById(com.xx.blbl.R.id.mainBackgroundImage);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById3, "findViewById(...)");
        ((AppCompatImageView) viewFindViewById3).setVisibility(themePreference == 3 ? View.VISIBLE : View.GONE);
        Fragment componentCallbacksC0311xF = getSupportFragmentManager().findFragmentByTag("tab0");
        boolean z8 = componentCallbacksC0311xF instanceof com.xx.blbl.ui.fragment.main.HomeTabFragment;
        ArrayList<Fragment> arrayList = this.tabFragments;
        if (z8) {
            arrayList.add(componentCallbacksC0311xF);
        } else {
            arrayList.add(new com.xx.blbl.ui.fragment.main.HomeTabFragment());
        }
        printStream.println(componentCallbacksC0311xF);
        Fragment componentCallbacksC0311xF2 = getSupportFragmentManager().findFragmentByTag("tab1");
        if (componentCallbacksC0311xF2 instanceof com.xx.blbl.ui.fragment.main.CategoryTabFragment) {
            arrayList.add(componentCallbacksC0311xF2);
        } else {
            arrayList.add(new com.xx.blbl.ui.fragment.main.CategoryTabFragment());
        }
        Fragment componentCallbacksC0311xF3 = getSupportFragmentManager().findFragmentByTag("tab2");
        if (componentCallbacksC0311xF3 instanceof com.xx.blbl.ui.fragment.main.DynamicTabFragment) {
            arrayList.add(componentCallbacksC0311xF3);
        } else {
            arrayList.add(new com.xx.blbl.ui.fragment.main.DynamicTabFragment());
        }
        Fragment componentCallbacksC0311xF4 = getSupportFragmentManager().findFragmentByTag("tab3");
        if (componentCallbacksC0311xF4 instanceof com.xx.blbl.ui.fragment.main.LiveTabFragment) {
            arrayList.add(componentCallbacksC0311xF4);
        } else {
            arrayList.add(new com.xx.blbl.ui.fragment.main.LiveTabFragment());
        }
        Fragment componentCallbacksC0311xF5 = getSupportFragmentManager().findFragmentByTag("tab4");
        if (componentCallbacksC0311xF5 instanceof com.xx.blbl.ui.fragment.main.MeTabFragment) {
            arrayList.add(componentCallbacksC0311xF5);
        } else {
            arrayList.add(new com.xx.blbl.ui.fragment.main.MeTabFragment());
        }
        Fragment componentCallbacksC0311xF6 = getSupportFragmentManager().findFragmentByTag("tab5");
        if (componentCallbacksC0311xF6 instanceof SearchFragment) {
            arrayList.add(componentCallbacksC0311xF6);
        } else {
            arrayList.add(new SearchFragment());
        }
        try {
            int i12 = getSharedPreferences("BLBL", 0).getInt("defaultStartPage", 1);
            if (i12 >= 0 && i12 < 2) {
                i4 = 0;
            } else if (i12 == 2) {
                i4 = 1;
            } else if (i12 == 3) {
                i4 = 2;
            } else if (4 > i12 || i12 >= 9) {
                i4 = 0;
            } else {
                i4 = 4;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        TabBarView tabBarView2 = this.leftTabView;
        if (tabBarView2 == null) {
            Intrinsics.throwUninitializedPropertyAccessException("leftTabView");
            throw null;
        }
        tabBarView2.selectTab(i4);
        switchTab(i4);
        List listP = getSupportFragmentManager().getFragments();
        Intrinsics.checkNotNullExpressionValue(listP, "getFragments(...)");
        if (!listP.isEmpty()) {
            List listP2 = getSupportFragmentManager().getFragments();
            Intrinsics.checkNotNullExpressionValue(listP2, "getFragments(...)");
            com.xx.blbl.ui.fragment.BaseTabFragment lVar = null;
            for (int iC = listP2.size() - 1; -1 < iC; iC--) {
                if (getSupportFragmentManager().getFragments().get(iC) instanceof com.xx.blbl.ui.fragment.BaseTabFragment) {
                    lVar = (com.xx.blbl.ui.fragment.BaseTabFragment) getSupportFragmentManager().getFragments().get(iC);
                }
            }
            if (lVar != null) {
                if (lVar instanceof com.xx.blbl.ui.fragment.main.HomeTabFragment) {
                    TabBarView tabBarView3 = this.leftTabView;
                    if (tabBarView3 == null) {
                        Intrinsics.throwUninitializedPropertyAccessException("leftTabView");
                        throw null;
                    }
                    tabBarView3.selectTab(0);
                    this.currentTabIndex = 0;
                } else if (lVar instanceof com.xx.blbl.ui.fragment.main.CategoryTabFragment) {
                    TabBarView tabBarView4 = this.leftTabView;
                    if (tabBarView4 == null) {
                        Intrinsics.throwUninitializedPropertyAccessException("leftTabView");
                        throw null;
                    }
                    tabBarView4.selectTab(1);
                    this.currentTabIndex = 1;
                } else if (lVar instanceof com.xx.blbl.ui.fragment.main.DynamicTabFragment) {
                    TabBarView tabBarView5 = this.leftTabView;
                    if (tabBarView5 == null) {
                        Intrinsics.throwUninitializedPropertyAccessException("leftTabView");
                        throw null;
                    }
                    tabBarView5.selectTab(2);
                    this.currentTabIndex = 2;
                } else if (lVar instanceof com.xx.blbl.ui.fragment.main.LiveTabFragment) {
                    TabBarView tabBarView6 = this.leftTabView;
                    if (tabBarView6 == null) {
                        Intrinsics.throwUninitializedPropertyAccessException("leftTabView");
                        throw null;
                    }
                    tabBarView6.selectTab(3);
                    this.currentTabIndex = 3;
                } else if (lVar instanceof com.xx.blbl.ui.fragment.main.MeTabFragment) {
                    TabBarView tabBarView7 = this.leftTabView;
                    if (tabBarView7 == null) {
                        Intrinsics.throwUninitializedPropertyAccessException("leftTabView");
                        throw null;
                    }
                    tabBarView7.selectTab(4);
                    this.currentTabIndex = 4;
                } else if (lVar instanceof SearchFragment) {
                    TabBarView tabBarView8 = this.leftTabView;
                    if (tabBarView8 == null) {
                        Intrinsics.throwUninitializedPropertyAccessException("leftTabView");
                        throw null;
                    }
                    tabBarView8.selectTab(5);
                    this.currentTabIndex = 5;
                }
            }
            List listP3 = getSupportFragmentManager().getFragments();
            Intrinsics.checkNotNullExpressionValue(listP3, "getFragments(...)");
            if (!(CollectionsKt.last(listP3) instanceof com.xx.blbl.ui.fragment.BaseTabFragment)) {
                setLeftTabVisible(false);
            }
        }
        com.microsoft.appcenter.AppCenter.setMaxStorageSize(5242880L);
        com.microsoft.appcenter.AppCenter.start(getApplication(), "69850fa6-00c1-43b3-9fd2-f5b1ee69068e", Analytics.class, Crashes.class);
        this.appUpdater = new AppUpdater(this, () -> !isVideoPlayerVisible());
        try {
            Point viewport = PlaybackViewport.measure(this);
            getSession().videoWidth = viewport.x;
            getSession().videoHeight = viewport.y;
            AppAnalytics.displayProperties(viewport.x, viewport.y);
            if (fullscreen) {
                Window window = getWindow();
                WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, window.getDecorView());
                controller.hide(WindowInsetsCompat.Type.statusBars() | WindowInsetsCompat.Type.navigationBars());
                controller.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
            }
        } catch (Exception e2) {
            e2.printStackTrace();
        }
        if (!getSharedPreferences("BLBL", 0).getBoolean("userAgree", false)) {
            AlertDialog agreement = new AlertDialog.Builder(this)
                    .setTitle(com.xx.blbl.R.string.user_agree_title)
                    .setMessage(com.xx.blbl.R.string.user_agree)
                    .setCancelable(false)
                    .setNegativeButton(com.xx.blbl.R.string.reject, (dialog, which) -> finish())
                    .setPositiveButton(com.xx.blbl.R.string.accept, (dialog, which) -> {
                        getSharedPreferences("BLBL", MODE_PRIVATE).edit().putBoolean("userAgree", true).apply();
                        dialog.dismiss();
                    }).create();
            Presentation.show(agreement);
        }
        refreshProfile();
        com.xx.blbl.storage.CacheStartup.launch(com.xx.blbl.ui.CoroutineScopes.activityIoScopeFactory.invoke());
    }

    private boolean isVideoPlayerVisible() {
        Fragment player = getSupportFragmentManager().findFragmentByTag("videoPlayer");
        return player instanceof VideoPlayerFragment && player.isVisible();
    }

    public final void checkForAppUpdate(View from) {
        if (this.appUpdater != null) {
            this.appUpdater.manual(from);
        }
    }

    @Override // androidx.fragment.app.FragmentActivity, androidx.activity.ComponentActivity, android.app.Activity
    public final void onDestroy() {
        if (this.appUpdater != null) {
            this.appUpdater.destroy();
            this.appUpdater = null;
        }
        Presentation.destroy(this);
        this.tabFragments.clear();
        super.onDestroy();
    }

    private boolean syntheticLongPressConsumed;

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event != null
                && event.getKeyCode() == KeyEvent.KEYCODE_DPAD_CENTER
                && (event.getFlags() & KeyEvent.FLAG_LONG_PRESS) != 0) {
            if (!isVideoPlayerVisible()) {
                if (event.getAction() == KeyEvent.ACTION_DOWN) {
                    View focused = getCurrentFocus();
                    if (focused != null && triggerLongClickUpwards(focused)) {
                        this.syntheticLongPressConsumed = true;
                        return true;
                    }
                    this.syntheticLongPressConsumed = false;
                } else if (event.getAction() == KeyEvent.ACTION_UP && this.syntheticLongPressConsumed) {
                    this.syntheticLongPressConsumed = false;
                    return true;
                }
            }
        }
        return super.dispatchKeyEvent(event);
    }

    private static boolean triggerLongClickUpwards(View view) {
        View cur = view;
        while (cur != null) {
            if (cur.isLongClickable() && cur.performLongClick()) {
                return true;
            }
            android.view.ViewParent parent = cur.getParent();
            cur = parent instanceof View ? (View) parent : null;
        }
        return false;
    }

    @Override // android.app.Activity, android.view.KeyEvent.Callback
    public final boolean onKeyDown(int i4, KeyEvent keyEvent) {
        if (keyEvent != null && keyEvent.getAction() == 0 && i4 == 82) {
            EventBus.getDefault().post("keyMenuPress");
        }
        return super.onKeyDown(i4, keyEvent);
    }

    /* JADX WARN: Type inference failed for: r3v2, types: [O5.c, java.lang.Object] */
    @Subscribe(threadMode = ThreadMode.MAIN)
    public final void onMessageEvent(String str) {
        if ("signIn".equals(str)) {
            refreshProfile();
        }
    }

    @Override // androidx.fragment.app.FragmentActivity, androidx.activity.ComponentActivity, android.app.Activity
    public final void onPause() {
        if (this.appUpdater != null) {
            this.appUpdater.pause();
        }
        Presentation.pause(this, true);
        super.onPause();
        Analytics.pause();
    }

    /* JADX WARN: Type inference failed for: r0v0, types: [O5.c, java.lang.Object] */
    @Override // androidx.fragment.app.FragmentActivity, androidx.activity.ComponentActivity, android.app.Activity
    public final void onResume() {
        Presentation.pause(this, false);
        super.onResume();
        if (this.appUpdater != null) {
            this.appUpdater.resume();
        }
        refreshProfile();
        Analytics.resume();
    }

    @Override // androidx.fragment.app.FragmentActivity, androidx.activity.ComponentActivity, android.app.Activity
    public final void onStart() {
        super.onStart();
        EventBus.getDefault().register(this);
    }

    private void refreshProfile() {
        networkManager.getValue().getUserDetailInfo(new AccountProfileCallback(this));
    }

    @Override // androidx.fragment.app.FragmentActivity, androidx.activity.ComponentActivity, android.app.Activity
    public final void onStop() {
        super.onStop();
        EventBus.getDefault().unregister(this);
    }

    public final void switchTab(int i4) {
        FragmentManager fragmentManager = getSupportFragmentManager();
        Intrinsics.checkNotNullExpressionValue(fragmentManager, "getSupportFragmentManager(...)");
        FragmentTransaction transaction = fragmentManager.beginTransaction();
        transaction.setCustomAnimations(com.xx.blbl.R.anim.nav_default_enter_anim, com.xx.blbl.R.anim.nav_default_exit_anim, com.xx.blbl.R.anim.nav_default_pop_enter_anim, com.xx.blbl.R.anim.nav_default_pop_exit_anim);
        Fragment fragment = tabFragments.get(i4);
        Fragment previous = tabFragments.get(this.currentTabIndex);
        this.currentTabIndex = i4;
        transaction.hide(previous);
        if (!fragment.isAdded()) {
            String str = "tab" + i4;
            if (fragmentManager.findFragmentByTag(str) == null) {
                transaction.add(com.xx.blbl.R.id.container, fragment, str);
            }
        }
        transaction.show(fragment);
        transaction.commit();
        AppAnalytics.event("clickTab" + i4, "tab" + i4);
    }

    public final void setLeftTabVisible(boolean z7) {
        if (z7) {
            Animation animationLoadAnimation = AnimationUtils.loadAnimation(this, com.xx.blbl.R.anim.slide_in_to_left);
            Intrinsics.checkNotNullExpressionValue(animationLoadAnimation, "loadAnimation(...)");
            TabBarView tabBarView = this.leftTabView;
            if (tabBarView == null) {
                Intrinsics.throwUninitializedPropertyAccessException("leftTabView");
                throw null;
            }
            if (tabBarView.getVisibility() == 8) {
                TabBarView tabBarView2 = this.leftTabView;
                if (tabBarView2 == null) {
                    Intrinsics.throwUninitializedPropertyAccessException("leftTabView");
                    throw null;
                }
                tabBarView2.setVisibility(0);
                View view = this.tabDivider;
                if (view == null) {
                    Intrinsics.throwUninitializedPropertyAccessException("divide");
                    throw null;
                }
                view.setVisibility(0);
                TabBarView tabBarView3 = this.leftTabView;
                if (tabBarView3 != null) {
                    tabBarView3.startAnimation(animationLoadAnimation);
                    return;
                } else {
                    Intrinsics.throwUninitializedPropertyAccessException("leftTabView");
                    throw null;
                }
            }
            return;
        }
        Animation animationLoadAnimation2 = AnimationUtils.loadAnimation(this, com.xx.blbl.R.anim.slide_out_to_left);
        Intrinsics.checkNotNullExpressionValue(animationLoadAnimation2, "loadAnimation(...)");
        TabBarView tabBarView4 = this.leftTabView;
        if (tabBarView4 == null) {
            Intrinsics.throwUninitializedPropertyAccessException("leftTabView");
            throw null;
        }
        if (tabBarView4.getVisibility() == 0) {
            TabBarView tabBarView5 = this.leftTabView;
            if (tabBarView5 == null) {
                Intrinsics.throwUninitializedPropertyAccessException("leftTabView");
                throw null;
            }
            tabBarView5.setVisibility(8);
            View view2 = this.tabDivider;
            if (view2 == null) {
                Intrinsics.throwUninitializedPropertyAccessException("divide");
                throw null;
            }
            view2.setVisibility(8);
            TabBarView tabBarView6 = this.leftTabView;
            if (tabBarView6 != null) {
                tabBarView6.startAnimation(animationLoadAnimation2);
            } else {
                Intrinsics.throwUninitializedPropertyAccessException("leftTabView");
                throw null;
            }
        }
    }

    public final void openSignIn() {
        pushFragment(new com.xx.blbl.ui.fragment.user.QrSignInFragment(), "signIn");
    }

    public final void pushFragment(Fragment fragment, String str) {
        View view;
        FragmentManager fragmentManager = getSupportFragmentManager();
        Intrinsics.checkNotNullExpressionValue(fragmentManager, "getSupportFragmentManager(...)");
        FragmentTransaction transaction = fragmentManager.beginTransaction();
        Fragment current = tabFragments.get(currentTabIndex);
        if (current.isVisible()) {
            transaction.hide(current);
        }
        List listP = fragmentManager.getFragments();
        Intrinsics.checkNotNullExpressionValue(listP, "getFragments(...)");
        if (!listP.isEmpty()) {
            List listP2 = fragmentManager.getFragments();
            Intrinsics.checkNotNullExpressionValue(listP2, "getFragments(...)");
            Fragment lastFragment = (Fragment) CollectionsKt.last(listP2);
            BaseFragment jVar = lastFragment instanceof BaseFragment ? (BaseFragment) lastFragment : null;
            if (jVar != null && (view = jVar.rootView) != null) {
                view.clearFocus();
            }
            for (Fragment item : (List<Fragment>) fragmentManager.getFragments()) {
                if (item.isVisible()) {
                    transaction.hide(item);
                }
            }
        }
        transaction.setTransition(4099);
        transaction.add(com.xx.blbl.R.id.container, fragment, str);
        transaction.addToBackStack(str);
        transaction.show(fragment);
        transaction.commit();
        setLeftTabVisible(false);
        AppAnalytics.event("startFragment", str);
    }
}
