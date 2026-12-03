package com.xx.blbl.ui.adapter;

import android.os.Bundle;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentStatePagerAdapter;
import com.xx.blbl.model.CategoryModel;
import com.xx.blbl.model.live.LiveAreaCategoryParent;
import com.xx.blbl.ui.fragment.main.home.LaneFeedFragment;
import com.xx.blbl.ui.fragment.main.home.RecommendVideosFragment;
import com.xx.blbl.ui.fragment.main.me.FavoriteFoldersFragment;
import com.xx.blbl.ui.fragment.main.me.HistoryFragment;
import com.xx.blbl.ui.fragment.main.me.WatchLaterFragment;
import com.xx.blbl.ui.fragment.main.me.FollowedSeriesFragment;
import java.util.ArrayList;

/**
 * Page adapter behind the four root tabs (category, home, live, me).
 *
 * <p>The shipped {@code j5.a} extended {@code r1.a}, a private fork of
 * {@code PagerAdapter} that only the shipped
 * {@code androidx.viewpager.widget.ViewPager} understood: the adapter never
 * produced a page itself, the pager asked it for an {@code r1.c} item and ran
 * the fragment factory inline. Stock AndroidX cannot call that contract, so
 * this is the same adapter expressed on {@link FragmentStatePagerAdapter}. The
 * shipped constructor hard-coded behaviour {@code d = 1}, which is
 * {@link #BEHAVIOR_RESUME_ONLY_CURRENT_FRAGMENT}: pages are added with
 * {@code setMenuVisibility(false)} and {@code setMaxLifecycle(STARTED)}, and
 * {@code setPrimaryItem} moves the current page to {@code RESUMED} while
 * clearing the previous one. Passing that constant to {@code super}
 * reproduces the shipped lifecycle exactly.</p>
 *
 * <p>{@link #k} is the page/title model list the owning root tab fills and
 * clears. It is deliberately public and mutable because every caller assigns
 * a fresh list ({@code aVar.k = new ArrayList()}) and then mutates it in place
 * before calling {@link #e()}.</p>
 *
 * <p>Page contract, transcribed from the shipped pager factory
 * ({@code ViewPager.a(II)Lr1/c;}, {@code packed-switch} on {@code j}):</p>
 *
 * <table>
 *   <caption>position to fragment mapping</caption>
 *   <tr><th>j</th><th>position</th><th>fragment</th><th>arguments</th></tr>
 *   <tr><td>0</td><td>0..k.size()-1</td><td>category.d</td><td>model: CategoryModel</td></tr>
 *   <tr><td>1</td><td>0</td><td>home.m</td><td>-</td></tr>
 *   <tr><td>1</td><td>1</td><td>home.d</td><td>-</td></tr>
 *   <tr><td>1</td><td>2</td><td>home.i</td><td>type: 1</td></tr>
 *   <tr><td>1</td><td>3</td><td>home.i</td><td>type: 2</td></tr>
 *   <tr><td>2</td><td>0</td><td>n5.d</td><td>-</td></tr>
 *   <tr><td>2</td><td>1..k.size()-1</td><td>n5.c</td><td>category: LiveAreaCategoryParent</td></tr>
 *   <tr><td>3</td><td>0</td><td>me.l</td><td>-</td></tr>
 *   <tr><td>3</td><td>1</td><td>me.g</td><td>-</td></tr>
 *   <tr><td>3</td><td>2</td><td>me.v</td><td>type: 1</td></tr>
 *   <tr><td>3</td><td>3</td><td>me.v</td><td>type: 2</td></tr>
 *   <tr><td>3</td><td>4</td><td>me.q</td><td>-</td></tr>
 * </table>
 *
 * <p>Out-of-range positions yield an empty {@link Fragment}, as shipped. The
 * {@code type} values are 1 and 2 for positions 2 and 3: the smali loads
 * {@code v3 = 1} and {@code v5 = 2} before the two {@code putInt} calls, so
 * the live and me pages are not passed 2 and 3.</p>
 */
public final class MainTabPagerAdapter extends FragmentStatePagerAdapter {

