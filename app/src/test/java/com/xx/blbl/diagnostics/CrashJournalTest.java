package com.xx.blbl.diagnostics;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.FileFilter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * Pure-JVM tests for CrashJournal.  Nothing here touches Android classes, so
 * the suite runs on a plain JDK with plain JUnit 4.
 */
public class CrashJournalTest {

    private static Thread.UncaughtExceptionHandler runnerDefault;

    private final List<File> tempRoots = new ArrayList<File>();

    @BeforeClass
    public static void rememberRunnerDefaultHandler() {
        runnerDefault = Thread.getDefaultUncaughtExceptionHandler();
    }

    @Before
    public void isolatedJournalState() {
        CrashJournal.resetForTest();
        Thread.setDefaultUncaughtExceptionHandler(null);
    }

    @After
    public void restoreRunnerAndRemoveTempFiles() {
        Thread.setDefaultUncaughtExceptionHandler(runnerDefault);
        CrashJournal.resetForTest();
        for (File root : tempRoots) deleteTree(root);
    }

    @Test
    public void firstInstallWinsLaterInstallsAreNoOps() throws Exception {
        File dirA = newTempDir();
        File dirB = newTempDir();
        CountingRunnable unusedTerminate = new CountingRunnable();
        CrashJournal.install(dirA, dirB, "build-first", null);
        Thread.UncaughtExceptionHandler handler = Thread.getDefaultUncaughtExceptionHandler();
        assertNotNull(handler);

        CrashJournal.install(dirB, dirA, "build-second", unusedTerminate);
        assertSame("a second install must not replace the handler", handler,
                Thread.getDefaultUncaughtExceptionHandler());

        handler.uncaughtException(namedThread("unused"), new ArithmeticException("ignored"));

        String report = read(onlyRecord(dirA));
        assertEquals(0, recordCount(dirB));
        assertTrue(report.contains("build build-first"));
        assertSame("a crash must not reinstall the handler either", handler,
                Thread.getDefaultUncaughtExceptionHandler());
        assertEquals(0, unusedTerminate.runs);
    }

    @Test
    public void recordIsOnDiskSynchronouslyBeforeDelegatingSameThreadAndThrowable() throws Exception {
        final File dir = newTempDir();
        RecordingHandler prior = new RecordingHandler();
        Thread.setDefaultUncaughtExceptionHandler(prior);
        CrashJournal.install(dir, null, "sync", null);
        Thread.UncaughtExceptionHandler handler = Thread.getDefaultUncaughtExceptionHandler();
        assertNotNull(handler);

        prior.onEachCall = new Runnable() {
            @Override public void run() {
                assertEquals("the record must be on disk before delegation", 1, recordCount(dir));
            }
        };
        Thread thread = namedThread("secret-thread-7");
        Throwable boom = new IllegalStateException("canary-message");
        handler.uncaughtException(thread, boom);

        assertEquals(1, prior.threads.size());
        assertSame(thread, prior.threads.get(0));
        assertSame(boom, prior.throwables.get(0));
        onlyRecord(dir);
    }

    @Test
    public void terminateCallbackRunsWhenThereIsNoPriorHandler() throws Exception {
        File dir = newTempDir();
        CountingRunnable terminate = new CountingRunnable();
        CrashJournal.install(dir, null, "term", terminate); // default handler is null here
        Thread.UncaughtExceptionHandler handler = Thread.getDefaultUncaughtExceptionHandler();
        assertNotNull(handler);

        handler.uncaughtException(namedThread("t"), new ArithmeticException("m"));

        assertEquals(1, terminate.runs);
        onlyRecord(dir);
    }

