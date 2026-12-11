package com.xx.blbl.update

import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.View
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import com.xx.blbl.BuildConfig
import com.xx.blbl.platform.Presentation
import java.io.IOException
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.Future

/**
 * Seam used by [AppUpdater] to start system UI (permission settings or the
 * ROM's own installer). The default implementation forwards to the hosting
 * activity; tests replace it to emulate ROMs without a matching activity.
 */
fun interface UpdateIntentLauncher {
    @Throws(Exception::class)
    fun launch(intent: Intent)
}

/**
 * Foreground-only updater for BBLL (shared by TV and RayNeo flavours).
 *
 * It never runs a background service and never downloads or prompts while video
 * playback is active. Automatic checks are enabled by default, and installation
 * always hands the verified APK to Android's package installer for user confirmation.
 */
class AppUpdater @JvmOverloads constructor(
    private val activity: Activity,
    private val idle: () -> Boolean,
    private val repository: AppUpdateSource = AppUpdateRepository(
        variant = UpdateVariant.fromKey(BuildConfig.UPDATE_VARIANT),
        token = BuildConfig.UPDATE_TOKEN,
    ),
    private val installedVersionCode: Long = BuildConfig.VERSION_CODE.toLong(),
    private val installedVersionName: String = BuildConfig.VERSION_NAME,
    private val variantKey: String = BuildConfig.UPDATE_VARIANT,
    private val sessionInstaller: InstallSessionStager = UpdateSessionInstaller(activity),
    private val intentLauncher: UpdateIntentLauncher = UpdateIntentLauncher { activity.startActivity(it) },
) {
    private val variant: UpdateVariant = UpdateVariant.fromKey(variantKey)
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "bbll-app-updater").apply { isDaemon = true }
    }
    private val preferences = activity.getSharedPreferences(PREFS_NAME, Activity.MODE_PRIVATE)
    private val apk = UpdateCache.apk(activity)

    private var task: Future<*>? = null
    private var generation = 0
    private var active = false
    private var busy = false
    private var available: AppUpdate? = null
    private var ready = false
    private var permissionRequested = false
    private var permissionAttempts = 0
    /** Independent marker: the verified APK was handed to the ROM installer. */
    private var systemInstallerHandoff = false
    private var dialog: AlertDialog? = null
    private var statusView: TextView? = null
    private var anchor: View? = null
    private var status = "当前版本 $installedVersionName（${variant.displayName}）"
    private var retryAfter = 0L
    private var promptedCode = 0L
    private var lastPendingConfirmation: Intent? = null
    private var lastTerminalStatus: Int? = null

    private val installListener = UpdateInstallState.Listener { state ->
        onInstallStateChanged(state)
    }

    val showing: Boolean get() = dialog?.isShowing == true

    var automatic: Boolean
        get() = preferences.getBoolean(KEY_AUTOMATIC, true)
        set(value) {
            preferences.edit().putBoolean(KEY_AUTOMATIC, value).apply()
            if (!value && busy) {
                interrupt()
                updateStatus("自动更新已关闭，可手动检查")
                renderActions()
            }
        }

    private val poll = object : Runnable {
        override fun run() {
            if (!active) return
            if (idle() && dialog == null && !busy && automatic) {
                val now = System.currentTimeMillis()
                val last = preferences.getLong(KEY_LAST_ATTEMPT, 0L)
                val update = available
                when {
                    ready && update != null && promptedCode != update.versionCode && !deferred(update) -> {
                        promptedCode = update.versionCode
                        show(activity.currentFocus)
                    }
                    update != null && !ready && now >= retryAfter && !deferred(update) -> download()
                    now >= retryAfter && (now < last || now - last >= AUTOMATIC_INTERVAL_MS) ->
                        check(manual = false)
                }
            }
            main.postDelayed(this, POLL_INTERVAL_MS)
        }
    }

    fun resume() {
        active = true
        // Track the pending confirmation we already know about so returning from
        // the system installer does not re-open the dialog on every resume.
        lastPendingConfirmation = UpdateInstallState.snapshot().pendingConfirmationIntent
        UpdateInstallState.attach(installListener)
        main.removeCallbacks(poll)
        main.postDelayed(poll, STARTUP_DELAY_MS)
        if (permissionRequested && !busy) {
            permissionRequested = false
            val update = available
            when {
                canInstallPackages() -> install()
                // The guidance limit is spent and the permission is still off:
                // stop reopening settings and hand the verified APK to the ROM
                // installer instead (only while no video is playing).
                update != null && ready && permissionAttempts >= MAX_PERMISSION_GUIDANCE && idle() ->
                    handOffToSystemInstaller(update)
                else -> {
                    status = if (permissionAttempts >= MAX_PERMISSION_GUIDANCE) {
                        "安装权限仍未开启，可改用系统安装器"
                    } else {
                        "安装权限未开启，可在这里再次安装"
                    }
                    show(anchor)
                }
            }
        }
    }

    fun pause() {
        active = false
        UpdateInstallState.detach(installListener)
        main.removeCallbacks(poll)
        interrupt()
        dialog?.dismiss()
    }

    private fun interrupt() {
        generation++
        task?.cancel(true)
        task = null
        busy = false
        repository.cancel()
    }

    fun destroy() {
        pause()
        worker.shutdownNow()
        // Closing TLS connections may block on close_notify; keep off the main thread.
        Thread({ repository.close() }, "bbll-update-cleanup").start()
    }

    /** Settings entry point: open the update dialog and start checking right away. */
    fun manual(from: View?) {
        show(from)
        when {
            busy || !active -> Unit
            ready -> Unit
            available != null -> download()
            else -> check(manual = true)
        }
    }

    fun show(from: View?) {
        if (!active) return
        anchor = from
        dialog?.dismiss()
        val padH = dp(24)
        val padV = dp(12)
        val body = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padH, padV, padH, 0)
        }
        statusView = TextView(activity).apply {
            text = status
            textSize = 15f
        }
        body.addView(statusView)
        body.addView(CheckBox(activity).apply {
            text = "自动检查并下载更新"
            isChecked = automatic
            setPadding(0, dp(8), 0, 0)
            setOnCheckedChangeListener { _, enabled ->
                automatic = enabled
                if (!enabled && busy) renderActions()
            }
        })
        body.addView(TextView(activity).apply {
            text = "仅检查当前通道（${variant.displayName}），只在前台浏览时检查，播放中不打扰。下载完成后由系统安装器确认，登录与观看记录保留。"
            textSize = 12f
            alpha = 0.72f
            setPadding(0, dp(8), 0, dp(8))
        })
        val next = AlertDialog.Builder(activity)
            .setTitle("检查更新 · $installedVersionName（${variant.displayName}）")
            .setView(ScrollView(activity).apply { addView(body) })
            .setNegativeButton("稍后", null)
            .setPositiveButton("检查更新", null)
            .create()
        dialog = next
        next.setOnDismissListener {
            if (dialog === next) {
                dialog = null
                statusView = null
            }
            if (from != null && from.isAttachedToWindow) {
                from.requestFocus()
            }
        }
        next.setOnShowListener {
            next.getButton(AlertDialog.BUTTON_POSITIVE)?.setOnClickListener {
                when {
                    ready -> install()
                    available != null -> download()
                    else -> check(manual = true)
                }
            }
            next.getButton(AlertDialog.BUTTON_NEGATIVE)?.setOnClickListener {
                available?.let {
                    preferences.edit()
                        .putLong(KEY_DEFERRED_CODE, it.versionCode)
                        .putLong(KEY_DEFERRED_UNTIL, System.currentTimeMillis() + DEFER_MS)
                        .apply()
                    promptedCode = 0L
                }
                next.dismiss()
            }
            renderActions()
            next.getButton(AlertDialog.BUTTON_POSITIVE)?.post {
                if (dialog === next) {
                    next.getButton(AlertDialog.BUTTON_POSITIVE)?.requestFocus()
                }
            }
        }
        Presentation.show(next)
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            activity.resources.displayMetrics,
        ).toInt()

    private fun updateStatus(text: String) {
        status = text
        statusView?.text = text
    }

    private fun deferred(update: AppUpdate): Boolean =
        preferences.getLong(KEY_DEFERRED_CODE, 0L) == update.versionCode &&
            preferences.getLong(KEY_DEFERRED_UNTIL, 0L) > System.currentTimeMillis()

    private fun renderActions() {
        val update = available
        val awaitingConfirmation = update != null &&
            UpdateInstallState.isPendingConfirmation(update.versionCode)
        dialog?.getButton(AlertDialog.BUTTON_POSITIVE)?.apply {
            text = when {
                busy -> "处理中…"
                awaitingConfirmation -> "打开安装确认"
                ready && systemInstallerHandoff -> "打开系统安装器"
                ready -> "安装新版"
                available != null -> "下载新版"
                else -> "检查更新"
            }
            // Keep D-pad focus stable while a request runs; action methods reject duplicates.
            isEnabled = true
        }
    }

    private fun <T> work(action: () -> T, done: (T) -> Unit) {
        busy = true
        renderActions()
        val ticket = ++generation
        task = worker.submit {
            try {
                val result = action()
                main.post {
                    if (active && generation == ticket) {
                        busy = false
                        done(result)
                        renderActions()
                    }
                }
            } catch (e: Exception) {
                main.post {
                    if (active && generation == ticket) {
                        busy = false
                        ready = false
                        retryAfter = System.currentTimeMillis() + RETRY_MS
                        updateStatus(
                            if (e is IOException) e.message ?: "更新失败，请重试"
                            else "更新校验失败，请重试",
                        )
                        renderActions()
                    }
                }
            }
        }
    }

    private fun check(manual: Boolean) {
        if (busy || !active || !idle()) return
        updateStatus("正在检查新版…")
        work({ repository.latest() }) { update ->
            preferences.edit().putLong(KEY_LAST_ATTEMPT, System.currentTimeMillis()).apply()
            retryAfter = 0L
            available = update.takeIf { it.newerThan(installedVersionCode, Build.VERSION.SDK_INT) }
            ready = false
            // A newly discovered release starts the guidance budget over.
            permissionAttempts = 0
            systemInstallerHandoff = false
            val found = available
            if (found == null) {
                updateStatus(
                    if (update.versionCode > installedVersionCode && update.minSdk > Build.VERSION.SDK_INT) {
                        "新版需要 Android API ${update.minSdk}，当前设备继续使用本版"
                    } else {
                        "已是最新版本 $installedVersionName（${variant.displayName}）"
                    },
                )
                worker.execute { apk.delete() }
            } else {
                val sizeMb = String.format(Locale.US, "%.1f", found.size / 1048576.0)
                val notes = if (found.notes.isBlank()) "" else "\n${found.notes}"
                updateStatus("发现 ${found.versionName} · $sizeMb MB$notes")
                if (manual || automatic) download()
            }
        }
    }

    private fun download() {
        val update = available ?: return
        if (busy || !active || !idle()) return
        updateStatus("正在下载 ${update.versionName}…")
        val ticket = generation + 1
        work({
            repository.download(update, apk) { percent ->
                main.post {
                    if (generation == ticket && active) {
                        updateStatus("正在下载 ${update.versionName} · $percent%")
                    }
                }
            }
            validateApk(update)
        }) {
            ready = true
            // A freshly verified APK is never in the handoff state yet.
            permissionAttempts = 0
            systemInstallerHandoff = false
            val notes = if (update.notes.isBlank()) "" else "\n${update.notes}"
            updateStatus("${update.versionName} 已下载并校验$notes\n\n确认后由系统覆盖安装，保留本机登录与记录。")
            if (idle() && dialog == null && !deferred(update)) {
                promptedCode = update.versionCode
                show(activity.currentFocus)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun validateApk(update: AppUpdate) {
        if (!UpdateFiles.verify(apk, update)) throw IOException("安装包校验未通过，请重新下载")
        val pm = activity.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // Android 9 (API 28) getPackageArchiveInfo only collects certificates when
            // GET_SIGNATURES is included alongside GET_SIGNING_CERTIFICATES.
            PackageManager.GET_SIGNING_CERTIFICATES or
                PackageManager.GET_SIGNATURES or
                PackageManager.GET_META_DATA
        } else {
            PackageManager.GET_SIGNATURES or PackageManager.GET_META_DATA
        }
        val candidate = pm.getPackageArchiveInfo(apk.path, flags)
            ?: throw IOException("安装包无法识别")
        val installed = pm.getPackageInfo(activity.packageName, flags)
        val version = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            candidate.longVersionCode
        } else {
            candidate.versionCode.toLong()
        }
        val minSdkMatches = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            candidate.applicationInfo?.minSdkVersion == update.minSdk
        } else {
            true
        }
        val candidateVariant = candidate.applicationInfo?.metaData
            ?.getString(META_DATA_UPDATE_VARIANT)
        val mismatch = when {
            candidate.packageName != activity.packageName -> "包名"
            version != update.versionCode ||
                candidate.versionName != update.versionName ||
                version <= installedVersionCode -> "版本"
            !minSdkMatches -> "系统版本"
            candidateVariant != variantKey -> "更新通道"
            signers(installed).isEmpty() || signers(installed) != signers(candidate) -> "签名"
            else -> null
        }
        if (mismatch != null) {
            throw IOException("新版${mismatch}不匹配，已阻止安装")
        }
    }

    @Suppress("DEPRECATION")
    private fun signers(info: PackageInfo): Set<String> {
        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners?.takeIf { it.isNotEmpty() } ?: info.signatures
        } else {
            info.signatures
        }
        return raw?.map { it.toCharsString() }?.toSet().orEmpty()
    }

    private fun canInstallPackages(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            activity.packageManager.canRequestPackageInstalls()

    private fun install() {
        val update = available ?: return
        if (busy || !active || !ready) return
        // A session may already be waiting for the system confirmation dialog;
        // reopening it is cheaper and never re-downloads or re-stages the APK.
        if (launchPendingConfirmation(update.versionCode)) {
            permissionRequested = false
            return
        }
        // The ROM installer was already opened once for this APK: only reopen
        // it. Reopening the unknown-sources page or committing another session
        // here would loop forever on ROMs whose settings page cannot be shown.
        if (!canInstallPackages() && systemInstallerHandoff) {
            handOffToSystemInstaller(update)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !canInstallPackages()) {
            if (permissionAttempts >= MAX_PERMISSION_GUIDANCE || !openInstallPermissionSettings()) {
                // Either no settings page can handle the intent or the user
                // came back without the permission too many times: hand the
                // verified APK to the ROM's own installer instead of a dead end.
                handOffToSystemInstaller(update)
            } else {
                permissionAttempts++
                permissionRequested = true
                updateStatus("请在系统设置中允许本应用安装未知应用，返回后会自动重试")
            }
            return
        }
        // Permission is granted: a session is always preferred over the ROM
        // installer handoff, so a late grant recovers the normal path.
        permissionRequested = false
        permissionAttempts = 0
        systemInstallerHandoff = false
        work({
            validateApk(update)
            try {
                sessionInstaller.stageAndCommit(apk, update.versionCode)
                InstallHandoff(sessionOk = true, reason = null)
            } catch (e: Exception) {
                // Pre-commit failure: keep the verified APK and use the
                // FileProvider handoff that OEM installers understand.
                InstallHandoff(sessionOk = false, reason = e.message)
            }
        }) { handoff ->
            if (handoff.sessionOk) {
                val state = UpdateInstallState.snapshot()
                val currentMessage = state.statusMessage?.takeIf { it.isNotBlank() }
                if (currentMessage != null) {
                    updateStatus(currentMessage)
                } else if (state.pendingConfirmationIntent == null && state.terminalStatus == null) {
                    updateStatus("已交给系统安装器，请在系统页面确认安装")
                }
            } else if (launchFileProviderFallback()) {
                val reason = handoff.reason?.take(40)
                updateStatus(
                    if (reason.isNullOrBlank()) {
                        "系统安装会话不可用，已改用文件方式打开安装包"
                    } else {
                        "系统安装会话不可用，已改用文件方式打开安装包（$reason）"
                    },
                )
            } else {
                updateStatus("设备未提供安装或授权入口，请通过系统文件管理器安装新版")
            }
        }
    }

    private data class InstallHandoff(val sessionOk: Boolean, val reason: String?)

    /** Launches the system confirmation only when foreground and not playing. */
    private fun launchPendingConfirmation(versionCode: Long): Boolean {
        val confirmation = UpdateInstallState.pendingConfirmation(versionCode) ?: return false
        if (!active || !idle()) return false
        return if (launchSystemIntent(confirmation)) {
            updateStatus("请在系统页面确认安装")
            true
        } else {
            updateStatus("请点击“安装新版”重新打开系统安装确认")
            false
        }
    }

    /**
     * Opens the unknown-sources permission page the current ROM actually has.
     *
     * @return `true` when at least one candidate settings page was launched.
     */
    private fun openInstallPermissionSettings(): Boolean {
        val packageUri = Uri.parse("package:${activity.packageName}")
        val candidates = listOf(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, packageUri),
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri),
            Intent(Settings.ACTION_SECURITY_SETTINGS),
        )
        return candidates.any { intent ->
            launchSystemIntent(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /**
     * Fallback install path for ROMs that do not register the unknown-sources
     * settings page (or ignore it). The APK is already downloaded, SHA-256
     * verified and package/signature/version/channel checked; [validateApk]
     * re-runs that whole verification before every handoff, so this path never
     * skips a safety check — it only changes who owns the install UI.
     */
    private fun handOffToSystemInstaller(update: AppUpdate) {
        if (busy || !active || !ready) return
        work({
            validateApk(update)
        }) {
            if (launchSystemInstallerFallback()) {
                systemInstallerHandoff = true
                updateStatus(
                    "已将安装包交给系统安装器，请在系统界面中确认安装；" +
                        "若没有出现，请再点“打开系统安装器”重新打开",
                )
            } else {
                systemInstallerHandoff = false
                updateStatus(
                    "系统没有可用的安装器，请通过系统文件管理器安装新版；" +
                        "也可到系统设置中允许本应用安装未知应用后重试",
                )
            }
        }
    }

    /**
     * Exposes the verified APK through FileProvider and tries the two installer
     * intents OEM ROMs understand, newest first: [Intent.ACTION_VIEW] and then
     * the legacy [Intent.ACTION_INSTALL_PACKAGE].
     */
    @Suppress("DEPRECATION")
    private fun launchSystemInstallerFallback(): Boolean {
        if (!apk.isFile) return false
        val uri = try {
            FileProvider.getUriForFile(activity, "${activity.packageName}.updates", apk)
        } catch (_: Exception) {
            return false
        }
        val clip = ClipData.newRawUri("更新安装包", uri)
        val view = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, APK_MIME_TYPE)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            .apply { clipData = clip }
        if (launchSystemIntent(view)) return true
        val legacy = Intent(Intent.ACTION_INSTALL_PACKAGE)
            .setData(uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
            .apply { clipData = clip }
        return launchSystemIntent(legacy)
    }

    /** Starts a system UI intent; missing/hostile handlers become `false`. */
    private fun launchSystemIntent(intent: Intent): Boolean = try {
        intentLauncher.launch(intent)
        true
    } catch (_: Exception) {
        false
    }

    /** Legacy FileProvider handoff, used when a session cannot be committed. */
    private fun launchFileProviderFallback(): Boolean = try {
        val uri = FileProvider.getUriForFile(
            activity,
            "${activity.packageName}.updates",
            apk,
        )
        launchSystemIntent(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, APK_MIME_TYPE)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                .apply { clipData = ClipData.newRawUri("更新安装包", uri) },
        )
    } catch (_: Exception) {
        false
    }

    private fun onInstallStateChanged(state: UpdateInstallState.Snapshot) {
        state.statusMessage?.takeIf { it.isNotBlank() }?.let { updateStatus(it) }
        // Only react when a session actually reaches a terminal state; the
        // snapshot keeps repeating it until a new session starts.
        val terminal = state.terminalStatus
        if (terminal != lastTerminalStatus) {
            lastTerminalStatus = terminal
            when (terminal) {
                PackageInstaller.STATUS_SUCCESS -> {
                    // Installed: the receiver deleted the staged APK, so a
                    // stale "安装新版" must not offer a missing file.
                    ready = false
                    available = null
                    promptedCode = 0L
                    permissionAttempts = 0
                    systemInstallerHandoff = false
                }
                PackageInstaller.STATUS_FAILURE_INVALID -> {
                    // Corrupt package removed: offer a fresh download.
                    ready = false
                    retryAfter = 0L
                }
            }
        }
        val pending = state.pendingConfirmationIntent
        val update = available
        if (pending == null) {
            lastPendingConfirmation = null
        } else {
            val fresh = pending !== lastPendingConfirmation
            lastPendingConfirmation = pending
            if (fresh && update != null && state.expectedVersionCode == update.versionCode) {
                // Silently suppressed while video is playing; the dialog button
                // ("打开安装确认") stays available for a manual launch.
                launchPendingConfirmation(update.versionCode)
            }
        }
        renderActions()
    }

    companion object {
        const val PREFS_NAME = "bbll_app_updates"
        const val KEY_AUTOMATIC = "automatic"
        const val KEY_LAST_ATTEMPT = "last_attempt"
        const val KEY_DEFERRED_CODE = "deferred_code"
        const val KEY_DEFERRED_UNTIL = "deferred_until"
        const val META_DATA_UPDATE_VARIANT = "com.xx.blbl.update.variant"

        const val STARTUP_DELAY_MS = 8_000L
        const val POLL_INTERVAL_MS = 15_000L
        const val AUTOMATIC_INTERVAL_MS = 6L * 60L * 60L * 1000L
        const val RETRY_MS = 30L * 60L * 1000L
        const val DEFER_MS = 24L * 60L * 60L * 1000L

        /** How often the unknown-sources page is reopened before falling back. */
        const val MAX_PERMISSION_GUIDANCE = 2
        const val APK_MIME_TYPE = "application/vnd.android.package-archive"
    }
}
