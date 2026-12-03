package com.xx.blbl.diagnostics;

import androidx.media3.common.Player;
import com.xx.blbl.playback.diagnostics.Media3SessionSampler;
import com.xx.blbl.playback.diagnostics.SessionSample;
import java.lang.ref.WeakReference;
import java.util.concurrent.Callable;

/** The playback UI calls these methods on the player application thread. */
public final class DiagnosticsSession {
    private static WeakReference<Player> current = new WeakReference<>(null);
    private static Media3SessionSampler session;

    private DiagnosticsSession() { }

    public static void attach(Player player) {
        current = new WeakReference<>(player);
        if (recording()) session.attach(player);
    }

    public static void detach(Player player) {
        if (current.get() != player) return;
        current.clear();
        if (recording()) session.detach(player);
    }

    public static boolean recording() { return session != null && session.isEnabled(); }
    public static int count() { return session == null ? 0 : session.getSampleCount(); }
    public static SessionSample latest() { return session == null ? null : session.latest(); }

    public static void start() {
        if (recording()) return;
        session = new Media3SessionSampler();
        session.setEnabled(true);
        Player player = current.get();
        if (player != null) session.attach(player);
    }

    public static void stop() {
        if (recording()) session.close(); // Freeze the ring for export, but release all callbacks.
    }

    public static void markReloadStart() { if (recording()) session.markReloadStart(); }
    public static void markReloadEnd() { if (recording()) session.markReloadEnd(); }

    /** Take a snapshot on the player thread; run the returned formatter on an I/O thread. */
    public static Callable<String> report() {
        if (session == null) throw new IllegalStateException("No diagnostic session");
        return session.snapshotReport();
    }
}
