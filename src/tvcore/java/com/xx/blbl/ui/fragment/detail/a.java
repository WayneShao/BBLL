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
public final class a implements NetResultCallback<BaseResponse<GetAllSeriesWrapper>>, com.xx.blbl.ui.adapter.OnItemClickListener {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ c a;

    public /* synthetic */ a(c cVar) {
        this.a = cVar;
    }

    @Override // a5.c
    public void onClick(View view, int i4) {
        c cVar = this.a;
        if (!cVar.S0) {
            cVar.l0(true);
        }
        SeriesFilterAdapter adapter = cVar.L0;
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
                model.getCurrentSelect(), new b(cVar, i4));
        Presentation.show(builder.create());
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public void onFailure(Throwable th) {
        c cVar = this.a;
        cVar.Y0 = false;
        if (cVar.U0 == 1) {
            String message = String.valueOf(th != null ? th.getMessage() : null);
            if (cVar.isAdded()) {
                View view = cVar.N0;
                if (view == null) {
                    kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("viewInfo");
                    throw null;
                }
                view.setVisibility(0);
                AppCompatImageView image = cVar.O0;
                if (image == null) {
                    kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("imageInfo");
                    throw null;
                }
                image.setImageResource(R.mipmap.net_error);
                AppCompatTextView text = cVar.P0;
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
        c cVar = this.a;
        View view = cVar.N0;
        if (view == null) {
            kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("viewInfo");
            throw null;
        }
        view.setVisibility(8);
        cVar.Y0 = false;
        boolean handled = false;
        GetAllSeriesWrapper wrapper = baseResponse != null ? baseResponse.getData() : null;
        List<LaneItemModel> list = wrapper != null ? wrapper.getList() : null;
        if (list != null) {
            if (!list.isEmpty()) {
                if (cVar.U0 == 1) {
                    com.xx.blbl.ui.adapter.video.SeriesCardAdapter adapter = cVar.I0;
                    if (adapter == null) {
                        kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("adapter");
                        throw null;
                    }
                    adapter.replaceItems(list);
                    adapter.hasMore = true;
                    cVar.V0 = true;
                    RecyclerView recyclerView = cVar.G0;
                    if (recyclerView == null) {
                        kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("recyclerView");
                        throw null;
                    }
                    recyclerView.smoothScrollToPosition(0);
                } else {
                    com.xx.blbl.ui.adapter.video.SeriesCardAdapter adapter2 = cVar.I0;
                    if (adapter2 == null) {
                        kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("adapter");
                        throw null;
                    }
                    adapter2.appendItems(list);
                }
                if (list.size() < 24) {
                    com.xx.blbl.ui.adapter.video.SeriesCardAdapter adapter3 = cVar.I0;
                    if (adapter3 == null) {
                        kotlin.jvm.internal.Intrinsics.throwUninitializedPropertyAccessException("adapter");
                        throw null;
                    }
                    adapter3.hasMore = false;
                    cVar.V0 = false;
                }
            } else if (cVar.U0 == 1) {
                c.j0(cVar);
            }
            handled = true;
        }
        if (!handled && cVar.U0 == 1) {
            c.j0(cVar);
        }
    }
}
