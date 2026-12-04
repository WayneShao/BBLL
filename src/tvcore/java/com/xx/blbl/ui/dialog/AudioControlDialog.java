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
import com.xx.blbl.player.AudioControlPreferences;

/**
 * Remote-friendly dialog for the independent player volume, loudness
 * normalization and audio-only mode.
 *
 * <p>Every option is a focusable chip, so a TV D-pad or the RayNeo touchpad can
 * reach it. Each change is reported immediately and the dialog stays open, so
 * the user can hear the result while adjusting. The dialog is displayed through
 * {@link Presentation#show} so both the plain TV window and the X3 Pro window
 * work.</p>
 *
 * <p>The listener is only a report. If the caller rejects an audio-only switch
 * (no supported audio track, see
 * {@link com.xx.blbl.player.PlayerAudioController#setAudioOnly(boolean)}), it
 * should show {@code R.string.audio_only_no_audio_track} and may re-open the
 * dialog; this view does not own the player state.</p>
 */
public final class AudioControlDialog {

    public interface Listener {
        void onVolumeChanged(int percent);

        void onLoudnessChanged(boolean enabled);

        void onAudioOnlyChanged(boolean enabled);
    }

    static final String TAG_VOLUME_PREFIX = "audio:volume:";
    static final String TAG_VOLUME_DOWN = "audio:volume_down";
    static final String TAG_VOLUME_UP = "audio:volume_up";
    static final String TAG_LOUDNESS_PREFIX = "audio:loudness:";
    static final String TAG_AUDIO_ONLY_PREFIX = "audio:only:";
    static final String TAG_CLOSE = "audio:close";

    private static final int[] VOLUME_PRESETS = {20, 50, 70, 85, 100};
    private static final int VOLUME_STEP = 10;
    private static final int COLOR_ACCENT = 0xFF3D5AFE;
    private static final int COLOR_FOCUS = 0xFF5C7CFF;
    private static final int COLOR_IDLE = 0x33FFFFFF;

    private static final class Toggle {
        final TextView off;
        final TextView on;

        Toggle(TextView off, TextView on) {
            this.off = off;
            this.on = on;
        }

        void select(boolean enabled) {
            this.off.setSelected(!enabled);
            this.on.setSelected(enabled);
        }

        void focus(boolean enabled) {
            (enabled ? this.on : this.off).requestFocus();
        }
    }

    private AudioControlDialog() {
    }

    /**
     * Shows the dialog and returns it so callers and tests can dismiss it.
     *
     * @param volumePercent   current independent volume, 0..100
     * @param loudnessEnabled current loudness-normalization state
     * @param audioOnlyEnabled current audio-only state
     * @param allowAudioOnly  false hides the audio-only section entirely
     */
    public static AppCompatDialog show(Context context, int volumePercent,
            boolean loudnessEnabled, boolean audioOnlyEnabled, boolean allowAudioOnly,
            final Listener listener) {
        final AppCompatDialog dialog = new AppCompatDialog(context, R.style.DialogTheme);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        final LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.dialog_background);
        int horizontal = dp(context, 24);
        root.setPadding(horizontal, dp(context, 18), horizontal, dp(context, 16));

        TextView title = text(context, context.getString(R.string.audio_control_title),
                22, R.color.textColor);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final int[] volume = {AudioControlPreferences.clampPercent(volumePercent)};
        final TextView volumeValue = text(context, volumeText(volume[0]), 15, R.color.subTextColor);
        addHeader(root, context, R.string.audio_volume_label, volumeValue);

