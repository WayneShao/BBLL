package com.xx.blbl.pico

import android.view.TextureView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * State-machine tests for [PicoFollowBridge].
 *
 * The bridge is deliberately free of Compose, so it is exercised on a plain
 * JVM. `TextureView` comes from the mockable `android.jar` (constructors are
 * stubs), which is enough because the bridge only forwards the instance and
 * never touches it.
 */
class PicoFollowBridgeTest {

    private var now = 1_000L

    private fun bridge() = PicoFollowBridge(clockMs = { now })

    /**
     * Allocates a `TextureView` shell without running its constructor: the
     * mockable `android.jar` used by unit tests has no usable `Context`, and the
     * bridge only forwards the instance to the host.
     */
    private fun texture(): TextureView {
        val unsafeClass = Class.forName("sun.misc.Unsafe")
        val unsafe = unsafeClass.getDeclaredField("theUnsafe")
            .apply { isAccessible = true }
            .get(null)
        val allocate = unsafeClass.getMethod("allocateInstance", Class::class.java)
        return allocate.invoke(unsafe, TextureView::class.java) as TextureView
    }

    private class FakeHost(
        private val aspect: Float = PicoFollowHost.DEFAULT_VIDEO_ASPECT_RATIO,
    ) : PicoFollowHost {
        var titleText: String = "测试视频 BV1xx"
        var playingState: Boolean = true
        var attachedViews: MutableList<TextureView> = mutableListOf()
        var restoreCount: Int = 0
        var ghostStopCount: Int = 0
        var exitToListCount: Int = 0
        var toggleCount: Int = 0
        var seekDeltas: MutableList<Long> = mutableListOf()

        override fun getTitle(): String = titleText

        override fun exitPlayerToList() {
            exitToListCount += 1
        }

        override fun isPlaying(): Boolean = playingState

        override fun togglePlayPause() {
            toggleCount += 1
            playingState = !playingState
        }

        override fun seekByMs(deltaMs: Long) {
            seekDeltas.add(deltaMs)
        }

        override fun attachExternalTextureView(textureView: TextureView) {
            attachedViews.add(textureView)
        }

        override fun restoreLocalVideoSurface() {
            restoreCount += 1
        }

        override fun videoAspectRatio(): Float = aspect

        override fun onFollowStageStoppedWhileHostBackgrounded() {
            ghostStopCount += 1
        }
    }

    // ------------------------------------------------------------------
    // Enter / exit transitions
    // ------------------------------------------------------------------

    @Test
    fun `enter transition is exclusive until a surface arrives`() {
        val bridge = bridge()
        val host = FakeHost()
        bridge.attachHost(host)

        assertTrue(bridge.requestEnter())
        assertTrue(bridge.followTransitioning)
        assertFalse(bridge.followActive)
        assertFalse(bridge.requestEnter())

        val view = texture()
        bridge.onStageTextureAvailable(view)

        assertTrue(bridge.followActive)
        assertFalse(bridge.followTransitioning)
        assertSame(view, bridge.stageView)
        assertEquals(listOf(view), host.attachedViews)
    }

    @Test
    fun `exit request is ignored while nothing follows`() {
        val bridge = bridge()
        bridge.attachHost(FakeHost())

        assertFalse(bridge.requestExit())
        assertFalse(bridge.followTransitioning)
    }

    @Test
    fun `exit request marks the transition`() {
        val bridge = bridge()
        bridge.attachHost(FakeHost())
        bridge.onStageTextureAvailable(texture())

        assertTrue(bridge.requestExit())
        assertTrue(bridge.followTransitioning)
        assertTrue(bridge.shouldKeepHostAlive)
    }

    @Test
    fun `stale transition expires only after the timeout`() {
        val bridge = bridge()
        bridge.attachHost(FakeHost())
        bridge.requestEnter()

        now += PicoFollowBridge.TRANSITION_TIMEOUT_MS - 1
        assertFalse(bridge.expireTransitionIfNeeded())
        assertTrue(bridge.followTransitioning)

        now += 1
        assertTrue(bridge.expireTransitionIfNeeded())
        assertFalse(bridge.followTransitioning)
        assertFalse(bridge.shouldKeepHostAlive)

        // A stale transition must not block the next attempt.
        assertTrue(bridge.requestEnter())
    }

    @Test
    fun `clear transition drops a failed navigation`() {
        val bridge = bridge()
        bridge.attachHost(FakeHost())
        bridge.requestEnter()

        bridge.clearTransition()

        assertFalse(bridge.followTransitioning)
        assertFalse(bridge.shouldKeepHostAlive)
    }

