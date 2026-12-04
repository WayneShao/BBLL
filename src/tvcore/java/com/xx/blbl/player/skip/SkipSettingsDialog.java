package com.xx.blbl.player.skip;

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
import com.xx.blbl.R;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.playback.skip.SkipSegmentTracker;

/** Remote- and RayNeo-friendly chip dialog for OP/ED and SponsorBlock skip modes. */
public final class SkipSettingsDialog {

    private static final int COLOR_ACCENT = 0xFF3D5AFE;
    private static final int COLOR_FOCUS = 0xFF5C7CFF;
    private static final int COLOR_IDLE = 0x33FFFFFF;
    private static final int[] MODES = {
            SkipSegmentTracker.MODE_OFF,
            SkipSegmentTracker.MODE_PROMPT,
            SkipSegmentTracker.MODE_AUTO,
    };

    private SkipSettingsDialog() {
    }

    public static AppCompatDialog show(Context context, Runnable onChanged) {
        final int[] opEd = {SkipPreferences.getOpEdMode(context)};
        final int[] sb = {SkipPreferences.getSponsorBlockMode(context)};

        final AppCompatDialog dialog = new AppCompatDialog(context, R.style.DialogTheme);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.dialog_background);
        int hPad = dp(context, 24);
        root.setPadding(hPad, dp(context, 18), hPad, dp(context, 16));

        TextView title = label(context, context.getString(R.string.skip_settings_menu), 20, R.color.textColor);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView hint = label(context, context.getString(R.string.skip_sponsorblock_hint), 12, R.color.subTextColor);
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintLp.topMargin = dp(context, 4);
        root.addView(hint, hintLp);

        TextView[] opEdChips = addModeRow(root, context, R.string.skip_oped_title, opEd[0], mode -> {
            opEd[0] = mode;
            SkipPreferences.setOpEdMode(context, mode);
            if (onChanged != null) onChanged.run();
        });
        addModeRow(root, context, R.string.skip_sponsorblock_title, sb[0], mode -> {
            sb[0] = mode;
            SkipPreferences.setSponsorBlockMode(context, mode);
            if (onChanged != null) onChanged.run();
        });

        LinearLayout footer = new LinearLayout(context);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.END);
        LinearLayout.LayoutParams footLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        footLp.topMargin = dp(context, 16);
        TextView done = chip(context, context.getString(R.string.danmaku_display_done));
        done.setOnClickListener(v -> dialog.dismiss());
        footer.addView(done);
        root.addView(footer, footLp);

        dialog.setContentView(root);
        Window w = dialog.getWindow();
        if (w != null) {
            DisplayMetrics dm = context.getResources().getDisplayMetrics();
            int width = Math.min(dp(context, 520), Math.round(dm.widthPixels * 0.90f));
            w.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.CENTER);
        }
        dialog.setCanceledOnTouchOutside(true);
        dialog.setOnShowListener(d -> {
            for (TextView tv : opEdChips) {
                if (tv.isSelected()) {
                    tv.requestFocus();
                    return;
                }
            }
            if (opEdChips.length > 0) opEdChips[0].requestFocus();
        });
        Presentation.show(dialog);
        return dialog;
    }

    private interface ModeSelect {
        void onMode(int mode);
    }

    private static TextView[] addModeRow(LinearLayout parent, Context context, int titleRes,
            int initial, ModeSelect listener) {
        TextView header = label(context, context.getString(titleRes), 15, R.color.textColor);
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hLp.topMargin = dp(context, 14);
        parent.addView(header, hLp);

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rLp.topMargin = dp(context, 8);

        TextView[] chips = new TextView[MODES.length];
        for (int i = 0; i < MODES.length; i++) {
            final int mode = MODES[i];
            TextView tv = chip(context, SkipPreferences.modeShortLabel(context, mode));
            tv.setSelected(mode == initial);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.setMarginStart(dp(context, 8));
            tv.setOnClickListener(v -> {
                for (int j = 0; j < MODES.length; j++) {
                    chips[j].setSelected(MODES[j] == mode);
                }
                listener.onMode(mode);
            });
            chips[i] = tv;
            row.addView(tv, lp);
        }
        parent.addView(row, rLp);
        return chips;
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
        tv.setPadding(dp(context, 12), dp(context, 9), dp(context, 12), dp(context, 9));
        tv.setFocusable(true);
        tv.setFocusableInTouchMode(false);
        tv.setClickable(true);
        tv.setBackground(chipBg(context));
        return tv;
    }

    private static Drawable chipBg(Context context) {
        float r = dp(context, 8);
        int stroke = dp(context, 2);
        StateListDrawable sld = new StateListDrawable();
        GradientDrawable focusedSelected = new GradientDrawable();
        focusedSelected.setColor(COLOR_ACCENT);
        focusedSelected.setCornerRadius(r);
        focusedSelected.setStroke(stroke, 0xFFFFFFFF);
        sld.addState(new int[]{android.R.attr.state_focused, android.R.attr.state_selected}, focusedSelected);

        GradientDrawable focused = new GradientDrawable();
        focused.setColor(COLOR_FOCUS);
        focused.setCornerRadius(r);
        focused.setStroke(stroke, 0xFFFFFFFF);
        sld.addState(new int[]{android.R.attr.state_focused}, focused);

        GradientDrawable selected = new GradientDrawable();
        selected.setColor(COLOR_ACCENT);
        selected.setCornerRadius(r);
        sld.addState(new int[]{android.R.attr.state_selected}, selected);

        GradientDrawable idle = new GradientDrawable();
        idle.setColor(COLOR_IDLE);
        idle.setCornerRadius(r);
        sld.addState(new int[0], idle);
        return sld;
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
