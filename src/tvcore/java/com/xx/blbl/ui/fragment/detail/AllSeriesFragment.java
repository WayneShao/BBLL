package com.xx.blbl.ui.fragment.detail;

import android.animation.ObjectAnimator;
import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.series.AllSeriesFilterModel;
import com.xx.blbl.model.series.SeriesTypeEnum;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.ui.MainActivity;
import com.xx.blbl.ui.adapter.series.SeriesFilterAdapter;
import com.xx.blbl.ui.adapter.series.SeriesFilters;
import com.xx.blbl.ui.view.WrapContentGirdLayoutManager;
import java.util.List;
import kotlin.Lazy;
import org.koin.java.KoinJavaComponent;

/* JADX INFO: loaded from: classes.dex */
public final class AllSeriesFragment extends com.xx.blbl.ui.BaseFragment {

    /* JADX INFO: renamed from: G0, reason: collision with root package name */
    public RecyclerView recyclerView;

    /* JADX INFO: renamed from: H0, reason: collision with root package name */
    public WrapContentGirdLayoutManager layoutManager;

    /* JADX INFO: renamed from: I0, reason: collision with root package name */
    public com.xx.blbl.ui.adapter.video.SeriesCardAdapter seriesAdapter;
    public RecyclerView filterRecyclerView;

    /* JADX INFO: renamed from: K0, reason: collision with root package name */
    public FrameLayout filterContainer;

    /* JADX INFO: renamed from: L0, reason: collision with root package name */
    public SeriesFilterAdapter filterAdapter;
    public AppCompatTextView topTitleView;

    /* JADX INFO: renamed from: N0, reason: collision with root package name */
    public View infoView;
    public AppCompatImageView infoImageView;

    /* JADX INFO: renamed from: P0, reason: collision with root package name */
    public AppCompatTextView infoTextView;

    /* JADX INFO: renamed from: S0, reason: collision with root package name */
    public boolean isFilterVisible;

    /* JADX INFO: renamed from: W0, reason: collision with root package name */
    public int totalItemCount;

    /* JADX INFO: renamed from: Y0, reason: collision with root package name */
    public boolean isLoadingMore;

    /* JADX INFO: renamed from: Q0, reason: collision with root package name */
    public int seasonType = 1;

    /* JADX INFO: renamed from: R0, reason: collision with root package name */
    public int filterSlideDistance = -215;

    public final Lazy<NetworkManager> networkManager = KoinJavaComponent.inject(NetworkManager.class, null, null);

    /* JADX INFO: renamed from: U0, reason: collision with root package name */
    public int currentPage = 1;

    /* JADX INFO: renamed from: V0, reason: collision with root package name */
    public boolean hasMorePages = true;

    /* JADX INFO: renamed from: X0, reason: collision with root package name */
    public final int loadMoreThreshold = 12;

    public static final void showEmptyInfo(AllSeriesFragment cVar) {
        if (cVar.isAdded()) {
            View view = cVar.infoView;
            if (view == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("viewInfo");
                throw null;
            }
            view.setVisibility(0);
            AppCompatImageView appCompatImageView = cVar.infoImageView;
            if (appCompatImageView == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("imageInfo");
                throw null;
            }
            appCompatImageView.setImageResource(R.mipmap.empty);
            AppCompatTextView appCompatTextView = cVar.infoTextView;
            if (appCompatTextView != null) {
                appCompatTextView.setText(cVar.getString(R.string.empty_data));
            } else {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("textInfo");
                throw null;
            }
        }
    }

    @Override // androidx.fragment.app.Fragment
    public final void onHiddenChanged(boolean z7) {
        if (z7) {
            return;
        }
        com.xx.blbl.ui.adapter.video.SeriesCardAdapter aVar = this.seriesAdapter;
        if (aVar != null) {
            aVar.restoreLastFocus();
        } else {
            kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("adapter");
            throw null;
        }
    }

    @Override // com.xx.blbl.ui.j
    public final int contentLayoutRes() {
        return R.layout.fragment_all_series;
    }

