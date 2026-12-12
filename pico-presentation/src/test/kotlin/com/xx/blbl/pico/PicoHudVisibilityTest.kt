package com.xx.blbl.pico

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PicoHudVisibilityTest {

    @Test
    fun `hud starts hidden and toggles on tap`() {
        val state = PicoHudVisibilityState(enabled = true)
        assertFalse(state.visible)

        state.toggle()
        assertTrue(state.visible)
        assertEquals(1, state.interactionToken)

        state.toggle()
        assertFalse(state.visible)
    }

    @Test
    fun `auto-hide dismisses only when interaction token matches`() {
        val state = PicoHudVisibilityState(enabled = true)
        state.toggle()
        val firstToken = state.interactionToken

        // User interacts with a HUD button before timeout expires.
        state.onInteraction()
        val secondToken = state.interactionToken
        assertTrue(secondToken > firstToken)

        // Stale timeout from firstToken must not dismiss the HUD.
        state.onAutoHideTimeout(firstToken)
        assertTrue(state.visible)

        // Matching timeout dismisses the HUD.
        state.onAutoHideTimeout(secondToken)
        assertFalse(state.visible)
    }

    @Test
    fun `disabled hud never opens and hides immediately when turned off`() {
        val state = PicoHudVisibilityState(enabled = false)
        state.toggle()
        assertFalse(state.visible)

        state.setEnabled(true)
        state.toggle()
        assertTrue(state.visible)

        state.setEnabled(false)
        assertFalse(state.visible)
    }

    @Test
    fun `auto-hide timeout constant is positive and matches player cadence`() {
        assertEquals(4_000L, HUD_AUTO_HIDE_MS)
    }

    @Test
    fun `fitVideoAspectSize preserves 16-9, portrait 9-16, 4-3 and ultrawide without stretching`() {
        assertEquals(1280 to 720, fitVideoAspectSize(1280, 720, 16f / 9f))
        assertEquals(405 to 720, fitVideoAspectSize(1280, 720, 9f / 16f))
        assertEquals(960 to 720, fitVideoAspectSize(1280, 720, 4f / 3f))
        assertEquals(1280 to 549, fitVideoAspectSize(1280, 720, 21f / 9f))
        assertEquals(1280 to 720, fitVideoAspectSize(1280, 720, 0f))
    }
}
