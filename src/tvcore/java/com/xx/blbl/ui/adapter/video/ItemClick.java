package com.xx.blbl.ui.adapter.video;

import android.view.View;

/**
 * Item click contract for the video adapters.
 *
 * <p>Direct port of the shipped {@code p006a5.c} interface. Holders dispatch through
 * {@link #onClick(View, int)} with {@code getBindingAdapterPosition()} so the adapter
 * always sees the current adapter position, never the stale layout position.</p>
 */
public interface ItemClick {

    /** Shipped {@code p006a5.c.onClick(View, int)}. */
    void onClick(View view, int position);
}
