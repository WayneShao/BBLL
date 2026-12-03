package h5;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.search.HotWordModel;
import com.xx.blbl.model.search.SearchSuggestModel;
import com.xx.blbl.platform.Presentation;
import java.util.ArrayList;
import java.util.List;
import kotlin.jvm.internal.Intrinsics;

/**
 * Hot-word / search-suggestion list of the search screens.
 *
 * <p>Direct port of the shipped {@code h5.a}. One adapter class serves three
 * modes, selected by the constructor argument:</p>
 * <ul>
 *   <li>{@code 0} – hot words ({@link HotWordModel}) in {@code cell_hot_word},
 *       rendered as {@code "1、keyword"};</li>
 *   <li>{@code 1} – recent searches / hot words ({@link HotWordModel}) in
 *       {@code cell_search_recently}, with the history/hot icon chosen from
 *       {@code hot_id};</li>
 *   <li>{@code 2} (default) – suggestions ({@link SearchSuggestModel}) in
 *       {@code cell_hot_word}.</li>
 * </ul>
 *
 * <p>The host installs its click target into {@link #c}. Every mode forwards
 * taps through the same {@link a5.c} contract, so this class never names the
 * concrete search screens: the old screen supplies {@code x}/{@code v}, the
 * new screen supplies its own {@code a5.c}. {@link #d} is the adapter's own
 * item listener and is what {@link h5.b} / {@link h5.c} call back into.</p>
 */
public final class a extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final int a;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final ArrayList b;

    /* JADX INFO: renamed from: c, reason: collision with root package name */
    public com.xx.blbl.ui.adapter.OnItemClickListener c;

    public final com.xx.blbl.ui.adapter.OnItemClickListener d;

    public a(int i4) {
        this.a = i4;
        this.b = new ArrayList();
        this.d = this::onItemClick;
    }

    /** Replaces the whole list, mirroring the shipped remove/add notification pair. */
    public void a(List list) {
        Intrinsics.checkNotNullParameter(list, "list");
        int size = this.b.size();
        this.b.clear();
        notifyItemRangeRemoved(0, size);
        this.b.addAll(list);
        notifyItemRangeChanged(0, this.b.size());
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public final int getItemCount() {
        return this.b.size();
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public final void onBindViewHolder(RecyclerView.ViewHolder viewHolder, int i4) {
        Presentation.bound(viewHolder.itemView);
        switch (this.a) {
            case 0: {
                b holder = (b) viewHolder;
                HotWordModel model = (HotWordModel) this.b.get(i4);
                holder.b.setTag(model.getKeyword());
                holder.a.setText(String.format("%d\u3001%s",
                        Integer.valueOf(model.getPos()), model.getShow_name()));
                return;
            }
            case 1: {
                c holder = (c) viewHolder;
                HotWordModel model = (HotWordModel) this.b.get(i4);
                holder.c.setTag(model.getKeyword());
                holder.b.setText(model.getShow_name());
                String hotId = model.getHot_id();
                if (Intrinsics.areEqual(hotId, "-1")) {
                    holder.a.setVisibility(View.VISIBLE);
                    holder.a.setImageResource(R.drawable.ic_history);
                } else if (!Intrinsics.areEqual(hotId, "0")) {
                    holder.a.setVisibility(View.VISIBLE);
                    holder.a.setImageResource(R.drawable.ic_hot);
                } else {
                    holder.a.setVisibility(View.GONE);
                    holder.a.setImageResource(R.drawable.ic_history);
                }
                return;
            }
            default: {
                b holder = (b) viewHolder;
                SearchSuggestModel model = (SearchSuggestModel) this.b.get(i4);
                holder.b.setTag(model.getValue());
                holder.a.setText(model.getName());
            }
        }
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public final RecyclerView.ViewHolder onCreateViewHolder(ViewGroup viewGroup, int i4) {
        switch (this.a) {
            case 1:
                return new c(inflate(viewGroup, R.layout.cell_search_recently), this.d);
            case 0:
            default:
                return new b(inflate(viewGroup, R.layout.cell_hot_word), this.d);
        }
    }

    private static View inflate(ViewGroup viewGroup, int layoutRes) {
        View view = LayoutInflater.from(viewGroup.getContext())
                .inflate(layoutRes, viewGroup, false);
        Intrinsics.checkNotNull(view);
        return view;
    }

    /**
     * Shipped {@code e5.k} (modes 0/2) and {@code e5.i} (mode 1) all forwarded
     * the tap to the host object in {@code c}; the concrete screen implements
     * {@link a5.c}.
     */
    private void onItemClick(View view, int i4) {
        com.xx.blbl.ui.adapter.OnItemClickListener target = this.c;
        if (target != null) {
            target.onClick(view, i4);
        }
    }
}
