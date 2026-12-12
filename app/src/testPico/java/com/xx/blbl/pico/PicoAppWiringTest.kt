package com.xx.blbl.pico

import com.xx.blbl.BuildConfig
import com.xx.blbl.platform.Presentation
import com.xx.blbl.update.UpdateVariant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM wiring verification for the `pico` product flavor.
 * Runs under `:app:testPicoDebugUnitTest` without requiring a Robolectric API 35 runtime.
 */
class PicoAppWiringTest {

    @Test
    fun picoBuildConfigAndUpdateVariantMatchContract() {
        assertEquals("com.wayneshao.bbll.pico", BuildConfig.APPLICATION_ID)
        assertEquals("pico", BuildConfig.UPDATE_VARIANT)
        assertEquals(UpdateVariant.PICO, UpdateVariant.fromKey(BuildConfig.UPDATE_VARIANT))
        assertEquals("BBLL-pico-release.apk", UpdateVariant.PICO.assetName)
        assertEquals("com.wayneshao.bbll.pico", UpdateVariant.PICO.packageName)
    }

    @Test
    fun picoPresentationPrefersSurfaceViewOn2dAndUsesNativeSurfaceSwitch() {
        assertTrue(Presentation.requiresTextureView(null))
        assertTrue(Presentation.preferSurfaceView(null))
        assertFalse(Presentation.requiresSafeSurfaceSwitch(null))
        assertFalse(Presentation.isRayNeo(null))
        assertFalse(Presentation.keepPlaybackAliveOnStop(null))
    }
}
