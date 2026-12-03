package com.xx.blbl.ui.adapter.video;

import android.view.View;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.search.SearchItemModel;
import com.xx.blbl.model.user.UserInfoModel;

/**
 * Card holder for {@code cell_user}.
 *
 * <p>Direct port of the shipped {@code p153y5.e}, the square avatar card used by
 * the search "user" grid and the following/follower list. The shipped class had
 * no bind methods; both modes bound the three views inline in
 * {@code p031e5.a.onBindViewHolder}, which is reproduced here.</p>
 */
public final class UserCardHolder extends RecyclerView.ViewHolder {

    public final AppCompatImageView imageView;
    public final AppCompatTextView title;
    public final AppCompatTextView sub;

    public UserCardHolder(View view, ItemClick onItemClick, ItemFocus onFocus) {
        super(view);
        this.imageView = view.findViewById(R.id.imageView);
        this.title = view.findViewById(R.id.textView);
        this.sub = view.findViewById(R.id.text_sub);
        ConstraintLayout layout = view.findViewById(R.id.click_view);
        layout.setOnClickListener(v -> onItemClick.onClick(v, getBindingAdapterPosition()));
        layout.setOnFocusChangeListener((v, hasFocus) -> {
            if (onFocus != null) onFocus.onFocus(v, getBindingAdapterPosition());
            title.setSelected(hasFocus);
        });
    }

    /** Shipped mode 4 bind: a search result user. */
    public void bindSearch(SearchItemModel searchItemModel) {
        AvatarThumbnail.load(searchItemModel.getUpic(), this.imageView);
        this.title.setText(searchItemModel.getUname());
        this.sub.setText(searchItemModel.getUsign());
    }

    /** Shipped mode 6 bind: a following/follower user. */
    public void bindUser(UserInfoModel userInfoModel) {
        AvatarThumbnail.load(userInfoModel.getFace(), this.imageView);
        this.title.setText(userInfoModel.getUname());
        this.sub.setText(userInfoModel.getSign());
    }
}
