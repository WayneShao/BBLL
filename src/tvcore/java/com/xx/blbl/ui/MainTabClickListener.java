package com.xx.blbl.ui;

import com.xx.blbl.ui.view.TabBarView;
import org.greenrobot.eventbus.EventBus;

/* JADX INFO: loaded from: classes.dex */
public final class MainTabClickListener implements TabBarView.OnTabClickListener {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ MainActivity activity;

    public /* synthetic */ MainTabClickListener(MainActivity mainActivity) {
        this.activity = mainActivity;
    }

    @Override // com.xx.blbl.ui.view.TabBarView.OnTabClickListener
    public void onTabClick(int i4) {
        EventBus.getDefault().post("clickTab" + i4);
        this.activity.switchTab(i4);
    }
}
