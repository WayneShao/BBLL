package com.xx.blbl.ui.fragment.detail;

import android.content.Context;
import android.view.View;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.lane.LaneItemModel;
import com.xx.blbl.model.series.AllSeriesFilterModel;
import com.xx.blbl.model.series.AllSeriesFilterOption;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.network.response.GetAllSeriesWrapper;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.ui.adapter.series.SeriesFilterAdapter;
import java.util.ArrayList;
import java.util.List;

/* JADX INFO: loaded from: classes.dex */
public final class AllSeriesCallback implements NetResultCallback<BaseResponse<GetAllSeriesWrapper>>, com.xx.blbl.ui.adapter.OnItemClickListener {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ AllSeriesFragment fragment;

    public /* synthetic */ AllSeriesCallback(AllSeriesFragment cVar) {
        this.fragment = cVar;
    }

    @Override // a5.c
    public void onClick(View view, int i4) {
        AllSeriesFragment cVar = this.fragment;
        if (!cVar.isFilterVisible) {
            cVar.setFilterPanelVisible(true);
        }
        SeriesFilterAdapter adapter = cVar.filterAdapter;
        if (adapter == null) {
            kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("adapterFilter");
            throw null;
        }
        List<AllSeriesFilterModel> filters = adapter.filters();
        AllSeriesFilterModel model = (i4 >= 0 && i4 < filters.size()) ? filters.get(i4) : null;
        Context context = cVar.getContext();
        if (model == null || model.getOptions() == null || context == null) {
            return;
        }
        ArrayList<CharSequence> titles = new ArrayList<>();
        for (AllSeriesFilterOption option : model.getOptions()) {
            titles.add(option.getTitle());
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setTitle(model.getTitle());
        builder.setSingleChoiceItems(titles.toArray(new CharSequence[0]),
                model.getCurrentSelect(), new AllSeriesFilterDialogListener(cVar, i4));
        Presentation.show(builder.create());
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public void onFailure(Throwable th) {
        AllSeriesFragment cVar = this.fragment;
        cVar.isLoadingMore = false;
        if (cVar.currentPage == 1) {
            String message = String.valueOf(th != null ? th.getMessage() : null);
            if (cVar.isAdded()) {
                View view = cVar.infoView;
                if (view == null) {
                    kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("viewInfo");
                    throw null;
                }
                view.setVisibility(0);
                AppCompatImageView image = cVar.infoImageView;
                if (image == null) {
                    kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("imageInfo");
                    throw null;
                }
                image.setImageResource(R.mipmap.net_error);
                AppCompatTextView text = cVar.infoTextView;
                if (text == null) {
                    kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("textInfo");
                    throw null;
                }
                text.setText(message);
            }
        }
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public void onResponse(BaseResponse<GetAllSeriesWrapper> baseResponse) {
        AllSeriesFragment cVar = this.fragment;
        View view = cVar.infoView;
        if (view == null) {
            kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("viewInfo");
            throw null;
        }
        view.setVisibility(8);
        cVar.isLoadingMore = false;
        boolean handled = false;
        GetAllSeriesWrapper wrapper = baseResponse != null ? baseResponse.getData() : null;
        List<LaneItemModel> list = wrapper != null ? wrapper.getList() : null;
        if (list != null) {
            if (!list.isEmpty()) {
                if (cVar.currentPage == 1) {
                    com.xx.blbl.ui.adapter.video.SeriesCardAdapter adapter = cVar.seriesAdapter;
                    if (adapter == null) {
                        kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("adapter");
                        throw null;
                    }
                    adapter.replaceItems(list);
                    adapter.hasMore = true;
                    cVar.hasMorePages = true;
                    RecyclerView recyclerView = cVar.recyclerView;
                    if (recyclerView == null) {
                        kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("recyclerView");
                        throw null;
                    }
                    recyclerView.smoothScrollToPosition(0);
                } else {
                    com.xx.blbl.ui.adapter.video.SeriesCardAdapter adapter2 = cVar.seriesAdapter;
                    if (adapter2 == null) {
                        kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("adapter");
                        throw null;
                    }
                    adapter2.appendItems(list);
                }
                if (list.size() < 24) {
                    com.xx.blbl.ui.adapter.video.SeriesCardAdapter adapter3 = cVar.seriesAdapter;
                    if (adapter3 == null) {
                        kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("adapter");
                        throw null;
                    }
                    adapter3.hasMore = false;
                    cVar.hasMorePages = false;
                }
            } else if (cVar.currentPage == 1) {
                AllSeriesFragment.showEmptyInfo(cVar);
            }
            handled = true;
        }
        if (!handled && cVar.currentPage == 1) {
            AllSeriesFragment.showEmptyInfo(cVar);
        }
    }
}
