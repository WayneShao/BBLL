package com.xx.blbl.diagnostics;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileFilter;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Pure-Java, dependency-free crash journal for uncaught exceptions.  Install
 * it once during startup; every exception that reaches this handler is then
 * written to disk synchronously, and the very same thread and throwable are
 * handed to the handler that was installed before us so the system's normal
 * crash behaviour (process death on Android) is preserved.  An exception
 * swallowed before the JVM dispatches it here (for example by an SDK that sits
 * later in the chain) is never seen, and therefore never journalled.
 *
 * <p>Privacy: a record holds the time, a fixed build label, the thread
 * category (main or background), exception class names, stack frames and a
 * bounded cause chain.  Exception messages, thread names, URLs, request data
 * and anything the user typed never reach the disk.
 *
 * <p>One record is the UTF-8 file {@code crash-<epochMillis>-<sequence>.log}:
 * <pre>
 * BBLL-CRASH 1
 * time 2026-12-09T12:34:56.789+0800
 * build &lt;label&gt;
 * thread main|background
 * exception &lt;class name&gt;
 * frames &lt;count&gt;
 *   at &lt;className&gt;.&lt;methodName&gt;(&lt;fileName&gt;:&lt;lineNumber&gt;)
 * frames-truncated            (only when the stack was cut at 40 frames)
 * cause &lt;n&gt; &lt;class name&gt;
 * ...
 * causes-truncated            (only when the chain was cut at 3 causes)
 * truncated                   (only when the 64 KiB cap was hit)
 * end
 * </pre>
 * Frame lines are two spaces, {@code at }, the class name, a dot, the method
 * name, then {@code (fileName:lineNumber)}; the file and line parts are
 * omitted when the element carries none, and every name is capped at 256
 * characters so a single pathological frame can neither allocate nor append a
 * huge line.  Frame and cause counts describe the exception before any
 * byte-level cut; the {@code truncated} marker is authoritative.
 *
 * <p>Limits: 4 records per directory (oldest pruned only after a new complete
 * record exists), 40 frames and 3 causes per throwable, and a hard 64 KiB
 * (65 536-byte) cap per record.  The closing lines are budgeted before any
 * line is admitted, so a finished record never exceeds the cap and always
 * ends with {@code end}.  Records are staged as {@code crash-*.tmp} and renamed into
 * place, so an interrupted write never damages an existing complete record;
 * stale {@code .tmp} files are swept on the next write.
 *
 * <p>Both directory arguments are final report directories; pass a directly
 * readable external app-specific directory as the preferred one.  When it
 * fails, the fallback is tried, and when both fail the exception is still
 * delivered to the previous handler.
 */
public final class CrashJournal implements Thread.UncaughtExceptionHandler {

    /** First line of every record; the number is the format version. */
    static final String FORMAT_LINE = "BBLL-CRASH 1";

    private static final int MAX_RECORDS = 4;         // history limit per directory
    private static final int MAX_CAUSES = 3;          // causes kept per record
    private static final int MAX_FRAMES = 40;         // frames kept per throwable
    private static final int MAX_RECORD_BYTES = 65536; // hard per-record size cap (64 KiB)
    private static final int MAX_NAME = 256;          // characters kept per name field

    private static final AtomicBoolean HANDLING = new AtomicBoolean();
    private static final AtomicLong SEQUENCE = new AtomicLong();
    private static final CrashJournal HANDLER = new CrashJournal();

    private static volatile boolean installed;
    private static volatile Thread.UncaughtExceptionHandler prior;
    private static volatile Runnable terminate;
    private static volatile File preferredDir;
    private static volatile File fallbackDir;
    private static volatile String buildLabel = "";

    private CrashJournal() { }

