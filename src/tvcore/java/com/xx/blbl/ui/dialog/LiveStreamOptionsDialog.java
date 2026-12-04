package com.xx.blbl.ui.dialog;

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
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatDialog;
import androidx.core.content.ContextCompat;
import com.xx.blbl.R;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.playback.live.LiveStreamPlan;
import java.util.List;

/**
 * Remote- and RayNeo-friendly dialog for live room quality, CDN line selection,
 * and quick links to audio control and sleep timer.
 */
public final class LiveStreamOptionsDialog {

    public interface Listener {
        void onSelectQuality(int qn);

        void onSelectLine(int lineIndex);

        default void onOpenAudioControl() {
        }

        default void onOpenSleepTimer() {
        }
    }

    public static final String TAG_QUALITY_PREFIX = "live:quality:";
    public static final String TAG_LINE_PREFIX = "live:line:";
    public static final String TAG_AUDIO_CONTROL = "live:audio";
    public static final String TAG_SLEEP_TIMER = "live:sleep";
    public static final String TAG_CLOSE = "live:close";

    private static final int COLOR_ACCENT = 0xFF3D5AFE;
    private static final int COLOR_FOCUS = 0xFF5C7CFF;
    private static final int COLOR_IDLE = 0x33FFFFFF;

    private LiveStreamOptionsDialog() {
    }

    public static AppCompatDialog show(Context context, LiveStreamPlan plan, final Listener listener) {
        final AppCompatDialog dialog = new AppCompatDialog(context, R.style.DialogTheme);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.dialog_background);
        int horizontal = dp(context, 24);
        root.setPadding(horizontal, dp(context, 18), horizontal, dp(context, 16));

