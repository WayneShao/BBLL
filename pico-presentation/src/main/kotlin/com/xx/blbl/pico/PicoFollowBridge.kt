package com.xx.blbl.pico

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.TextureView

/**
 * State machine that keeps the shared 2D player and the spatial follow stage in
 * sync.
 *
 * The bridge is deliberately free of Compose and of any stage API: it only
 * tracks who currently owns the video surface and when a stage transition
 * started. That keeps every rule (surface hand-off, transition timeout, ghost
 * playback guard) unit-testable on a plain JVM by injecting [clockMs].
 *
 * Production code uses the shared [instance]; tests build their own bridge.
 */
class PicoFollowBridge(
    private val clockMs: () -> Long = { System.nanoTime() / 1_000_000L },
    private val backgroundStopGraceMs: Long = BACKGROUND_STOP_GRACE_MS,
    private val scheduleDelayed: (Long, Runnable) -> (() -> Unit) = ::defaultMainThreadSchedule,
) {
    companion object {
        /** A stage that never delivers a surface within this window is considered gone. */
        const val TRANSITION_TIMEOUT_MS = 4_000L

        /**
         * Grace window after stage teardown before treating a backgrounded 2D
         * host as genuinely away. When closing the follow stage to return to
         * the 2D activity, the stage surface is destroyed slightly before the
         * 2D activity receives onStart().
         */
        const val BACKGROUND_STOP_GRACE_MS = 1_500L

        /** Fallback ratio used by the stage when the host reports no useful aspect. */
        const val DEFAULT_ASPECT_RATIO = 16f / 9f

        @JvmField
        val instance = PicoFollowBridge()

        private fun defaultMainThreadSchedule(delayMs: Long, task: Runnable): () -> Unit {
            val looper = runCatching { Looper.getMainLooper() }.getOrNull()
            if (delayMs <= 0L || looper == null) {
                task.run()
                return {}
            }
            val handler = Handler(looper)
            handler.postDelayed(task, delayMs)
            return { handler.removeCallbacks(task) }
        }
    }

    /** Player the stage is currently borrowing, if any. */
    var currentHost: PicoFollowHost? = null
        private set

    /** True while the stage owns the video surface. */
    var followActive: Boolean = false
        private set

    /** True between a stage open/close request and the matching surface callback. */
    var followTransitioning: Boolean = false
        private set

    /** True when the current follow session was entered automatically on player start. */
    var autoEnteredFollow: Boolean = false
        private set

    /** Whether the 2D player activity is currently started/resumed. */
    var hostInForeground: Boolean = true
        private set

    /** Stage anchor distance in metres, clamped to the preference range. */
    var distanceMeters: Float = PicoPreferences.DEFAULT_DISTANCE_METERS
        private set

    /** Stage panel scale, clamped to the preference range. */
    var scale: Float = PicoPreferences.DEFAULT_SCALE
        private set

    /** Whether the stage HUD is currently shown. */
    var showHud: Boolean = true
        private set

    /** Last known playback state of [currentHost]. */
    var playing: Boolean = false
        private set

    /** Last known title of [currentHost]. */
    var title: String = ""
        private set

    /** Normalised video aspect ratio of [currentHost] (always > 0). */
    var aspectRatio: Float = DEFAULT_ASPECT_RATIO
        private set

    private var transitionStartedAtMs: Long = 0L

    private var stageTextureView: TextureView? = null

    private var cancelPendingBackgroundStop: (() -> Unit)? = null

    /** Optional listener notified on main-thread UI changes to [followActive]. */
    var onFollowActiveListener: ((Boolean) -> Unit)? = null

    val stageView: TextureView?
        get() = stageTextureView

    /** True when the 2D host must keep playing even though its activity stopped. */
    val shouldKeepHostAlive: Boolean
        get() = currentHost != null && (followActive || followTransitioning)

    // ---------------------------------------------------------------------
    // Host binding
    // ---------------------------------------------------------------------

    /** Registers the player the stage drives and refreshes the mirrored state. */
    fun attachHost(host: PicoFollowHost?) {
        currentHost = host
        refreshFromHost()
        // A player screen recreated while the stage stays open must render into
        // the stage surface again instead of the (now detached) 2D surface.
        if (host != null) reattachStageTextureIfActive()
    }

    /**
     * Re-pushes the active stage surface into the current host. Used when the
     * 2D player activity restarts under an already-open stage.
     */
    fun reattachStageTextureIfActive() {
        val host = currentHost ?: return
        val view = stageTextureView ?: return
        if (!followActive) return
        host.attachExternalTextureView(view)
        refreshFromHost()
    }

    /**
     * Drops [host] (or whatever host is registered when [host] is null).
     * A different host is left untouched so a late detach from an old player
     * cannot unbind the player that replaced it.
     */
    fun detachHost(host: PicoFollowHost? = null) {
        if (host != null && host !== currentHost) return
        cancelBackgroundStopGuard()
        val wasActive = followActive
        currentHost = null
        stageTextureView = null
        followActive = false
        followTransitioning = false
        autoEnteredFollow = false
        playing = false
        title = ""
        aspectRatio = DEFAULT_ASPECT_RATIO
        if (wasActive) {
            onFollowActiveListener?.invoke(false)
        }
    }

    /** Records whether the active/opening follow session was entered automatically. */
    fun markAutoEntered(autoEntered: Boolean) {
        autoEnteredFollow = autoEntered
    }

    /**
     * Consumes the auto-entered flag once when closing the follow stage:
     * auto-entered sessions exit back to the video list; manual sessions return
     * to the 2D player.
     */
    fun consumeAutoEnteredForExit(): Boolean {
        val wasAuto = autoEnteredFollow
        autoEnteredFollow = false
        return wasAuto
    }

    /** Asks the bound 2D player host to close itself and return to the video list. */
    fun requestHostExitToList() {
        currentHost?.exitPlayerToList()
    }

    /** Re-reads title, playback state and aspect ratio from the registered host. */
    fun refreshFromHost() {
        val host = currentHost
        if (host == null) {
            playing = false
            title = ""
            aspectRatio = DEFAULT_ASPECT_RATIO
            return
        }
        playing = host.isPlaying
        title = host.title
        aspectRatio = normaliseAspect(host.videoAspectRatio())
    }

    /** Copies persisted stage preferences into the live state. */
    fun syncPreferences(context: Context) {
        distanceMeters = PicoPreferences.clampDistance(PicoPreferences.distanceMeters(context))
        scale = PicoPreferences.clampScale(PicoPreferences.scale(context))
        showHud = PicoPreferences.showHudControls(context)
    }

    // ---------------------------------------------------------------------
    // Stage transitions
    // ---------------------------------------------------------------------

    /**
     * Starts an enter transition. Returns false when the stage is already
     * active or a transition is still pending, so repeated remote presses
     * cannot open duplicate stages.
     */
    fun requestEnter(): Boolean {
        expireTransitionIfNeeded()
        if (followActive || followTransitioning) return false
        followTransitioning = true
        transitionStartedAtMs = clockMs()
        return true
    }

    /** Starts an exit transition; ignored when nothing is following. */
    fun requestExit(): Boolean {
        expireTransitionIfNeeded()
        if (!followActive && !followTransitioning) return false
        followTransitioning = true
        transitionStartedAtMs = clockMs()
        return true
    }

    /** Clears a pending transition after an explicit navigation failure. */
    fun clearTransition() {
        followTransitioning = false
    }

    /**
     * Drops a transition that never completed (e.g. the stage failed to open).
     * Returns true when a stale transition was cleared.
     */
    fun expireTransitionIfNeeded(nowMs: Long? = null): Boolean {
        if (!followTransitioning) return false
        val currentMs = nowMs ?: clockMs()
        if (currentMs - transitionStartedAtMs < TRANSITION_TIMEOUT_MS) return false
        followTransitioning = false
        return true
    }

    /** Milliseconds spent in the current transition, 0 when idle. */
    val transitionElapsedMs: Long
        get() = if (followTransitioning) (clockMs() - transitionStartedAtMs).coerceAtLeast(0L) else 0L

    // ---------------------------------------------------------------------
    // Stage surface callbacks
    // ---------------------------------------------------------------------

    /**
     * Called from the stage `TextureView` once a surface exists. From this
     * point the stage owns rendering and the 2D surface is parked.
     */
    fun onStageTextureAvailable(textureView: TextureView?) {
        cancelBackgroundStopGuard()
        val changed = !followActive
        followActive = true
        followTransitioning = false
        stageTextureView = textureView
        if (textureView != null) {
            currentHost?.attachExternalTextureView(textureView)
        }
        refreshFromHost()
        if (changed) {
            onFollowActiveListener?.invoke(true)
        }
    }

    /**
     * Called when the stage surface is destroyed. Rendering is handed back to
     * the 2D player; if the player activity is not in the foreground either,
     * a short grace window is scheduled so returning to the 2D activity does
     * not kill playback before its onStart() arrives, while genuine background
     * teardown still stops ghost audio.
     */
    fun onStageTextureDestroyed() {
        // Both the TextureView listener and the stage DisposableEffect report
        // teardown; only the first one owns the surface hand-back.
        val hadSurface = followActive || stageTextureView != null
        val wasActive = followActive
        stageTextureView = null
        followActive = false
        followTransitioning = false
        if (wasActive) {
            onFollowActiveListener?.invoke(false)
        }
        if (!hadSurface) return
        val host = currentHost
        host?.restoreLocalVideoSurface()
        if (!hostInForeground && host != null) {
            scheduleBackgroundStopGuard(host)
        }
        refreshFromHost()
    }

    /**
     * Called when the stage composition is disposed. Idempotent with
     * [onStageTextureDestroyed] so the ghost playback guard runs at most once.
     */
    fun onStageDisposed() {
        if (!followActive && stageTextureView == null) {
            followTransitioning = false
            return
        }
        onStageTextureDestroyed()
    }

    /** Tracks whether the 2D player activity is started. */
    fun onHostForegroundChanged(foreground: Boolean) {
        hostInForeground = foreground
        if (foreground) {
            cancelBackgroundStopGuard()
        }
    }

    private fun scheduleBackgroundStopGuard(host: PicoFollowHost) {
        cancelBackgroundStopGuard()
        cancelPendingBackgroundStop = scheduleDelayed(backgroundStopGraceMs, Runnable {
            cancelPendingBackgroundStop = null
            if (!hostInForeground && !followActive && !followTransitioning && currentHost === host) {
                host.onFollowStageStoppedWhileHostBackgrounded()
                refreshFromHost()
            }
        })
    }

    private fun cancelBackgroundStopGuard() {
        cancelPendingBackgroundStop?.invoke()
        cancelPendingBackgroundStop = null
    }

    // ---------------------------------------------------------------------
    // HUD driven playback / ergonomics
    // ---------------------------------------------------------------------

    fun togglePlayPause() {
        val host = currentHost ?: return
        host.togglePlayPause()
        refreshFromHost()
    }

    fun seekByMs(deltaMs: Long) {
        currentHost?.seekByMs(deltaMs)
        refreshFromHost()
    }

    /** Applies an already computed (and persisted) distance. */
    fun applyDistance(meters: Float) {
        distanceMeters = PicoPreferences.clampDistance(meters)
    }

    /** Applies an already computed (and persisted) scale. */
    fun applyScale(value: Float) {
        scale = PicoPreferences.clampScale(value)
    }

    fun setShowHud(show: Boolean) {
        showHud = show
    }

    private fun normaliseAspect(aspect: Float): Float =
        if (aspect.isFinite() && aspect > 0f) aspect else DEFAULT_ASPECT_RATIO
}
