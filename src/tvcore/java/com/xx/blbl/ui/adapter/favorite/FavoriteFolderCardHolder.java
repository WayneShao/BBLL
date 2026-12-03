package com.xx.blbl.ui.adapter.favorite;

import android.view.View;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.ui.adapter.video.ItemClick;

/**
 * Row holder for {@code cell_video} in the favorite-folder detail list.
 *
 * <p>Direct port of the shipped {@code p138v5.b}. The shipped holder hid the
 * avatar, the duration, both stat icons and both stat labels while keeping the
 * owner slot visible; the folder adapter later fills the owner slot with the
 * favorite time and re-shows the counters only when the media has
 * {@code cnt_info}. It is a distinct holder from
 * {@link com.xx.blbl.ui.adapter.video.VideoCardHolder}, which leaves avatar and
 * duration visible.</p>
 */
public final class FavoriteFolderCardHolder extends RecyclerView.ViewHolder {

    public final AppCompatImageView imageView;
    public final AppCompatTextView title;
    public final AppCompatTextView owner;
    public final AppCompatTextView playCount;
    public final AppCompatImageView playIcon;
    public final AppCompatTextView danmakuCount;
    public final AppCompatImageView danmakuIcon;

    public FavoriteFolderCardHolder(View view, ItemClick onItemClick) {
        super(view);
        this.imageView = view.findViewById(R.id.imageView);
        this.title = view.findViewById(R.id.textView);
        this.owner = view.findViewById(R.id.textView_owner);
        this.playCount = view.findViewById(R.id.text_play_count);
        this.playIcon = view.findViewById(R.id.icon_play_count);
        this.danmakuCount = view.findViewById(R.id.text_danmaku_count);
        this.danmakuIcon = view.findViewById(R.id.icon_danmaku);
        ConstraintLayout layout = view.findViewById(R.id.click_view);
        layout.setOnClickListener(v -> onItemClick.onClick(v, getBindingAdapterPosition()));
        view.findViewById(R.id.image_avatar).setVisibility(View.GONE);
        this.playIcon.setVisibility(View.GONE);
        this.danmakuIcon.setVisibility(View.GONE);
        this.playCount.setVisibility(View.GONE);
        this.danmakuCount.setVisibility(View.GONE);
        view.findViewById(R.id.text_duration).setVisibility(View.GONE);
    }
}
