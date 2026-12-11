package com.xx.blbl.update

import android.app.Activity
import android.app.Application
import android.content.DialogInterface
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.Signature
import android.os.Bundle
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowPackageManager
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class AppUpdaterTest {

    @Before
    fun resetInstallState() {
        UpdateInstallState.resetForTest()
    }

    @After
    fun clearInstallState() {
        UpdateInstallState.resetForTest()
        fileProviderStrategyCache().remove("${RuntimeEnvironment.getApplication().packageName}.updates")
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun waitFor(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5000L
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return
            Thread.sleep(15L)
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun fakeUpdate(variant: UpdateVariant, versionCode: Long, versionName: String, bytes: ByteArray) =
        AppUpdate(
            versionCode = versionCode,
            versionName = versionName,
            minSdk = 21,
            tag = "v$versionName",
            variant = variant,
            packageName = variant.packageName,
            fileName = variant.assetName,
            size = bytes.size.toLong(),
            sha256 = sha256(bytes),
            notes = "测试更新说明",
            assetId = 2048L,
        )

    private fun buildPackageInfo(
        packageName: String,
        versionCode: Long,
        versionName: String,
        variantMeta: String,
        signatureHex: String,
    ): PackageInfo {
        val info = PackageInfo()
        info.packageName = packageName
        info.longVersionCode = versionCode
        info.versionName = versionName
        info.applicationInfo = ApplicationInfo().apply {
            this.packageName = packageName
            minSdkVersion = 21
            metaData = Bundle().apply {
                putString(AppUpdater.META_DATA_UPDATE_VARIANT, variantMeta)
            }
        }
        val sig = Signature(signatureHex)
        @Suppress("DEPRECATION")
        info.signatures = arrayOf(sig)
        info.signingInfo = android.content.pm.SigningInfo()
        val shadowSigning = org.robolectric.shadow.api.Shadow.extract<org.robolectric.shadows.ShadowSigningInfo>(info.signingInfo)
        shadowSigning.setSignatures(arrayOf(sig))
        return info
    }

    private fun dialogTexts(dialog: AlertDialog): String {
        val collected = mutableListOf<String>()
        fun walk(view: View?) {
            when (view) {
                is TextView -> collected.add(view.text?.toString().orEmpty())
                is ViewGroup -> for (index in 0 until view.childCount) walk(view.getChildAt(index))
                else -> Unit
            }
        }
        walk(dialog.window?.decorView)
        return collected.joinToString("\n")
    }

    private fun sourceServing(update: () -> AppUpdate, payload: () -> ByteArray): AppUpdateSource =
        object : AppUpdateSource {
            override fun latest(): AppUpdate = update()
            override fun download(update: AppUpdate, file: File, progress: (Int) -> Unit) {
                file.parentFile?.mkdirs()
                file.writeBytes(payload())
                progress(100)
            }
            override fun cancel() {}
            override fun close() {}
        }

    /** Registers the installed package and the archive metadata validateApk() reads. */
    private fun installVerifiedUpdate(
        activity: Activity,
        installedCode: Long,
        installedName: String,
        candidateCode: Long,
        candidateName: String,
    ) {
        val signature = "30820122300d06092a864886f70d01010105000382010f00"
        val spm: ShadowPackageManager = shadowOf(activity.packageManager)
        spm.installPackage(
            buildPackageInfo(activity.packageName, installedCode, installedName, "tv", signature),
        )
        spm.setPackageArchiveInfo(
            UpdateCache.apk(activity).path,
            buildPackageInfo(activity.packageName, candidateCode, candidateName, "tv", signature),
        )
    }

    private fun waitForInstallButton(dialogText: String = "安装新版") {
        waitFor {
            val dlg = ShadowDialog.getLatestDialog() as? AlertDialog
            dlg != null && dlg.getButton(DialogInterface.BUTTON_POSITIVE)?.text == dialogText
        }
    }

    /**
     * Robolectric runs on the host filesystem and FileProvider only accepts
     * roots separated by "/", so a real Windows cache path can never be
     * resolved through the shipped XML. Put the resolved strategy in the
     * provider cache instead: the updater under test still has to hand the
     * installer a granted content:// URI, which is what this test verifies.
     */
    private fun stubUpdateFileProvider(activity: Activity) {
        val strategyClass = Class.forName("androidx.core.content.FileProvider\$PathStrategy")
        val strategy = java.lang.reflect.Proxy.newProxyInstance(
            strategyClass.classLoader,
            arrayOf(strategyClass),
        ) { _, method, args ->
            if (method.name == "getUriForFile") {
                val name = (args?.firstOrNull() as? File)?.name.orEmpty()
                android.net.Uri.parse(
                    "content://${activity.packageName}.updates/updates/$name",
                )
            } else {
                null
            }
        }
        fileProviderStrategyCache()["${activity.packageName}.updates"] = strategy
    }

    @Suppress("UNCHECKED_CAST")
    private fun fileProviderStrategyCache(): MutableMap<String, Any> =
        androidx.core.content.FileProvider::class.java
            .getDeclaredField("sCache")
            .apply { isAccessible = true }
            .get(null) as MutableMap<String, Any>

    /** Records every launch attempt and fails the ones the fake ROM lacks. */
    private class RecordingLauncher(
        private val allow: (Intent) -> Boolean,
    ) : UpdateIntentLauncher {
        val attempts = mutableListOf<Intent>()
        val delivered = mutableListOf<Intent>()

        override fun launch(intent: Intent) {
            attempts.add(intent)
            if (!allow(intent)) {
                throw android.content.ActivityNotFoundException("no activity for ${intent.action}")
            }
            delivered.add(intent)
        }

        fun deliveredCount(action: String): Int = delivered.count { it.action == action }
    }

    private val permissionSettingsActions = setOf(
        android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
        android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        android.provider.Settings.ACTION_SECURITY_SETTINGS,
    )

    @Test
    fun manualCheckShowsUpToDateAndBlocksCrossChannelApk() {
        val bytes = "bbll-apk-v155".toByteArray()
        val currentUpdate = fakeUpdate(UpdateVariant.TV, 126L, "1.5.4", bytes)
        var served = currentUpdate

        val fakeSource = object : AppUpdateSource {
            override fun latest(): AppUpdate = served
            override fun download(update: AppUpdate, file: File, progress: (Int) -> Unit) {
                file.parentFile?.mkdirs()
                file.writeBytes(bytes)
                progress(100)
            }
            override fun cancel() {}
            override fun close() {}
        }

        val controller = Robolectric.buildActivity(Activity::class.java).setup()
        val activity = controller.get()
        activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat)

        val updater = AppUpdater(
            activity = activity,
            idle = { true },
            repository = fakeSource,
            installedVersionCode = 126L,
            installedVersionName = "1.5.4",
            variantKey = "tv",
        )
        try {
            updater.resume()
            updater.manual(null)
            waitFor {
                val dlg = ShadowDialog.getLatestDialog() as? AlertDialog
                dlg != null && dlg.getButton(DialogInterface.BUTTON_POSITIVE)?.text == "检查更新" &&
                    activity.getSharedPreferences(AppUpdater.PREFS_NAME, Activity.MODE_PRIVATE)
                        .getLong(AppUpdater.KEY_LAST_ATTEMPT, 0L) > 0L
            }
            assertTrue(updater.showing)

            // Now serve a newer TV release, but pretend the downloaded APK carries RayNeo variant metadata!
            served = fakeUpdate(UpdateVariant.TV, 127L, "1.5.5", bytes)
            val apkPath = File(activity.cacheDir, "updates/update.apk").path
            val spm: ShadowPackageManager = shadowOf(activity.packageManager)
            val installedSig = "30820122300d06092a864886f70d01010105000382010f00"
            spm.installPackage(buildPackageInfo(activity.packageName, 126L, "1.5.4", "tv", installedSig))
            spm.setPackageArchiveInfo(
                apkPath,
                buildPackageInfo(activity.packageName, 127L, "1.5.5", "rayneo", installedSig),
            )

            val dlg = ShadowDialog.getLatestDialog() as AlertDialog
            dlg.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
            waitFor {
                dlg.getButton(DialogInterface.BUTTON_POSITIVE).text == "下载新版"
            }
            // Cross-channel metadata mismatch MUST stop before becoming ready for install.
            assertNull(shadowOf(activity).nextStartedActivity)
        } finally {
            updater.destroy()
            controller.pause().stop().destroy()
        }
    }

    @Test
    @Config(sdk = [28])
    fun android9NullSigningInfoFallsBackToLegacySignatures() {
        val bytes = "bbll-tv-verified-api28".toByteArray()
        val served = fakeUpdate(UpdateVariant.TV, 128L, "1.5.6", bytes)
        val fakeSource = object : AppUpdateSource {
            override fun latest(): AppUpdate = served
            override fun download(update: AppUpdate, file: File, progress: (Int) -> Unit) {
                file.parentFile?.mkdirs()
                file.writeBytes(bytes)
                progress(100)
            }
            override fun cancel() {}
            override fun close() {}
        }
        val controller = Robolectric.buildActivity(Activity::class.java).setup()
        val activity = controller.get()
        activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat)

        val apkPath = File(activity.cacheDir, "updates/update.apk").path
        val spm: ShadowPackageManager = shadowOf(activity.packageManager)
        val sig = "30820122300d06092a864886f70d01010105000382010f00"
        val installed = buildPackageInfo(activity.packageName, 127L, "1.5.5", "tv", sig).apply {
            signingInfo = null
        }
        val candidate = buildPackageInfo(activity.packageName, 128L, "1.5.6", "tv", sig).apply {
            signingInfo = null
        }
        spm.installPackage(installed)
        spm.setPackageArchiveInfo(apkPath, candidate)

        val updater = AppUpdater(
            activity = activity,
            idle = { true },
            repository = fakeSource,
            installedVersionCode = 127L,
            installedVersionName = "1.5.5",
            variantKey = "tv",
        )
        try {
            updater.resume()
            updater.manual(null)
            waitFor {
                val dlg = ShadowDialog.getLatestDialog() as? AlertDialog
                dlg != null && dlg.getButton(DialogInterface.BUTTON_POSITIVE)?.text == "安装新版"
            }
            val dlg = ShadowDialog.getLatestDialog() as AlertDialog
            assertEquals("安装新版", dlg.getButton(DialogInterface.BUTTON_POSITIVE).text.toString())
        } finally {
            updater.destroy()
            controller.pause().stop().destroy()
        }
    }

    @Test
    @Config(sdk = [28])
    fun android9NullSigningInfoRejectsMismatchedSignature() {
        val bytes = "bbll-tv-mismatched-api28".toByteArray()
        val served = fakeUpdate(UpdateVariant.TV, 129L, "1.5.7", bytes)
        val fakeSource = object : AppUpdateSource {
            override fun latest(): AppUpdate = served
            override fun download(update: AppUpdate, file: File, progress: (Int) -> Unit) {
                file.parentFile?.mkdirs()
                file.writeBytes(bytes)
                progress(100)
            }
            override fun cancel() {}
            override fun close() {}
        }
        val controller = Robolectric.buildActivity(Activity::class.java).setup()
        val activity = controller.get()
        activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat)

        val apkPath = File(activity.cacheDir, "updates/update.apk").path
        val spm: ShadowPackageManager = shadowOf(activity.packageManager)
        val installedSig = "30820122300d06092a864886f70d01010105000382010f00"
        val otherSig = "30820122300d06092a864886f70d01010105000382010f01"
        spm.installPackage(
            buildPackageInfo(activity.packageName, 128L, "1.5.6", "tv", installedSig).apply {
                signingInfo = null
            },
        )
        spm.setPackageArchiveInfo(
            apkPath,
            buildPackageInfo(activity.packageName, 129L, "1.5.7", "tv", otherSig).apply {
                signingInfo = null
            },
        )

        val updater = AppUpdater(
            activity = activity,
            idle = { true },
            repository = fakeSource,
            installedVersionCode = 128L,
            installedVersionName = "1.5.6",
            variantKey = "tv",
        )
        try {
            updater.resume()
            updater.manual(null)
            // A manual check finds the newer build and downloads it right away;
            // validation must reject the APK before it becomes installable.
            waitFor {
                val dlg = ShadowDialog.getLatestDialog() as? AlertDialog
                dlg != null &&
                    dlg.getButton(DialogInterface.BUTTON_POSITIVE)?.text == "下载新版" &&
                    dialogTexts(dlg).contains("签名")
            }
            val dlg = ShadowDialog.getLatestDialog() as AlertDialog

            // The mismatch must stop before the package becomes installable.
            assertTrue(dialogTexts(dlg).contains("签名"))
            assertEquals("下载新版", dlg.getButton(DialogInterface.BUTTON_POSITIVE).text.toString())
            assertNull(shadowOf(activity).nextStartedActivity)
        } finally {
            updater.destroy()
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun verifiedApkMatchesChannelAndSignatureAndDoesNotPromptWhilePlaying() {
        val bytes = "bbll-tv-verified-155".toByteArray()
        val served = fakeUpdate(UpdateVariant.TV, 127L, "1.5.5", bytes)
        var playing = true
        var latestCalls = 0

        val fakeSource = object : AppUpdateSource {
            override fun latest(): AppUpdate {
                latestCalls++
                return served
            }
            override fun download(update: AppUpdate, file: File, progress: (Int) -> Unit) {
                file.parentFile?.mkdirs()
                file.writeBytes(bytes)
                progress(100)
            }
            override fun cancel() {}
            override fun close() {}
        }

        val controller = Robolectric.buildActivity(Activity::class.java).setup()
        val activity = controller.get()
        activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat)

        val updater = AppUpdater(
            activity = activity,
            idle = { !playing },
            repository = fakeSource,
            installedVersionCode = 126L,
            installedVersionName = "1.5.4",
            variantKey = "tv",
        )
        try {
            val apkPath = File(activity.cacheDir, "updates/update.apk").path
            val spm: ShadowPackageManager = shadowOf(activity.packageManager)
            // ShadowApplicationPackageManager keeps this flag in static state, so
            // pin it instead of relying on the default or on test ordering.
            spm.setCanRequestPackageInstalls(false)
            val sig = "30820122300d06092a864886f70d01010105000382010f00"
            spm.installPackage(buildPackageInfo(activity.packageName, 126L, "1.5.4", "tv", sig))
            spm.setPackageArchiveInfo(
                apkPath,
                buildPackageInfo(activity.packageName, 127L, "1.5.5", "tv", sig),
            )

            updater.resume()
            // While playing, manual check does not hit network.
            updater.manual(null)
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(0, latestCalls)

            // Stop playback and run manual check -> downloads & verifies -> positive button becomes "安装新版".
            playing = false
            updater.manual(null)
            waitFor {
                val dlg = ShadowDialog.getLatestDialog() as? AlertDialog
                dlg != null && dlg.getButton(DialogInterface.BUTTON_POSITIVE)?.text == "安装新版"
            }

            // Clicking install when install permission is disabled opens unknown-app-sources settings.
            val dlg = ShadowDialog.getLatestDialog() as AlertDialog
            assertEquals("安装新版", dlg.getButton(DialogInterface.BUTTON_POSITIVE).text)
            dlg.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
            waitFor { shadowOf(activity).peekNextStartedActivity() != null }
            val intent: Intent? = shadowOf(activity).nextStartedActivity
            assertNotNull(dialogTexts(dlg), intent)
            assertEquals(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, intent?.action)
            assertFalse(updater.automatic.not())
        } finally {
            updater.destroy()
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun pendingConfirmationLaunchesOnlyWhenForegroundAndPlayerHidden() {
        val bytes = "bbll-tv-session-confirmation".toByteArray()
        val served = fakeUpdate(UpdateVariant.TV, 127L, "1.5.5", bytes)
        var playing = true
        val source = sourceServing({ served }, { bytes })

        val controller = Robolectric.buildActivity(Activity::class.java).setup()
        val activity = controller.get()
        activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat)
        installVerifiedUpdate(activity, 126L, "1.5.4", 127L, "1.5.5")
        shadowOf(activity.packageManager).setCanRequestPackageInstalls(true)

        val stager = InstallSessionStager { _, versionCode ->
            UpdateInstallState.beginSession(77, versionCode)
            77
        }
        val updater = AppUpdater(
            activity = activity,
            idle = { !playing },
            repository = source,
            installedVersionCode = 126L,
            installedVersionName = "1.5.4",
            variantKey = "tv",
            sessionInstaller = stager,
        )
        try {
            updater.resume()
            playing = false
            updater.manual(null)
            waitForInstallButton()

            val dialog = ShadowDialog.getLatestDialog() as AlertDialog
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
            waitFor { UpdateInstallState.snapshot().activeSessionId == 77 }
            assertEquals(77, UpdateInstallState.snapshot().activeSessionId)

            // The system asks for confirmation while a video is playing:
            // NOTHING may be started, but the confirmation must be kept.
            playing = true
            val confirmation = Intent("com.xx.test.CONFIRM_INSTALL")
                .setPackage(activity.packageName)
                .putExtra("version", 127L)
            UpdateInstallReceiver().onReceive(
                activity,
                UpdateInstallReceiver.resultIntent(
                    activity,
                    77,
                    PackageInstaller.STATUS_PENDING_USER_ACTION,
                    "waiting",
                    confirmation,
                ),
            )
            shadowOf(Looper.getMainLooper()).idle()
            assertNull(shadowOf(activity).nextStartedActivity)
            assertTrue(UpdateInstallState.snapshot().inProgress)
            assertEquals(77, UpdateInstallState.snapshot().activeSessionId)
            assertNotNull(UpdateInstallState.snapshot().pendingConfirmationIntent)

            // Player hidden again: the in-app button reopens the confirmation.
            playing = false
            updater.manual(null)
            waitForInstallButton("打开安装确认")
            val reopened = ShadowDialog.getLatestDialog() as AlertDialog
            assertEquals(
                "打开安装确认",
                reopened.getButton(DialogInterface.BUTTON_POSITIVE).text.toString(),
            )
            assertTrue(dialogTexts(reopened).contains("请确认系统安装提示"))

            reopened.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
            waitFor { shadowOf(activity).peekNextStartedActivity() != null }
            val launched = shadowOf(activity).nextStartedActivity
            assertEquals("com.xx.test.CONFIRM_INSTALL", launched?.action)
            assertEquals(127L, launched?.getLongExtra("version", -1L))
        } finally {
            updater.destroy()
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun lateCommitCallbackDoesNotOverwritePendingConfirmationStatus() {
        val bytes = "bbll-tv-session-confirmation-race".toByteArray()
        val served = fakeUpdate(UpdateVariant.TV, 127L, "1.5.5", bytes)
        var playing = true
        val source = sourceServing({ served }, { bytes })

        val controller = Robolectric.buildActivity(Activity::class.java).setup()
        val activity = controller.get()
        activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat)
        installVerifiedUpdate(activity, 126L, "1.5.4", 127L, "1.5.5")
        shadowOf(activity.packageManager).setCanRequestPackageInstalls(true)

        val sessionRegistered = CountDownLatch(1)
        val allowCommitReturn = CountDownLatch(1)
        val commitFinished = CountDownLatch(1)
        val stager = InstallSessionStager { _, versionCode ->
            UpdateInstallState.beginSession(88, versionCode)
            sessionRegistered.countDown()
            assertTrue(allowCommitReturn.await(5, TimeUnit.SECONDS))
            commitFinished.countDown()
            88
        }
        val updater = AppUpdater(
            activity = activity,
            idle = { !playing },
            repository = source,
            installedVersionCode = 126L,
            installedVersionName = "1.5.4",
            variantKey = "tv",
            sessionInstaller = stager,
        )
        try {
            updater.resume()
            playing = false
            updater.manual(null)
            waitForInstallButton()

            val dialog = ShadowDialog.getLatestDialog() as AlertDialog
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
            assertTrue(sessionRegistered.await(5, TimeUnit.SECONDS))

            // System callback arrives on main thread BEFORE worker's stageAndCommit returns.
            playing = true
            val confirmation = Intent("com.xx.test.CONFIRM_INSTALL_RACE")
                .setPackage(activity.packageName)
                .putExtra("version", 127L)
            UpdateInstallReceiver().onReceive(
                activity,
                UpdateInstallReceiver.resultIntent(
                    activity,
                    88,
                    PackageInstaller.STATUS_PENDING_USER_ACTION,
                    "waiting",
                    confirmation,
                ),
            )
            // Release worker commit and flush both queued beginSession snapshot and work onSuccess callback.
            allowCommitReturn.countDown()
            assertTrue(commitFinished.await(5, TimeUnit.SECONDS))
            waitFor {
                shadowOf(Looper.getMainLooper()).idle()
                UpdateInstallState.snapshot().pendingConfirmationIntent != null
            }
            // Wait a tiny beat for worker's main.post(onSuccess) to enqueue and drain.
            Thread.sleep(50)
            shadowOf(Looper.getMainLooper()).idle()
            assertNull(shadowOf(activity).nextStartedActivity)

            playing = false
            updater.manual(null)
            waitForInstallButton("打开安装确认")
            val reopened = ShadowDialog.getLatestDialog() as AlertDialog
            assertEquals(
                "打开安装确认",
                reopened.getButton(DialogInterface.BUTTON_POSITIVE).text.toString(),
            )
            assertTrue(
                "Expected pending confirmation prompt, got: ${dialogTexts(reopened)}",
                dialogTexts(reopened).contains("请确认系统安装提示"),
            )
        } finally {
            allowCommitReturn.countDown()
            updater.destroy()
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun abortedInstallKeepsVerifiedApkAndClearsSession() {
        val context = RuntimeEnvironment.getApplication()
        val apk = UpdateCache.apk(context).apply {
            parentFile?.mkdirs()
            writeBytes("bbll-tv-verified-cache".toByteArray())
        }
        val part = UpdateCache.part(context).apply { writeBytes(byteArrayOf(1, 2, 3)) }
        UpdateInstallState.beginSession(7, 127L)

        UpdateInstallReceiver().onReceive(
            context,
            UpdateInstallReceiver.resultIntent(context, 7, PackageInstaller.STATUS_FAILURE_ABORTED),
        )

        val state = UpdateInstallState.snapshot()
        assertNull(state.activeSessionId)
        assertNull(state.expectedVersionCode)
        assertFalse(state.inProgress)
        assertNull(state.pendingConfirmationIntent)
        assertEquals("已取消安装，可再次点击立即更新重试", state.statusMessage)
        // Retry from the cached, already verified APK must stay possible.
        assertTrue(apk.isFile)
        assertTrue(part.isFile)
    }

    @Test
    fun successInstallClearsSessionAndDeletesCachedApk() {
        val context = RuntimeEnvironment.getApplication()
        val apk = UpdateCache.apk(context).apply {
            parentFile?.mkdirs()
            writeBytes("bbll-tv-installed".toByteArray())
        }
        val part = UpdateCache.part(context).apply { writeBytes(byteArrayOf(9)) }
        UpdateInstallState.beginSession(8, 128L)

        UpdateInstallReceiver().onReceive(
            context,
            UpdateInstallReceiver.resultIntent(context, 8, PackageInstaller.STATUS_SUCCESS),
        )

        val state = UpdateInstallState.snapshot()
        assertNull(state.activeSessionId)
        assertFalse(state.inProgress)
        assertEquals("更新已安装完成", state.statusMessage)
        assertEquals(PackageInstaller.STATUS_SUCCESS, state.terminalStatus)
        assertFalse(apk.exists())
        assertFalse(part.exists())
    }

    @Test
    fun staleOrMismatchedSessionResultIsIgnored() {
        val context = RuntimeEnvironment.getApplication()
        val apk = UpdateCache.apk(context).apply {
            parentFile?.mkdirs()
            writeBytes("bbll-tv-stale".toByteArray())
        }
        UpdateInstallState.beginSession(9, 129L)
        val before = UpdateInstallState.snapshot()

        // Wrong session id entirely.
        UpdateInstallReceiver().onReceive(
            context,
            UpdateInstallReceiver.resultIntent(context, 10, PackageInstaller.STATUS_FAILURE_INVALID),
        )
        assertEquals(before, UpdateInstallState.snapshot())
        assertTrue(apk.isFile)

        // Session id agrees with the active one but the expected-session extra
        // points elsewhere: the receiver refuses to act.
        val crossWired = UpdateInstallReceiver
            .resultIntent(context, 9, PackageInstaller.STATUS_SUCCESS)
            .apply {
                putExtra(
                    UpdateInstallReceiver.EXTRA_EXPECTED_SESSION_ID,
                    10,
                )
            }
        UpdateInstallReceiver().onReceive(context, crossWired)
        assertEquals(before, UpdateInstallState.snapshot())
        assertTrue(apk.isFile)
    }

    @Test
    fun packageReplacedReceiverClearsStateAndCache() {
        val context = RuntimeEnvironment.getApplication()
        val apk = UpdateCache.apk(context).apply {
            parentFile?.mkdirs()
            writeBytes("bbll-tv-replaced".toByteArray())
        }
        val part = UpdateCache.part(context).apply { writeBytes(byteArrayOf(4)) }
        UpdateInstallState.beginSession(11, 130L)

        UpdatePackageReplacedReceiver().onReceive(
            context,
            Intent(Intent.ACTION_MY_PACKAGE_REPLACED),
        )

        val state = UpdateInstallState.snapshot()
        assertNull(state.activeSessionId)
        assertNull(state.statusMessage)
        assertFalse(apk.exists())
        assertFalse(part.exists())
    }

    @Test
    fun shippedUpdatePathsXmlStillMapsTheUpdatesCacheDirectory() {
        val context = RuntimeEnvironment.getApplication()
        val id = context.resources.getIdentifier("update_paths", "xml", context.packageName)
        assertTrue("update_paths.xml must be packaged", id != 0)

        var cachePath: String? = null
        val parser = context.resources.getXml(id)
        try {
            var event = parser.next()
            while (event != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
                if (event == org.xmlpull.v1.XmlPullParser.START_TAG &&
                    parser.name == "cache-path" &&
                    parser.getAttributeValue(null, "name") == "updates"
                ) {
                    cachePath = parser.getAttributeValue(null, "path")
                }
                event = parser.next()
            }
        } finally {
            parser.close()
        }
        assertEquals("updates/", cachePath)
    }

    @Test
    fun preCommitSessionFailureFallsBackToFileProvider() {
        val bytes = "bbll-tv-session-fallback".toByteArray()
        val served = fakeUpdate(UpdateVariant.TV, 127L, "1.5.5", bytes)
        val source = sourceServing({ served }, { bytes })

        val controller = Robolectric.buildActivity(Activity::class.java).setup()
        val activity = controller.get()
        activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat)
        installVerifiedUpdate(activity, 126L, "1.5.4", 127L, "1.5.5")
        shadowOf(activity.packageManager).setCanRequestPackageInstalls(true)
        stubUpdateFileProvider(activity)

        var staged = 0
        val stager = InstallSessionStager { _, _ ->
            staged++
            throw IOException("session unavailable")
        }
        val updater = AppUpdater(
            activity = activity,
            idle = { true },
            repository = source,
            installedVersionCode = 126L,
            installedVersionName = "1.5.4",
            variantKey = "tv",
            sessionInstaller = stager,
        )
        try {
            updater.resume()
            updater.manual(null)
            waitForInstallButton()

            val dialog = ShadowDialog.getLatestDialog() as AlertDialog
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
            waitFor { shadowOf(activity).peekNextStartedActivity() != null }
            assertEquals(1, staged)
            assertNull(UpdateInstallState.snapshot().activeSessionId)

            val launched = shadowOf(activity).nextStartedActivity
            assertEquals(dialogTexts(dialog), Intent.ACTION_VIEW, launched?.action)
            assertEquals("application/vnd.android.package-archive", launched?.type)
            assertEquals("${activity.packageName}.updates", launched?.data?.authority)
            assertTrue(
                launched != null &&
                    (launched.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0,
            )
            assertNotNull(launched?.clipData)
            // The verified APK stays cached for the system installer to read.
            assertTrue(UpdateCache.apk(activity).isFile)
            assertTrue(dialogTexts(dialog).contains("已改用文件方式打开安装包"))
        } finally {
            updater.destroy()
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun unknownSourcePermissionReturnResumesSessionInstall() {
        val bytes = "bbll-tv-session-permission".toByteArray()
        val served = fakeUpdate(UpdateVariant.TV, 127L, "1.5.5", bytes)
        val source = sourceServing({ served }, { bytes })

        val controller = Robolectric.buildActivity(Activity::class.java).setup()
        val activity = controller.get()
        activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat)
        installVerifiedUpdate(activity, 126L, "1.5.4", 127L, "1.5.5")

        val spm = shadowOf(activity.packageManager)
        spm.setCanRequestPackageInstalls(false)
        var staged = 0
        val stager = InstallSessionStager { _, versionCode ->
            staged++
            UpdateInstallState.beginSession(55, versionCode)
            55
        }
        val updater = AppUpdater(
            activity = activity,
            idle = { true },
            repository = source,
            installedVersionCode = 126L,
            installedVersionName = "1.5.4",
            variantKey = "tv",
            sessionInstaller = stager,
        )
        try {
            updater.resume()
            updater.manual(null)
            waitForInstallButton()

            val dialog = ShadowDialog.getLatestDialog() as AlertDialog
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
            waitFor { shadowOf(activity).peekNextStartedActivity() != null }
            assertEquals(
                android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                shadowOf(activity).nextStartedActivity?.action,
            )
            assertEquals(0, staged)

            // Returning from the unknown-sources settings resumes the session
            // path (never the removed FileProvider-first path).
            spm.setCanRequestPackageInstalls(true)
            updater.resume()
            waitFor { staged == 1 }
            assertEquals(1, staged)
            assertEquals(55, UpdateInstallState.snapshot().activeSessionId)
        } finally {
            updater.destroy()
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun romWithoutPermissionSettingsPageHandsVerifiedApkToSystemInstaller() {
        val bytes = "bbll-tv-installer-handoff".toByteArray()
        val served = fakeUpdate(UpdateVariant.TV, 127L, "1.5.5", bytes)
        val source = sourceServing({ served }, { bytes })

        val controller = Robolectric.buildActivity(Activity::class.java).setup()
        val activity = controller.get()
        activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat)
        installVerifiedUpdate(activity, 126L, "1.5.4", 127L, "1.5.5")
        shadowOf(activity.packageManager).setCanRequestPackageInstalls(false)
        stubUpdateFileProvider(activity)

        var staged = 0
        val stager = InstallSessionStager { _, _ ->
            staged++
            901
        }
        val launcher = RecordingLauncher { it.action !in permissionSettingsActions }
        val updater = AppUpdater(
            activity = activity,
            idle = { true },
            repository = source,
            installedVersionCode = 126L,
            installedVersionName = "1.5.4",
            variantKey = "tv",
            sessionInstaller = stager,
            intentLauncher = launcher,
        )
        try {
            updater.resume()
            updater.manual(null)
            waitForInstallButton()

            val dialog = ShadowDialog.getLatestDialog() as AlertDialog
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
            // No settings page exists on this ROM: every candidate is tried and
            // the verified APK goes to the ROM installer through ACTION_VIEW.
            waitFor { launcher.deliveredCount(Intent.ACTION_VIEW) == 1 }

            assertEquals(0, staged)
            assertEquals(
                4,
                launcher.attempts.count { it.action in permissionSettingsActions },
            )
            val view = launcher.delivered.single()
            assertEquals(Intent.ACTION_VIEW, view.action)
            assertEquals(AppUpdater.APK_MIME_TYPE, view.type)
            assertEquals("${activity.packageName}.updates", view.data?.authority)
            assertTrue((view.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
            assertNotNull(view.clipData)
            // The verified APK stays cached for the system installer to read.
            assertTrue(UpdateCache.apk(activity).isFile)
            assertTrue(dialogTexts(dialog).contains("已将安装包交给系统安装器"))
            assertEquals(
                "打开系统安装器",
                dialog.getButton(DialogInterface.BUTTON_POSITIVE).text.toString(),
            )

            // Tapping the button again only reopens the installer: it must not
            // fall back to the settings page nor stage another session.
            val beforeRetry = launcher.attempts.size
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
            waitFor { launcher.attempts.size > beforeRetry }
            assertEquals(beforeRetry + 1, launcher.attempts.size)
            assertEquals(Intent.ACTION_VIEW, launcher.attempts.last().action)
            assertEquals(0, staged)
        } finally {
            updater.destroy()
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun legacyInstallPackageIntentIsUsedWhenNoViewHandlerExists() {
        val bytes = "bbll-tv-installer-legacy".toByteArray()
        val served = fakeUpdate(UpdateVariant.TV, 127L, "1.5.5", bytes)
        val source = sourceServing({ served }, { bytes })

        val controller = Robolectric.buildActivity(Activity::class.java).setup()
        val activity = controller.get()
        activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat)
        installVerifiedUpdate(activity, 126L, "1.5.4", 127L, "1.5.5")
        shadowOf(activity.packageManager).setCanRequestPackageInstalls(false)
        stubUpdateFileProvider(activity)

        val stager = InstallSessionStager { _, _ -> 902 }
        val launcher = RecordingLauncher { it.action == Intent.ACTION_INSTALL_PACKAGE }
        val updater = AppUpdater(
            activity = activity,
            idle = { true },
            repository = source,
            installedVersionCode = 126L,
            installedVersionName = "1.5.4",
            variantKey = "tv",
            sessionInstaller = stager,
            intentLauncher = launcher,
        )
        try {
            updater.resume()
            updater.manual(null)
            waitForInstallButton()

            val dialog = ShadowDialog.getLatestDialog() as AlertDialog
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
            waitFor { launcher.deliveredCount(Intent.ACTION_INSTALL_PACKAGE) == 1 }

            // ACTION_VIEW was attempted first and rejected, then the legacy
            // installer intent carried the same granted content:// URI.
            assertEquals(1, launcher.attempts.count { it.action == Intent.ACTION_VIEW })
            val legacy = launcher.delivered.single()
            assertEquals(Intent.ACTION_INSTALL_PACKAGE, legacy.action)
            assertEquals("${activity.packageName}.updates", legacy.data?.authority)
            assertEquals(true, legacy.getBooleanExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, false))
            assertTrue((legacy.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
            assertNotNull(legacy.clipData)
            assertTrue(dialogTexts(dialog).contains("已将安装包交给系统安装器"))
        } finally {
            updater.destroy()
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun romWithoutAnyInstallerLeavesManualInstallInstructions() {
        val bytes = "bbll-tv-installer-missing".toByteArray()
        val served = fakeUpdate(UpdateVariant.TV, 127L, "1.5.5", bytes)
        val source = sourceServing({ served }, { bytes })

        val controller = Robolectric.buildActivity(Activity::class.java).setup()
        val activity = controller.get()
        activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat)
        installVerifiedUpdate(activity, 126L, "1.5.4", 127L, "1.5.5")
        shadowOf(activity.packageManager).setCanRequestPackageInstalls(false)
        stubUpdateFileProvider(activity)

        var staged = 0
        val stager = InstallSessionStager { _, _ ->
            staged++
            903
        }
        // Neither the settings page nor any installer intent resolves.
        val launcher = RecordingLauncher { false }
        val updater = AppUpdater(
            activity = activity,
            idle = { true },
            repository = source,
            installedVersionCode = 126L,
            installedVersionName = "1.5.4",
            variantKey = "tv",
            sessionInstaller = stager,
            intentLauncher = launcher,
        )
        try {
            updater.resume()
            updater.manual(null)
            waitForInstallButton()

            val dialog = ShadowDialog.getLatestDialog() as AlertDialog
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
            waitFor { dialogTexts(dialog).contains("系统没有可用的安装器") }

            assertEquals(0, staged)
            assertTrue(launcher.delivered.isEmpty())
            assertTrue(dialogTexts(dialog).contains("系统文件管理器"))
            // Nothing was handed off, so the button still offers the normal install.
            assertEquals(
                "安装新版",
                dialog.getButton(DialogInterface.BUTTON_POSITIVE).text.toString(),
            )
        } finally {
            updater.destroy()
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun deniedPermissionStopsReopeningSettingsAndNeverRepeatsOnResume() {
        val bytes = "bbll-tv-installer-denied".toByteArray()
        val served = fakeUpdate(UpdateVariant.TV, 127L, "1.5.5", bytes)
        val source = sourceServing({ served }, { bytes })

        val controller = Robolectric.buildActivity(Activity::class.java).setup()
        val activity = controller.get()
        activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat)
        installVerifiedUpdate(activity, 126L, "1.5.4", 127L, "1.5.5")
        val spm = shadowOf(activity.packageManager)
        spm.setCanRequestPackageInstalls(false)
        stubUpdateFileProvider(activity)

        var staged = 0
        val stager = InstallSessionStager { _, versionCode ->
            staged++
            UpdateInstallState.beginSession(56, versionCode)
            56
        }
        val launcher = RecordingLauncher { true }
        val updater = AppUpdater(
            activity = activity,
            idle = { true },
            repository = source,
            installedVersionCode = 126L,
            installedVersionName = "1.5.4",
            variantKey = "tv",
            sessionInstaller = stager,
            intentLauncher = launcher,
        )
        try {
            updater.resume()
            updater.manual(null)
            waitForInstallButton()

            val dialog = ShadowDialog.getLatestDialog() as AlertDialog
            val settingsDelivered = {
                launcher.delivered.count { it.action in permissionSettingsActions }
            }

            // First attempt: the settings page opens and no session is staged.
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
            waitFor { settingsDelivered() == 1 }
            assertEquals(0, staged)

            // Returning without the grant only informs the user; settings stays
            // closed until the user asks again.
            val afterFirst = launcher.attempts.size
            updater.resume()
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(afterFirst, launcher.attempts.size)
            val resumed = ShadowDialog.getLatestDialog() as AlertDialog
            assertTrue(dialogTexts(resumed).contains("安装权限未开启"))

            // Second attempt exhausts the guidance budget.
            resumed.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
            waitFor { settingsDelivered() == 2 }

            // Next return hands the verified APK to the ROM installer instead of
            // reopening settings forever, without staging a session.
            updater.resume()
            waitFor { launcher.deliveredCount(Intent.ACTION_VIEW) == 1 }
            assertEquals(2, settingsDelivered())
            assertEquals(0, staged)
            assertTrue(dialogTexts(resumed).contains("已将安装包交给系统安装器"))

            // Further resumes must not relaunch anything by themselves.
            val afterHandoff = launcher.attempts.size
            updater.resume()
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(afterHandoff, launcher.attempts.size)
            assertEquals(0, staged)

            // A late grant recovers the normal PackageInstaller session path.
            spm.setCanRequestPackageInstalls(true)
            resumed.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
            waitFor { staged == 1 }
            assertEquals(1, staged)
            assertEquals(56, UpdateInstallState.snapshot().activeSessionId)
        } finally {
            updater.destroy()
            controller.pause().stop().destroy()
        }
    }
}
