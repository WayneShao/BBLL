package com.xx.blbl.ui.fragment

import android.content.Context
import android.os.Build
import android.view.View
import com.xx.blbl.AppController
import com.xx.blbl.R
import com.xx.blbl.model.ContinuationPlayEnum
import com.xx.blbl.model.SettingModel
import com.xx.blbl.model.StartPageEnum
import com.xx.blbl.model.dm.DmScreenArea
import com.xx.blbl.model.player.VideoCodecEnum
import com.xx.blbl.model.video.quality.AudioQuality
import com.xx.blbl.model.video.quality.VideoQuality
import com.xx.blbl.storage.CacheMaintenance
import com.xx.blbl.ui.MainActivity
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Settings-screen background work.
 *
 * <p>Replaces the four synthetic {@code SuspendLambda} workers the decompiled
 * fragment used ({@code c}, {@code d}, {@code g} and {@code h}). The work is
 * unchanged; it simply lives in one named object instead of one anonymous
 * continuation per step.</p>
 *
 * <p>Both entry points run on the fragment's IO scope ([j.S]) and touch the
 * adapter only after hopping to the fragment's main scope ([j.D0]). That is the
 * shipped order: read/clear on IO, then update the rows on the main thread.</p>
 */
object SettingsWork {

    private const val PREFS_NAME = "BLBL"

    /**
     * Fills the common, player and danmaku rows from the BLBL preferences,
     * appends the device rows, then returns the list to the common tab.
     *
     * <p>Every row keeps its original default. The defaults created in
     * [k.i0] are only the placeholders shown before this work finishes; the
     * values below are the ones the shipped fragment installed.</p>
     */
    @JvmStatic
    fun load(scope: CoroutineScope, fragment: SettingsFragment, view: View) {
        scope.launch {
            val context = AppController.accessor.get()
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

            val cacheSize = CacheMaintenance.formatSize(CacheMaintenance.sizeBytes(context))
            val startPage = prefs.getInt("defaultStartPage", 1)
            val imageQuality = prefs.getInt("imageQualityLevel", 1)
            val resolution = prefs.getInt("defaultResolution", 80)
            val audioTrack = prefs.getInt("defaultAudioTrack", 30280)
            val playSpeed = prefs.getFloat("defaultPlaySpeed", 1.0f)
            val theme = prefs.getInt("theme", 1)
            val cacheLimit = prefs.getInt("cacheLimit", 0)
            val fullscreen = prefs.getBoolean("fullscreenEnable", true)

            val dmTextSize = prefs.getInt("dmTextSize", 40).toString()
            val dmAlpha = String.format(Locale.CHINA, "%.2f", prefs.getFloat("dmAlpha", 1.0f))
            val dmSpeed = String.format(Locale.CHINA, "%d", prefs.getInt("dmSpeed", 4))
            val dmScreenArea = prefs.getInt("dmScreenArea", 3)
            val dmSwitch = if (prefs.getInt("dmSwitch", 1) == 1) "开" else "关"
            val dmAllowTop = if (prefs.getBoolean("dmAllowTop", false)) "开" else "关"
            val dmAllowBottom = if (prefs.getBoolean("dmAllowBottom", false)) "开" else "关"
            val dmFilterWeight = prefs.getInt("dmFilterWeight", 12)
            val allowVipColorfulDm = if (prefs.getBoolean("allowVipColorfulDm", false)) "开" else "关"

            val continuationPlayType = prefs.getInt("continuationPlayType", 0)
            val showFfRe = if (prefs.getBoolean("showFfRe", false)) "开" else "关"
            val videoCodec = prefs.getInt("videoCodec", 1)
            val showSubtitle = if (prefs.getInt("showSubtitle", 0) == 1) "开" else "关"
            val showDebug = if (prefs.getBoolean("showDebug", false)) "开" else "关"
            val subtitleTextSize = prefs.getInt("subtitleTextSize", 45).toString()
            val showVideoDetail = prefs.getBoolean("showVideoDetail", false)
            val showBottomProgressBar = prefs.getBoolean("showBottomProgressBar", false)
            val simpleKeyPress = prefs.getBoolean("simpleKeyPress", false)
            val exitPlayerAfterPlay = prefs.getBoolean("exitPlayerAfterPlay", false)
            val giveCoinNumber = prefs.getInt("giveCoinNumber", 2)
            val showNextPrevious = prefs.getBoolean("showNextPrevious", false)
            val showDmSwitch = prefs.getBoolean("showDmSwitch", false)
            val ffSeekSecond = prefs.getInt("ffSeekSecond", 10)

            val common = commonRows(fragment)
            common[0].info = cacheSize
            common[1].info = if (cacheLimit == 0) "无限制" else "${cacheLimit}MB"
            for (page in StartPageEnum.values()) {
                if (page.order == startPage) {
                    common[3].info = page.showName
                }
            }
            val imageQualities = view.context.resources.getStringArray(R.array.image_qualities)
            if (imageQuality >= 0 && imageQuality < imageQualities.size) {
                common[4].info = imageQualities[imageQuality]
            }
            val themes = view.context.resources.getStringArray(R.array.themes)
            if (theme >= 0 && theme < themes.size) {
                common[5].info = themes[theme]
            }
            common[6].info = if (fullscreen) "开" else "关"

            val player = playerRows(fragment)
            for (quality in VideoQuality.values()) {
                if (quality.code == resolution) {
                    player[0].info = quality.showName
                }
            }
            for (quality in AudioQuality.values()) {
                if (quality.code == audioTrack) {
                    player[1].info = quality.showName
                }
            }
            player[2].info = playSpeed.toString()
            for (continuation in ContinuationPlayEnum.values()) {
                if (continuation.order == continuationPlayType) {
                    player[3].info = continuation.showName
                }
            }
            player[4].info = if (exitPlayerAfterPlay) "开" else "关"
            player[5].info = showFfRe
            for (codec in VideoCodecEnum.values()) {
                if (codec.code == videoCodec) {
                    player[6].info = codec.showName
                }
            }
            player[7].info = showSubtitle
            player[8].info = subtitleTextSize
            player[9].info = showDebug
            player[10].info = if (showVideoDetail) "开" else "关"
            player[11].info = if (showBottomProgressBar) "开" else "关"
            player[12].info = if (simpleKeyPress) "开" else "关"
            player[13].info = giveCoinNumber.toString()
            player[14].info = if (showNextPrevious) "开" else "关"
            player[15].info = if (showDmSwitch) "开" else "关"
            player[16].info = "${ffSeekSecond}s"
            if (player.size > 17) {
                player[17].info = if (com.xx.blbl.player.IncognitoPreferences.isEnabled(AppController.accessor.get())) "开" else "关"
            }
            if (player.size > 18) {
                val ctx = AppController.accessor.get()
                val preset = com.xx.blbl.player.BufferPresetPreferences.load(ctx)
                player[18].info = when (preset) {
                    com.xx.blbl.playback.BufferPreset.FAST -> ctx.getString(com.xx.blbl.R.string.buffer_preset_fast)
                    com.xx.blbl.playback.BufferPreset.STABLE -> ctx.getString(com.xx.blbl.R.string.buffer_preset_stable)
                    else -> ctx.getString(com.xx.blbl.R.string.buffer_preset_balanced)
                }
            }

            val danmaku = danmakuRows(fragment)
            danmaku[0].info = dmSwitch
            danmaku[1].info = dmAlpha
            danmaku[2].info = dmTextSize
            for (area in DmScreenArea.values()) {
                if (area.area == dmScreenArea) {
                    danmaku[3].info = area.showName
                }
            }
            danmaku[4].info = dmSpeed
            danmaku[5].info = dmAllowTop
            danmaku[6].info = dmAllowBottom
            danmaku[7].info = if (dmFilterWeight < 12) dmFilterWeight.toString() else "关"
            danmaku[8].info = allowVipColorfulDm

            val devices = deviceRows(fragment)
            devices.add(
                SettingModel(
                    "CPU",
                    Build.HARDWARE + " " + Build.CPU_ABI + " " + Build.CPU_ABI2,
                ),
            )
            devices.add(SettingModel("设备", Build.MANUFACTURER + " " + Build.MODEL))
            devices.add(
                SettingModel(
                    "系统",
                    "Android " + Build.VERSION.RELEASE + " API" + Build.VERSION.SDK_INT,
                ),
            )
            devices.add(SettingModel("分辨率", "${fragment.session.videoWidth}x${fragment.session.videoHeight}"))
            devices.add(SettingModel("网络", ""))
            devices.add(
                SettingModel(
                    "User-Agent(点击可以刷新)",
                    fragment.networkManager.value.currentUA,
                ),
            )

            fragment.mainScope.launch { showCommon(fragment) }
        }
    }

