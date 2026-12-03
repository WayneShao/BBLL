package com.xx.blbl.ui.view.exoplayer;

import android.annotation.SuppressLint;
import android.view.View;
import android.widget.TextView;
import androidx.media3.common.util.Util;
import androidx.recyclerview.widget.RecyclerView;

/* JADX INFO: loaded from: classes.dex */
public class SubSettingViewHolder extends RecyclerView.ViewHolder {
    public final View checkView;
    public final TextView textView;

    @SuppressLint({"UnsafeOptInUsageError"})
    public SubSettingViewHolder(View view) {
        super(view);
        if (Util.SDK_INT < 26) {
            view.setFocusable(true);
        }
        this.textView = (TextView) view.findViewById(com.xx.blbl.R.id.exo_text);
        this.checkView = view.findViewById(com.xx.blbl.R.id.exo_check);
    }
}
