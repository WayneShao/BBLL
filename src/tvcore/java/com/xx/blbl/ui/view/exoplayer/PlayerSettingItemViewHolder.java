package com.xx.blbl.ui.view.exoplayer;

import android.view.View;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.ui.adapter.OnItemClickListener;

/**
 * Selectable row of the player settings menu ({@code cell_player_setting}).
 *
 * <p>Direct port of the shipped {@code x5.b}. The icon, primary text, optional
 * value text, the "more" chevron and the "selected" check are bound by
 * {@link e5.g}. Tapping the row forwards the adapter position so the current
 * menu level can resolve the clicked value.</p>
 */
public final class PlayerSettingItemViewHolder extends RecyclerView.ViewHolder {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final AppCompatImageView iconView;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final AppCompatTextView primaryTextView;

    /* JADX INFO: renamed from: c, reason: collision with root package name */
    public final AppCompatTextView valueTextView;

    public final AppCompatImageView moreIconView;
    public final AppCompatImageView checkIconView;

    public PlayerSettingItemViewHolder(View view, OnItemClickListener onItemClickListener) {
        super(view);
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(onItemClickListener, "onItemClickListener");
        this.iconView = (AppCompatImageView) view.findViewById(R.id.imageView);
        this.primaryTextView = (AppCompatTextView) view.findViewById(R.id.text_view_primary);
        this.valueTextView = (AppCompatTextView) view.findViewById(R.id.text_view_sub);
        this.moreIconView = (AppCompatImageView) view.findViewById(R.id.icon_more);
        this.checkIconView = (AppCompatImageView) view.findViewById(R.id.icon_check);
        view.findViewById(R.id.click_view).setOnClickListener(
                v -> onItemClickListener.onClick(v, getBindingAdapterPosition()));
    }
}