    @Test
    public void chainedSdkInstalledAfterUsStaysDefaultAndStillReceivesCrashes() throws Exception {
        File dir = newTempDir();
        CountingRunnable terminate = new CountingRunnable();
        CrashJournal.install(dir, null, "chain-sdk", terminate); // prior was null
        final Thread.UncaughtExceptionHandler journal = Thread.getDefaultUncaughtExceptionHandler();
        assertNotNull(journal);
        final int[] sdkCalls = new int[1];
        Thread.UncaughtExceptionHandler sdk = new Thread.UncaughtExceptionHandler() {
            @Override public void uncaughtException(Thread thread, Throwable throwable) {
                sdkCalls[0]++;
                journal.uncaughtException(thread, throwable); // a chained SDK calls its prior: us
            }
        };
        Thread.setDefaultUncaughtExceptionHandler(sdk);

        Thread thread = namedThread("sdk");
        Throwable boom = new ArithmeticException("sdk-canary");
        sdk.uncaughtException(thread, boom);

        assertEquals(1, sdkCalls[0]);
        assertSame("the later SDK must remain the default handler", sdk,
                Thread.getDefaultUncaughtExceptionHandler());
        String report = read(onlyRecord(dir));
        assertTrue(report.contains("build chain-sdk"));
        assertEquals(1, terminate.runs); // our own prior was null
        assertFalse(report.contains("sdk-canary"));
    }

    @Test
    public void secondDirectoryIsUsedWhenPreferredDirectoryFails() throws Exception {
        File parent = newTempDir();
        File preferred = newBlockingFile(parent);
        File fallback = newTempDir();
        RecordingHandler prior = new RecordingHandler();
        Thread.setDefaultUncaughtExceptionHandler(prior);
        CrashJournal.install(preferred, fallback, "fallback", null);
        Thread.UncaughtExceptionHandler handler = Thread.getDefaultUncaughtExceptionHandler();
        assertNotNull(handler);

        handler.uncaughtException(namedThread("f"), new ArithmeticException("m"));

        String report = read(onlyRecord(fallback));
        assertEquals(0, recordCount(parent));
        assertTrue("the blocking file must not be clobbered", preferred.isFile());
        assertEquals(1, prior.threads.size());
        assertTrue(report.contains("build fallback"));
    }

    @Test
    public void delegationSurvivesWhenBothDirectoriesFail() throws Exception {
        File parent = newTempDir();
        File preferred = newBlockingFile(parent);
        File fallback = newBlockingFile(parent);
        RecordingHandler prior = new RecordingHandler();
        Thread.setDefaultUncaughtExceptionHandler(prior);
        CountingRunnable terminate = new CountingRunnable();
        CrashJournal.install(preferred, fallback, "dead", terminate);
        Thread.UncaughtExceptionHandler handler = Thread.getDefaultUncaughtExceptionHandler();
        assertNotNull(handler);

        Thread thread = namedThread("both-fail");
        Throwable boom = new ArithmeticException("canary-both");
        handler.uncaughtException(thread, boom);

        assertEquals(1, prior.threads.size());
        assertSame(thread, prior.threads.get(0));
        assertSame(boom, prior.throwables.get(0));
        assertEquals("the prior handler wins over the terminate callback", 0, terminate.runs);
        assertEquals(0, recordCount(parent));
    }

    @Test
    public void nullDirectoriesStillDelegateAndTerminate() throws Exception {
        CountingRunnable terminate = new CountingRunnable();
        CrashJournal.install(null, null, null, terminate);
        Thread.UncaughtExceptionHandler handler = Thread.getDefaultUncaughtExceptionHandler();
        assertNotNull(handler);

        handler.uncaughtException(namedThread("n"), new ArithmeticException("m"));

        assertEquals(1, terminate.runs); // no prior handler, no record directory
    }

    @Test
    public void reportOmitsMessagesThreadNamesAndUserContent() throws Exception {
        File dir = newTempDir();
        CrashJournal.install(dir, null, "privacy", null);
        Thread.UncaughtExceptionHandler handler = Thread.getDefaultUncaughtExceptionHandler();
        assertNotNull(handler);

        Throwable cause = new IllegalArgumentException("user-canary http://user@evil.example/x?token=abc hunter2");
        Throwable boom = new IllegalStateException("password top-secret", cause);
        Thread thread = namedThread("secret-thread-7");
        handler.uncaughtException(thread, boom);

        String report = read(onlyRecord(dir));
        Map<String, String> fields = fields(report);
        assertEquals("background", fields.get("thread"));
        assertEquals("java.lang.IllegalStateException", fields.get("exception"));
        assertTrue(report.contains("java.lang.IllegalArgumentException"));
        assertFalse(report.contains("password"));
        assertFalse(report.contains("top-secret"));
        assertFalse(report.contains("user-canary"));
        assertFalse(report.contains("evil.example"));
        assertFalse(report.contains("token="));
        assertFalse(report.contains("hunter2"));
        assertFalse("thread names must never reach the disk", report.contains("secret-thread-7"));
        assertTrue(report.endsWith("end\n"));
    }

