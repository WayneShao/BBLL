package com.xx.blbl.update

import android.app.Application
import android.content.Context
import android.content.pm.PackageInstaller
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

// A plain Application keeps this installer test free of the real app graph
// (AppController starts Koin once per sandbox and fails on a second start).
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class UpdateSessionInstallerTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before
    fun resetState() {
        UpdateInstallState.resetForTest()
    }

    @After
    fun clearState() {
        UpdateInstallState.resetForTest()
    }

    private fun stagedApk(bytes: ByteArray): File =
        File(context.cacheDir, "updates/update.apk").apply {
            parentFile?.mkdirs()
            writeBytes(bytes)
        }

    /**
     * `SessionParams` getters such as `getMode()` are hidden from the SDK stub
     * used for unit-test compilation, while Robolectric's runtime jar keeps the
     * fields public. Reading them here asserts what `sessionParams()` actually
     * configured instead of trusting that the setters were called.
     */
    private fun sessionParam(params: PackageInstaller.SessionParams, name: String): Any =
        params.javaClass.getField(name).get(params)

    /** Null when the running platform does not declare the field at all. */
    private fun sessionParamOrNull(params: PackageInstaller.SessionParams, name: String): Any? =
        runCatching { sessionParam(params, name) }.getOrNull()

    @Test
    fun stagesApkIntoFullInstallSessionForOwnPackage() {
        val bytes = "bbll-tv-verified-session-155".toByteArray()
        val apk = stagedApk(bytes)
        val installer = UpdateSessionInstaller(context)

        val sessionId = installer.stageAndCommit(apk, 127L)

        assertTrue(sessionId >= 0)
        val sessions = context.packageManager.packageInstaller.mySessions
        assertEquals(1, sessions.size)
        assertEquals(sessionId, sessions.single().sessionId)
        // The session must be targeted at the running flavour's package.
        assertEquals(context.packageName, sessions.single().appPackageName)
        // The existing verified download is never modified by staging.
        assertTrue(apk.isFile)
        assertEquals(bytes.size.toLong(), apk.length())

        // Process-scoped state was registered before commit so the result can
        // be matched even if the activity is recreated.
        val state = UpdateInstallState.snapshot()
        assertEquals(sessionId, state.activeSessionId)
        assertEquals(127L, state.expectedVersionCode)
        assertTrue(state.inProgress)
    }

    @Test
    fun abandonsStaleOwnedSessionsBeforeCommittingNewOne() {
        val installer = UpdateSessionInstaller(context)
        val apk = stagedApk("bbll-tv-session-retry".toByteArray())
        val first = installer.stageAndCommit(apk, 127L)

        // A second attempt (e.g. after "已取消安装") must not accumulate sessions.
        val second = installer.stageAndCommit(apk, 128L)

        assertTrue(second >= 0)
        val sessions = context.packageManager.packageInstaller.mySessions
        assertEquals(1, sessions.size)
        assertEquals(second, sessions.single().sessionId)
        assertEquals(second, UpdateInstallState.snapshot().activeSessionId)
        assertEquals(128L, UpdateInstallState.snapshot().expectedVersionCode)
        assertFalse(first == second)
    }

    @Test
    @Config(sdk = [34])
    fun sessionParamsRequestFullInstallWithUserAction() {
        val params = UpdateSessionInstaller(context)
            .sessionParams(context.packageName, 4096L)

        assertEquals(PackageInstaller.SessionParams.MODE_FULL_INSTALL, sessionParam(params, "mode"))
        assertEquals(context.packageName, sessionParam(params, "appPackageName"))
        assertEquals(
            PackageInstaller.SessionParams.USER_ACTION_REQUIRED,
            sessionParam(params, "requireUserAction"),
        )
    }

    @Test
    @Config(sdk = [30])
    fun sessionParamsSkipUserActionBeforeApi31() {
        val params = UpdateSessionInstaller(context)
            .sessionParams(context.packageName, 4096L)

        assertEquals(PackageInstaller.SessionParams.MODE_FULL_INSTALL, sessionParam(params, "mode"))
        assertEquals(context.packageName, sessionParam(params, "appPackageName"))
        // API 30 has no setRequireUserAction at all, so building the params
        // above must succeed untouched: the field cannot exist yet.
        assertNull(sessionParamOrNull(params, "requireUserAction"))
    }

    @Test
    fun resultPendingIntentIsExplicitMutableBroadcast() {
        val installer = UpdateSessionInstaller(context)
        val pending = installer.resultPendingIntent(sessionId = 42, expectedVersionCode = 127L)
        val shadow = shadowOf(pending)

        assertTrue(shadow.isBroadcast)
        // targetSdk 35 requires FLAG_MUTABLE so the OS can attach the extras.
        assertFalse(shadow.isImmutable)
        assertTrue(
            (shadow.flags and android.app.PendingIntent.FLAG_MUTABLE) != 0,
        )

        val saved = shadow.savedIntent
        assertNotNull(saved)
        assertEquals(
            UpdateSessionInstaller.actionFor(context.packageName),
            saved.action,
        )
        assertEquals(UpdateInstallReceiver::class.java.name, saved.component?.className)
        assertEquals(
            42,
            saved.getIntExtra(UpdateInstallReceiver.EXTRA_EXPECTED_SESSION_ID, -1),
        )
        assertEquals(
            127L,
            saved.getLongExtra(UpdateInstallReceiver.EXTRA_EXPECTED_VERSION_CODE, -1L),
        )
    }

    @Test
    fun stagingCopyStreamsExactVerifiedBytes() {
        val bytes = ByteArray(70_000) { (it % 251).toByte() }
        val apk = stagedApk(bytes)
        val sink = ByteArrayOutputStream()

        val written = UpdateStaging.copy(apk, sink)

        assertEquals(bytes.size.toLong(), written)
        assertTrue(bytes.contentEquals(sink.toByteArray()))
    }

    @Test(expected = IOException::class)
    fun stagingCopyRejectsMissingApk() {
        UpdateStaging.copy(File(context.cacheDir, "updates/missing.apk"), ByteArrayOutputStream())
    }
}
