package com.xx.blbl.ui.fragment.main;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatDialog;
import androidx.core.content.ContextCompat;
import com.google.android.flexbox.FlexWrap;
import com.google.android.flexbox.FlexboxLayout;
import com.xx.blbl.R;
import com.xx.blbl.model.search.SearchVideoFilter;
import com.xx.blbl.platform.Presentation;

/** Multi-row chip dialog for search duration and zone filtering. */
public final class SearchFilterDialog {

    public interface Listener {
        void onFilterApplied(SearchVideoFilter filter);
    }

    public static final String TAG_DURATION_PREFIX = "search_filter_duration:";
    public static final String TAG_TID_PREFIX = "search_filter_tid:";
    public static final String TAG_APPLY = "search_filter_apply";
    public static final String TAG_RESET = "search_filter_reset";

    private static final int COLOR_ACCENT = 0xFF3D5AFE;
    private static final int COLOR_FOCUS = 0xFF5C7CFF;
    private static final int COLOR_IDLE = 0x33FFFFFF;

    private SearchFilterDialog() {
    }

    public static AppCompatDialog show(Context context, SearchVideoFilter current,
            final Listener listener) {
        final SearchVideoFilter initial = current != null ? current : SearchVideoFilter.DEFAULT;
        final int[] duration = {initial.getDuration()};
        final int[] tid = {initial.getTid()};

        final AppCompatDialog dialog = new AppCompatDialog(context, R.style.DialogTheme);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.dialog_background);
        int pad = dp(context, 22);
        root.setPadding(pad, dp(context, 16), pad, dp(context, 14));

        TextView title = label(context, context.getString(R.string.search_filter_title), 21,
                R.color.textColor);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        final int[] durations = SearchVideoFilter.durationValues();
        final TextView[] durationChips = new TextView[durations.length];
        addSection(root, context, R.string.search_filter_duration, durations,
                TAG_DURATION_PREFIX, durationChips, false);

        final int[] tids = SearchVideoFilter.tidValues();
        final TextView[] tidChips = new TextView[tids.length];
        addSection(root, context, R.string.search_filter_zone, tids,
                TAG_TID_PREFIX, tidChips, true);

        final Runnable refresh = new Runnable() {
            @Override
            public void run() {
                sync(durationChips, durations, duration[0]);
                sync(tidChips, tids, tid[0]);
            }
        };
        for (int i = 0; i < durationChips.length; i++) {
            final int value = durations[i];
            durationChips[i].setOnClickListener(v -> {
                duration[0] = value;
                refresh.run();
            });
        }
        for (int i = 0; i < tidChips.length; i++) {
            final int value = tids[i];
            tidChips[i].setOnClickListener(v -> {
                tid[0] = value;
                refresh.run();
            });
        }
        refresh.run();

        LinearLayout footer = new LinearLayout(context);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.END);
        LinearLayout.LayoutParams footerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        footerLp.topMargin = dp(context, 16);

        TextView reset = chip(context, context.getString(R.string.search_filter_reset));
        reset.setTag(TAG_RESET);
        reset.setOnClickListener(v -> {
            duration[0] = SearchVideoFilter.DURATION_ALL;
            tid[0] = SearchVideoFilter.TID_ALL;
            if (listener != null) {
                listener.onFilterApplied(SearchVideoFilter.DEFAULT);
            }
            dialog.dismiss();
        });
        LinearLayout.LayoutParams resetLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        resetLp.setMarginEnd(dp(context, 10));
        footer.addView(reset, resetLp);

        TextView apply = chip(context, context.getString(R.string.search_filter_apply));
        apply.setTag(TAG_APPLY);
        apply.setOnClickListener(v -> {
            if (listener != null) {
                listener.onFilterApplied(new SearchVideoFilter(duration[0], tid[0]));
            }
            dialog.dismiss();
        });
        footer.addView(apply, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(footer, footerLp);

        dialog.setContentView(root);
        Window window = dialog.getWindow();
        if (window != null) {
            DisplayMetrics dm = context.getResources().getDisplayMetrics();
            window.setLayout(Math.min(dp(context, 640), Math.round(dm.widthPixels * 0.92f)),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setGravity(Gravity.CENTER);
        }
        dialog.setCanceledOnTouchOutside(true);
        dialog.setOnShowListener(d -> {
            if (durationChips.length > 0) {
                durationChips[0].requestFocus();
            }
        });
        Presentation.show(dialog);
        return dialog;
    }

    private static void addSection(LinearLayout root, Context context, int titleRes,
            int[] values, String tagPrefix, TextView[] out, boolean zone) {
        TextView header = label(context, context.getString(titleRes), 14, R.color.subTextColor);
        LinearLayout.LayoutParams headerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headerLp.topMargin = dp(context, 12);
        root.addView(header, headerLp);

        FlexboxLayout row = new FlexboxLayout(context);
        row.setFlexWrap(FlexWrap.WRAP);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dp(context, 6);
        for (int i = 0; i < values.length; i++) {
            final int value = values[i];
            TextView item = chip(context, zone
                    ? SearchVideoFilter.zoneLabel(value)
                    : SearchVideoFilter.durationLabel(value));
            item.setTag(tagPrefix + value);
            FlexboxLayout.LayoutParams lp = new FlexboxLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, dp(context, 8), dp(context, 8));
            row.addView(item, lp);
            out[i] = item;
        }
        root.addView(row, rowLp);
    }

    private static void sync(TextView[] chips, int[] values, int selected) {
        for (int i = 0; i < chips.length; i++) {
            chips[i].setSelected(values[i] == selected);
        }
    }

    private static TextView label(Context context, String text, float sp, int colorRes) {
        TextView tv = new TextView(context);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTextColor(ContextCompat.getColor(context, colorRes));
        return tv;
    }

    private static TextView chip(Context context, String text) {
        TextView tv = new TextView(context);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tv.setTextColor(ContextCompat.getColor(context, R.color.textColor));
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(context, 12), dp(context, 8), dp(context, 12), dp(context, 8));
        tv.setFocusable(true);
        tv.setFocusableInTouchMode(false);
        tv.setClickable(true);
        tv.setBackground(chipBg(context));
        return tv;
    }

    private static Drawable chipBg(Context context) {
        float radius = dp(context, 8);
        int stroke = dp(context, 2);
        StateListDrawable states = new StateListDrawable();

        GradientDrawable focusedSelected = new GradientDrawable();
        focusedSelected.setColor(COLOR_ACCENT);
        focusedSelected.setCornerRadius(radius);
        focusedSelected.setStroke(stroke, 0xFFFFFFFF);
        states.addState(new int[]{android.R.attr.state_focused, android.R.attr.state_selected},
                focusedSelected);

        GradientDrawable focused = new GradientDrawable();
        focused.setColor(COLOR_FOCUS);
        focused.setCornerRadius(radius);
        focused.setStroke(stroke, 0xFFFFFFFF);
        states.addState(new int[]{android.R.attr.state_focused}, focused);

        GradientDrawable selected = new GradientDrawable();
        selected.setColor(COLOR_ACCENT);
        selected.setCornerRadius(radius);
        states.addState(new int[]{android.R.attr.state_selected}, selected);

        GradientDrawable idle = new GradientDrawable();
        idle.setColor(COLOR_IDLE);
        idle.setCornerRadius(radius);
        states.addState(new int[0], idle);
        return states;
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
