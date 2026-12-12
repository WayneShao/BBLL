package com.xx.blbl.pico

import android.content.Context
import android.content.SharedPreferences

/**
 * Persistent settings for PICO Space Pro follow-screen playback.
 *
 * Defaults match the validated SpacePro Follow ergonomics (1.25 m viewing distance,
 * 1.0x panel scale, Follow enabled when running on a supported PICO Spatial runtime).
 */
object PicoPreferences {
    private const val PREFS_NAME = "bbll_pico_spatial"
    private const val KEY_FOLLOW_ENABLED = "follow_enabled"
    private const val KEY_AUTO_ENTER_FOLLOW = "follow_auto_enter"
    private const val KEY_DISTANCE_METERS = "follow_distance_m"
    private const val KEY_SCALE = "follow_scale"
    private const val KEY_SHOW_HUD_CONTROLS = "follow_show_hud_controls"

    const val DEFAULT_DISTANCE_METERS = 1.25f
    const val MIN_DISTANCE_METERS = 0.80f
    const val MAX_DISTANCE_METERS = 2.50f
    const val DISTANCE_STEP_METERS = 0.15f

    const val DEFAULT_SCALE = 1.0f
    const val MIN_SCALE = 0.70f
    const val MAX_SCALE = 2.00f
    const val SCALE_STEP = 0.15f

    const val BASE_PANEL_WIDTH_DP = 640
    const val BASE_PANEL_HEIGHT_DP = 360

    const val DEFAULT_AUTO_ENTER_FOLLOW = false
    const val DEFAULT_SHOW_HUD = true

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @JvmStatic
    fun isFollowEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_FOLLOW_ENABLED, true)

    @JvmStatic
    fun setFollowEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_FOLLOW_ENABLED, enabled).apply()
    }

    /**
     * When enabled the follow stage is opened automatically once per player session
     * instead of waiting for the "随身屏" button.
     */
    @JvmStatic
    fun isAutoEnterFollow(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_ENTER_FOLLOW, DEFAULT_AUTO_ENTER_FOLLOW)

    @JvmStatic
    fun setAutoEnterFollow(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_ENTER_FOLLOW, enabled).apply()
    }

    @JvmStatic
    fun distanceMeters(context: Context): Float =
        clampDistance(prefs(context).getFloat(KEY_DISTANCE_METERS, DEFAULT_DISTANCE_METERS))

    @JvmStatic
    fun setDistanceMeters(context: Context, meters: Float): Float {
        val clamped = clampDistance(meters)
        prefs(context).edit().putFloat(KEY_DISTANCE_METERS, clamped).apply()
        return clamped
    }

    @JvmStatic
    fun scale(context: Context): Float =
        clampScale(prefs(context).getFloat(KEY_SCALE, DEFAULT_SCALE))

    @JvmStatic
    fun setScale(context: Context, scale: Float): Float {
        val clamped = clampScale(scale)
        prefs(context).edit().putFloat(KEY_SCALE, clamped).apply()
        return clamped
    }

    @JvmStatic
    fun showHudControls(context: Context): Boolean =
        prefs(context).getBoolean(KEY_SHOW_HUD_CONTROLS, true)

    @JvmStatic
    fun setShowHudControls(context: Context, show: Boolean) {
        prefs(context).edit().putBoolean(KEY_SHOW_HUD_CONTROLS, show).apply()
    }

    @JvmStatic
    fun reset(context: Context) {
        prefs(context).edit()
            .putBoolean(KEY_FOLLOW_ENABLED, true)
            .putBoolean(KEY_AUTO_ENTER_FOLLOW, DEFAULT_AUTO_ENTER_FOLLOW)
            .putFloat(KEY_DISTANCE_METERS, DEFAULT_DISTANCE_METERS)
            .putFloat(KEY_SCALE, DEFAULT_SCALE)
            .putBoolean(KEY_SHOW_HUD_CONTROLS, DEFAULT_SHOW_HUD)
            .apply()
    }

    @JvmStatic
    fun clampDistance(meters: Float): Float =
        if (meters.isNaN()) DEFAULT_DISTANCE_METERS
        else meters.coerceIn(MIN_DISTANCE_METERS, MAX_DISTANCE_METERS)

    @JvmStatic
    fun clampScale(scale: Float): Float =
        if (scale.isNaN()) DEFAULT_SCALE
        else scale.coerceIn(MIN_SCALE, MAX_SCALE)

    /**
     * Next distance on the fixed 0.15 m grid used by the settings stepper.
     * A non-zero [direction] moves one step; the result is clamped to the
     * supported range, so the ends of the range simply saturate.
     */
    @JvmStatic
    fun nextDistance(current: Float, direction: Int): Float {
        if (direction == 0) return clampDistance(current)
        val base = clampDistance(current)
        val steps = Math.round((base - MIN_DISTANCE_METERS) / DISTANCE_STEP_METERS)
        val step = if (direction > 0) steps + 1 else steps - 1
        return clampDistance(MIN_DISTANCE_METERS + step * DISTANCE_STEP_METERS)
    }

    /** Next scale on the fixed 0.15x grid used by the settings stepper. */
    @JvmStatic
    fun nextScale(current: Float, direction: Int): Float {
        if (direction == 0) return clampScale(current)
        val base = clampScale(current)
        val steps = Math.round((base - MIN_SCALE) / SCALE_STEP)
        val step = if (direction > 0) steps + 1 else steps - 1
        return clampScale(MIN_SCALE + step * SCALE_STEP)
    }
}
