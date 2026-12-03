package com.xx.blbl.ui.adapter.live;

import android.view.View;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.ui.adapter.video.ItemClick;

/**
 * Holder for one live sub-category tile ({@code cell_user}).
 *
 * <p>Direct port of the shipped {@code w5.a}. The tile is an image plus a
 * single-line caption; the shipped holder hid the secondary caption
 * ({@code text_sub}) in its constructor because the category grid only ever
 * shows one label. Clicks dispatch through {@link ItemClick} with
 * {@code getBindingAdapterPosition()}, exactly like the shipped
 * {@code p118s5.b} case {@code 10}.</p>
 */
public final class LiveAreaCategoryHolder extends RecyclerView.ViewHolder {

    public final AppCompatImageView imageView;
    public final AppCompatTextView title;
    public final AppCompatTextView subtitle;

    public LiveAreaCategoryHolder(View view, ItemClick onItemClick) {
        super(view);
        this.imageView = view.findViewById(R.id.imageView);
        this.title = view.findViewById(R.id.textView);
        this.subtitle = view.findViewById(R.id.text_sub);
        view.findViewById(R.id.click_view)
                .setOnClickListener(v -> onItemClick.onClick(v, getBindingAdapterPosition()));
        this.subtitle.setVisibility(View.GONE);
    }
}
