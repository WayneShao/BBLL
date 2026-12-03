package com.xx.blbl

import androidx.multidex.MultiDexApplication
import com.xx.blbl.session.SessionState
import com.xx.blbl.ApplicationAccessor
import com.xx.blbl.network.NetworkManager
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
    }
}
