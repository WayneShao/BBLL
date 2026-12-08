package com.xx.blbl.update

import android.content.Context
import java.io.File

/**
 * Single source of truth for the verified update cache location.
 *
 * [AppUpdater] downloads and verifies `updates/update.apk`; the install
 * receivers must clean exactly the same files, so the path is defined once
 * here instead of being rebuilt from literals in every component.
 */
object UpdateCache {

    const val DIRECTORY = "updates"
    const val APK_NAME = "update.apk"
    const val PART_NAME = APK_NAME + ".part"

    @JvmStatic
    fun apk(context: Context): File = File(File(context.cacheDir, DIRECTORY), APK_NAME)

    @JvmStatic
    fun part(context: Context): File = File(File(context.cacheDir, DIRECTORY), PART_NAME)

    /**
     * Best-effort removal of the staged APK and any half-written `.part` file.
     * Deleting two small cache entries is cheap enough for a broadcast receiver;
     * failures are ignored because the cache is rewritten on the next download.
     */
    @JvmStatic
    fun delete(context: Context) {
        runCatching { apk(context).delete() }
        runCatching { part(context).delete() }
    }
}
