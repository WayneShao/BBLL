package com.xx.blbl.ui.settings;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.SettingModel;
import com.xx.blbl.platform.Presentation;
import java.util.ArrayList;
import java.util.List;
import com.xx.blbl.ui.adapter.OnItemClickListener;

/**
 * Adapter behind the TV settings list.
 *
 * <p>Direct port of the shipped {@code p031e5.j} case {@code 0}. The shipped
 * class was a single adapter reused by many screens through a synthetic case
 * selector; only the settings case is reproduced here. The list is a flat
 * {@link SettingModel} list rendered with {@code cell_setting}.</p>
 *
 * <p>Field and method names mirror the shipped class: {@link #b} is the backing
 * list (read by the settings fragment when it updates one row in place) and
 * {@link #c} is the click listener for the currently shown category, replaced
 * by the fragment on every category switch.</p>
 */
public final class SettingsAdapter extends RecyclerView.Adapter<SettingsItemHolder> {

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final ArrayList items = new ArrayList();

    /* JADX INFO: renamed from: c, reason: collision with root package name */
    public OnItemClickListener itemClickListener;

    /** Replace the whole list, mirroring the shipped {@code b(List)}. */
    public final void submitItems(List data) {
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(data, "data");
        int size = this.items.size();
        this.items.clear();
        notifyItemRangeRemoved(0, size);
        this.items.addAll(data);
        notifyItemRangeChanged(0, data.size());
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public final int getItemCount() {
        return this.items.size();
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public final void onBindViewHolder(SettingsItemHolder holder, int i4) {
        Presentation.bound(holder.itemView);
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(holder, "holder");
        SettingModel settingModel = (SettingModel) this.items.get(i4);
        holder.titleView.setText(settingModel.getTitle());
        holder.subtitleView.setText(settingModel.getInfo());
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public final SettingsItemHolder onCreateViewHolder(ViewGroup parent, int i4) {
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(parent, "parent");
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.cell_setting, parent, false);
        kotlin.jvm.internal.Intrinsics.checkNotNull(view);
        return new SettingsItemHolder(view, this);
    }
}
