package com.xx.blbl.diagnostics;

import android.app.Activity;
import android.app.Application;
import android.content.DialogInterface;
import android.os.Looper;
import android.view.View;
import androidx.appcompat.app.AlertDialog;
import androidx.media3.exoplayer.ExoPlayer;
import com.xx.blbl.R;
import com.xx.blbl.ui.dialog.DiagnosticsDialog;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class DiagnosticsDialogTest {
    @Test public void openingIsNotConsentAndStoppingKeepsTheSaveAction() throws Exception {
        try (ActivityController<Activity> host = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = host.get();
            activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);
            ExoPlayer player = new ExoPlayer.Builder(activity).build();
            try {
                DiagnosticsSession.attach(player);
                int frozenCount = DiagnosticsSession.count();
                DiagnosticsDialog.show(activity);
                AlertDialog first = (AlertDialog) ShadowDialog.getLatestDialog();
                assertFalse(DiagnosticsSession.recording());
                assertEquals(frozenCount > 0,
                        first.getButton(DialogInterface.BUTTON_NEUTRAL).getVisibility() == View.VISIBLE);
                first.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
                shadowOf(Looper.getMainLooper()).idle();
                assertTrue(DiagnosticsSession.recording());
                DiagnosticsSession.markReloadStart();
                DiagnosticsSession.markReloadEnd();

                DiagnosticsDialog.show(activity);
                AlertDialog recording = (AlertDialog) ShadowDialog.getLatestDialog();
                String summary = ((android.widget.TextView) recording.findViewById(android.R.id.message)).getText().toString();
                assertTrue(summary.contains("前向缓冲"));
                assertTrue(summary.contains("掉帧：?")); // No renderer on this player; do not report zero.
                assertEquals(activity.getString(R.string.diagnostics_stop),
                        recording.getButton(DialogInterface.BUTTON_POSITIVE).getText().toString());
                recording.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
                shadowOf(Looper.getMainLooper()).idle();

                DiagnosticsDialog.show(activity);
                AlertDialog stopped = (AlertDialog) ShadowDialog.getLatestDialog();
                assertFalse(DiagnosticsSession.recording());
                assertEquals(View.VISIBLE, stopped.getButton(DialogInterface.BUTTON_NEUTRAL).getVisibility());
                File report = new File(activity.getExternalFilesDir(null), "last-playback-diagnostics.txt");
                String expected = DiagnosticsSession.report().call();
                assertTrue(expected.contains("reload-start"));
                assertTrue(expected.contains("reload-end"));
                Files.write(report.toPath(), "previous recording".getBytes(StandardCharsets.UTF_8));
                stopped.getButton(DialogInterface.BUTTON_NEUTRAL).performClick();
                shadowOf(Looper.getMainLooper()).idle();
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
                String actual;
                do {
                    actual = new String(Files.readAllBytes(report.toPath()), StandardCharsets.UTF_8);
                    if (actual.equals(expected)) break;
                    Thread.sleep(10);
                } while (System.nanoTime() < deadline);
                assertEquals(expected, actual);
            } finally {
                DiagnosticsSession.stop();
                DiagnosticsSession.detach(player);
                player.release();
            }
        }
    }
}