    /** Root-tab mode: 0 category, 1 home, 2 live, 3 me. */
    public final int tabMode;

    /** Page models, also used for the tab titles; owned by the root tab. */
    public ArrayList pageModels;

    public MainTabPagerAdapter(FragmentManager fragmentManager, int i4) {
        super(fragmentManager, BEHAVIOR_RESUME_ONLY_CURRENT_FRAGMENT);
        this.tabMode = i4;
        this.pageModels = new ArrayList();
    }

    /** Shipped name for {@link #notifyDataSetChanged()}. */
    public final void refreshPages() {
        notifyDataSetChanged();
    }

    @Override
    public final int getCount() {
        return this.pageModels.size();
    }

    @Override
    public final Fragment getItem(int i4) {
        switch (this.tabMode) {
            case 0:
                return categoryPage(i4);
            case 1:
                return homePage(i4);
            case 2:
                return livePage(i4);
            default:
                return mePage(i4);
        }
    }

    @Override
    public final CharSequence getPageTitle(int i4) {
        ArrayList arrayList = this.pageModels;
        if (i4 >= arrayList.size()) {
            return "";
        }
        if (this.tabMode == 2) {
            return ((LiveAreaCategoryParent) arrayList.get(i4)).getName();
        }
        return ((CategoryModel) arrayList.get(i4)).getName();
    }

    private Fragment categoryPage(int i4) {
        if (i4 < 0 || i4 >= this.pageModels.size()) {
            return new Fragment();
        }
        CategoryModel categoryModel = (CategoryModel) this.pageModels.get(i4);
        com.xx.blbl.ui.fragment.main.category.CategoryVideoListFragment dVar =
                new com.xx.blbl.ui.fragment.main.category.CategoryVideoListFragment();
        Bundle bundle = new Bundle();
        bundle.putSerializable("model", categoryModel);
        dVar.setArguments(bundle);
        return dVar;
    }

    private Fragment homePage(int i4) {
        if (i4 == 0) {
            return new RecommendVideosFragment();
        }
        if (i4 == 1) {
            return new com.xx.blbl.ui.fragment.main.home.HotVideosFragment();
        }
        if (i4 == 2) {
            return homeTypePage(1);
        }
        if (i4 == 3) {
            return homeTypePage(2);
        }
        return new Fragment();
    }

    private Fragment homeTypePage(int i4) {
        LaneFeedFragment iVar = new LaneFeedFragment();
        Bundle bundle = new Bundle();
        bundle.putInt("type", i4);
        iVar.setArguments(bundle);
        return iVar;
    }

    private Fragment livePage(int i4) {
        if (i4 == 0) {
            return new com.xx.blbl.ui.fragment.live.LiveHomeFragment();
        }
        if (i4 < 0 || i4 >= this.pageModels.size()) {
            return new Fragment();
        }
        LiveAreaCategoryParent liveAreaCategoryParent =
                (LiveAreaCategoryParent) this.pageModels.get(i4);
        com.xx.blbl.ui.fragment.live.LiveAreaSubCategoryFragment cVar = new com.xx.blbl.ui.fragment.live.LiveAreaSubCategoryFragment();
        Bundle bundle = new Bundle();
        bundle.putSerializable("category", liveAreaCategoryParent);
        cVar.setArguments(bundle);
        return cVar;
    }

    private Fragment mePage(int i4) {
        if (i4 == 0) {
            return new HistoryFragment();
        }
        if (i4 == 1) {
            return new FavoriteFoldersFragment();
        }
        if (i4 == 2) {
            return meTypePage(1);
        }
        if (i4 == 3) {
            return meTypePage(2);
        }
        if (i4 == 4) {
            return new WatchLaterFragment();
        }
        return new Fragment();
    }

    private Fragment meTypePage(int i4) {
        FollowedSeriesFragment vVar = new FollowedSeriesFragment();
        Bundle bundle = new Bundle();
        bundle.putInt("type", i4);
        vVar.setArguments(bundle);
        return vVar;
    }
}
