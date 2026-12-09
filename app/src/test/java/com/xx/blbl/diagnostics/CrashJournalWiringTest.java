package com.xx.blbl.diagnostics;

import android.app.Application;
import android.content.Context;
import android.content.ContextWrapper;
import com.xx.blbl.AppController;
import java.io.File;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.koin.core.context.GlobalContext;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Startup smoke test for the crash journal wiring.
 *
 * <p>{@code AppController.onCreate} must install the journal as the process
 * default uncaught-exception handler, wrapping the handler that was already
 * installed. Dispatching a crash to it must synchronously drop a report file
 * under the app's external {@code crash-reports} dir, hand the same crash to
 * the prior handler, and never run the termination callback: reaching the
 * final assertions at all proves the JVM survived the dispatch.</p>
 *
 * <p>Robolectric 4.12 has no {@code buildApplication}, so the test attaches a
 * fresh {@code AppController} to the sandbox base context through the
 * protected {@code attachBaseContext} and then runs the real
 * {@code onCreate}; the manifest application stays the plain {@code Application}
 * so nothing runs twice. The default handler, the journal's static state and
 * Koin are reset around the test so other tests are not affected.</p>
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public final class CrashJournalWiringTest {

    private Thread.UncaughtExceptionHandler priorHandler;

    @Before
    public void saveGlobals() {
        priorHandler = Thread.getDefaultUncaughtExceptionHandler();
        CrashJournal.resetForTest();
        GlobalContext.INSTANCE.stopKoin();
    }

    @After
    public void restoreGlobals() {
        Thread.setDefaultUncaughtExceptionHandler(priorHandler);
        CrashJournal.resetForTest();
        GlobalContext.INSTANCE.stopKoin();
    }

    @Test
    public void startupInstallsAJournalThatDelegatesToThePriorHandler() throws Exception {
        AtomicInteger delegated = new AtomicInteger();
        Thread.UncaughtExceptionHandler prior =
                (thread, throwable) -> delegated.incrementAndGet();
        Thread.setDefaultUncaughtExceptionHandler(prior);

        AppController app = new AppController();
        Method attach = ContextWrapper.class.getDeclaredMethod("attachBaseContext", Context.class);
        attach.setAccessible(true);
        attach.invoke(app, RuntimeEnvironment.getApplication().getBaseContext());
        app.onCreate();

        Thread.UncaughtExceptionHandler journal = Thread.getDefaultUncaughtExceptionHandler();
        assertNotNull("onCreate installed a default uncaught-exception handler", journal);
        assertTrue("the installed handler is the crash journal", journal instanceof CrashJournal);
        assertNotSame("the journal wraps the prior handler instead of replacing it", prior, journal);

        journal.uncaughtException(Thread.currentThread(),
                new RuntimeException("crash journal wiring smoke"));

        File reports = new File(app.getExternalFilesDir(null), "crash-reports");
        File[] records = reports.listFiles((dir, name) ->
                name.startsWith("crash-") && name.endsWith(".log"));
        assertNotNull("crash-reports exists: " + reports, records);
        assertEquals("the crash is journalled under the external crash-reports dir: " + reports,
                1, records.length);
        assertTrue("the record is not empty", records[0].length() > 0);
        assertEquals("the journal hands the crash to the prior handler", 1, delegated.get());
    }
}
