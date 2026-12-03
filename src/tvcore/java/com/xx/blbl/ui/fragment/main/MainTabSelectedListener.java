package com.xx.blbl.ui.fragment.main;

import com.google.android.material.tabs.TabLayout;
import org.greenrobot.eventbus.EventBus;

/**
 * Tab listener shared by the root tabs.
 *
 * <p>The shipped class implemented {@code h3.d}, the obfuscated
 * {@code TabLayout.OnTabSelectedListener}: {@code h3/c} declares
 * {@code a(Tab)} and {@code b(Tab)}, and {@code h3/d} extends it without adding
 * anything. {@code TabLayout.k(Tab, boolean)} (the obfuscated
 * {@code selectTab}) calls {@code b} on the reselect branch
 * ({@code iget-object v0, ...->c:Lh3/g;} / {@code if-ne v0, p1}) and {@code a}
 * on the new-tab branch, so the shipped mapping is {@code a = onTabSelected}
 * and {@code b = onTabReselected}. R8 dropped the unused
 * {@code onTabUnselected} from the interface, which is why the old-tab loop in
 * {@code selectTab} only null-checks the listener.</p>
 *
 * <p>Only the reselect callback does work: page switching is already handled by
 * {@link TabLayout#setupWithViewPager}, so the fragment just broadcasts the
 * same strings the rest of the app listens for. {@code clickTopTabN} goes out
 * for the category, home and me roots; {@code clickLiveTopTabN} only for the
 * live root.</p>
 */
public final class MainTabSelectedListener implements TabLayout.OnTabSelectedListener {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final int tabMode;

    public MainTabSelectedListener(int i4) {
        this.tabMode = i4;
    }

    @Override
    public final void onTabSelected(TabLayout.Tab tab) {
    }

    @Override
    public final void onTabUnselected(TabLayout.Tab tab) {
    }

    @Override
    public final void onTabReselected(TabLayout.Tab tab) {
        StringBuilder sb = new StringBuilder(this.tabMode == 1 ? "clickLiveTopTab" : "clickTopTab");
        sb.append(tab != null ? Integer.valueOf(tab.getPosition()) : null);
        EventBus.getDefault().post(sb.toString());
    }
}
