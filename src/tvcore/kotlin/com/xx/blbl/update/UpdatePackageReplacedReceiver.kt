package com.xx.blbl.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Fires after this package has actually been replaced (including installs done
 * by an OEM installer via the FileProvider fallback).
 *
 * The new process starts with a clean slate: drop in-memory session state, the
 * staged APK and any owned package-installer sessions left behind.
 */
class UpdatePackageReplacedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val appContext = context.applicationContext ?: context
        UpdateInstallState.clear()
        UpdateCache.delete(appContext)
        abandonOwnedSessions(appContext)
    }

    private fun abandonOwnedSessions(context: Context) {
        try {
            val installer = context.packageManager.packageInstaller
            installer.mySessions.forEach { info ->
                runCatching { installer.abandonSession(info.sessionId) }
            }
        } catch (_: Exception) {
            // Best effort: a leftover session is harmless and expires on its own.
        }
    }
}
