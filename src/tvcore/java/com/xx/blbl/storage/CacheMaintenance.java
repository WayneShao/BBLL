package com.xx.blbl.storage;

import android.content.Context;
import android.os.Environment;
import java.io.File;
import java.io.IOException;
import java.text.DecimalFormat;
import java.util.Locale;

/**
 * Cache size accounting and clearing, restored from the read-only references
 * {@code Z4.d.a(android.content.Context)}, {@code Z4.d.b(java.io.File)} and
 * {@code Z4.d.g(com.xx.blbl.AppController)} plus {@code p000a.b.h(java.io.File)}.
 *
 * <p>The original helpers were decompiled into {@code src/sources}; this class
 * is the canonical, source-owned equivalent used by the TV tree.  It keeps the
 * same targets and accounting:</p>
 *
 * <ul>
 *   <li>{@link #sizeBytes(Context)} sums the app cache directory and the
 *       {@code app_webview} directory (the two roots {@code Z4.d.g} reads).</li>
 *   <li>{@link #clear(Context)} deletes the app cache directory, the
 *       {@code app_webview} directory and the {@code BLBL_Crash_Reports}
 *       directory under public Downloads (the three targets {@code Z4.d.a}
 *       deletes).</li>
 *   <li>{@link #formatSize(long)} mirrors {@code p000a.b.f} so the settings row
 *       keeps its existing text.</li>
 * </ul>
 *
 * <p>Every recursive walk is confined to the canonical path of the root it was
 * given.  Symbolic links and junctions are never followed: a linked directory
 * contributes no size and is removed as a link rather than traversed.  This
 * keeps the helpers from reaching outside the intended cache roots while still
 * using APIs available on API 21 ({@link File#getCanonicalFile()}, no
 * {@code java.nio.file}).</p>
 */
public final class CacheMaintenance {

    private static final String PREFS_NAME = "BLBL";
    private static final String KEY_CACHE_LIMIT = "cacheLimit";
    private static final String WEBVIEW_DIR = "app_webview";
    private static final String CRASH_REPORTS_DIR = "BLBL_Crash_Reports";
    private static final long BYTES_PER_MB = 1024L * 1024L;

    private CacheMaintenance() {
    }

    /**
     * Total size, in bytes, of the app cache directory plus the webview
     * directory.  Mirrors {@code Z4.d.g}: a missing root contributes zero.
     */
    public static long sizeBytes(Context context) {
        if (context == null) {
            return 0L;
        }
        long total = 0L;
        for (File root : sizeRoots(context)) {
            total += sizeBytes(root);
        }
        return total;
    }

    /**
     * Deletes the app cache directory, the webview directory and the app's own
     * crash-report directory.  Mirrors {@code Z4.d.a}.
     */
    public static void clear(Context context) {
        if (context == null) {
            return;
        }
        File cacheDir = context.getCacheDir();
        if (cacheDir != null) {
            clear(cacheDir);
        }
        clear(webViewDir(context));
        clear(crashReportsDir());
    }

    /**
     * Applies the user's {@code cacheLimit} preference (megabytes, default
     * zero meaning unlimited).  When the limit is non-zero and the current
     * size exceeds it, the cache is cleared.  This is the work the startup
     * lambda performed on the IO dispatcher.
     */
    public static void enforceLimit(Context context) {
        if (context == null) {
            return;
        }
        int limitMb = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getInt(KEY_CACHE_LIMIT, 0);
        if (limitMb != 0 && ((long) limitMb) * BYTES_PER_MB < sizeBytes(context)) {
            clear(context);
        }
    }

    /** Human readable size, matching {@code p000a.b.f}. */
    public static String formatSize(long bytes) {
        DecimalFormat format = new DecimalFormat("#.00");
        if (bytes == 0L) {
            return "0B";
        }
        if (bytes < 1024L) {
            return format.format(bytes) + "B";
        }
        if (bytes < 1048576L) {
            return format.format(bytes / 1024.0d) + "K";
        }
        if (bytes < 1073741824L) {
            return format.format(bytes / 1048576.0d) + "M";
        }
        return format.format(bytes / 1073741824.0d) + "G";
    }

