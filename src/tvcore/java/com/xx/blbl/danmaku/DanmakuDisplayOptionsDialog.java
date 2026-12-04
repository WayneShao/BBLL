package com.xx.blbl.danmaku;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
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
import com.xx.blbl.R;
import com.xx.blbl.platform.Presentation;

/**
 * Remote-friendly dialog for the rolling switch and the density cap.
 *
 * <p>Like the subtitle style dialog, every option is a focusable, clickable
 * chip, so a D-pad or the RayNeo cursor can reach it.  Choosing an option is
 * reported immediately so the caller can update the live danmaku config; there
 * is no separate apply step.  The dialog is shown through
 * {@link Presentation#show} so both the plain TV window and the X3 Pro window
 * work.</p>
 */
public final class DanmakuDisplayOptionsDialog {

    public interface Listener {
        void onOptionsChanged(DanmakuDisplayOptions options);
    }

    static final String TAG_SCROLL_PREFIX = "danmaku:scroll:";
    static final String TAG_DENSITY_PREFIX = "danmaku:density:";
    static final String TAG_RESET = "danmaku:reset";
    static final String TAG_DONE = "danmaku:done";

    private static final int COLOR_ACCENT = 0xFF3D5AFE;
    private static final int COLOR_FOCUS = 0xFF5C7CFF;
    private static final int COLOR_IDLE = 0x33FFFFFF;

    private interface ValueChange {
        void onValue(int value);
    }

    private interface Label {
        CharSequence text(int value);
    }

    private static final class Section {
        final int[] values;
        final TextView[] options;
        final TextView valueLabel;
        final Label label;

        Section(int[] values, TextView valueLabel, Label label) {
            this.values = values;
            this.options = new TextView[values.length];
            this.valueLabel = valueLabel;
            this.label = label;
        }

        void select(int value) {
            for (int i = 0; i < values.length; i++) {
                options[i].setSelected(values[i] == value);
            }
            valueLabel.setText(label.text(value));
        }

        void focus() {
            for (TextView option : options) {
                if (option.isSelected()) {
                    option.requestFocus();
                    return;
                }
            }
            if (options.length > 0) {
                options[0].requestFocus();
            }
        }
    }

    private DanmakuDisplayOptionsDialog() {
    }

    /**
     * Shows the dialog and returns it so callers and tests can dismiss it.
     */
    public static AppCompatDialog show(Context context, DanmakuDisplayOptions current,
            final Listener listener) {
        final DanmakuDisplayOptions initial = current != null
                ? current : DanmakuDisplayOptions.defaults();
        final boolean[] scroll = {initial.isAllowScroll()};
        final int[] density = {initial.getDensityLevel()};
        final int[] weight = {initial.getWeightLevel()};
        final boolean[] merge = {initial.isMergeDuplicates()};
        final boolean[] blockColor = {initial.isBlockColor()};
        final String[] keywords = {initial.getBlockKeywords()};
        final boolean[] dmMask = {com.xx.blbl.danmaku.mask.DanmakuMaskPreferences.isEnabled(context)};

        final AppCompatDialog dialog = new AppCompatDialog(context, R.style.DialogTheme);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        final LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.dialog_background);
        int horizontal = dp(context, 24);
        root.setPadding(horizontal, dp(context, 18), horizontal, dp(context, 16));

        TextView title = text(context, context.getString(R.string.danmaku_display_title),
                22, R.color.textColor);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView hint = text(context, context.getString(R.string.danmaku_display_hint),
                13, R.color.subTextColor);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintParams.topMargin = dp(context, 4);
        root.addView(hint, hintParams);

        final Runnable commit = new Runnable() {
            @Override
            public void run() {
                if (listener != null) {
                    listener.onOptionsChanged(new DanmakuDisplayOptions(
                            scroll[0], density[0], weight[0], merge[0], blockColor[0], keywords[0]));
                }
            }
        };

