package com.xx.blbl.ui.adapter.search;

import android.view.View;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.appcompat.widget.LinearLayoutCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import kotlin.jvm.internal.Intrinsics;

/**
 * One row of {@code cell_search_recently}: a leading icon plus a title.
 *
 * <p>Direct port of the shipped {@code y5.b}. {@link h5.a} binds the title and
 * picks the icon ({@code ic_history} for a stored search, {@code ic_hot} for a
 * hot word, hidden when {@code hot_id} is {@code "0"}); the container carries
 * the search keyword as its tag and forwards taps with the adapter position.
 * Focus toggles the selected state of the title so the pill background reacts
 * to the remote's focus.</p>
 */
public final class RecentSearchViewHolder extends RecyclerView.ViewHolder {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final AppCompatImageView icon;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final AppCompatTextView title;

    /* JADX INFO: renamed from: c, reason: collision with root package name */
    public final LinearLayoutCompat clickView;

    public RecentSearchViewHolder(View view, com.xx.blbl.ui.adapter.OnItemClickListener onItemClick) {
        super(view);
        Intrinsics.checkNotNullParameter(onItemClick, "onItemClick");
        this.icon = (AppCompatImageView) view.findViewById(R.id.image_icon);
        this.title = (AppCompatTextView) view.findViewById(R.id.text_title);
        LinearLayoutCompat clickView = (LinearLayoutCompat) view.findViewById(R.id.click_view);
        this.clickView = clickView;
        clickView.setOnClickListener(v -> onItemClick.onClick(v, getBindingAdapterPosition()));
        clickView.setOnFocusChangeListener((v, hasFocus) -> this.title.setSelected(hasFocus));
    }
}