        TextView title = label(context, context.getString(R.string.live_options_title), 22, R.color.textColor);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title, matchWrap());

        TextView firstFocus = null;

        List<LiveStreamPlan.QualityOption> qualities = plan != null ? plan.getQualities() : null;
        int currentQn = plan != null ? plan.getCurrentQn() : 0;
        if (qualities != null && !qualities.isEmpty()) {
            addSectionHeader(root, context, R.string.live_quality_label);
            TextView focusedQuality = addChipGrid(root, context, 3, qualities.size(), i -> {
                LiveStreamPlan.QualityOption opt = qualities.get(i);
                TextView chip = option(context, opt.getLabel());
                chip.setTag(TAG_QUALITY_PREFIX + opt.getQn());
                boolean selected = opt.getQn() == currentQn;
                chip.setSelected(selected);
                chip.setOnClickListener(v -> {
                    dialog.dismiss();
                    if (listener != null) {
                        listener.onSelectQuality(opt.getQn());
                    }
                });
                return chip;
            });
            firstFocus = focusedQuality;
        }

        List<LiveStreamPlan.LineOption> lines = plan != null ? plan.getLines() : null;
        int selectedLine = plan != null ? plan.getSelectedLineIndex() : 0;
        addSectionHeader(root, context, R.string.live_line_label);
        if (lines != null && !lines.isEmpty()) {
            TextView focusedLine = addChipGrid(root, context, 3, lines.size(), i -> {
                LiveStreamPlan.LineOption line = lines.get(i);
                String text = line.getLabel();
                if (text.isEmpty()) {
                    text = "线路 " + (i + 1);
                }
                TextView chip = option(context, text);
                chip.setTag(TAG_LINE_PREFIX + i);
                chip.setSelected(i == selectedLine);
                chip.setOnClickListener(v -> {
                    dialog.dismiss();
                    if (listener != null) {
                        listener.onSelectLine(i);
                    }
                });
                return chip;
            });
            if (firstFocus == null) {
                firstFocus = focusedLine;
            }
        } else {
            TextView empty = label(context, context.getString(R.string.live_no_lines), 14, R.color.subTextColor);
            root.addView(empty, matchWrap());
        }

        addSectionHeader(root, context, R.string.live_tools_label);
        LinearLayout toolRow = new LinearLayout(context);
        toolRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView audioBtn = option(context, context.getString(R.string.audio_control_menu));
        audioBtn.setTag(TAG_AUDIO_CONTROL);
        audioBtn.setOnClickListener(v -> {
            dialog.dismiss();
            if (listener != null) {
                listener.onOpenAudioControl();
            }
        });
        TextView sleepBtn = option(context, context.getString(R.string.sleep_timer_menu));
        sleepBtn.setTag(TAG_SLEEP_TIMER);
        sleepBtn.setOnClickListener(v -> {
            dialog.dismiss();
            if (listener != null) {
                listener.onOpenSleepTimer();
            }
        });
        LinearLayout.LayoutParams half1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        LinearLayout.LayoutParams half2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        half2.setMarginStart(dp(context, 8));
        toolRow.addView(audioBtn, half1);
        toolRow.addView(sleepBtn, half2);
        root.addView(toolRow, matchWrap());

        TextView close = option(context, context.getString(R.string.close));
        close.setTag(TAG_CLOSE);
        close.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams closeLp = matchWrap();
        closeLp.topMargin = dp(context, 14);
        root.addView(close, closeLp);

        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dialog.setContentView(scroll);

        if (firstFocus == null) {
            firstFocus = audioBtn;
        }
        final TextView initialFocus = firstFocus;
        dialog.setOnShowListener(d -> initialFocus.requestFocus());

        Presentation.show(dialog);
        Window window = dialog.getWindow();
        if (window != null) {
            DisplayMetrics dm = context.getResources().getDisplayMetrics();
            int width = Math.min(dp(context, 520), (int) (dm.widthPixels * 0.88f));
            window.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setGravity(Gravity.CENTER);
        }
        return dialog;
    }

    private interface ChipFactory {
        TextView create(int index);
    }

    private static TextView addChipGrid(LinearLayout parent, Context context, int columns, int count, ChipFactory factory) {
        TextView selectedChip = null;
        TextView firstChip = null;
        LinearLayout row = null;
        for (int i = 0; i < count; i++) {
            if (i % columns == 0) {
                row = new LinearLayout(context);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rowLp = matchWrap();
                if (i > 0) {
                    rowLp.topMargin = dp(context, 6);
                }
                parent.addView(row, rowLp);
            }
            TextView chip = factory.create(i);
            if (firstChip == null) {
                firstChip = chip;
            }
            if (chip.isSelected() && selectedChip == null) {
                selectedChip = chip;
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i % columns > 0) {
                lp.setMarginStart(dp(context, 6));
            }
            row.addView(chip, lp);
        }
        return selectedChip != null ? selectedChip : firstChip;
    }

    private static void addSectionHeader(LinearLayout parent, Context context, int textRes) {
        TextView header = label(context, context.getString(textRes), 15, R.color.subTextColor);
        LinearLayout.LayoutParams lp = matchWrap();
        lp.topMargin = dp(context, 12);
        lp.bottomMargin = dp(context, 6);
        parent.addView(header, lp);
    }

    private static TextView option(Context context, String text) {
        TextView view = new TextView(context);
        view.setText(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        view.setTextColor(ContextCompat.getColor(context, R.color.textColor));
        view.setGravity(Gravity.CENTER);
        view.setSingleLine(true);
        view.setFocusable(true);
        view.setFocusableInTouchMode(false);
        view.setClickable(true);
        int padH = dp(context, 10);
        int padV = dp(context, 8);
        view.setPadding(padH, padV, padH, padV);
        view.setBackground(chipBackground(context));
        return view;
    }

    private static Drawable chipBackground(Context context) {
        int radius = dp(context, 8);
        int stroke = dp(context, 2);
        StateListDrawable states = new StateListDrawable();

        GradientDrawable focusedSelected = rounded(COLOR_ACCENT, radius);
        focusedSelected.setStroke(stroke, 0xFFFFFFFF);
        states.addState(new int[]{android.R.attr.state_focused, android.R.attr.state_selected}, focusedSelected);

        GradientDrawable focused = rounded(COLOR_FOCUS, radius);
        focused.setStroke(stroke, 0xFFFFFFFF);
        states.addState(new int[]{android.R.attr.state_focused}, focused);

        GradientDrawable selected = rounded(COLOR_ACCENT, radius);
        states.addState(new int[]{android.R.attr.state_selected}, selected);

        states.addState(new int[0], rounded(COLOR_IDLE, radius));
        return states;
    }

    private static GradientDrawable rounded(int color, int radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radiusPx);
        return d;
    }

    private static TextView label(Context context, String text, int sp, int colorRes) {
        TextView view = new TextView(context);
        view.setText(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        view.setTextColor(ContextCompat.getColor(context, colorRes));
        return view;
    }

    private static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private static int dp(Context context, int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, context.getResources().getDisplayMetrics()));
    }
}
