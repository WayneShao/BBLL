package com.xx.blbl.ui.adapter.detail.video;

import android.view.View;
import android.view.ViewGroup;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.platform.Presentation;

/**
 * Blank lane created for the shipped {@code -1} row type.
 *
 * <p>Direct port of the shipped {@code p160z5.i}: a {@code cell_series_lane}
 * with a horizontal list whose adapter has no items. The shipped holder never
 * assigns a title, so the layout's default title stays in place. The mode-3
 * bind branch matches no holder class for this row, so binding is a no-op.</p>
 */
final class VideoDetailBlankHolder extends RecyclerView.ViewHolder {

    VideoDetailBlankHolder(View view) {
        super(view);
        RecyclerView list = view.findViewById(R.id.recyclerView);
        list.setLayoutManager(
                new LinearLayoutManager(view.getContext(), LinearLayoutManager.HORIZONTAL, false));
        list.setAdapter(new EmptyAdapter());
    }

    /** The shipped empty {@code p055i5.c} list. */
    private static final class EmptyAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

        @Override
        public int getItemCount() {
            return 0;
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            throw new IllegalStateException("the empty lane has no rows");
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            Presentation.bound(holder.itemView);
        }
    }
}