    @Test
    public void threadCategoryIsMainOnlyForTheMainThreadName() throws Exception {
        File dir = newTempDir();
        CrashJournal.install(dir, null, "cat", null);
        Thread.UncaughtExceptionHandler handler = Thread.getDefaultUncaughtExceptionHandler();
        assertNotNull(handler);

        handler.uncaughtException(namedThread("main"), new ArithmeticException("a"));
        handler.uncaughtException(namedThread("worker-9"), new ArithmeticException("b"));

        File[] files = records(dir);
        assertEquals(2, files.length);
        Arrays.sort(files); // names are epoch-millis based, so this is write order
        assertEquals("main", fields(read(files[0])).get("thread"));
        assertEquals("background", fields(read(files[1])).get("thread"));
        assertFalse(read(files[1]).contains("worker-9"));
    }

    @Test
    public void causeDepthAndFrameCountAreCapped() throws Exception {
        File dir = newTempDir();
        CrashJournal.install(dir, null, "caps", null);
        Thread.UncaughtExceptionHandler handler = Thread.getDefaultUncaughtExceptionHandler();
        assertNotNull(handler);

        Throwable chain = chainOfFiveDistinctExceptions();
        chain.setStackTrace(syntheticFrames(300, 0));
        // Causes get short deterministic stacks too: the real stacks a test
        // runner attaches are long enough to hit the byte cap before the
        // cause chain itself is cut.
        for (Throwable cause = chain.getCause(); cause != null; cause = cause.getCause()) {
            cause.setStackTrace(syntheticFrames(6, 0));
        }
        handler.uncaughtException(namedThread("caps"), chain);

        String report = read(onlyRecord(dir));
        Map<String, String> fields = fields(report);
        assertEquals("40", fields.get("frames"));
        assertTrue(report.contains("frames-truncated"));
        assertTrue(report.contains("cause 1 java.lang.IllegalArgumentException"));
        assertTrue(report.contains("cause 2 java.lang.UnsupportedOperationException"));
        assertTrue(report.contains("cause 3 java.lang.ArithmeticException"));
        assertFalse("the fourth cause must be cut", report.contains("NegativeArraySizeException"));
        assertTrue(report.contains("causes-truncated"));
        assertFalse("the character cap must not be reached here", report.contains("\ntruncated\n"));
        for (String canary : new String[] {"canary-0", "canary-1", "canary-2", "canary-3", "canary-4"}) {
            assertFalse(report.contains(canary));
        }
    }

    @Test
    public void stackAboveTwelveThousandBytesIsKeptWholeUnderSixtyFourKiB() throws Exception {
        File dir = newTempDir();
        CrashJournal.install(dir, null, "keep", null);
        Thread.UncaughtExceptionHandler handler = Thread.getDefaultUncaughtExceptionHandler();
        assertNotNull(handler);

        Throwable boom = new IllegalStateException("keep-canary");
        boom.setStackTrace(syntheticFrames(300, 400)); // 40 capped frames, about 31 KiB
        handler.uncaughtException(namedThread("keep"), boom);

        File record = onlyRecord(dir);
        String report = read(record);
        assertFalse("a reasonable stack beyond 12 000 bytes must no longer be cut",
                report.contains("\ntruncated\n"));
        assertTrue(report.contains("frames-truncated")); // the 40-frame cut still applies
        assertEquals("all 40 kept frames are written", 40, countLines(report, "  at "));
        assertTrue("the record must exceed the old 12 000-byte cap, was " + record.length(),
                record.length() > 12000);
        assertTrue("the record must stay under the 64 KiB cap, was " + record.length(),
                record.length() <= 65536);
        assertFalse(report.contains("keep-canary"));
    }

