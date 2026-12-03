package com.xx.blbl.ui.settings;

import android.view.View;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.ui.adapter.OnItemClickListener;

/**
 * Row of the TV settings list ({@code cell_setting}).
 *
 * <p>Direct port of the shipped {@code p138v5.i}. The shipped holder was built
 * with the adapter's own click shim, and that shim resolved the adapter's
 * current listener when the row was tapped. The adapter swaps its listener
 * whenever the user changes category, so this holder keeps the adapter and
 * reads {@link SettingsAdapter#c} at click time instead of capturing it.</p>
 *
 * <p>The shipped long-click callback only read the binding adapter position and
 * returned {@code false}, so the row does not consume long presses.</p>
 */
public final class SettingsItemHolder extends RecyclerView.ViewHolder {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final AppCompatTextView titleView;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final AppCompatTextView subtitleView;

    public SettingsItemHolder(View view, final SettingsAdapter adapter) {
        super(view);
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(adapter, "adapter");
        this.titleView = (AppCompatTextView) view.findViewById(R.id.text_title);
        this.subtitleView = (AppCompatTextView) view.findViewById(R.id.text_sub);
        View clickView = view.findViewById(R.id.click_view);
        clickView.setOnClickListener(new View.OnClickListener() { // from class: com.xx.blbl.ui.settings.SettingsItemHolder$onItemClickListener$1
            @Override // android.view.View.OnClickListener
            public void onClick(View v) {
                OnItemClickListener listener = adapter.itemClickListener;
                if (listener != null) {
                    listener.onClick(v, getBindingAdapterPosition());
                }
            }
        });
        clickView.setOnLongClickListener(new View.OnLongClickListener() { // from class: com.xx.blbl.ui.settings.SettingsItemHolder$onItemLongClickListener$1
            @Override // android.view.View.OnLongClickListener
            public boolean onLongClick(View v) {
                getBindingAdapterPosition();
                return false;
            }
        });
    }
}