        final TextView[] volumeChips = new TextView[VOLUME_PRESETS.length];
        LinearLayout presetRow = new LinearLayout(context);
        presetRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < VOLUME_PRESETS.length; i++) {
            final int preset = VOLUME_PRESETS[i];
            TextView chip = option(context, preset + "%");
            chip.setTag(TAG_VOLUME_PREFIX + preset);
            chip.setOnClickListener(v -> {
                volume[0] = preset;
                selectVolume(volumeChips, volume[0]);
                volumeValue.setText(volumeText(volume[0]));
                if (listener != null) {
                    listener.onVolumeChanged(volume[0]);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) {
                lp.setMarginStart(dp(context, 6));
            }
            presetRow.addView(chip, lp);
            volumeChips[i] = chip;
        }
        root.addView(presetRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout stepRow = new LinearLayout(context);
        stepRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams stepRowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stepRowParams.topMargin = dp(context, 6);
        TextView down = option(context, "-" + VOLUME_STEP + "%");
        down.setTag(TAG_VOLUME_DOWN);
        down.setOnClickListener(v -> {
            volume[0] = AudioControlPreferences.clampPercent(volume[0] - VOLUME_STEP);
            selectVolume(volumeChips, volume[0]);
            volumeValue.setText(volumeText(volume[0]));
            if (listener != null) {
                listener.onVolumeChanged(volume[0]);
            }
        });
        TextView up = option(context, "+" + VOLUME_STEP + "%");
        up.setTag(TAG_VOLUME_UP);
        up.setOnClickListener(v -> {
            volume[0] = AudioControlPreferences.clampPercent(volume[0] + VOLUME_STEP);
            selectVolume(volumeChips, volume[0]);
            volumeValue.setText(volumeText(volume[0]));
            if (listener != null) {
                listener.onVolumeChanged(volume[0]);
            }
        });
        LinearLayout.LayoutParams halfLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        stepRow.addView(down, halfLp);
        LinearLayout.LayoutParams halfLp2 = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        halfLp2.setMarginStart(dp(context, 6));
        stepRow.addView(up, halfLp2);
        root.addView(stepRow, stepRowParams);

        final boolean[] loudness = {loudnessEnabled};
        TextView loudnessValue = text(context,
                context.getString(loudness[0] ? R.string.audio_on : R.string.audio_off),
                15, R.color.subTextColor);
        addHeader(root, context, R.string.audio_loudness_label, loudnessValue);
        final Toggle loudnessToggle = addToggleRow(root, context, TAG_LOUDNESS_PREFIX,
                loudness[0], enabled -> {
                    loudness[0] = enabled;
                    loudnessValue.setText(context.getString(
                            enabled ? R.string.audio_on : R.string.audio_off));
                    if (listener != null) {
                        listener.onLoudnessChanged(enabled);
                    }
                });
        TextView hint = text(context, context.getString(R.string.audio_loudness_hint),
                13, R.color.subTextColor);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintParams.topMargin = dp(context, 4);
        root.addView(hint, hintParams);

        final Toggle audioOnlyToggle;
        if (allowAudioOnly) {
            final boolean[] audioOnly = {audioOnlyEnabled};
            TextView audioOnlyValue = text(context,
                    context.getString(audioOnly[0] ? R.string.audio_on : R.string.audio_off),
                    15, R.color.subTextColor);
            addHeader(root, context, R.string.audio_only_label, audioOnlyValue);
            final TextView audioOnlyState = audioOnlyValue;
            audioOnlyToggle = addToggleRow(root, context, TAG_AUDIO_ONLY_PREFIX,
                    audioOnly[0], enabled -> {
                        audioOnly[0] = enabled;
                        audioOnlyState.setText(context.getString(
                                enabled ? R.string.audio_on : R.string.audio_off));
                        if (listener != null) {
                            listener.onAudioOnlyChanged(enabled);
                        }
                    });
        } else {
            audioOnlyToggle = null;
        }

        LinearLayout footer = new LinearLayout(context);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams footerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        footerParams.topMargin = dp(context, 18);
        TextView close = actionButton(context, R.string.close);
        close.setTag(TAG_CLOSE);
        close.setOnClickListener(v -> dialog.dismiss());
        footer.addView(close, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(footer, footerParams);

        selectVolume(volumeChips, volume[0]);
        loudnessToggle.select(loudness[0]);
        if (audioOnlyToggle != null) {
            audioOnlyToggle.select(audioOnlyEnabled);
        }

        ScrollView scroller = new ScrollView(context);
        scroller.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dialog.setContentView(scroller);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(dialogWidth(context), ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setGravity(Gravity.CENTER);
        }
        dialog.setCanceledOnTouchOutside(true);
        dialog.setOnShowListener(d -> {
            // Land the D-pad on the current volume so the first press is useful.
            TextView focused = volumeChips[0];
            for (TextView chip : volumeChips) {
                if (chip.isSelected()) {
                    focused = chip;
                    break;
                }
            }
            focused.requestFocus();
        });
        Presentation.show(dialog);
        return dialog;
    }

    interface ToggleChange {
        void onToggle(boolean enabled);
    }

    private static Toggle addToggleRow(LinearLayout root, final Context context,
            final String tagPrefix, boolean initial, final ToggleChange change) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowParams.topMargin = dp(context, 2);

        final TextView off = option(context, context.getString(R.string.audio_off));
        off.setTag(tagPrefix + 0);
        final TextView on = option(context, context.getString(R.string.audio_on));
        on.setTag(tagPrefix + 1);
        final Toggle toggle = new Toggle(off, on);

        off.setOnClickListener(v -> {
            toggle.select(false);
            change.onToggle(false);
        });
        on.setOnClickListener(v -> {
            toggle.select(true);
            change.onToggle(true);
        });

        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(off, half);
        LinearLayout.LayoutParams half2 = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        half2.setMarginStart(dp(context, 6));
        row.addView(on, half2);
        root.addView(row, rowParams);
        toggle.select(initial);
        return toggle;
    }

    private static void addHeader(LinearLayout root, Context context, int titleRes,
            TextView valueLabel) {
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, dp(context, 14), 0, dp(context, 6));

        TextView title = text(context, context.getString(titleRes), 16, R.color.textColor);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(valueLabel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private static void selectVolume(TextView[] chips, int percent) {
        for (int i = 0; i < chips.length; i++) {
            chips[i].setSelected(VOLUME_PRESETS[i] == percent);
        }
    }

    private static String volumeText(int percent) {
        return percent + "%";
    }

    private static TextView option(Context context, CharSequence label) {
        TextView view = text(context, label, 15, R.color.white);
        view.setGravity(Gravity.CENTER);
        view.setSingleLine(true);
        view.setFocusable(true);
        view.setClickable(true);
        view.setBackground(optionBackground(context));
        view.setMinHeight(dp(context, 40));
        view.setPadding(dp(context, 4), dp(context, 6), dp(context, 4), dp(context, 6));
        return view;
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

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
