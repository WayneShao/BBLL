package com.xx.blbl.update

import android.app.Activity
import android.app.Application
import android.content.DialogInterface
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.Signature
import android.os.Bundle
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowPackageManager
import java.io.File
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class AppUpdaterTest {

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
            assertNotNull(intent)
            assertEquals(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, intent?.action)
            assertFalse(updater.automatic.not())
        } finally {
            updater.destroy()
            controller.pause().stop().destroy()
        }
    }
}