    /**
     * Installs the journal handler exactly once: the first call wins and later
     * calls, including any made after another SDK has chained itself on top of
     * us, are ignored so the original handler chain is never replaced or
     * re-wrapped.
     *
     * @param preferredDir       preferred final report directory
     * @param fallbackDir        fallback final report directory
     * @param buildLabel         fixed build identifier written into every record
     * @param terminateIfNoPrior run when a crash arrives and no handler was
     *                           installed before us (on Android, terminate the
     *                           process the way the default handler would)
     */
    public static synchronized void install(File preferredDir, File fallbackDir, String buildLabel,
            Runnable terminateIfNoPrior) {
        if (installed) return;
        if (Thread.getDefaultUncaughtExceptionHandler() == HANDLER) return;
        Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        // Configuration is written first: once our handler is the default it
        // must never observe half-written configuration.
        CrashJournal.prior = previous;
        CrashJournal.preferredDir = preferredDir;
        CrashJournal.fallbackDir = fallbackDir;
        CrashJournal.buildLabel = sanitizeLabel(buildLabel);
        CrashJournal.terminate = terminateIfNoPrior;
        Thread.setDefaultUncaughtExceptionHandler(HANDLER);
        installed = true; // only after the handler is actually in place
    }

    @Override
    public void uncaughtException(final Thread thread, final Throwable throwable) {
        boolean owner = HANDLING.compareAndSet(false, true);
        try {
            if (owner) {
                try {
                    record(thread, throwable);
                } catch (Throwable ignored) {
                    // A failing journal must never break crash delivery.
                }
            }
        } finally {
            try {
                delegate(thread, throwable);
            } finally {
                if (owner) HANDLING.set(false);
            }
        }
    }

    private static void delegate(Thread thread, Throwable throwable) {
        Thread.UncaughtExceptionHandler handler = prior;
        if (handler != null) {
            handler.uncaughtException(thread, throwable);
            return;
        }
        Runnable terminateIfNoPrior = terminate;
        if (terminateIfNoPrior != null) terminateIfNoPrior.run();
    }

    private static void record(Thread thread, Throwable throwable) {
        String report = buildReport(thread, throwable);
        if (write(preferredDir, report)) return;
        write(fallbackDir, report);
    }

    private static String buildReport(Thread thread, Throwable throwable) {
        Lines out = new Lines();
        out.add(FORMAT_LINE);
        out.add("time " + timestamp());
        out.add("build " + buildLabel);
        // The Android main thread is named "main"; only the category, never the
        // name itself, is written.
        out.add("thread " + ("main".equals(thread.getName()) ? "main" : "background"));
        List<Throwable> seen = new ArrayList<Throwable>(MAX_CAUSES + 1);
        appendThrowable(out, "exception", throwable, seen);
        Throwable cause = throwable.getCause();
        int causes = 0;
        while (cause != null && causes < MAX_CAUSES && !seen.contains(cause)) {
            appendThrowable(out, "cause " + (causes + 1), cause, seen);
            causes++;
            cause = cause.getCause();
        }
        if (cause != null && !seen.contains(cause)) out.add("causes-truncated");
        return out.done();
    }

    private static void appendThrowable(Lines out, String label, Throwable throwable,
            List<Throwable> seen) {
        seen.add(throwable);
        out.add(label + " " + capped(throwable.getClass().getName()));
        StackTraceElement[] stack = throwable.getStackTrace();
        int kept = Math.min(stack.length, MAX_FRAMES);
        out.add("frames " + kept);
        for (int i = 0; i < kept; i++) appendFrame(out, stack[i]);
        if (stack.length > MAX_FRAMES) out.add("frames-truncated");
    }

    /**
     * Writes one frame as {@code "  at <className>.<methodName>(<fileName>:
     * <lineNumber>)"}, taking only the necessary fields from the stack element
     * and capping each of them, so no frame line is ever huge.
     */
    private static void appendFrame(Lines out, StackTraceElement element) {
        StringBuilder line = new StringBuilder(64);
        line.append("  at ").append(capped(element.getClassName())).append('.')
                .append(capped(element.getMethodName())).append('(');
        String file = element.getFileName();
        if (file != null) {
            line.append(capped(file));
            int number = element.getLineNumber();
            if (number >= 0) line.append(':').append(number);
        }
        line.append(')');
        out.add(line.toString());
    }

    private static String capped(String name) {
        if (name == null) return "?";
        return name.length() > MAX_NAME ? name.substring(0, MAX_NAME) : name;
    }

