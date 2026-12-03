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
public final class c extends com.xx.blbl.ui.BaseFragment {

    /* JADX INFO: renamed from: G0, reason: collision with root package name */
    public RecyclerView G0;

    /* JADX INFO: renamed from: H0, reason: collision with root package name */
    public WrapContentGirdLayoutManager H0;

    /* JADX INFO: renamed from: I0, reason: collision with root package name */
    public com.xx.blbl.ui.adapter.video.SeriesCardAdapter I0;
    public RecyclerView J0;

    /* JADX INFO: renamed from: K0, reason: collision with root package name */
    public FrameLayout K0;

    /* JADX INFO: renamed from: L0, reason: collision with root package name */
    public SeriesFilterAdapter L0;
    public AppCompatTextView M0;

    /* JADX INFO: renamed from: N0, reason: collision with root package name */
    public View N0;
    public AppCompatImageView O0;

    /* JADX INFO: renamed from: P0, reason: collision with root package name */
    public AppCompatTextView P0;

    /* JADX INFO: renamed from: S0, reason: collision with root package name */
    public boolean S0;

    /* JADX INFO: renamed from: W0, reason: collision with root package name */
    public int W0;

    /* JADX INFO: renamed from: Y0, reason: collision with root package name */
    public boolean Y0;

    /* JADX INFO: renamed from: Q0, reason: collision with root package name */
    public int Q0 = 1;

    /* JADX INFO: renamed from: R0, reason: collision with root package name */
    public int R0 = -215;

    public final Lazy<NetworkManager> T0 = KoinJavaComponent.inject(NetworkManager.class, null, null);

    /* JADX INFO: renamed from: U0, reason: collision with root package name */
    public int U0 = 1;

    /* JADX INFO: renamed from: V0, reason: collision with root package name */
    public boolean V0 = true;

    /* JADX INFO: renamed from: X0, reason: collision with root package name */
    public final int X0 = 12;

    public static final void j0(c cVar) {
        if (cVar.isAdded()) {
            View view = cVar.N0;
            if (view == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("viewInfo");
                throw null;
            }
            view.setVisibility(0);
            AppCompatImageView appCompatImageView = cVar.O0;
            if (appCompatImageView == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("imageInfo");
                throw null;
            }
            appCompatImageView.setImageResource(R.mipmap.empty);
            AppCompatTextView appCompatTextView = cVar.P0;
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
        com.xx.blbl.ui.adapter.video.SeriesCardAdapter aVar = this.I0;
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
        this.N0 = view.findViewById(R.id.view_info);
        this.O0 = (AppCompatImageView) view.findViewById(R.id.image_info);
        this.P0 = (AppCompatTextView) view.findViewById(R.id.text_info);
        this.M0 = (AppCompatTextView) view.findViewById(R.id.text_top_title);
        this.K0 = (FrameLayout) view.findViewById(R.id.viewFilter);

        RecyclerView recyclerView = (RecyclerView) view.findViewById(R.id.recyclerView);
        this.G0 = recyclerView;
        WrapContentGirdLayoutManager layoutManager =
                new WrapContentGirdLayoutManager(view.getContext(), 6);
        this.H0 = layoutManager;
        if (recyclerView != null) {
            recyclerView.setLayoutManager(layoutManager);
        }
        com.xx.blbl.ui.adapter.video.SeriesCardAdapter adapter = new com.xx.blbl.ui.adapter.video.SeriesCardAdapter(5);
        this.I0 = adapter;
        if (recyclerView != null) {
            recyclerView.setAdapter(adapter);
        }

        RecyclerView recyclerViewFilter = (RecyclerView) view.findViewById(R.id.recyclerViewFilter);
        this.J0 = recyclerViewFilter;
        if (recyclerViewFilter != null) {
            recyclerViewFilter.setLayoutManager(new LinearLayoutManager(view.getContext()));
        }
        SeriesFilterAdapter filterAdapter =
                new SeriesFilterAdapter(new a(this), () -> this.l0(true));
        this.L0 = filterAdapter;
        if (recyclerViewFilter != null) {
            recyclerViewFilter.setAdapter(filterAdapter);
        }

        Context context = view.getContext();
        List<AllSeriesFilterModel> filters = SeriesFilters.forType(context, this.Q0);
        if (filters != null) {
            filterAdapter.replace(filters);
        }
        for (SeriesTypeEnum type : SeriesTypeEnum.values()) {
            if (type.getType() == this.Q0) {
                AppCompatTextView title = this.M0;
                if (title != null) {
                    title.setText(type.getShowName());
                }
                break;
            }
        }

        this.R0 = -((int) getResources().getDimension(R.dimen.px215));
        FrameLayout viewFilter = this.K0;
        if (viewFilter != null) {
            ViewGroup.LayoutParams layoutParams = viewFilter.getLayoutParams();
            if (layoutParams instanceof ConstraintLayout.LayoutParams) {
                ((ConstraintLayout.LayoutParams) layoutParams).setMarginEnd(this.R0);
            }
        }

        if (recyclerView != null) {
            recyclerView.addOnScrollListener(new RecyclerView.OnScrollListener() {
                @Override // androidx.recyclerview.widget.RecyclerView.OnScrollListener
                public void onScrolled(RecyclerView rv, int dx, int dy) {
                    if (c.this.S0) {
                        c.this.l0(false);
                    }
                    WrapContentGirdLayoutManager manager = c.this.H0;
                    if (manager != null) {
                        c.this.W0 = manager.getItemCount();
                        int lastVisible = manager.findLastVisibleItemPosition();
                        if (!c.this.Y0 && c.this.W0 <= lastVisible + c.this.X0 && c.this.V0) {
                            c.this.U0++;
                            c.this.k0();
                        }
                    }
                }
            });
            recyclerView.post(() -> {
                this.U0 = 1;
                this.k0();
            });
        }
    }

    public final void k0() {
        this.Y0 = true;
        SeriesFilterAdapter adapter = this.L0;
        if (adapter == null) {
            kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("adapterFilter");
            throw null;
        }
        NetworkManager networkManager = this.T0.getValue();
        networkManager.getAllSeries(this.U0, this.Q0, adapter.filters(), new a(this));
    }

    public final void l0(boolean z7) {
        if (z7) {
            if (this.S0) {
                return;
            }
            this.S0 = true;
            FrameLayout frameLayout = this.K0;
            if (frameLayout == null) {
                kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("viewFilter");
                throw null;
            }
            ObjectAnimator objectAnimatorOfFloat = ObjectAnimator.ofFloat(frameLayout, "translationX", this.R0);
            objectAnimatorOfFloat.setDuration(500L);
            objectAnimatorOfFloat.start();
            return;
        }
        if (this.S0) {
            this.S0 = false;
            FrameLayout frameLayout2 = this.K0;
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
            this.Q0 = bundle2.getInt("seasonType");
        }
    }
}
