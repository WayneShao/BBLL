package com.xx.blbl.ui.view.exoplayer;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.xx.blbl.R;
import com.xx.blbl.model.common.PlayerSettingModel;
import com.xx.blbl.platform.Presentation;
import java.util.ArrayList;
import java.util.List;
import com.xx.blbl.ui.adapter.OnItemClickListener;

/**
 * Adapter behind the in-player settings panel.
 *
 * <p>Direct port of the shipped {@code e5.g}. The list mixes two row kinds,
 * selected by {@link PlayerSettingModel#getType()}: type {@code 1} is a section
 * header ({@code cell_player_setting_head}) and every other type is a normal
 * option row ({@code cell_player_setting}).</p>
 *
 * <p>{@link #b} is the click listener for the currently shown list. The view
 * swaps it whenever it enters a sub-menu, so the holder must read it at click
 * time instead of capturing it when the row is created.</p>
 */
public final class PlayerSettingAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final ArrayList items = new ArrayList();

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public OnItemClickListener itemClickListener;

    /** Replace the whole list (menu level switch). */
    public final void submitItems(List list) {
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(list, "list");
        int size = this.items.size();
        this.items.clear();
        if (size > 0) {
            notifyItemRangeRemoved(0, size);
        }
        this.items.addAll(list);
        notifyItemRangeInserted(0, this.items.size());
    }

    /** Update the value text of one row without rebuilding the list. */
    public final void updateItemValue(int i4, String value) {
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(value, "value");
        if (i4 < this.items.size()) {
            ((PlayerSettingModel) this.items.get(i4)).setShowValue(value);
            notifyItemChanged(i4);
        }
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public final int getItemCount() {
        return this.items.size();
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public final int getItemViewType(int i4) {
        return ((PlayerSettingModel) this.items.get(i4)).getType();
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public final void onBindViewHolder(RecyclerView.ViewHolder holder, int i4) {
        Presentation.bound(holder.itemView);
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(holder, "holder");
        if (holder instanceof PlayerSettingHeaderViewHolder) {
            PlayerSettingHeaderViewHolder header = (PlayerSettingHeaderViewHolder) holder;
            PlayerSettingModel model = (PlayerSettingModel) this.items.get(i4);
            header.titleView.setText(model.getTitle());
            String showValue = model.getShowValue();
            if (TextUtils.isEmpty(showValue)) {
                header.subtitleView.setVisibility(8);
            } else {
                header.subtitleView.setVisibility(0);
                header.subtitleView.setText(showValue);
            }
            return;
        }
        if (holder instanceof PlayerSettingItemViewHolder) {
            PlayerSettingItemViewHolder row = (PlayerSettingItemViewHolder) holder;
            PlayerSettingModel model = (PlayerSettingModel) this.items.get(i4);
            int icon = model.getIcon();
            if (icon == 0) {
                row.iconView.setVisibility(8);
            } else {
                row.iconView.setVisibility(0);
                Glide.with(row.iconView.getContext())
                        .load(Integer.valueOf(model.getIcon()))
                        .into(row.iconView);
            }
            row.primaryTextView.setText(model.getTitle());
            if (TextUtils.isEmpty(model.getShowValue())) {
                row.valueTextView.setVisibility(8);
            } else {
                row.valueTextView.setVisibility(0);
                row.valueTextView.setText(model.getShowValue());
            }
            if (model.getType() == 2) {
                row.checkIconView.setVisibility(model.getCheck() ? 0 : 8);
                row.moreIconView.setVisibility(8);
            } else {
                row.checkIconView.setVisibility(8);
                row.moreIconView.setVisibility(0);
            }
        }
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public final RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int i4) {
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(parent, "parent");
        if (i4 == 1) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.cell_player_setting_head, parent, false);
            kotlin.jvm.internal.Intrinsics.checkNotNull(view);
            return new PlayerSettingHeaderViewHolder(view);
        }
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.cell_player_setting, parent, false);
        kotlin.jvm.internal.Intrinsics.checkNotNull(view);
        return new PlayerSettingItemViewHolder(view, new OnItemClickListener() { // from class: e5.g$onItemClickListener$1
            @Override // a5.c
            public void onClick(View view2, int i7) {
                OnItemClickListener listener = PlayerSettingAdapter.this.itemClickListener;
                if (listener != null) {
                    listener.onClick(view2, i7);
                }
            }
        });
    }
}