    @Test
    fun `transition elapsed time is clamped to zero`() {
        val bridge = bridge()
        bridge.attachHost(FakeHost())
        bridge.requestEnter()

        assertEquals(0L, bridge.transitionElapsedMs)
        now += 1_500L
        assertEquals(1_500L, bridge.transitionElapsedMs)
    }

    // ------------------------------------------------------------------
    // Surface hand-off
    // ------------------------------------------------------------------

    @Test
    fun `surface destroy hands rendering back while the host is visible`() {
        val bridge = bridge()
        val host = FakeHost()
        bridge.attachHost(host)
        bridge.onStageTextureAvailable(texture())

        bridge.onStageTextureDestroyed()

        assertFalse(bridge.followActive)
        assertFalse(bridge.followTransitioning)
        assertNull(bridge.stageView)
        assertEquals(1, host.restoreCount)
        assertEquals(0, host.ghostStopCount)
    }

    @Test
    fun `surface destroy while host is backgrounded stops ghost playback once`() {
        val bridge = bridge()
        val host = FakeHost()
        bridge.attachHost(host)
        bridge.onStageTextureAvailable(texture())
        bridge.onHostForegroundChanged(false)

        bridge.onStageTextureDestroyed()
        assertEquals(1, host.restoreCount)
        assertEquals(1, host.ghostStopCount)

        // The stage composition reports disposal too; it must not run again.
        bridge.onStageDisposed()
        assertEquals(1, host.restoreCount)
        assertEquals(1, host.ghostStopCount)
    }

    @Test
    fun `returning to 2d host within grace window cancels ghost stop`() {
        var pendingTask: Runnable? = null
        var cancelled = false
        val bridge = PicoFollowBridge(
            clockMs = { now },
            backgroundStopGraceMs = 1_500L,
            scheduleDelayed = { _, task ->
                pendingTask = task
                {
                    cancelled = true
                    pendingTask = null
                }
            },
        )
        val host = FakeHost()
        bridge.attachHost(host)
        bridge.onStageTextureAvailable(texture())
        bridge.onHostForegroundChanged(false)

        // Closing the follow stage destroys the stage texture slightly before
        // the 2D player activity receives onStart().
        bridge.onStageTextureDestroyed()
        assertEquals(1, host.restoreCount)
        assertEquals(0, host.ghostStopCount)
        assertTrue(pendingTask != null)

        // 2D host comes back to foreground within the grace window.
        bridge.onHostForegroundChanged(true)
        assertTrue(cancelled)
        assertNull(pendingTask)
        assertEquals(0, host.ghostStopCount)
    }

    @Test
    fun `genuinely backgrounded host still stops after grace window expires`() {
        var pendingTask: Runnable? = null
        val bridge = PicoFollowBridge(
            clockMs = { now },
            backgroundStopGraceMs = 1_500L,
            scheduleDelayed = { _, task ->
                pendingTask = task
                { pendingTask = null }
            },
        )
        val host = FakeHost()
        bridge.attachHost(host)
        bridge.onStageTextureAvailable(texture())
        bridge.onHostForegroundChanged(false)

        bridge.onStageTextureDestroyed()
        assertEquals(0, host.ghostStopCount)

        // Grace window expires while 2D host is still backgrounded.
        pendingTask!!.run()
        assertEquals(1, host.ghostStopCount)
    }

    @Test
    fun `stage disposed is idempotent without an active surface`() {
        val bridge = bridge()
        val host = FakeHost()
        bridge.attachHost(host)

        bridge.onStageDisposed()
        bridge.onStageDisposed()

        assertEquals(0, host.restoreCount)
        assertEquals(0, host.ghostStopCount)
        assertFalse(bridge.followActive)
    }

    // ------------------------------------------------------------------
    // Host binding
    // ------------------------------------------------------------------

    @Test
    fun `a stale detach does not unbind the replacement host`() {
        val bridge = bridge()
        val first = FakeHost()
        val second = FakeHost()

        bridge.attachHost(first)
        bridge.attachHost(second)
        bridge.detachHost(first)

        assertSame(second, bridge.currentHost)
        assertEquals(second.titleText, bridge.title)

        bridge.detachHost()
        assertNull(bridge.currentHost)
        assertFalse(bridge.playing)
        assertEquals("", bridge.title)
        assertEquals(PicoFollowBridge.DEFAULT_ASPECT_RATIO, bridge.aspectRatio, 0.0001f)
    }

