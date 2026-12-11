package com.xx.blbl.pico

import android.app.Activity
import android.app.Application
import android.content.Context
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import com.pico.spatial.ui.foundation.dsl.Stage
import com.pico.spatial.ui.foundation.dsl.launch
import com.pico.spatial.ui.platform.containers.OpenStageResult
import com.pico.spatial.ui.platform.containers.StageStyle
import com.pico.spatial.ui.platform.containers.closeStage
import com.pico.spatial.ui.platform.containers.openStage
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch as launchCoroutine

/**
 * Entry point for the PICO Space Pro follow-screen variant.
 *
 * The class keeps the shared TV tree untouched: the TV player reports its
 * lifecycle and playback seam here, and everything spatial (stage
 * registration, the follow stage, the shared TextureView) stays inside this
 * module.
 *
 * Every member is safe to call from a device that does not run the PICO
 * Spatial runtime; failures are contained in [runCatching] and logged.
 */
object PicoRuntime {
    /**
     * Manifest-bound default native 2D window container id on `MainActivity`
     * (`pico.spatial.windowcontainer.id` in `app/src/pico/AndroidManifest.xml`).
     */
    const val MAIN_WINDOW_CONTAINER_ID = "bbll_main_window"

    /** Id of the spatial stage declared by [onApplicationCreate]. */
    const val FOLLOW_STAGE_ID = "bbll_follow_stage"

    /** Tag of the injected "随身屏" button, also used by tests/verification. */
    const val FOLLOW_BUTTON_TAG = "bbll_pico_follow_btn"

    private const val TAG = "PicoRuntime"
    private const val BOTTOM_CONTROLLER_ID = "view_bottom_controller"
    private const val FOLLOW_BUTTON_TEXT = "随身屏"

    private val stageRegistered = AtomicBoolean(false)

    private val mainScope: CoroutineScope by lazy {
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    }

    private var appContext: Context? = null

    /** Auto-enter is requested at most once per player session. */
    private var autoEnterRequested = false

    /**
     * Registers the spatial stage. Must run from `Application.onCreate`.
     * Idempotent: repeated calls (configuration changes, multiple
     * initialisers) register the stage exactly once.
     */
    @JvmStatic
    fun onApplicationCreate(app: Application) {
        appContext = app.applicationContext
        if (!stageRegistered.compareAndSet(false, true)) return
        runCatching {
            app.launch {
                Stage(id = FOLLOW_STAGE_ID) {
                    PicoFollowStageContent()
                }
            }
        }.onFailure { error ->
            Log.e(TAG, "Unable to register the PICO follow stage", error)
        }
    }

    /**
     * Binds the running TV player to the follow stage and installs the
     * "随身屏" entry point next to the player controls.
     *
     * [rootView] is the TV player root; the button is injected into
     * `view_bottom_controller` when that container exists. A null [host] still
     * installs the button so the 2D UI keeps working.
     */
    @JvmStatic
    fun attachPlayer(activity: Activity, rootView: View?, host: PicoFollowHost?) {
        appContext = activity.applicationContext
        val bridge = PicoFollowBridge.instance
        bridge.onHostForegroundChanged(true)
        bridge.syncPreferences(activity)
        bridge.attachHost(host)

        installFollowButton(activity, rootView) {
            if (PicoFollowBridge.instance.followActive) {
                closeFollowStage(activity)
            } else {
                openFollowStage(activity)
            }
        }

        maybeAutoEnter(activity, host)
    }

    /**
     * Releases the player binding. The injected button is removed so a later
     * player screen can install a fresh one.
     */
    @JvmStatic
    fun detachPlayer(activity: Activity?, playerRoot: View?) {
        removeFollowButton(playerRoot)
        val bridge = PicoFollowBridge.instance
        if (bridge.followActive || bridge.followTransitioning) {
            activity?.let { closeFollowStage(it) }
        }
        bridge.detachHost()
        autoEnterRequested = false
    }

    /**
     * Returns true when the 2D activity may stop without pausing playback
     * because the follow stage owns the video surface.
     */
    @JvmStatic
    fun keepPlaybackAliveOnStop(activity: Activity?): Boolean {
        val bridge = PicoFollowBridge.instance
        bridge.expireTransitionIfNeeded()
        return bridge.shouldKeepHostAlive
    }

