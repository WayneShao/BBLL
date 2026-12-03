package com.xx.blbl.ui.fragment.main;

import android.content.Context;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import com.google.android.flexbox.FlexboxLayout;
import com.xx.blbl.R;
import java.util.List;
import kotlin.collections.CollectionsKt;

final class RecentSearchView {
    private RecentSearchView() {}

    static void show(Context context, TextView title, FlexboxLayout group, List<String> history,
                     View.OnClickListener onWordClick) {
        if (title != null) title.setVisibility(View.VISIBLE);
        if (group == null) return;
        group.setVisibility(View.VISIBLE);
        group.removeAllViews();
        if (context == null) return;

        TypedValue textColor = new TypedValue();
        context.getTheme().resolveAttribute(android.R.attr.textColorPrimary, textColor, true);
        float textSize = context.getResources().getDimension(R.dimen.px30);
        for (String word : CollectionsKt.reversed(history)) {
            TextView chip = new TextView(context);
            chip.setText(word);
            chip.setTag(word);
            chip.setFocusable(true);
            chip.setTextColor(textColor.data);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_PX, textSize);
            chip.setLayoutParams(new FlexboxLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            chip.setPadding(20, 10, 20, 10);
            chip.setBackgroundResource(R.drawable.cell_background);
            chip.setOnClickListener(onWordClick);
            group.addView(chip);
        }
    }
}
