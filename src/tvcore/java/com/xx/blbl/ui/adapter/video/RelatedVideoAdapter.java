package com.xx.blbl.ui.adapter.video;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.ui.adapter.video.ItemClick;
import com.xx.blbl.ui.adapter.video.VideoCardHolder;
import java.util.ArrayList;
import kotlin.Lazy;
import org.koin.java.KoinJavaComponent;

/**
 * Adapter behind the player's related-video rail.
 *
 * <p>Direct port of the shipped {@code p031e5.h}. The rail is a one-column
 * {@code cell_video} list that reuses the normal card holder
 * ({@link VideoCardHolder#bindVideo(VideoModel)}), so titles stay on the normal
 * multi-line style instead of the single-line variant.</p>
 *
 * <p>{@link #b} is the current click callback. The shipped class routed clicks
 * through a shared {@code C0217t} trampoline that read the callback field at
 * click time; {@link #d} keeps that behaviour so the rail still honours a
 * callback swapped in after the holders were created.</p>
 *
 * <p>Unlike the other card adapters, this one sizes each card from the current
 * video width ({@code c5.d.j / 5}) and, when {@link #c} is set, recolours the
 * title and owner line for the player overlay. {@link VideoCardHolder} is
 * shared with the grids, so those two rail-only adjustments are applied here
 * after the holder is built rather than in the holder constructor.</p>
 *
 * <p>Colours go through {@link ContextCompat#getColor}, matching the shipped
 * {@code p000a.a.j} helper: it uses {@code Context.getColor} on API 23+ and the
 * resource fallback below that, so the rail also works at the project's
 * {@code minSdk 21}.</p>
 */
public final class RelatedVideoAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final ArrayList<VideoModel> items = new ArrayList<>();

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public com.xx.blbl.ui.adapter.OnItemClickListener itemClickListener;

    /* JADX INFO: renamed from: c, reason: collision with root package name */
    public boolean useThemeTextColor = true;

    /** Shipped {@code C0217t(this, 27)}: forward the click to the current {@link #b}. */
    public final ItemClick cardClickListener = new ItemClick() {
        @Override
        public void onClick(View view, int position) {
            com.xx.blbl.ui.adapter.OnItemClickListener listener = RelatedVideoAdapter.this.itemClickListener;
            if (listener != null) {
                listener.onClick(view, position);
            }
        }
    };

    private final Lazy<com.xx.blbl.session.SessionState> session = KoinJavaComponent.inject(com.xx.blbl.session.SessionState.class, null, null);

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public final int getItemCount() {
        return this.items.size();
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public final RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.cell_video, parent, false);
        VideoCardHolder holder = new VideoCardHolder(view, this.cardClickListener, false, null);
        Context context = view.getContext();
        holder.clickView.getLayoutParams().width = session().videoWidth / 5;
        if (this.useThemeTextColor) {
            holder.title.setTextColor(ContextCompat.getColor(context, R.color.textColor));
            holder.owner.setTextColor(ContextCompat.getColor(context, R.color.subTextColor));
            holder.avatar.setColorFilter(ContextCompat.getColor(context, R.color.subTextColor));
        }
        return holder;
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public final void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
        Presentation.bound(holder.itemView);
        if (holder instanceof VideoCardHolder) {
            ((VideoCardHolder) holder).bindVideo(this.items.get(position));
        }
    }

    private com.xx.blbl.session.SessionState session() {
        return this.session.getValue();
    }
}