    /** The TV player activity became visible again. */
    @JvmStatic
    fun onPlayerHostStarted(activity: Activity?) {
        val bridge = PicoFollowBridge.instance
        bridge.onHostForegroundChanged(true)
        bridge.refreshFromHost()
        // The player view (and its DecorView) is recreated on every start, so a
        // stage that stayed open must grab the fresh surface again.
        bridge.reattachStageTextureIfActive()
    }

    /**
     * The TV player activity went to the background. Playback is not touched
     * here: the ghost playback guard runs when the stage surface is destroyed
     * while the host is still backgrounded.
     */
    @JvmStatic
    fun onPlayerHostStopped(activity: Activity?) {
        PicoFollowBridge.instance.onHostForegroundChanged(false)
    }

    /**
     * Opens the follow stage. Returns false when a transition is already
     * pending or the navigation could not be started.
     */
    @JvmStatic
    fun openFollowStage(context: Context?): Boolean {
        val target = (context ?: appContext) ?: return false
        val application = target.applicationContext
        val bridge = PicoFollowBridge.instance
        bridge.syncPreferences(application)
        if (bridge.followActive) return true
        if (!bridge.requestEnter()) return false

        mainScope.launchCoroutine {
            runCatching {
                target.openStage(id = FOLLOW_STAGE_ID, style = StageStyle.Automatic)
            }.onSuccess { result ->
                if (result !is OpenStageResult.Allowed) {
                    Log.w(TAG, "openStage($FOLLOW_STAGE_ID) rejected: $result")
                    bridge.clearTransition()
                }
            }.onFailure { error ->
                Log.e(TAG, "openStage($FOLLOW_STAGE_ID) failed", error)
                bridge.clearTransition()
            }
        }
        return true
    }

    /** Closes the follow stage and hands rendering back to the 2D player. */
    @JvmStatic
    fun closeFollowStage(context: Context?) {
        val target = (context ?: appContext)?.applicationContext ?: return
        val bridge = PicoFollowBridge.instance
        if (!bridge.requestExit()) return
        mainScope.launchCoroutine {
            runCatching {
                closeStage()
            }.onFailure { error ->
                Log.e(TAG, "closeStage($FOLLOW_STAGE_ID) failed", error)
                bridge.clearTransition()
            }
        }
    }

    private fun maybeAutoEnter(activity: Activity, host: PicoFollowHost?) {
        if (host == null || autoEnterRequested) return
        if (!PicoPreferences.isFollowEnabled(activity)) return
        if (!PicoPreferences.isAutoEnterFollow(activity)) return
        autoEnterRequested = true
        openFollowStage(activity)
    }

    // ---------------------------------------------------------------------
    // Button injection
    // ---------------------------------------------------------------------

    private fun installFollowButton(activity: Activity, rootView: View?, onClick: () -> Unit) {
        val container = resolveBottomController(rootView) ?: return
        val existing = container.findViewWithTag<View>(FOLLOW_BUTTON_TAG)
        if (existing != null) {
            existing.setOnClickListener { onClick() }
            return
        }
        val button = Button(activity).apply {
            text = FOLLOW_BUTTON_TEXT
            tag = FOLLOW_BUTTON_TAG
            contentDescription = "在 PICO 空间屏中继续播放"
            isFocusable = true
            isFocusableInTouchMode = false
            setOnClickListener { onClick() }
        }
        container.addView(button)
    }

    private fun removeFollowButton(rootView: View?) {
        val container = resolveBottomController(rootView) ?: return
        container.findViewWithTag<View>(FOLLOW_BUTTON_TAG)?.let(container::removeView)
    }

    private fun resolveBottomController(rootView: View?): ViewGroup? {
        val root = rootView ?: return null
        val context = root.context
        val id = context.resources.getIdentifier(BOTTOM_CONTROLLER_ID, "id", context.packageName)
        if (id == 0) return null
        return root.findViewById<View>(id) as? ViewGroup
    }
}
