package com.xx.blbl.ui.settings;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;

/**
 * Thin divider under every settings row.
 *
 * <p>Direct port of the shipped {@code p097p5.a}: the drawable is
 * {@code R.drawable.divider}, inset by {@code R.dimen.px50} on both sides, and
 * drawn under each attached child using that child's bottom margin.</p>
 */
public final class SettingsDivider extends RecyclerView.ItemDecoration {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final Drawable dividerDrawable;

    public SettingsDivider(Context context) {
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(context, "context");
        this.dividerDrawable = context.getDrawable(R.drawable.divider);
    }

    @Override // androidx.recyclerview.widget.RecyclerView.ItemDecoration
    public final void onDraw(Canvas c8, RecyclerView recyclerView, RecyclerView.State state) {
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(c8, "c");
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(state, "state");
        Drawable drawable = this.dividerDrawable;
        if (drawable != null) {
            int dimension = (int) recyclerView.getContext().getResources().getDimension(R.dimen.px50);
            int width = recyclerView.getWidth() - dimension;
            int childCount = recyclerView.getChildCount();
            for (int i4 = 0; i4 < childCount; i4++) {
                View childAt = recyclerView.getChildAt(i4);
                ViewGroup.LayoutParams layoutParams = childAt.getLayoutParams();
                kotlin.jvm.internal.Intrinsics.checkNotNull(layoutParams, "null cannot be cast to non-null type androidx.recyclerview.widget.RecyclerView.LayoutParams");
                int bottom = childAt.getBottom() + ((ViewGroup.MarginLayoutParams) layoutParams).bottomMargin;
                drawable.setBounds(dimension, bottom, width, drawable.getIntrinsicHeight() + bottom);
                drawable.draw(c8);
            }
        }
    }
}