        Label scrollLabel = new Label() {
            @Override
            public CharSequence text(int value) {
                return context.getString(value != 0
                        ? R.string.danmaku_display_on : R.string.danmaku_display_off);
            }
        };
        Label densityLabel = new Label() {
            @Override
            public CharSequence text(int value) {
                return context.getString(densityLabelRes(value));
            }
        };

        final Section scrollSection = addSection(root, context,
                R.string.danmaku_display_scroll, new int[]{1, 0},
                TAG_SCROLL_PREFIX, scrollLabel, new ValueChange() {
                    @Override
                    public void onValue(int value) {
                        scroll[0] = value != 0;
                        commit.run();
                    }
                });
        final Section densitySection = addSection(root, context,
                R.string.danmaku_display_density, DanmakuDisplayOptions.densityLevels(),
                TAG_DENSITY_PREFIX, densityLabel, new ValueChange() {
                    @Override
                    public void onValue(int value) {
                        density[0] = DanmakuDisplayOptions.sanitizeDensity(value);
                        commit.run();
                    }
                });

        Label weightLabel = new Label() {
            @Override
            public CharSequence text(int value) {
                return value >= DanmakuDisplayOptions.MIN_WEIGHT && value <= DanmakuDisplayOptions.MAX_WEIGHT
                        ? context.getString(R.string.danmaku_weight_level, value)
                        : context.getString(R.string.danmaku_weight_off);
            }
        };
        Label toggleLabel = new Label() {
            @Override
            public CharSequence text(int value) {
                return context.getString(value != 0
                        ? R.string.danmaku_display_on : R.string.danmaku_display_off);
            }
        };
        final Section weightSection = addSection(root, context,
                R.string.danmaku_weight_label, DanmakuDisplayOptions.weightPresets(),
                "danmaku:weight:", weightLabel, new ValueChange() {
                    @Override
                    public void onValue(int value) {
                        weight[0] = DanmakuDisplayOptions.sanitizeWeight(value);
                        commit.run();
                    }
                });
        final Section mergeSection = addSection(root, context,
                R.string.danmaku_merge_duplicates, new int[]{0, 1},
                "danmaku:merge:", toggleLabel, new ValueChange() {
                    @Override
                    public void onValue(int value) {
                        merge[0] = value != 0;
                        commit.run();
                    }
                });
        final Section colorSection = addSection(root, context,
                R.string.danmaku_block_color, new int[]{0, 1},
                "danmaku:color:", toggleLabel, new ValueChange() {
                    @Override
                    public void onValue(int value) {
                        blockColor[0] = value != 0;
                        commit.run();
                    }
                });
        final Section maskSection = addSection(root, context,
                R.string.dm_mask_option_label, new int[]{0, 1},
                "danmaku:mask:", toggleLabel, new ValueChange() {
                    @Override
                    public void onValue(int value) {
                        dmMask[0] = value != 0;
                        com.xx.blbl.danmaku.mask.DanmakuMaskPreferences.setEnabled(context, dmMask[0]);
                        commit.run();
                    }
                });

