package com.xx.blbl.ui.adapter.live;

import android.view.View;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.ui.view.WrapContentGirdLayoutManager;
import com.xx.blbl.ui.adapter.video.SeriesCardAdapter;
import java.util.List;

/**
 * Holder for one horizontal lane on the live page.
 *
 * <p>Direct port of the shipped {@code w5.c}. A lane is a title plus a
 * four-column grid of live rooms; the grid adapter is the shared
 * {@link e5.a} in "lane" mode ({@code 2}). When the lane has no rooms both the
 * title and the grid are hidden, so an empty lane collapses to nothing
 * instead of showing an empty row.</p>
 *
 * <p>Note on the layout manager: the shipped bytecode calls the synthetic
 * one-argument {@code WrapContentGirdLayoutManager(int)} that R8 creates for
 * Kotlin default arguments (span count 4, vertical). The canonical source
 * passes the context explicitly, which is the same layout manager the other
 * grids in this tree use.</p>
 */
public final class LiveLaneViewHolder extends RecyclerView.ViewHolder {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final AppCompatTextView titleView;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final RecyclerView recyclerView;

    /* JADX INFO: renamed from: c, reason: collision with root package name */
    public final SeriesCardAdapter roomAdapter;

    public LiveLaneViewHolder(View view) {
        super(view);
        this.titleView = (AppCompatTextView) view.findViewById(R.id.top_title);
        RecyclerView recyclerView = (RecyclerView) view.findViewById(R.id.recyclerView);
        this.recyclerView = recyclerView;
        SeriesCardAdapter aVar = new SeriesCardAdapter(2);
        aVar.hasMore = false;
        this.roomAdapter = aVar;
        recyclerView.setLayoutManager(new WrapContentGirdLayoutManager(view.getContext(), 4));
        recyclerView.setAdapter(aVar);
    }

    /** Shows the lane with {@code str} as title, or hides it when empty. */
    public final void bindLane(String str, List list) {
        RecyclerView recyclerView = this.recyclerView;
        AppCompatTextView appCompatTextView = this.titleView;
        if (list == null || list.isEmpty()) {
            appCompatTextView.setVisibility(8);
            recyclerView.setVisibility(8);
            return;
        }
        appCompatTextView.setVisibility(0);
        recyclerView.setVisibility(0);
        appCompatTextView.setText(str);
        this.roomAdapter.replaceItems(list);
    }
}