    @Test
    public void sixtyFourKiBBoundaryTruncatesAndNeverExceeds() throws Exception {
        File dir = newTempDir();
        CrashJournal.install(dir, null, "kib", null);
        Thread.UncaughtExceptionHandler handler = Thread.getDefaultUncaughtExceptionHandler();
        assertNotNull(handler);

        Throwable second = new UnsupportedOperationException("kib-canary-2");
        second.setStackTrace(syntheticFrames(300, 400, true)); // 3 UTF-8 bytes per padded character
        Throwable first = new IllegalArgumentException("kib-canary-1", second);
        first.setStackTrace(syntheticFrames(300, 400, true));
        Throwable root = new IllegalStateException("kib-canary-root", first);
        root.setStackTrace(syntheticFrames(300, 400)); // ASCII, about 31 KiB, kept whole
        handler.uncaughtException(namedThread("kib"), root);

        File record = onlyRecord(dir);
        String report = read(record);
        assertTrue(report.contains("\ntruncated\n")); // the 64 KiB cap was hit
        assertTrue(report.endsWith("end\n"));
        assertTrue("the record must respect the 64 KiB cap, was " + record.length(),
                record.length() <= 65536);
        assertTrue("the ASCII root section survives whole", countLines(report, "  at ") >= 40);
        assertFalse(report.contains("kib-canary"));
    }

    @Test
    public void oneOversizedFrameCannotBlowTheSizeCap() throws Exception {
        File dir = newTempDir();
        CrashJournal.install(dir, null, "giant", null);
        Thread.UncaughtExceptionHandler handler = Thread.getDefaultUncaughtExceptionHandler();
        assertNotNull(handler);

        Throwable boom = new IllegalStateException("giant-canary");
        boom.setStackTrace(new StackTraceElement[] {
                new StackTraceElement(repeat('A', 100000), "giant-method", "Giant.java", 1)
        });
        handler.uncaughtException(namedThread("giant"), boom);

        File record = onlyRecord(dir);
        String report = read(record);
        assertTrue(report.startsWith("BBLL-CRASH 1\n"));
        assertTrue(report.endsWith("end\n"));
        assertTrue("a single huge frame must not break the size cap, was " + record.length(),
                record.length() <= 65536);
        assertTrue("the capped frame is still written", report.contains("  at "));
        assertFalse("the frame class name must be capped, not copied wholesale",
                report.contains(repeat('A', 300)));
        assertFalse(report.contains("giant-canary"));
    }

    @Test
    public void reentrantInvocationRecordsOnceAndDelegatesEachTime() throws Exception {
        final File dir = newTempDir();
        final Thread.UncaughtExceptionHandler[] self = new Thread.UncaughtExceptionHandler[1];
        RecordingHandler prior = new RecordingHandler() {
            private boolean reentered;
            @Override public synchronized void uncaughtException(Thread thread, Throwable throwable) {
                super.uncaughtException(thread, throwable);
                if (!reentered) {
                    reentered = true;
                    self[0].uncaughtException(thread, throwable); // a chained SDK re-entering us
                }
            }
        };
        Thread.setDefaultUncaughtExceptionHandler(prior);
        CrashJournal.install(dir, null, "chain", null);
        self[0] = Thread.getDefaultUncaughtExceptionHandler();
        assertNotNull(self[0]);

        Thread thread = namedThread("re");
        Throwable boom = new ArithmeticException("re-canary");
        self[0].uncaughtException(thread, boom);

        assertEquals("outer plus reentrant call", 2, prior.threads.size());
        assertSame(thread, prior.threads.get(0));
        assertSame(boom, prior.throwables.get(1));
        assertEquals("reentrancy must not double-record", 1, recordCount(dir));
        assertFalse(read(onlyRecord(dir)).contains("re-canary"));
    }