        LinearLayout kwRow = new LinearLayout(context);
        kwRow.setOrientation(LinearLayout.HORIZONTAL);
        kwRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams kwRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        kwRowLp.topMargin = dp(context, 14);
        TextView kwTitle = text(context, context.getString(R.string.danmaku_block_keywords), 15, R.color.textColor);
        kwRow.addView(kwTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView kwButton = actionButton(context, R.string.danmaku_block_keywords_empty);
        final Runnable refreshKwLabel = new Runnable() {
            @Override public void run() {
                int count = DanmakuDisplayOptions.parseKeywords(keywords[0]).size();
                kwButton.setText(count == 0
                        ? context.getString(R.string.danmaku_block_keywords_empty)
                        : context.getString(R.string.danmaku_block_keywords_count, count));
            }
        };
        refreshKwLabel.run();
        kwButton.setOnClickListener(v -> showKeywordDialog(context, keywords[0], updated -> {
            keywords[0] = updated;
            refreshKwLabel.run();
            commit.run();
        }));
        kwRow.addView(kwButton);
        root.addView(kwRow, kwRowLp);

        scrollSection.select(scroll[0] ? 1 : 0);
        densitySection.select(density[0]);
        weightSection.select(weight[0]);
        mergeSection.select(merge[0] ? 1 : 0);
        colorSection.select(blockColor[0] ? 1 : 0);
        maskSection.select(dmMask[0] ? 1 : 0);

        LinearLayout footer = new LinearLayout(context);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams footerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        footerParams.topMargin = dp(context, 18);

        TextView reset = actionButton(context, R.string.danmaku_display_reset);
        reset.setTag(TAG_RESET);
        reset.setOnClickListener(v -> {
            DanmakuDisplayOptions defaults = DanmakuDisplayOptions.defaults();
            scroll[0] = defaults.isAllowScroll();
            density[0] = defaults.getDensityLevel();
            weight[0] = defaults.getWeightLevel();
            merge[0] = defaults.isMergeDuplicates();
            blockColor[0] = defaults.isBlockColor();
            keywords[0] = defaults.getBlockKeywords();
            dmMask[0] = false;
            com.xx.blbl.danmaku.mask.DanmakuMaskPreferences.setEnabled(context, false);
            commit.run();
            scrollSection.select(scroll[0] ? 1 : 0);
            densitySection.select(density[0]);
            weightSection.select(weight[0]);
            mergeSection.select(merge[0] ? 1 : 0);
            colorSection.select(blockColor[0] ? 1 : 0);
            maskSection.select(0);
            refreshKwLabel.run();
        });
        footer.addView(reset, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView done = actionButton(context, R.string.danmaku_display_done);
        done.setTag(TAG_DONE);
        done.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams doneParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        doneParams.setMarginStart(dp(context, 8));
        footer.addView(done, doneParams);

        root.addView(footer, footerParams);
        android.widget.ScrollView scroller = new android.widget.ScrollView(context);
        scroller.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dialog.setContentView(scroller);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(dialogWidth(context), ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setGravity(Gravity.CENTER);
        }
        dialog.setCanceledOnTouchOutside(true);
        dialog.setOnShowListener(d -> scrollSection.focus());
        Presentation.show(dialog);
        return dialog;
    }

    static int densityLabelRes(int value) {
        switch (DanmakuDisplayOptions.sanitizeDensity(value)) {
            case DanmakuDisplayOptions.DENSITY_LOOSE:
                return R.string.danmaku_display_density_loose;
            case DanmakuDisplayOptions.DENSITY_STANDARD:
                return R.string.danmaku_display_density_standard;
            case DanmakuDisplayOptions.DENSITY_DENSE:
                return R.string.danmaku_display_density_dense;
            case DanmakuDisplayOptions.DENSITY_UNLIMITED:
            default:
                return R.string.danmaku_display_density_unlimited;
        }
    }

    private static Section addSection(LinearLayout root, final Context context,
            int titleRes, int[] values, String tagPrefix, Label label, ValueChange change) {
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, dp(context, 14), 0, dp(context, 6));

        TextView title = text(context, context.getString(titleRes), 16, R.color.textColor);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView valueLabel = text(context, "", 15, R.color.subTextColor);
        header.addView(valueLabel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final Section section = new Section(values, valueLabel, label);
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);

        for (int i = 0; i < values.length; i++) {
            final int value = values[i];
            TextView option = text(context, label.text(value), 15, R.color.white);
            option.setGravity(Gravity.CENTER);
            option.setSingleLine(true);
            option.setFocusable(true);
            option.setClickable(true);
            option.setBackground(optionBackground(context));
            option.setMinHeight(dp(context, 40));
            option.setPadding(dp(context, 4), dp(context, 6), dp(context, 4), dp(context, 6));
            option.setTag(tagPrefix + value);
            option.setOnClickListener(v -> {
                change.onValue(value);
                section.select(value);
            });

            LinearLayout.LayoutParams optionParams = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) {
                optionParams.setMarginStart(dp(context, 6));
            }
            row.addView(option, optionParams);
            section.options[i] = option;
        }

