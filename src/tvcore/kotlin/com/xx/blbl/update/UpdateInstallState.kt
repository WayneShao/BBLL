package com.xx.blbl.update

import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Handler
import android.os.Looper

/**
 * Process-scoped coordinator for a `PackageInstaller` install session.
 *
 * The activity hosting [AppUpdater] can be recreated (configuration change,
 * return from the system installer UI) while the package installer keeps
 * running the session. This singleton keeps the session id, the expected
 * version code and the confirmation [Intent] alive across recreation and
 * delivers them to a single main-thread listener.
 *
 * Every mutating call is synchronized, and [onInstallResult] strictly ignores
 * callbacks whose session id does not match the active session, so a late or
 * spoofed broadcast can never redirect an install.
 */
object UpdateInstallState {

    /** Snapshot handed to [Listener] instances on the main thread. */
    data class Snapshot(
        val activeSessionId: Int?,
        val expectedVersionCode: Long?,
        val inProgress: Boolean,
        val pendingConfirmationIntent: Intent?,
        val statusMessage: String?,
        val terminalStatus: Int?,
    )

    fun interface Listener {
        fun onInstallStateChanged(state: Snapshot)
    }

    private val lock = Any()
    private val main = Handler(Looper.getMainLooper())

    private var listener: Listener? = null

    private var activeSessionId: Int? = null
    private var expectedVersionCode: Long? = null
    private var inProgress = false
    private var pendingConfirmationIntent: Intent? = null
    private var statusMessage: String? = null
    private var terminalStatus: Int? = null

    /** Registers [newListener] and immediately delivers the current snapshot. */
    fun attach(newListener: Listener) {
        synchronized(lock) { listener = newListener }
        deliverLatest(newListener)
    }

    fun detach(oldListener: Listener) {
        synchronized(lock) {
            if (listener === oldListener) listener = null
        }
    }

    fun snapshot(): Snapshot = synchronized(lock) {
        Snapshot(
            activeSessionId = activeSessionId,
            expectedVersionCode = expectedVersionCode,
            inProgress = inProgress,
            pendingConfirmationIntent = pendingConfirmationIntent,
            statusMessage = statusMessage,
            terminalStatus = terminalStatus,
        )
    }

    /** Marks [sessionId] as the one install session whose callbacks are accepted. */
    fun beginSession(sessionId: Int, versionCode: Long) {
        synchronized(lock) {
            activeSessionId = sessionId
            expectedVersionCode = versionCode
            inProgress = true
            pendingConfirmationIntent = null
            statusMessage = "已交给系统安装器，请在系统页面确认安装"
            terminalStatus = null
        }
        notifyChanged()
    }

    /**
     * Accepts a package-installer callback for [sessionId].
     *
     * @return `true` when the callback belongs to the active session, `false`
     * for stale/unknown session ids (which are ignored completely).
     */
    fun onInstallResult(
        sessionId: Int,
        status: Int,
        message: String?,
        confirmationIntent: Intent?,
    ): Boolean {
        val accepted = synchronized(lock) {
            val active = activeSessionId
            if (active == null || active != sessionId) return false
            statusMessage = message
            terminalStatus = status
            when (status) {
                PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                    inProgress = true
                    pendingConfirmationIntent = confirmationIntent
                }
                else -> {
                    // Success or any failure terminates this session.
                    inProgress = false
                    pendingConfirmationIntent = null
                    activeSessionId = null
                    expectedVersionCode = null
                }
            }
            true
        }
        notifyChanged()
        return accepted
    }

    /** Pending system confirmation for exactly [versionCode], if any. */
    fun pendingConfirmation(versionCode: Long): Intent? = synchronized(lock) {
        if (expectedVersionCode == versionCode) pendingConfirmationIntent else null
    }

    fun isPendingConfirmation(versionCode: Long): Boolean =
        pendingConfirmation(versionCode) != null

    /** Clears everything (used by the replacement receiver and tests). */
    fun clear() {
        synchronized(lock) {
            activeSessionId = null
            expectedVersionCode = null
            inProgress = false
            pendingConfirmationIntent = null
            statusMessage = null
            terminalStatus = null
        }
        notifyChanged()
    }

    /** Clears state only while [sessionId] is still the active session. */
    fun clearSession(sessionId: Int) {
        val cleared = synchronized(lock) {
            if (activeSessionId != sessionId) return
            activeSessionId = null
            expectedVersionCode = null
            inProgress = false
            pendingConfirmationIntent = null
            true
        }
        if (cleared) notifyChanged()
    }

    fun resetForTest() {
        synchronized(lock) {
            listener = null
            activeSessionId = null
            expectedVersionCode = null
            inProgress = false
            pendingConfirmationIntent = null
            statusMessage = null
            terminalStatus = null
        }
        main.removeCallbacksAndMessages(null)
    }

    private fun notifyChanged() {
        val current = synchronized(lock) { listener } ?: return
        deliverLatest(current)
    }

    private fun deliverLatest(target: Listener) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            val active = synchronized(lock) { listener === target }
            if (active) target.onInstallStateChanged(snapshot())
        } else {
            main.post {
                val active = synchronized(lock) { listener === target }
                if (active) target.onInstallStateChanged(snapshot())
            }
        }
    }
}
