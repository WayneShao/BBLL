package com.xx.blbl.ui.adapter.live;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.xx.blbl.AppController;
import com.xx.blbl.R;
import com.xx.blbl.model.live.LiveAreaCategory;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.ui.adapter.video.ItemClick;

/**
 * Grid adapter for the live sub-category page.
 *
 * <p>Direct port of the shipped {@code p031e5.f} case {@code 2} binding. The
 * shipped class was a five-variant adapter; only the live-category variant is
 * restored here, on the shared {@link com.xx.blbl.ui.b} list base so the
 * replace semantics of {@code p031e5.f.a(List)} (clear, range-remove, refill,
 * range-change) stay the canonical {@code e(List)} implementation. The footer
 * row is disabled because the shipped grid never showed one.</p>
 *
 * <p>The image is loaded with the same plain Glide chain as the shipped code:
 * application context, {@code asDrawable()}, URL, {@code into(imageView)}. The
 * caption is the name when present, then the title overrides it when present.</p>
 */
public final class LiveAreaCategoryGridAdapter extends com.xx.blbl.ui.BaseListAdapter implements ItemClick {

    public LiveAreaCategoryGridAdapter() {
        this.hasMore = false;
    }

    @Override // com.xx.blbl.ui.b
    public RecyclerView.ViewHolder onCreateItemViewHolder(ViewGroup viewGroup, int i4) {
        View view = LayoutInflater.from(viewGroup.getContext())
                .inflate(R.layout.cell_user, viewGroup, false);
        return new LiveAreaCategoryHolder(view, this);
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public void onBindViewHolder(RecyclerView.ViewHolder holder, int i4) {
        Presentation.bound(holder.itemView);
        Object item = getItem(i4);
        if (!(holder instanceof LiveAreaCategoryHolder) || item == null) {
            return;
        }
        LiveAreaCategory category = (LiveAreaCategory) item;
        Glide.with(AppController.accessor.get())
                .asDrawable()
                .load(category.getPic())
                .into(((LiveAreaCategoryHolder) holder).imageView);
        LiveAreaCategoryHolder categoryHolder = (LiveAreaCategoryHolder) holder;
        if (!TextUtils.isEmpty(category.getName())) {
            categoryHolder.title.setText(category.getName());
        }
        if (!TextUtils.isEmpty(category.getTitle())) {
            categoryHolder.title.setText(category.getTitle());
        }
    }

    @Override // com.xx.blbl.ui.adapter.video.ItemClick
    public void onClick(View view, int position) {
        Object item = getItem(position);
        if (item != null) {
            LiveAreaCategoryNavigator.open(view.getContext(), (LiveAreaCategory) item);
        }
    }
}