        root.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return section;
    }

    private static TextView actionButton(Context context, int textRes) {
        TextView view = text(context, context.getString(textRes), 16, R.color.textColor);
        view.setGravity(Gravity.CENTER);
        view.setFocusable(true);
        view.setClickable(true);
        view.setBackground(optionBackground(context));
        view.setMinHeight(dp(context, 44));
        view.setPadding(dp(context, 18), dp(context, 8), dp(context, 18), dp(context, 8));
        return view;
    }

    private static TextView text(Context context, CharSequence value, int sizeSp, int colorRes) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        view.setTextColor(ContextCompat.getColor(context, colorRes));
        return view;
    }

    private static Drawable optionBackground(Context context) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused}, chip(context, COLOR_FOCUS));
        states.addState(new int[]{android.R.attr.state_selected}, chip(context, COLOR_ACCENT));
        states.addState(new int[]{}, chip(context, COLOR_IDLE));
        return states;
    }

    private static Drawable chip(Context context, int color) {
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.RECTANGLE);
        shape.setColor(color);
        shape.setCornerRadius(dp(context, 6));
        return shape;
    }

    /**
     * A fraction of the usable window, so the same dialog fits a TV and one
     * RayNeo eye without fixed device pixels.
     */
    private static int dialogWidth(Context context) {
        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        int window = metrics.widthPixels;
        Activity activity = activity(context);
        if (activity != null) {
            window = Presentation.contentWidth(activity, window);
        }
        int preferred = Math.round(window * 0.62f);
        int min = Math.min(dp(context, 280), window);
        int max = Math.min(dp(context, 960), window);
        return Math.max(min, Math.min(max, preferred));
    }

    private static Activity activity(Context context) {
        Context current = context;
        while (current instanceof ContextWrapper) {
            if (current instanceof Activity) {
                return (Activity) current;
            }
            Context base = ((ContextWrapper) current).getBaseContext();
            if (base == null || base == current) {
                return null;
            }
            current = base;
        }
        return current instanceof Activity ? (Activity) current : null;
    }

    private interface KeywordCallback {
        void onKeywords(String raw);
    }

    private static void showKeywordDialog(Context context, String currentRaw, KeywordCallback callback) {
        final java.util.List<String> active = new java.util.ArrayList<>(
                DanmakuDisplayOptions.parseKeywords(currentRaw));
        final String[] presets = {"剧透", "前方高能", "打卡", "签到", "第一", "哈哈哈哈"};
        final boolean[] checked = new boolean[presets.length];
        for (int i = 0; i < presets.length; i++) {
            checked[i] = active.contains(presets[i].toLowerCase(java.util.Locale.ROOT));
        }
        final android.widget.EditText input = new android.widget.EditText(context);
        input.setHint(R.string.danmaku_keywords_add_hint);
        input.setText(currentRaw != null ? currentRaw : "");
        input.setSingleLine(false);
        input.setMaxLines(3);
        int pad = dp(context, 16);
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, dp(context, 8), pad, dp(context, 4));
        box.addView(input);

        androidx.appcompat.app.AlertDialog dialog = new androidx.appcompat.app.AlertDialog.Builder(context)
                .setTitle(R.string.danmaku_keywords_dialog_title)
                .setMultiChoiceItems(presets, checked, (d, which, isChecked) -> {
                    String token = presets[which].toLowerCase(java.util.Locale.ROOT);
                    java.util.List<String> list = new java.util.ArrayList<>(
                            DanmakuDisplayOptions.parseKeywords(input.getText().toString()));
                    if (isChecked) {
                        if (!list.contains(token)) list.add(token);
                    } else {
                        list.remove(token);
                    }
                    input.setText(DanmakuDisplayOptions.joinKeywords(list));
                })
                .setView(box)
                .setPositiveButton(R.string.danmaku_display_done, (d, w) -> {
                    String joined = DanmakuDisplayOptions.joinKeywords(
                            DanmakuDisplayOptions.parseKeywords(input.getText().toString()));
                    callback.onKeywords(joined);
                })
                .setNeutralButton(R.string.danmaku_keywords_clear, (d, w) -> callback.onKeywords(""))
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        Presentation.show(dialog);
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
