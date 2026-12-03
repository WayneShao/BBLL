package com.xx.blbl.diagnostics;

import android.app.Application;
import androidx.media3.exoplayer.ExoPlayer;
import java.util.concurrent.Callable;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class DiagnosticsSessionTest {
    @Test public void recordingIsOptInAndStoppingFreezesTheLastReport() throws Exception {
        ExoPlayer player = new ExoPlayer.Builder(RuntimeEnvironment.getApplication()).build();
        try {
            int frozenCount = DiagnosticsSession.count(); // A previous, stopped session may exist.
            DiagnosticsSession.attach(player);
            assertFalse(DiagnosticsSession.recording());
            assertEquals(frozenCount, DiagnosticsSession.count());
            DiagnosticsSession.start();
            DiagnosticsSession.markReloadStart();
            DiagnosticsSession.markReloadEnd();
            assertTrue(DiagnosticsSession.count() > 0);
            DiagnosticsSession.stop();
            int stopped = DiagnosticsSession.count();
            Callable<String> snapshot = DiagnosticsSession.report();
            DiagnosticsSession.markReloadStart();
            assertEquals(stopped, DiagnosticsSession.count());
            DiagnosticsSession.detach(player);
            String text = snapshot.call();
            assertTrue(text.contains("reload-start"));
            assertTrue(text.contains("reload-end"));
            assertFalse(DiagnosticsSession.recording());
        } finally {
            DiagnosticsSession.stop();
            DiagnosticsSession.detach(player);
            player.release();
        }
    }
}