    @Test
    public void concurrentCrashesDelegateAllAndKeepValidRecords() throws Exception {
        File dir = newTempDir();
        RecordingHandler prior = new RecordingHandler();
        Thread.setDefaultUncaughtExceptionHandler(prior);
        CrashJournal.install(dir, null, "conc", null);
        final Thread.UncaughtExceptionHandler handler = Thread.getDefaultUncaughtExceptionHandler();
        assertNotNull(handler);

        final Throwable boom1 = new ArithmeticException("conc-canary-1");
        final Throwable boom2 = new ArrayStoreException("conc-canary-2");
        final CyclicBarrier gate = new CyclicBarrier(2);
        Thread t1 = new Thread(new Runnable() {
            @Override public void run() { await(gate); handler.uncaughtException(Thread.currentThread(), boom1); }
        }, "conc-1");
        Thread t2 = new Thread(new Runnable() {
            @Override public void run() { await(gate); handler.uncaughtException(Thread.currentThread(), boom2); }
        }, "conc-2");
        t1.start();
        t2.start();
        t1.join(10000);
        t2.join(10000);
        assertFalse(t1.isAlive());
        assertFalse(t2.isAlive());

        assertEquals(2, prior.threads.size());
        assertTrue(prior.threads.contains(t1));
        assertTrue(prior.threads.contains(t2));
        assertTrue(prior.throwables.contains(boom1));
        assertTrue(prior.throwables.contains(boom2));

        File[] files = records(dir);
        assertTrue("at least the guard owner records", files.length >= 1);
        assertTrue(files.length <= 2);
        for (File file : files) {
            String report = read(file);
            assertTrue(report.startsWith("BBLL-CRASH 1\n"));
            assertTrue(report.endsWith("end\n"));
            boolean first = report.contains("java.lang.ArithmeticException");
            boolean second = report.contains("java.lang.ArrayStoreException");
            assertTrue("exactly one exception per record", first ^ second);
            assertFalse(report.contains("conc-canary"));
        }
    }

    @Test
    public void realWorkerThreadCrashIsJournalledEndToEnd() throws Exception {
        File dir = newTempDir();
        RecordingHandler prior = new RecordingHandler();
        Thread.setDefaultUncaughtExceptionHandler(prior);
        CountingRunnable terminate = new CountingRunnable();
        CrashJournal.install(dir, null, "e2e", terminate);

        final IllegalStateException boom = new IllegalStateException("e2e-canary");
        Thread worker = new Thread(new Runnable() {
            @Override public void run() { throw boom; }
        }, "e2e-worker-7");
        worker.start();
        worker.join(15000);
        assertFalse(worker.isAlive());

        assertEquals(1, prior.threads.size());
        assertSame(worker, prior.threads.get(0));
        assertSame(boom, prior.throwables.get(0));
        assertEquals(0, terminate.runs);
        String report = read(onlyRecord(dir));
        assertEquals("background", fields(report).get("thread"));
        assertEquals("java.lang.IllegalStateException", fields(report).get("exception"));
        assertTrue(report.contains("CrashJournalTest"));
        assertFalse(report.contains("e2e-canary"));
        assertFalse(report.contains("e2e-worker-7"));
    }

    @Test
    public void keepsExistingRecordsPrunesOldestBeyondLimitAndSweepsTempFiles() throws Exception {
        File dir = newTempDir();
        File other = newTempDir();
        String oldest = "crash-0000000000100-00001.log";
        String older2 = "crash-0000000000200-00002.log";
        String older3 = "crash-0000000000300-00003.log";
        String staleTmp = "crash-0000000000300-00004.tmp";
        writeBytes(new File(dir, oldest), "old 1\n");
        writeBytes(new File(dir, older2), "old 2\n");
        writeBytes(new File(dir, older3), "old 3\n");
        writeBytes(new File(dir, staleTmp), "partial");
        CountingRunnable terminate = new CountingRunnable();
        CrashJournal.install(dir, other, "prune", terminate);
        Thread.UncaughtExceptionHandler handler = Thread.getDefaultUncaughtExceptionHandler();
        assertNotNull(handler);

        for (int i = 0; i < 3; i++) {
            handler.uncaughtException(namedThread("prune"), new ArithmeticException("prune-canary"));
        }
        assertEquals(3, terminate.runs);

        assertTrue("records within the limit are kept", new File(dir, older3).isFile());
        assertFalse("oldest is pruned first", new File(dir, oldest).exists());
        assertFalse(new File(dir, older2).exists());
        assertFalse("partial writes are swept", new File(dir, staleTmp).exists());
        File[] files = records(dir);
        assertEquals(4, files.length); // one kept plus three fresh
        assertEquals(0, recordCount(other));
        Arrays.sort(files);
        assertEquals(older3, files[0].getName());
        assertTrue(read(files[1]).contains("build prune"));
        assertFalse(read(files[3]).contains("prune-canary"));
    }

    // ------------------------------------------------------------------ helpers

    private static Thread namedThread(String name) {
        Thread thread = new Thread();
        thread.setName(name);
        return thread;
    }

    private File newTempDir() throws IOException {
        File dir = Files.createTempDirectory("crashjournal-test").toFile();
        tempRoots.add(dir);
        return dir;
    }

