package e5;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.xx.blbl.R;
import com.xx.blbl.model.common.PlayerSettingModel;
import com.xx.blbl.platform.Presentation;
import java.util.ArrayList;
import java.util.List;
import a5.c;
import x5.a;
import x5.b;

/**
 * Adapter behind the in-player settings panel.
 *
 * <p>Direct port of the shipped {@code e5.g}. The list mixes two row kinds,
 * selected by {@link PlayerSettingModel#getType()}: type {@code 1} is a section
 * header ({@code cell_player_setting_head}) and every other type is a normal
 * option row ({@code cell_player_setting}).</p>
 *
 * <p>{@link #b} is the click listener for the currently shown list. The view
 * swaps it whenever it enters a sub-menu, so the holder must read it at click
 * time instead of capturing it when the row is created.</p>
 */
public final class g extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final ArrayList a = new ArrayList();

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public c b;

    /** Replace the whole list (menu level switch). */
    public final void a(List list) {
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(list, "list");
        int size = this.a.size();
        this.a.clear();
        if (size > 0) {
            notifyItemRangeRemoved(0, size);
        }
        this.a.addAll(list);
        notifyItemRangeInserted(0, this.a.size());
    }

    /** Update the value text of one row without rebuilding the list. */
    public final void b(int i4, String value) {
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(value, "value");
        if (i4 < this.a.size()) {
            ((PlayerSettingModel) this.a.get(i4)).setShowValue(value);
            notifyItemChanged(i4);
        }
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public final int getItemCount() {
        return this.a.size();
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public final int getItemViewType(int i4) {
        return ((PlayerSettingModel) this.a.get(i4)).getType();
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public final void onBindViewHolder(RecyclerView.ViewHolder holder, int i4) {
        Presentation.bound(holder.itemView);
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(holder, "holder");
        if (holder instanceof a) {
            a header = (a) holder;
            PlayerSettingModel model = (PlayerSettingModel) this.a.get(i4);
            header.a.setText(model.getTitle());
            String showValue = model.getShowValue();
            if (TextUtils.isEmpty(showValue)) {
                header.b.setVisibility(8);
            } else {
                header.b.setVisibility(0);
                header.b.setText(showValue);
            }
            return;
        }
        if (holder instanceof b) {
            b row = (b) holder;
            PlayerSettingModel model = (PlayerSettingModel) this.a.get(i4);
            int icon = model.getIcon();
            if (icon == 0) {
                row.a.setVisibility(8);
            } else {
                row.a.setVisibility(0);
                Glide.with(row.a.getContext())
                        .load(Integer.valueOf(model.getIcon()))
                        .into(row.a);
            }
            row.b.setText(model.getTitle());
            if (TextUtils.isEmpty(model.getShowValue())) {
                row.c.setVisibility(8);
            } else {
                row.c.setVisibility(0);
                row.c.setText(model.getShowValue());
            }
            if (model.getType() == 2) {
                row.e.setVisibility(model.getCheck() ? 0 : 8);
                row.d.setVisibility(8);
            } else {
                row.e.setVisibility(8);
                row.d.setVisibility(0);
            }
        }
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public final RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int i4) {
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(parent, "parent");
        if (i4 == 1) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.cell_player_setting_head, parent, false);
            kotlin.jvm.internal.Intrinsics.checkNotNull(view);
            return new a(view);
        }
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.cell_player_setting, parent, false);
        kotlin.jvm.internal.Intrinsics.checkNotNull(view);
        return new b(view, new c() { // from class: e5.g$onItemClickListener$1
            @Override // a5.c
            public void onClick(View view2, int i7) {
                c listener = g.this.b;
                if (listener != null) {
                    listener.onClick(view2, i7);
                }
            }
        });
    }
}
