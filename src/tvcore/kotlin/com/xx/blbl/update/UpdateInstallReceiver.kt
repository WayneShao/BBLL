package com.xx.blbl.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.os.Parcelable

/**
 * Receives the result of our `PackageInstaller.Session` commit.
 *
 * The receiver never starts an activity: `STATUS_PENDING_USER_ACTION` only
 * stores the confirmation [Intent] in [UpdateInstallState]. The foreground
 * [AppUpdater] launches it, and only while playback is not visible, so a system
 * dialog can never interrupt video.
 *
 * [UpdateInstallState.onInstallResult] ignores callbacks whose session id does
 * not match the active session, which covers stale/replayed broadcasts.
 */
class UpdateInstallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val expected = intent.getIntExtra(EXTRA_EXPECTED_SESSION_ID, -1)
        val sessionId = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, expected)
        if (sessionId < 0) return
        // The OS must report the very session we asked about.
        if (expected >= 0 && expected != sessionId) return

        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, STATUS_UNKNOWN)
        if (status == STATUS_UNKNOWN) return
        val rawMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        val confirmation = confirmationIntent(intent)
        val appContext = context.applicationContext ?: context

        val accepted = UpdateInstallState.onInstallResult(
            sessionId = sessionId,
            status = status,
            message = statusMessage(status, rawMessage),
            confirmationIntent = if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                confirmation
            } else {
                null
            },
        )
        if (!accepted) return

        when (status) {
            PackageInstaller.STATUS_SUCCESS ->
                // Installed: the staged copy is no longer needed.
                UpdateCache.delete(appContext)
            PackageInstaller.STATUS_FAILURE_INVALID ->
                // Corrupt/unreadable package: drop it so the next tap re-downloads.
                UpdateCache.delete(appContext)
            else ->
                // Pending confirmation, cancel and every other failure keep the
                // verified APK cached so "安装新版" can retry instantly.
                Unit
        }
    }

    @Suppress("DEPRECATION")
    private fun confirmationIntent(intent: Intent): Intent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_INTENT)
        }

    private fun statusMessage(status: Int, raw: String?): String = when (status) {
        PackageInstaller.STATUS_SUCCESS -> "更新已安装完成"
        PackageInstaller.STATUS_PENDING_USER_ACTION -> "请确认系统安装提示"
        PackageInstaller.STATUS_FAILURE_ABORTED -> "已取消安装，可再次点击立即更新重试"
        PackageInstaller.STATUS_FAILURE_BLOCKED -> "系统或安全策略阻止了本次安装，请确认权限后重试"
        PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> "新版本与当前系统不兼容，已停止安装"
        PackageInstaller.STATUS_FAILURE_CONFLICT -> "安装与系统已有应用冲突，已停止安装"
        PackageInstaller.STATUS_FAILURE_STORAGE -> "存储空间不足，安装未完成，请清理后重试"
        PackageInstaller.STATUS_FAILURE_INVALID -> "安装包无效，已删除缓存，请重新下载"
        else -> genericFailure(raw)
    }

    private fun genericFailure(raw: String?): String {
        val detail = raw?.trim().orEmpty()
        return if (detail.isEmpty()) {
            "系统安装失败，可再次点击立即更新重试"
        } else {
            "系统安装失败，可再次点击立即更新重试（$detail）"
        }
    }

    companion object {
        const val EXTRA_EXPECTED_SESSION_ID = "com.xx.blbl.update.extra.EXPECTED_SESSION_ID"
        const val EXTRA_EXPECTED_VERSION_CODE = "com.xx.blbl.update.extra.EXPECTED_VERSION_CODE"

        private const val STATUS_UNKNOWN = Int.MIN_VALUE

        /** Action the commit `PendingIntent` broadcasts with. */
        @JvmStatic
        fun actionFor(packageName: String): String = UpdateSessionInstaller.actionFor(packageName)

        /** Builds the exact result intent shape the platform delivers. */
        @JvmStatic
        fun resultIntent(
            context: Context,
            sessionId: Int,
            status: Int,
            message: String? = null,
            confirmation: Intent? = null,
        ): Intent = Intent(context, UpdateInstallReceiver::class.java).apply {
            action = actionFor(context.packageName)
            putExtra(EXTRA_EXPECTED_SESSION_ID, sessionId)
            putExtra(PackageInstaller.EXTRA_SESSION_ID, sessionId)
            putExtra(PackageInstaller.EXTRA_STATUS, status)
            if (message != null) putExtra(PackageInstaller.EXTRA_STATUS_MESSAGE, message)
            if (confirmation != null) {
                putExtra(Intent.EXTRA_INTENT, confirmation as Parcelable)
            }
        }
    }
}