    /** A regular file that blocks a directory path, simulating an unusable report directory. */
    private File newBlockingFile(File parent) throws IOException {
        File blocker = new File(parent, "blocker-" + System.nanoTime() + ".file");
        assertTrue(blocker.createNewFile());
        return blocker;
    }

    private static File[] records(File dir) {
        File[] files = dir.listFiles(new FileFilter() {
            @Override public boolean accept(File candidate) {
                String name = candidate.getName();
                return candidate.isFile() && name.startsWith("crash-") && name.endsWith(".log");
            }
        });
        return files == null ? new File[0] : files;
    }

    private static int recordCount(File dir) {
        return records(dir).length;
    }

    private static File onlyRecord(File dir) {
        File[] files = records(dir);
        assertEquals("expected exactly one record in " + dir, 1, files.length);
        return files[0];
    }

    private static String read(File file) throws IOException {
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }

    private static void writeBytes(File file, String content) throws IOException {
        Files.write(file.toPath(), content.getBytes(StandardCharsets.UTF_8));
    }

    /** First-word-per-line view of a report; indented frame lines and markers are skipped. */
    private static Map<String, String> fields(String report) {
        Map<String, String> map = new HashMap<String, String>();
        for (String line : report.split("\n")) {
            if (line.length() == 0 || line.charAt(0) == ' ') continue;
            int space = line.indexOf(' ');
            if (space < 0) continue;
            String key = line.substring(0, space);
            if (!map.containsKey(key)) map.put(key, line.substring(space + 1));
        }
        return map;
    }

    private static Throwable chainOfFiveDistinctExceptions() {
        Throwable deepest = new NegativeArraySizeException("canary-4");
        Throwable third = new ArithmeticException("canary-3");
        third.initCause(deepest);
        Throwable second = new UnsupportedOperationException("canary-2");
        second.initCause(third);
        Throwable first = new IllegalArgumentException("canary-1");
        first.initCause(second);
        return new IllegalStateException("canary-0", first);
    }

    /** Every name field is padded so field caps and the byte budget are exercised. */
    private static StackTraceElement[] syntheticFrames(int count, int padding) {
        return syntheticFrames(count, padding, false);
    }

    /** Multibyte padding makes every capped name cost 3 UTF-8 bytes per character. */
    private static StackTraceElement[] syntheticFrames(int count, int padding, boolean multibyte) {
        char classPad = multibyte ? '喵' : 'x';
        char methodPad = multibyte ? '呜' : 'm';
        char filePad = multibyte ? '汪' : 'f';
        String className = "com.xx.blbl.synthetic.Synthetic" + repeat(classPad, padding);
        String methodName = "frame" + repeat(methodPad, padding);
        String fileName = "Synthetic" + repeat(filePad, padding) + ".java";
        StackTraceElement[] frames = new StackTraceElement[count];
        for (int i = 0; i < count; i++) {
            frames[i] = new StackTraceElement(className, methodName + i, fileName, i);
        }
        return frames;
    }

    private static int countLines(String report, String prefix) {
        int count = 0;
        for (String line : report.split("\n")) {
            if (line.startsWith(prefix)) count++;
        }
        return count;
    }

    private static String repeat(char c, int count) {
        StringBuilder builder = new StringBuilder(count);
        for (int i = 0; i < count; i++) builder.append(c);
        return builder.toString();
    }

    private static void await(CyclicBarrier gate) {
        try { gate.await(); } catch (Exception ignored) { }
    }

    private static void deleteTree(File root) {
        if (root == null || !root.exists()) return;
        File[] children = root.listFiles();
        if (children != null) for (File child : children) deleteTree(child);
        root.delete();
    }

    /** Stands in for the previously installed handler (or a chained SDK). */
    private static class RecordingHandler implements Thread.UncaughtExceptionHandler {
        final List<Thread> threads = new ArrayList<Thread>();
        final List<Throwable> throwables = new ArrayList<Throwable>();
        Runnable onEachCall;

        @Override public synchronized void uncaughtException(Thread thread, Throwable throwable) {
            threads.add(thread);
            throwables.add(throwable);
            Runnable hook = onEachCall;
            if (hook != null) hook.run();
        }
    }

    private static final class CountingRunnable implements Runnable {
        int runs;
        @Override public void run() { runs++; }
    }
}
