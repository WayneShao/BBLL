package com.xx.blbl.ui.adapter.video;

import android.view.View;

/** Tracks the last card reported by a holder, using its current adapter position. */
public interface ItemFocus {
    void onFocus(View view, int position);
}
