package com.xx.blbl.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import java.io.File
import java.io.IOException
import java.io.OutputStream

/**
 * Seam used by [AppUpdater] so the session handoff can be replaced in tests
 * (including failure paths) without touching the real package installer.
 */
fun interface InstallSessionStager {
    /**
     * Stages [apk] into a new full-install session and commits it.
     *
     * @return the created session id.
     * @throws Exception when anything fails before `commit()`; callers must
     * fall back to the FileProvider handoff in that case.
     */
    @Throws(Exception::class)
    fun stageAndCommit(apk: File, expectedVersionCode: Long): Int
}

/**
 * Primary install handoff: `PackageInstaller.Session`.
 *
 * The APK is already SHA-256 verified and `validateApk()`-checked before this
 * runs. The session is a full install of our own package, and the result is
 * delivered to an explicit, non-exported [UpdateInstallReceiver] through a
 * mutable broadcast `PendingIntent` (mandatory on targetSdk 35 so the OS can
 * attach `EXTRA_STATUS`/`EXTRA_INTENT`).
 */
class UpdateSessionInstaller(context: Context) : InstallSessionStager {

    private val appContext: Context = context.applicationContext ?: context

    override fun stageAndCommit(apk: File, expectedVersionCode: Long): Int {
        val installer = appContext.packageManager.packageInstaller
        // Sessions we own from an earlier attempt are useless once a new one is
        // created; abandoning them is best effort so OEM quirks never block us.
        val stale = ownedSessionIds(installer)

        val params = sessionParams(appContext.packageName, apk.length())
        val sessionId = installer.createSession(params)

        var beganSession = false
        try {
            stale.filter { it != sessionId }.forEach { id ->
                runCatching { installer.abandonSession(id) }
            }
            installer.openSession(sessionId).use { session ->
                val output = session.openWrite(APK_NAME, 0L, apk.length())
                try {
                    UpdateStaging.copy(apk, output)
                    session.fsync(output)
                } finally {
                    runCatching { output.close() }
                }
                UpdateInstallState.beginSession(sessionId, expectedVersionCode)
                beganSession = true
                session.commit(resultPendingIntent(sessionId, expectedVersionCode).intentSender)
            }
            return sessionId
        } catch (e: Exception) {
            if (beganSession) UpdateInstallState.clearSession(sessionId)
            runCatching { installer.abandonSession(sessionId) }
            throw e
        }
    }

    /**
     * Builds the full-install session parameters. Exposed so tests can assert
     * mode, target package and API 31+ user-action requirement directly.
     */
    fun sessionParams(packageName: String, size: Long): PackageInstaller.SessionParams =
        PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(packageName)
            setSize(size)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
            }
        }

    /** Explicit broadcast result intent; exposed for the same reason as [sessionParams]. */
    fun resultIntent(sessionId: Int, expectedVersionCode: Long): Intent =
        Intent(appContext, UpdateInstallReceiver::class.java).apply {
            action = actionFor(appContext.packageName)
            putExtra(UpdateInstallReceiver.EXTRA_EXPECTED_SESSION_ID, sessionId)
            putExtra(UpdateInstallReceiver.EXTRA_EXPECTED_VERSION_CODE, expectedVersionCode)
        }

    fun resultPendingIntent(sessionId: Int, expectedVersionCode: Long): PendingIntent {
        val mutableFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE
        } else {
            0
        }
        return PendingIntent.getBroadcast(
            appContext,
            sessionId,
            resultIntent(sessionId, expectedVersionCode),
            PendingIntent.FLAG_UPDATE_CURRENT or mutableFlag,
        )
    }

    private fun ownedSessionIds(installer: PackageInstaller): List<Int> =
        try {
            installer.mySessions.map { it.sessionId }
        } catch (_: Exception) {
            emptyList()
        }

    companion object {
        const val APK_NAME = "base.apk"

        /** Flavour-scoped so a stray broadcast cannot address another build. */
        @JvmStatic
        fun actionFor(packageName: String): String =
            "$packageName.action.UPDATE_INSTALL_RESULT"
    }
}

/** Streams a verified APK into an install-session stream. */
object UpdateStaging {

    /** Copies [apk] into [sink] and returns the number of bytes written. */
    @JvmStatic
    @Throws(IOException::class)
    fun copy(apk: File, sink: OutputStream): Long {
        if (!apk.isFile) throw IOException("安装包缓存不存在")
        var total = 0L
        apk.inputStream().use { input ->
            val buffer = ByteArray(32768)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                sink.write(buffer, 0, read)
                total += read
            }
        }
        sink.flush()
        return total
    }
}