    /**
     * Clears the same caches the shipped "clear cache" row cleared and then
     * refreshes the size text.
     *
     * <p>[CacheMaintenance.clear] recursively removes the app cache directory,
     * the webview profile directory and the crash-report directory. The legacy
     * session cache is then reset in place exactly as before: drop its
     * bookkeeping map, zero its byte count and delete the direct children of
     * its directory (one level only, as the shipped code did).</p>
     */
    @JvmStatic
    fun clear(scope: CoroutineScope, fragment: SettingsFragment, activity: MainActivity) {
        scope.launch {
            CacheMaintenance.clear(activity)
            val store = fragment.session.diskCache.store
            store.lastUsageDates.clear()
            store.cacheSizeBytes.set(0L)
            store.cacheDir.listFiles()?.forEach { it.delete() }

            val size = CacheMaintenance.formatSize(CacheMaintenance.sizeBytes(activity))
            fragment.mainScope.launch { updateCacheSize(fragment, size) }
        }
    }

    /** Selects the common tab and installs its list, on the main thread. */
    private fun showCommon(fragment: SettingsFragment) {
        fragment.currentSection = 0
        fragment.settingsAdapter.submitItems(commonRows(fragment))
        fragment.settingsAdapter.itemClickListener = fragment.commonClickListener
        fragment.commonTabButton.setSelected(true)
    }

    /** Writes the refreshed cache size into the first common row. */
    private fun updateCacheSize(fragment: SettingsFragment, newSize: String) {
        SettingsFragment.updateSettingValue(fragment, 0, 0, newSize)
    }

    @Suppress("UNCHECKED_CAST")
    private fun commonRows(fragment: SettingsFragment): List<SettingModel> = fragment.commonSettings as List<SettingModel>

    @Suppress("UNCHECKED_CAST")
    private fun playerRows(fragment: SettingsFragment): List<SettingModel> = fragment.playerSettings as List<SettingModel>

    @Suppress("UNCHECKED_CAST")
    private fun danmakuRows(fragment: SettingsFragment): List<SettingModel> = fragment.danmakuSettings as List<SettingModel>

    @Suppress("UNCHECKED_CAST")
    private fun deviceRows(fragment: SettingsFragment): ArrayList<SettingModel> =
        fragment.deviceSettings as ArrayList<SettingModel>
}
