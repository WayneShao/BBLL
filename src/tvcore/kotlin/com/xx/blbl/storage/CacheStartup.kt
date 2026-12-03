package com.xx.blbl.storage

import com.xx.blbl.AppController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Startup cache-limit sweep.
 *
 * <p>Replaces the synthetic `com.xx.blbl.ui.l` suspend lambda that
 * `MainActivity` launched on its IO scope.  The behaviour is unchanged: read
 * the `cacheLimit` preference (megabytes, default zero meaning unlimited) and,
 * when the limit is non-zero and the current cache is larger than it, clear the
 * cache roots described by [CacheMaintenance].</p>
 *
 * <p>The recursive size walk and the deletions therefore never run on the main
 * thread, matching the original `Dispatchers.IO` launch.  The host activity
 * wires this from Java with `com.xx.blbl.storage.CacheStartup.launch()` (or
 * `launch(scope)` to reuse its existing IO scope).</p>
 */
object CacheStartup {

    /**
     * Runs the sweep on a private [Dispatchers.IO] scope, the same scope shape
     * the original startup lambda used.
     */
    @JvmStatic
    fun launch() {
        launch(CoroutineScope(Dispatchers.IO))
    }

    /**
     * Runs the sweep on [scope].  The caller owns the scope's lifecycle; the
     * host activity passes its lazily created IO scope.
     */
    @JvmStatic
    fun launch(scope: CoroutineScope) {
        scope.launch {
            try {
                CacheMaintenance.enforceLimit(AppController.instance)
            } catch (e: Exception) {
                // The original lambda logged and continued: a cache sweep must
                // never take the process down at startup.
                e.printStackTrace()
            }
        }
    }
}
