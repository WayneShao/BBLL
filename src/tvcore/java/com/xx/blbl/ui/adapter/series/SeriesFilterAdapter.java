package com.xx.blbl.ui.adapter.series;

import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.series.AllSeriesFilterModel;
import com.xx.blbl.model.series.AllSeriesFilterOption;
import com.xx.blbl.platform.Presentation;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class SeriesFilterAdapter extends RecyclerView.Adapter<SeriesFilterAdapter.Holder> {
    private final ArrayList<AllSeriesFilterModel> rows = new ArrayList<>();
    private final List<AllSeriesFilterModel> filters = Collections.unmodifiableList(rows);
    private final com.xx.blbl.ui.adapter.OnItemClickListener onClick;
    private final Runnable onFocusGained;

    public SeriesFilterAdapter(com.xx.blbl.ui.adapter.OnItemClickListener onClick, Runnable onFocusGained) {
        this.onClick = onClick;
        this.onFocusGained = onFocusGained;
    }

    public List<AllSeriesFilterModel> filters() { return filters; }

    public void replace(List<AllSeriesFilterModel> data) {
        int previousSize = rows.size();
        rows.clear();
        notifyItemRangeRemoved(0, previousSize);
        rows.addAll(data);
        notifyItemRangeChanged(0, data.size());
    }

    public void select(int row, int option) {
        if (row < 0 || row >= rows.size()) return;
        rows.get(row).setCurrentSelect(option);
        notifyItemChanged(row);
    }

    @Override public int getItemCount() { return rows.size(); }

    @Override public Holder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.cell_series_filter, parent, false);
        Holder holder = new Holder(view);
        View button = view.findViewById(R.id.click_view);
        button.setOnClickListener(v -> onClick.onClick(v, holder.getBindingAdapterPosition()));
        button.setOnFocusChangeListener((v, focused) -> { if (focused) onFocusGained.run(); });
        return holder;
    }

    @Override public void onBindViewHolder(Holder holder, int position) {
        Presentation.bound(holder.itemView);
        AllSeriesFilterModel row = rows.get(position);
        List<AllSeriesFilterOption> options = row.getOptions();
        int index = row.getCurrentSelect();
        boolean nonDefault = options != null && index > 0 && index < options.size();
        String label = row.getTitle();
        if (options != null && !options.isEmpty() && index >= 0) {
            label = options.get(nonDefault ? index : 0).getTitle();
        }
        int color = nonDefault ? holder.accent : holder.primary;
        holder.icon.setImageResource(row.getIconResourceId());
        holder.icon.setColorFilter(color);
        holder.label.setText(label);
        holder.label.setTextColor(color);
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView label;
        final int accent, primary;

        Holder(View view) {
            super(view);
            icon = view.findViewById(R.id.image_icon);
            label = view.findViewById(R.id.text_filter);
            accent = themeValue(view, android.R.attr.colorAccent);
            primary = themeValue(view, android.R.attr.textColorPrimary);
        }

        private static int themeValue(View view, int attribute) {
            TypedValue value = new TypedValue();
            view.getContext().getTheme().resolveAttribute(attribute, value, true);
            return value.data;
        }
    }
}