    /**
     * Recursively sums the regular files under {@code root}.  The walk never
     * follows a symbolic link or junction, and never leaves the canonical
     * subtree of {@code root}.  Missing or unreadable roots contribute zero.
     */
    public static long sizeBytes(File root) {
        if (root == null) {
            return 0L;
        }
        try {
            return sizeBytes(root, root.getCanonicalFile());
        } catch (IOException e) {
            return 0L;
        }
    }

    /**
     * Recursively deletes {@code root}.  The walk never follows a symbolic
     * link or junction: a link is removed itself, and its target is left
     * untouched.  Missing roots are ignored.
     */
    public static void clear(File root) {
        if (root == null) {
            return;
        }
        try {
            clear(root, root.getCanonicalFile());
        } catch (IOException ignored) {
            // An unresolvable root cannot be safely bounded; leave it alone.
        }
    }

    private static File[] sizeRoots(Context context) {
        File cacheDir = context.getCacheDir();
        File webView = webViewDir(context);
        if (cacheDir == null) {
            return new File[]{webView};
        }
        return new File[]{cacheDir, webView};
    }

    private static File webViewDir(Context context) {
        return new File("/data/data/" + context.getPackageName() + "/" + WEBVIEW_DIR);
    }

    private static File crashReportsDir() {
        return new File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                CRASH_REPORTS_DIR);
    }

    private static long sizeBytes(File file, File canonicalRoot) {
        if (file == null || isSymlink(file) || !file.exists()) {
            return 0L;
        }
        try {
            File canonical = file.getCanonicalFile();
            if (!isUnder(canonical, canonicalRoot)) {
                return 0L;
            }
            if (file.isFile()) {
                return file.length();
            }
            File[] children = file.listFiles();
            if (children == null) {
                return 0L;
            }
            long total = 0L;
            for (File child : children) {
                total += sizeBytes(child, canonicalRoot);
            }
            return total;
        } catch (IOException e) {
            return 0L;
        }
    }

    private static void clear(File file, File canonicalRoot) {
        if (file == null) {
            return;
        }
        if (isSymlink(file)) {
            // Remove the link itself; never descend into its target.  This also
            // covers dangling links, which File.exists() reports as absent.
            file.delete();
            return;
        }
        if (!file.exists()) {
            return;
        }
        try {
            File canonical = file.getCanonicalFile();
            if (!isUnder(canonical, canonicalRoot)) {
                return;
            }
        } catch (IOException e) {
            return;
        }
        if (file.isFile()) {
            file.delete();
            return;
        }
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                clear(child, canonicalRoot);
            }
        }
        file.delete();
    }

    /**
     * True when {@code candidate} is {@code root} or a descendant of it.
     * Both paths are expected to be canonical.  Windows comparisons are
     * case-insensitive, matching that filesystem; Android stays exact.
     */
    static boolean isUnder(File candidate, File root) {
        String child = candidate.getPath();
        String parent = root.getPath();
        if (File.separatorChar == '\\') {
            child = child.toLowerCase(Locale.ROOT);
            parent = parent.toLowerCase(Locale.ROOT);
        }
        String prefix = parent.endsWith(File.separator) ? parent : parent + File.separator;
        return child.equals(parent) || child.startsWith(prefix);
    }

    /**
     * True when the final path component of {@code file} is a symbolic link or
     * junction.  Ancestor links are intentionally not considered here: they are
     * already resolved by the canonical root used for the walk.
     */
    static boolean isSymlink(File file) {
        File parent = file.getParentFile();
        if (parent == null) {
            return false;
        }
        try {
            File expected = new File(parent.getCanonicalFile(), file.getName());
            return !expected.equals(file.getCanonicalFile());
        } catch (IOException e) {
            return false;
        }
    }
}
