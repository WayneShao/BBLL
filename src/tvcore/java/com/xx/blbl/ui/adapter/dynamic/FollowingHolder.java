package com.xx.blbl.ui.adapter.dynamic;

import android.view.View;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.appcompat.widget.LinearLayoutCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.ui.adapter.video.ItemClick;

/**
 * Row holder for the following-uploader rail ({@code cell_following}).
 *
 * <p>Direct port of the shipped {@code p138v5.d}. The shipped class attached
 * two trampolines to {@code click_view}: {@code p118s5.b} case 4 forwarded the
 * click with {@code getBindingAdapterPosition()}, and
 * {@code ViewOnFocusChangeListenerC0540j} case 4 set {@code text_name} selected
 * so the focus highlight follows the row.</p>
 *
 * <p>Only the view lookup and those two listeners live here; binding the
 * avatar, name, indicator and selected state stays in {@code e5.d}, exactly as
 * in the shipped adapter.</p>
 */
public final class FollowingHolder extends RecyclerView.ViewHolder {

    public final AppCompatImageView avatar;
    public final AppCompatTextView name;
    public final LinearLayoutCompat clickView;
    public final View indicator;

    public FollowingHolder(View view, ItemClick onItemClick) {
        super(view);
        this.avatar = view.findViewById(R.id.image_avatar);
        this.name = view.findViewById(R.id.text_name);
        LinearLayoutCompat layout = view.findViewById(R.id.click_view);
        this.clickView = layout;
        this.indicator = view.findViewById(R.id.indicator);
        layout.setOnClickListener(
                v -> onItemClick.onClick(v, getBindingAdapterPosition()));
        layout.setOnFocusChangeListener((v, hasFocus) -> this.name.setSelected(hasFocus));
    }
}
