package com.xx.blbl.ui.view.exoplayer;

import android.view.View;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;

/**
 * Header row of the player settings menu ({@code cell_player_setting_head}).
 *
 * <p>Direct port of the shipped {@code x5.a}. It only exposes the two text
 * views the adapter binds: the section title and the optional sub-title.</p>
 */
public final class PlayerSettingHeaderViewHolder extends RecyclerView.ViewHolder {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final AppCompatTextView titleView;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final AppCompatTextView subtitleView;

    public PlayerSettingHeaderViewHolder(View view) {
        super(view);
        this.titleView = (AppCompatTextView) view.findViewById(R.id.textView);
        this.subtitleView = (AppCompatTextView) view.findViewById(R.id.subTextView);
    }
}
