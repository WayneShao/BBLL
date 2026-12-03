package com.xx.blbl.playback.diagnostics;

import android.content.Context;
import android.net.Uri;
import android.os.SystemClock;
import androidx.annotation.Nullable;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Lightweight, privacy-safe file logger with runtime level switch for devices
 * without {@code logcat} (such as VIDAA TVs).
 *
 * <p>Defaults to {@link #LEVEL_OFF} so release builds perform zero file I/O
 * unless explicitly enabled via {@code <externalFilesDir>/bbll_debug.properties}
 * (key {@code log_level=OFF|ERROR|WARN|INFO|DEBUG}) or {@link #setLevel(int)}.</p>
 */
public final class AppFileLog {
    public static final int LEVEL_OFF = 0;
    public static final int LEVEL_ERROR = 1;
    public static final int LEVEL_WARN = 2;
    public static final int LEVEL_INFO = 3;
    public static final int LEVEL_DEBUG = 4;

    public static final String CONFIG_FILE_NAME = "bbll_debug.properties";
    public static final String LOG_FILE_NAME = "bbll-trace.log";
    private static final long MAX_LOG_BYTES = 2L * 1024L * 1024L;

    private static volatile int level = LEVEL_OFF;
    @Nullable
    private static volatile File logFile;
    private static final AtomicInteger TRACE_SEQ = new AtomicInteger(0);
    private static volatile int activeTraceId = 0;
    private static volatile long activeTraceStartMs = 0L;
    private static volatile long activePrepareStartMs = 0L;

    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "bbll-file-log");
        t.setDaemon(true);
        return t;
    });

    private AppFileLog() {}

    public static void init(@Nullable Context context) {
        if (context == null) return;
        File dir = resolveDir(context);
        if (dir == null) return;
        logFile = new File(dir, LOG_FILE_NAME);
        reloadConfig(context);
    }

    public static void reloadConfig(@Nullable Context context) {
        if (context == null) return;
        File dir = resolveDir(context);
        if (dir == null) return;
        if (logFile == null) {
            logFile = new File(dir, LOG_FILE_NAME);
        }
        File cfg = new File(dir, CONFIG_FILE_NAME);
        if (!cfg.isFile()) {
            return;
        }
        Properties props = new Properties();
        try (FileInputStream in = new FileInputStream(cfg)) {
            props.load(in);
            String lvl = props.getProperty("log_level");
            if (lvl != null) {
                level = parseLevel(lvl);
            }
        } catch (IOException ignored) {
            // Keep existing level on unreadable config.
        }
    }

    @Nullable
    public static File resolveDir(@Nullable Context context) {
        if (context == null) return null;
        File ext = context.getExternalFilesDir(null);
        return ext != null ? ext : context.getFilesDir();
    }

    public static int parseLevel(@Nullable String raw) {
        if (raw == null) return LEVEL_OFF;
        String s = raw.trim().toUpperCase(Locale.US);
        switch (s) {
            case "1":
            case "ERROR":
                return LEVEL_ERROR;
            case "2":
            case "WARN":
                return LEVEL_WARN;
            case "3":
            case "INFO":
                return LEVEL_INFO;
            case "4":
            case "DEBUG":
            case "VERBOSE":
                return LEVEL_DEBUG;
            default:
                return LEVEL_OFF;
        }
    }

    public static void setLevel(int newLevel) {
        level = Math.max(LEVEL_OFF, Math.min(LEVEL_DEBUG, newLevel));
    }

    public static int getLevel() {
        return level;
    }

    public static boolean isEnabled(int msgLevel) {
        return level >= msgLevel && msgLevel > LEVEL_OFF;
    }

    public static int beginPlaybackTrace(String summary) {
        int id = TRACE_SEQ.incrementAndGet();
        activeTraceId = id;
        activeTraceStartMs = SystemClock.elapsedRealtime();
        activePrepareStartMs = 0L;
        info("PLAY", "T0_START " + summary);
        return id;
    }

    public static void markPrepareStart(String summary) {
        activePrepareStartMs = SystemClock.elapsedRealtime();
        info("PLAY", "T5_PREPARE " + summary);
    }

    public static int currentTraceId() {
        return activeTraceId;
    }

    public static long elapsedSinceTraceStartMs() {
        long start = activeTraceStartMs;
        return start > 0L ? Math.max(0L, SystemClock.elapsedRealtime() - start) : -1L;
    }

    public static long elapsedSincePrepareMs() {
        long start = activePrepareStartMs;
        return start > 0L ? Math.max(0L, SystemClock.elapsedRealtime() - start) : -1L;
    }

    public static String hostOf(@Nullable String url) {
        if (url == null || url.isEmpty()) return "-";
        try {
            String host = Uri.parse(url).getHost();
            return host != null && !host.isEmpty() ? host : "-";
        } catch (Throwable ignored) {
            return "-";
        }
    }

    public static void error(String tag, String msg) {
        log(LEVEL_ERROR, "E", tag, msg);
    }

    public static void warn(String tag, String msg) {
        log(LEVEL_WARN, "W", tag, msg);
    }

    public static void info(String tag, String msg) {
        log(LEVEL_INFO, "I", tag, msg);
    }

    public static void debug(String tag, String msg) {
        log(LEVEL_DEBUG, "D", tag, msg);
    }

    private static void log(int msgLevel, String lvlChar, String tag, String msg) {
        if (!isEnabled(msgLevel)) return;
        final File target = logFile;
        if (target == null) return;
        final long nowWall = System.currentTimeMillis();
        final int tid = activeTraceId;
        final long dt = elapsedSinceTraceStartMs();
        final long dp = elapsedSincePrepareMs();
        final String line = formatLine(nowWall, lvlChar, tag, tid, dt, dp, msg);
        WRITER.execute(() -> appendLine(target, line));
    }

    private static String formatLine(long wallMs, String lvlChar, String tag,
            int traceId, long dtMs, long dpMs, String msg) {
        SimpleDateFormat fmt = new SimpleDateFormat("HH:mm:ss.SSS", Locale.US);
        StringBuilder sb = new StringBuilder(128);
        sb.append(fmt.format(new Date(wallMs)))
                .append(' ').append(lvlChar).append('/').append(tag)
                .append(" [tr=").append(traceId)
                .append(" +").append(dtMs).append("ms");
        if (dpMs >= 0L) {
            sb.append(" prep+").append(dpMs).append("ms");
        }
        sb.append("] ").append(msg).append('\n');
        return sb.toString();
    }

    private static void appendLine(File target, String line) {
        try {
            File parent = target.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            if (target.exists() && target.length() >= MAX_LOG_BYTES) {
                File backup = new File(target.getParentFile(), LOG_FILE_NAME + ".1");
                if (backup.exists()) {
                    backup.delete();
                }
                target.renameTo(backup);
            }
            try (BufferedWriter w = new BufferedWriter(new OutputStreamWriter(
                    new FileOutputStream(target, true), StandardCharsets.UTF_8))) {
                w.write(line);
                w.flush();
            }
        } catch (IOException ignored) {
            // Never disrupt playback due to logging I/O.
        }
    }
}
