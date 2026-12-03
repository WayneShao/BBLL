package com.xx.blbl.ui.dialog;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.Build;
import androidx.appcompat.app.AlertDialog;
import com.xx.blbl.R;
import com.xx.blbl.diagnostics.DiagnosticsSession;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.playback.diagnostics.SessionSample;
import com.xx.blbl.ui.view.InAppToast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicBoolean;

public final class DiagnosticsDialog {
    private static final AtomicBoolean saving = new AtomicBoolean();

    private DiagnosticsDialog() { }

    public static void show(Context context) {
        boolean recording = DiagnosticsSession.recording();
        int count = DiagnosticsSession.count();
        String message = context.getString(R.string.diagnostics_explanation,
                context.getString(recording ? R.string.diagnostics_on : R.string.diagnostics_off), count);
        SessionSample sample = DiagnosticsSession.latest();
        if (sample != null) {
            message += "\n\n" + context.getString(R.string.diagnostics_latest,
                    number(sample.bufferedAheadMs, 1000), number(sample.droppedFramesInWindow, 1),
                    number(sample.renderedFramesInWindow, 1), number(sample.audioUnderrunsInWindow, 1));
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(context)
                .setTitle(R.string.playback_diagnostics)
                .setMessage(message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(recording ? R.string.diagnostics_stop : R.string.diagnostics_start,
                        (dialog, which) -> { if (recording) DiagnosticsSession.stop(); else DiagnosticsSession.start(); });
        if (count > 0) builder.setNeutralButton(R.string.diagnostics_save, (dialog, which) -> save(context));
        Presentation.show(builder.create());
    }

    private static String number(long value, int divisor) {
        return value == SessionSample.UNKNOWN ? "?" : Long.toString(value / divisor);
    }

    private static void save(Context context) {
        if (!saving.compareAndSet(false, true)) return;
        Callable<String> report = DiagnosticsSession.report();
        new Thread(() -> {
            String result;
            try {
                File dir = context.getExternalFilesDir(null);
                if (dir == null) dir = context.getFilesDir();
                File file = new File(dir, "last-playback-diagnostics.txt");
                byte[] bytes = report.call().getBytes(StandardCharsets.UTF_8);
                File pending = new File(dir, file.getName() + ".new");
                try {
                    try (FileOutputStream stream = new FileOutputStream(pending)) {
                        stream.write(bytes);
                        stream.getFD().sync();
                    }
                    if (Build.VERSION.SDK_INT >= 26) {
                        Files.move(pending.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE,
                                StandardCopyOption.REPLACE_EXISTING);
                    } else if (!pending.renameTo(file)) {
                        throw new IOException("Could not replace playback report");
                    }
                } finally {
                    if (pending.exists()) pending.delete();
                }
                result = context.getString(R.string.diagnostics_saved, file.getAbsolutePath());
            } catch (Exception error) {
                result = context.getString(R.string.diagnostics_save_failed);
            } finally {
                saving.set(false);
            }
            String message = result;
            new Handler(Looper.getMainLooper()).post(() -> InAppToast.show(context, message, 1));
        }, "BBLL-diagnostics-export").start();
    }
}
