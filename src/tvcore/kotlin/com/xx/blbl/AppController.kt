package com.xx.blbl

import android.os.Build
import android.os.Process
import androidx.multidex.MultiDexApplication
import com.xx.blbl.session.SessionState
import com.xx.blbl.ApplicationAccessor
import com.xx.blbl.network.NetworkManager
import com.xx.blbl.diagnostics.CrashJournal
import java.io.File
import kotlin.properties.Delegates
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.dsl.module

class AppController : MultiDexApplication() {
    companion object {
        @JvmField val accessor = ApplicationAccessor()
        @JvmStatic var instance: AppController by Delegates.notNull()
            private set
    }

    override fun onCreate() {
        super.onCreate()
        installCrashJournal()
        instance = this
        com.xx.blbl.playback.diagnostics.AppFileLog.init(this)
        com.xx.blbl.playback.media3.PlaybackRuntimeConfig.reload(this)
        com.xx.blbl.playback.diagnostics.AppFileLog.info(
            "APP",
            "onCreate profile=" + com.xx.blbl.playback.media3.PlaybackRuntimeConfig.getProfile()
                + " logLevel=" + com.xx.blbl.playback.diagnostics.AppFileLog.getLevel()
        )
        startKoin {
            androidContext(this@AppController)
            modules(
                module { single { NetworkManager() } },
                module { single { SessionState(androidContext()) } },
            )
        }
        // Force safe MediaCodec surface recreation only on flavours that move
        // decoded video across windows/stages (no-op on TV/RayNeo).
        com.xx.blbl.playback.media3.BbllMediaSources.setForceSetOutputSurfaceWorkaround(
            com.xx.blbl.platform.Presentation.requiresSafeSurfaceSwitch(this)
        )
        // No-op for TV/RayNeo; the PICO flavour installs its Spatial runtime here.
        com.xx.blbl.platform.Presentation.onApplicationCreate(this)
    }

    /**
     * Registers the crash journal before anything else in [onCreate] can fail,
     * so a crash while AppFileLog, the playback runtime config or Koin start
     * is still journalled. The journal itself only records the uncaught
     * exception: it hands control back to the pre-existing handler chain and
     * never tries to recover.
     */
    private fun installCrashJournal() {
        // Both directory lookups degrade independently and only on the expected
        // RuntimeExceptions (SecurityException included): a failing external
        // store still installs the internal dir, a failing internal dir leaves
        // the external one untouched, and fatal startup errors (OOM,
        // ThreadDeath) keep propagating instead of being swallowed.
        val preferredDir = try {
            getExternalFilesDir(null)?.let { File(it, "crash-reports") }
        } catch (expected: RuntimeException) {
            null
        }
        val fallbackDir = try {
            filesDir?.let { File(it, "crash-reports") }
        } catch (expected: RuntimeException) {
            null
        }
        CrashJournal.install(
            preferredDir,
            fallbackDir,
            crashJournalBuildLabel(),
        ) {
            // Reached only when no earlier handler exists to hand control
            // back to: end the process the way an uncaught crash would.
            Process.killProcess(Process.myPid())
            Runtime.getRuntime().exit(10)
        }
    }

    /** Version, package and SDK only: the label never contains user input. */
    private fun crashJournalBuildLabel(): String {
        return packageName + "/" + BuildConfig.VERSION_NAME + "/sdk" + Build.VERSION.SDK_INT
    }
}
