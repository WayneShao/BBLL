package com.xx.blbl.pico

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Range and stepper tests for the follow-stage preferences. Only the pure
 * functions are exercised; the `SharedPreferences` backed members are device
 * concerns and are covered by the 2D settings verification instead.
 */
class PicoPreferencesTest {

    private val epsilon = 0.0001f

    @Test
    fun `distance defaults and clamps`() {
        assertEquals(PicoPreferences.DEFAULT_DISTANCE_METERS, PicoPreferences.clampDistance(1.25f), epsilon)
        assertEquals(PicoPreferences.MIN_DISTANCE_METERS, PicoPreferences.clampDistance(0f), epsilon)
        assertEquals(PicoPreferences.MAX_DISTANCE_METERS, PicoPreferences.clampDistance(9f), epsilon)
        assertEquals(PicoPreferences.DEFAULT_DISTANCE_METERS, PicoPreferences.clampDistance(Float.NaN), epsilon)
    }

    @Test
    fun `scale defaults and clamps`() {
        assertEquals(PicoPreferences.DEFAULT_SCALE, PicoPreferences.clampScale(1f), epsilon)
        assertEquals(PicoPreferences.MIN_SCALE, PicoPreferences.clampScale(0.1f), epsilon)
        assertEquals(PicoPreferences.MAX_SCALE, PicoPreferences.clampScale(4f), epsilon)
        assertEquals(PicoPreferences.DEFAULT_SCALE, PicoPreferences.clampScale(Float.NaN), epsilon)
    }

    @Test
    fun `distance steps up and down on the 015 grid`() {
        assertEquals(1.40f, PicoPreferences.nextDistance(1.25f, 1), epsilon)
        assertEquals(1.10f, PicoPreferences.nextDistance(1.25f, -1), epsilon)
        assertEquals(1.25f, PicoPreferences.nextDistance(1.25f, 0), epsilon)
    }

    @Test
    fun `distance stepper saturates at the range ends`() {
        assertEquals(2.50f, PicoPreferences.nextDistance(2.50f, 1), epsilon)
        assertEquals(2.50f, PicoPreferences.nextDistance(2.45f, 1), epsilon)
        assertEquals(0.80f, PicoPreferences.nextDistance(0.80f, -1), epsilon)
        assertEquals(0.80f, PicoPreferences.nextDistance(0.85f, -1), epsilon)
    }

    @Test
    fun `distance stepper fails safe on invalid input`() {
        assertEquals(1.25f, PicoPreferences.nextDistance(Float.NaN, 0), epsilon)
        assertEquals(1.25f + PicoPreferences.DISTANCE_STEP_METERS, PicoPreferences.nextDistance(Float.NaN, 1), epsilon)
        assertEquals(PicoPreferences.MIN_DISTANCE_METERS, PicoPreferences.nextDistance(-5f, -1), epsilon)
    }

    @Test
    fun `scale steps up and down on the 015 grid`() {
        assertEquals(1.15f, PicoPreferences.nextScale(1.00f, 1), epsilon)
        assertEquals(0.85f, PicoPreferences.nextScale(1.00f, -1), epsilon)
        assertEquals(1.00f, PicoPreferences.nextScale(1.00f, 0), epsilon)
    }

    @Test
    fun `scale stepper saturates at the range ends`() {
        assertEquals(2.00f, PicoPreferences.nextScale(2.00f, 1), epsilon)
        assertEquals(2.00f, PicoPreferences.nextScale(1.95f, 1), epsilon)
        assertEquals(0.70f, PicoPreferences.nextScale(0.70f, -1), epsilon)
        assertEquals(0.70f, PicoPreferences.nextScale(0.75f, -1), epsilon)
    }

    @Test
    fun `every step keeps the value inside the supported range`() {
        var distance = PicoPreferences.MIN_DISTANCE_METERS
        repeat(30) {
            distance = PicoPreferences.nextDistance(distance, 1)
            assert(distance in PicoPreferences.MIN_DISTANCE_METERS..PicoPreferences.MAX_DISTANCE_METERS)
        }
        repeat(30) {
            distance = PicoPreferences.nextDistance(distance, -1)
            assert(distance in PicoPreferences.MIN_DISTANCE_METERS..PicoPreferences.MAX_DISTANCE_METERS)
        }

        var scale = PicoPreferences.MIN_SCALE
        repeat(30) {
            scale = PicoPreferences.nextScale(scale, 1)
            assert(scale in PicoPreferences.MIN_SCALE..PicoPreferences.MAX_SCALE)
        }
        repeat(30) {
            scale = PicoPreferences.nextScale(scale, -1)
            assert(scale in PicoPreferences.MIN_SCALE..PicoPreferences.MAX_SCALE)
        }
    }

    @Test
    fun `panel geometry defaults stay in sync with the preference surface`() {
        assertEquals(640, PicoPreferences.BASE_PANEL_WIDTH_DP)
        assertEquals(360, PicoPreferences.BASE_PANEL_HEIGHT_DP)
        assertEquals(false, PicoPreferences.DEFAULT_AUTO_ENTER_FOLLOW)
    }
}
