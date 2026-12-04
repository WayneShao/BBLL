package com.xx.blbl.ui.dialog;

import android.content.Context;
import androidx.appcompat.app.AlertDialog;
import com.xx.blbl.R;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.playback.SleepTimerController;

/** Single-choice sleep timer picker rendered through {@link Presentation#show}. */
public final class SleepTimerDialog {

    public interface Listener {
        void onSleepModeSelected(SleepTimerController.Mode mode);
    }

    private static final SleepTimerController.Mode[] MODES = {
            SleepTimerController.Mode.OFF,
            SleepTimerController.Mode.MINUTES_15,
            SleepTimerController.Mode.MINUTES_30,
            SleepTimerController.Mode.MINUTES_60,
            SleepTimerController.Mode.AFTER_EPISODE,
    };

    private SleepTimerDialog() {
    }

    public static void show(Context context, SleepTimerController.Mode current, Listener listener) {
        if (context == null || listener == null) {
            return;
        }
        String[] labels = {
                context.getString(R.string.sleep_timer_off),
                context.getString(R.string.sleep_timer_15m),
                context.getString(R.string.sleep_timer_30m),
                context.getString(R.string.sleep_timer_60m),
                context.getString(R.string.sleep_timer_after_episode),
        };
        int checked = 0;
        for (int i = 0; i < MODES.length; i++) {
            if (MODES[i] == current) {
                checked = i;
                break;
            }
        }
        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(R.string.sleep_timer_menu)
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    if (which >= 0 && which < MODES.length) {
                        listener.onSleepModeSelected(MODES[which]);
                    }
                    d.dismiss();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        Presentation.show(dialog);
    }

    public static String formatSummary(Context context, SleepTimerController controller, long nowMs) {
        if (context == null || controller == null || !controller.isActive()) {
            return context != null ? context.getString(R.string.sleep_timer_off) : "";
        }
        if (controller.getMode() == SleepTimerController.Mode.AFTER_EPISODE) {
            return context.getString(R.string.sleep_timer_after_episode_short);
        }
        long remainingMs = controller.remainingMs(nowMs);
        long minutes = Math.max(1L, (remainingMs + 59_999L) / 60_000L);
        return context.getString(R.string.sleep_timer_remaining_min, minutes);
    }
}