    private static boolean write(File dir, String report) {
        if (dir == null) return false;
        try {
            if (!dir.isDirectory() && !dir.mkdirs()) return false;
            List<String> stale = recordFileNames(dir, ".tmp");
            for (String name : stale) new File(dir, name).delete();
            String base = "crash-" + System.currentTimeMillis()
                    + "-" + paddedSequence(SEQUENCE.getAndIncrement());
            File partial = new File(dir, base + ".tmp");
            File record = new File(dir, base + ".log");
            if (!writeBytes(partial, report)) {
                partial.delete();
                return false;
            }
            if (!partial.renameTo(record)) {
                partial.delete();
                return false;
            }
            pruneOldRecords(dir);
            return true;
        } catch (Exception failure) {
            return false;
        }
    }

    private static boolean writeBytes(File target, String content) {
        Writer writer = null;
        try {
            writer = new BufferedWriter(
                    new OutputStreamWriter(new FileOutputStream(target), StandardCharsets.UTF_8), 1024);
            writer.write(content);
            writer.close();
            writer = null;
            return true;
        } catch (IOException failure) {
            return false;
        } finally {
            if (writer != null) {
                try { writer.close(); } catch (IOException ignored) { }
            }
        }
    }

    private static void pruneOldRecords(File dir) {
        List<String> names = recordFileNames(dir, ".log");
        Collections.sort(names); // millis-based names sort chronologically
        for (int i = 0; i < names.size() - MAX_RECORDS; i++) {
            new File(dir, names.get(i)).delete(); // oldest first
        }
    }

    private static List<String> recordFileNames(File dir, final String suffix) {
        File[] files = dir.listFiles(new FileFilter() {
            @Override public boolean accept(File candidate) {
                String name = candidate.getName();
                return candidate.isFile() && name.startsWith("crash-") && name.endsWith(suffix);
            }
        });
        List<String> names = new ArrayList<String>();
        if (files != null) {
            for (File file : files) names.add(file.getName());
        }
        return names;
    }

    private static String paddedSequence(long sequence) {
        String digits = Long.toString(sequence);
        StringBuilder padded = new StringBuilder(Math.max(5, digits.length()));
        for (int i = digits.length(); i < 5; i++) padded.append('0');
        return padded.append(digits).toString();
    }

    private static String timestamp() {
        try {
            return new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSZ", Locale.US).format(new Date());
        } catch (Throwable failure) {
            return Long.toString(System.currentTimeMillis());
        }
    }

    private static String sanitizeLabel(String label) {
        if (label == null) return "";
        int length = Math.min(label.length(), 64);
        StringBuilder safe = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            char c = label.charAt(i);
            safe.append(c < 0x20 || c == 0x7F ? '_' : c);
        }
        return safe.toString();
    }

    /** Test-only: clears all state; never called from production code. */
    static synchronized void resetForTest() {
        installed = false;
        prior = null;
        terminate = null;
        preferredDir = null;
        fallbackDir = null;
        buildLabel = "";
        HANDLING.set(false);
    }

    /**
     * Line accumulator enforcing the per-record byte cap.  A line is admitted
     * only when it, the newline and the reserved closing lines still fit, so
     * the finished record can never exceed {@link #MAX_RECORD_BYTES}.
     */
    private static final class Lines {
        private static final String TRUNCATED_LINE = "truncated\n";
        private static final String END_LINE = "end\n";
        /** Worst-case bytes done() may append; reserved by every add(). */
        private static final int TAIL_ROOM = TRUNCATED_LINE.length() + END_LINE.length();

        private final StringBuilder text = new StringBuilder(1024);
        private int bytes;
        private boolean truncated;

        void add(String line) {
            if (truncated) return;
            int cost = utf8Bytes(line) + 1;
            if (bytes + cost + TAIL_ROOM > MAX_RECORD_BYTES) {
                truncated = true; // stop writing; the tail still fits
                return;
            }
            text.append(line).append('\n');
            bytes += cost;
        }

        String done() {
            text.append(truncated ? TRUNCATED_LINE : "").append(END_LINE);
            return text.toString();
        }

        /**
         * UTF-8 size of the string, counting every char as at least its
         * encoding needs and surrogate pairs as six bytes instead of four:
         * an overestimate that can only stop writing early, never late.
         */
        private static int utf8Bytes(String line) {
            int total = 0;
            for (int i = 0; i < line.length(); i++) {
                char c = line.charAt(i);
                total += c < 0x80 ? 1 : (c < 0x800 ? 2 : 3);
            }
            return total;
        }
    }
}