    @Test
    fun `attaching a host under an open stage re-pushes the stage surface`() {
        val bridge = bridge()
        val first = FakeHost()
        val second = FakeHost()
        bridge.attachHost(first)

        val view = texture()
        bridge.onStageTextureAvailable(view)
        assertEquals(1, first.attachedViews.size)

        bridge.attachHost(second)

        assertEquals(1, second.attachedViews.size)
        assertSame(view, second.attachedViews.single())
        assertTrue(bridge.followActive)
    }

    @Test
    fun `host foreground flag drives the ghost playback guard`() {
        val bridge = bridge()
        val host = FakeHost()
        bridge.attachHost(host)

        assertTrue(bridge.hostInForeground)
        bridge.onHostForegroundChanged(false)
        assertFalse(bridge.hostInForeground)
        bridge.onHostForegroundChanged(true)
        assertTrue(bridge.hostInForeground)
    }

    @Test
    fun `host state is mirrored and refreshed`() {
        val bridge = bridge()
        val host = FakeHost(aspect = 4f / 3f)
        bridge.attachHost(host)

        assertEquals("测试视频 BV1xx", bridge.title)
        assertTrue(bridge.playing)
        assertEquals(4f / 3f, bridge.aspectRatio, 0.0001f)

        host.titleText = "另一个视频"
        host.playingState = false
        bridge.refreshFromHost()

        assertEquals("另一个视频", bridge.title)
        assertFalse(bridge.playing)
    }

    // ------------------------------------------------------------------
    // Aspect normalisation
    // ------------------------------------------------------------------

    @Test
    fun `aspect ratio falls back for invalid host values`() {
        val invalid = listOf(Float.NaN, 0f, -1f, -0.0001f, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY)

        for (value in invalid) {
            val bridge = bridge()
            bridge.attachHost(FakeHost(aspect = value))
            assertEquals(
                "aspect=$value",
                PicoFollowBridge.DEFAULT_ASPECT_RATIO,
                bridge.aspectRatio,
                0.0001f,
            )
        }
    }

    @Test
    fun `aspect ratio keeps positive host values`() {
        val bridge = bridge()
        bridge.attachHost(FakeHost(aspect = 21f / 9f))

        assertEquals(21f / 9f, bridge.aspectRatio, 0.0001f)
    }

    // ------------------------------------------------------------------
    // HUD actions and preference mirroring
    // ------------------------------------------------------------------

    @Test
    fun `play pause and seek are forwarded to the host`() {
        val bridge = bridge()
        val host = FakeHost()
        bridge.attachHost(host)

        bridge.togglePlayPause()
        assertEquals(1, host.toggleCount)
        assertFalse(bridge.playing)

        bridge.seekByMs(-10_000L)
        bridge.seekByMs(10_000L)
        assertEquals(listOf(-10_000L, 10_000L), host.seekDeltas)
    }

    @Test
    fun `geometry and hud setters clamp their input`() {
        val bridge = bridge()

        bridge.applyDistance(99f)
        bridge.applyScale(-1f)
        bridge.setShowHud(false)

        assertEquals(PicoPreferences.MAX_DISTANCE_METERS, bridge.distanceMeters, 0.0001f)
        assertEquals(PicoPreferences.MIN_SCALE, bridge.scale, 0.0001f)
        assertFalse(bridge.showHud)
    }

    @Test
    fun `host is only kept alive while the stage owns or awaits the surface`() {
        val bridge = bridge()
        val host = FakeHost()
        bridge.attachHost(host)

        assertFalse(bridge.shouldKeepHostAlive)

        bridge.requestEnter()
        assertTrue(bridge.shouldKeepHostAlive)

        bridge.onStageTextureAvailable(texture())
        assertTrue(bridge.shouldKeepHostAlive)

        bridge.onStageTextureDestroyed()
        assertFalse(bridge.shouldKeepHostAlive)

        bridge.detachHost()
        assertFalse(bridge.shouldKeepHostAlive)
    }

    @Test
    fun `auto entered follow session consumes exit flag once and notifies host`() {
        val bridge = bridge()
        val host = FakeHost()
        bridge.attachHost(host)

        bridge.markAutoEntered(true)
        assertTrue(bridge.autoEnteredFollow)
        assertTrue(bridge.consumeAutoEnteredForExit())
        assertFalse(bridge.autoEnteredFollow)
        assertFalse(bridge.consumeAutoEnteredForExit())

        bridge.requestHostExitToList()
        assertEquals(1, host.exitToListCount)
    }

    @Test
    fun `manual follow session does not trigger exit to list`() {
        val bridge = bridge()
        val host = FakeHost()
        bridge.attachHost(host)

        bridge.markAutoEntered(false)
        assertFalse(bridge.consumeAutoEnteredForExit())
        assertEquals(0, host.exitToListCount)
    }
}