    @Override // com.xx.blbl.ui.j
    public final void bindContentView(View view) {
        AppCompatImageView back = (AppCompatImageView) view.findViewById(R.id.button_back_1);
        if (back != null) {
            back.setOnClickListener(v -> {
                MainActivity activity = this.hostActivity;
                if (activity != null) {
                    activity.onBackPressed();
                }
            });
        }
        this.infoView = view.findViewById(R.id.view_info);
        this.infoImageView = (AppCompatImageView) view.findViewById(R.id.image_info);
        this.infoTextView = (AppCompatTextView) view.findViewById(R.id.text_info);
        this.topTitleView = (AppCompatTextView) view.findViewById(R.id.text_top_title);
        this.filterContainer = (FrameLayout) view.findViewById(R.id.viewFilter);

        RecyclerView recyclerView = (RecyclerView) view.findViewById(R.id.recyclerView);
        this.recyclerView = recyclerView;
        WrapContentGirdLayoutManager layoutManager =
                new WrapContentGirdLayoutManager(view.getContext(), 6);
        this.layoutManager = layoutManager;
        if (recyclerView != null) {
            recyclerView.setLayoutManager(layoutManager);
        }
        com.xx.blbl.ui.adapter.video.SeriesCardAdapter adapter = new com.xx.blbl.ui.adapter.video.SeriesCardAdapter(5);
        this.seriesAdapter = adapter;
        if (recyclerView != null) {
            recyclerView.setAdapter(adapter);
        }

        RecyclerView recyclerViewFilter = (RecyclerView) view.findViewById(R.id.recyclerViewFilter);
        this.filterRecyclerView = recyclerViewFilter;
        if (recyclerViewFilter != null) {
            recyclerViewFilter.setLayoutManager(new LinearLayoutManager(view.getContext()));
        }
        SeriesFilterAdapter filterAdapter =
                new SeriesFilterAdapter(new AllSeriesCallback(this), () -> this.setFilterPanelVisible(true));
        this.filterAdapter = filterAdapter;
        if (recyclerViewFilter != null) {
            recyclerViewFilter.setAdapter(filterAdapter);
        }

        Context context = view.getContext();
        List<AllSeriesFilterModel> filters = SeriesFilters.forType(context, this.seasonType);
        if (filters != null) {
            filterAdapter.replace(filters);
        }
        for (SeriesTypeEnum type : SeriesTypeEnum.values()) {
            if (type.getType() == this.seasonType) {
                AppCompatTextView title = this.topTitleView;
                if (title != null) {
                    title.setText(type.getShowName());
                }
                break;
            }
        }

        this.filterSlideDistance = -((int) getResources().getDimension(R.dimen.px215));
        FrameLayout viewFilter = this.filterContainer;
        if (viewFilter != null) {
            ViewGroup.LayoutParams layoutParams = viewFilter.getLayoutParams();
            if (layoutParams instanceof ConstraintLayout.LayoutParams) {
                ((ConstraintLayout.LayoutParams) layoutParams).setMarginEnd(this.filterSlideDistance);
            }
        }

        if (recyclerView != null) {
            recyclerView.addOnScrollListener(new RecyclerView.OnScrollListener() {
                @Override // androidx.recyclerview.widget.RecyclerView.OnScrollListener
                public void onScrolled(RecyclerView rv, int dx, int dy) {
                    if (AllSeriesFragment.this.isFilterVisible) {
                        AllSeriesFragment.this.setFilterPanelVisible(false);
                    }
                    WrapContentGirdLayoutManager manager = AllSeriesFragment.this.layoutManager;
                    if (manager != null) {
                        AllSeriesFragment.this.totalItemCount = manager.getItemCount();
                        int lastVisible = manager.findLastVisibleItemPosition();
                        if (!AllSeriesFragment.this.isLoadingMore && AllSeriesFragment.this.totalItemCount <= lastVisible + AllSeriesFragment.this.loadMoreThreshold && AllSeriesFragment.this.hasMorePages) {
                            AllSeriesFragment.this.currentPage++;
                            AllSeriesFragment.this.loadSeriesPage();
                        }
                    }
                }
            });
            recyclerView.post(() -> {
                this.currentPage = 1;
                this.loadSeriesPage();
            });
        }
    }

    public final void loadSeriesPage() {
        this.isLoadingMore = true;
        SeriesFilterAdapter adapter = this.filterAdapter;
        if (adapter == null) {
            kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("adapterFilter");
            throw null;
        }
        NetworkManager networkManager = this.networkManager.getValue();
        networkManager.getAllSeries(this.currentPage, this.seasonType, adapter.filters(), new AllSeriesCallback(this));
    }

    public final void setFilterPanelVisible(boolean z7) {
        if (z7) {
            if (this.isFilterVisible) {
                return;
            }
            this.isFilterVisible = true;
            FrameLayout frameLayout = this.filterContainer;
            if (frameLayout == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("viewFilter");
                throw null;
            }
            ObjectAnimator objectAnimatorOfFloat = ObjectAnimator.ofFloat(frameLayout, "translationX", this.filterSlideDistance);
            objectAnimatorOfFloat.setDuration(500L);
            objectAnimatorOfFloat.start();
            return;
        }
        if (this.isFilterVisible) {
            this.isFilterVisible = false;
            FrameLayout frameLayout2 = this.filterContainer;
            if (frameLayout2 == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("viewFilter");
                throw null;
            }
            ObjectAnimator objectAnimatorOfFloat2 = ObjectAnimator.ofFloat(frameLayout2, "translationX", 0.0f);
            objectAnimatorOfFloat2.setDuration(500L);
            objectAnimatorOfFloat2.start();
        }
    }

    @Override // com.xx.blbl.ui.j, androidx.fragment.app.Fragment
    public final void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        Bundle bundle2 = getArguments();
        if (bundle2 != null) {
            this.seasonType = bundle2.getInt("seasonType");
        }
    }
}
