package com.xx.blbl.pico

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.pico.spatial.ui.foundation.dsl.Stage
import com.pico.spatial.ui.foundation.dsl.launch
import com.pico.spatial.ui.platform.containers.OpenStageResult
import com.pico.spatial.ui.platform.containers.StageStyle
import com.pico.spatial.ui.platform.containers.closeStage
import com.pico.spatial.ui.platform.containers.minimizeWindowContainer
import com.pico.spatial.ui.platform.containers.openStage
import com.pico.spatial.ui.platform.containers.restoreWindowContainer
import java.lang.ref.WeakReference
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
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

    /** Tag of the injected follow-screen icon button, also used by tests/verification. */
    const val FOLLOW_BUTTON_TAG = "bbll_pico_follow_btn"

    /** Tag of the 2D placeholder shown while video is routed to the follow stage. */
    const val FOLLOW_PLACEHOLDER_TAG = "bbll_pico_follow_placeholder"

    private const val TAG = "PicoRuntime"
    private const val BOTTOM_CONTROLLER_ID = "view_bottom_controller"
    private const val CLOSE_BUTTON_ID = "button_close"
    private const val CELL_BACKGROUND_DRAWABLE = "cell_background"
    private const val PX100_DIMEN = "px100"
    private const val PX22_DIMEN = "px22"

    private val stageRegistered = AtomicBoolean(false)

    private val mainScope: CoroutineScope by lazy {
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    }

    private var appContext: Context? = null

    private var hostActivityRef: WeakReference<Activity>? = null

    private var restoreMainWindowJob: Job? = null

    /** Auto-enter is requested at most once per player session. */
    private var autoEnterRequested = false

    /** True while we have minimized the 2D main window for the follow stage. */
    @Volatile
    private var mainWindowMinimized = false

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
        hostActivityRef = WeakReference(activity)
        val bridge = PicoFollowBridge.instance
        bridge.onHostForegroundChanged(true)
        bridge.syncPreferences(activity)
        bridge.attachHost(host)

        installFollowButton(activity, rootView) {
            if (PicoFollowBridge.instance.followActive) {
                closeFollowStage(activity)
            } else {
                openFollowStage(activity, autoEntered = false)
            }
        }
        suppressVideoCanvasHover(activity, rootView)
        val placeholder = installFollowPlaceholder(activity, rootView) {
            closeFollowStage(activity)
        }
        bridge.onFollowActiveListener = { active ->
            placeholder?.post {
                placeholder.visibility = if (active) View.VISIBLE else View.GONE
            }
            if (active) {
                if (!mainWindowMinimized) {
                    mainScope.launchCoroutine { minimizeMainWindow(activity) }
                }
            } else {
                if (bridge.consumeAutoEnteredForExit()) {
                    bridge.requestHostExitToList()
                }
                val restoreTarget = appContext ?: activity
                if (mainWindowMinimized || !bridge.hostInForeground) {
                    scheduleRestoreMainWindow(restoreTarget)
                }
            }
        }
        placeholder?.visibility = if (bridge.followActive) View.VISIBLE else View.GONE

        maybeAutoEnter(activity, host)
    }

    /**
     * Releases the player binding. The injected button is removed so a later
     * player screen can install a fresh one.
     */
    @JvmStatic
    fun detachPlayer(activity: Activity?, playerRoot: View?) {
        val bridge = PicoFollowBridge.instance
        bridge.onFollowActiveListener = null
        // The player is already leaving; clear auto-entered so closing the stage
        // does not fire a second exitPlayerToList() on the host activity.
        bridge.markAutoEntered(false)
        removeFollowButton(playerRoot)
        removeFollowPlaceholder(playerRoot)
        val restoreTarget = appContext ?: activity
        if (bridge.followActive || bridge.followTransitioning) {
            closeFollowStage(restoreTarget)
        } else if (mainWindowMinimized && restoreTarget != null) {
            scheduleRestoreMainWindow(restoreTarget)
        }
        if (hostActivityRef?.get() === activity) {
            hostActivityRef = null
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
        if (activity != null) {
            hostActivityRef = WeakReference(activity)
        }
        // The 2D host activity actually reached onStart(), confirming the main
        // window container is visible again.
        mainWindowMinimized = false
        restoreMainWindowJob?.cancel()
        restoreMainWindowJob = null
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
    fun openFollowStage(context: Context?): Boolean = openFollowStage(context, autoEntered = false)

    @JvmStatic
    fun openFollowStage(context: Context?, autoEntered: Boolean): Boolean {
        val target = (context ?: appContext) ?: return false
        val application = target.applicationContext
        val bridge = PicoFollowBridge.instance
        bridge.syncPreferences(application)
        if (bridge.followActive) return true
        if (!bridge.requestEnter()) return false
        bridge.markAutoEntered(autoEntered)

        mainScope.launchCoroutine {
            runCatching {
                target.openStage(id = FOLLOW_STAGE_ID, style = StageStyle.Automatic)
            }.onSuccess { result ->
                if (result is OpenStageResult.Allowed) {
                    minimizeMainWindow(target)
                } else {
                    Log.w(TAG, "openStage($FOLLOW_STAGE_ID) rejected: $result")
                    bridge.markAutoEntered(false)
                    bridge.clearTransition()
                }
            }.onFailure { error ->
                Log.e(TAG, "openStage($FOLLOW_STAGE_ID) failed", error)
                bridge.markAutoEntered(false)
                bridge.clearTransition()
            }
        }
        return true
    }

    /** Closes the follow stage and hands rendering back to the 2D player or video list. */
    @JvmStatic
    fun closeFollowStage(context: Context?) {
        val target = (appContext ?: context) ?: return
        val stageContext = context ?: target
        val bridge = PicoFollowBridge.instance
        if (bridge.consumeAutoEnteredForExit()) {
            bridge.requestHostExitToList()
        }
        val startedExit = bridge.requestExit()
        mainScope.launchCoroutine {
            // PICO Spatial SDK enforces an open Stage inside restoreWindowContainer()
            // ("There is no stage open" otherwise). Restore bbll_main_window FIRST while
            // bbll_follow_stage is still open, wait briefly for PICO WM to commit the
            // visibility change, and only then invoke closeStage().
            restoreBeforeClosingStage(target, stageContext)
            if (startedExit) {
                runCatching {
                    closeStage()
                }.onFailure { error ->
                    Log.e(TAG, "closeStage($FOLLOW_STAGE_ID) failed", error)
                    bridge.clearTransition()
                }
            }
        }
    }

    private suspend fun restoreBeforeClosingStage(appTarget: Context, stageContext: Context) {
        restoreMainWindowJob?.cancel()
        restoreMainWindowJob = null
        val restored = attemptRestoreMainWindow(appTarget, "pre-close-stage")
        if (restored) {
            delay(150L)
        } else {
            // Fallback while the Stage activity is still foregrounded so Android 16 BAL permits it.
            bringHostActivityToFront(stageContext)
            delay(100L)
        }
    }

    private suspend fun minimizeMainWindow(context: Context) {
        restoreMainWindowJob?.cancel()
        restoreMainWindowJob = null
        val target = appContext ?: context
        runCatching {
            val minimized = target.minimizeWindowContainer(id = MAIN_WINDOW_CONTAINER_ID)
            if (minimized) {
                mainWindowMinimized = true
                Log.d(TAG, "Minimized main window container ($MAIN_WINDOW_CONTAINER_ID)")
            } else {
                Log.w(TAG, "minimizeWindowContainer($MAIN_WINDOW_CONTAINER_ID) returned false")
            }
        }.onFailure { error ->
            Log.w(TAG, "minimizeWindowContainer($MAIN_WINDOW_CONTAINER_ID) failed", error)
        }
    }

    /**
     * Restores the minimized 2D main window container after closing the Follow
     * Stage. PICO OS closes Full Space stages asynchronously, so an immediate
     * restore can be dropped during the transition; keep [mainWindowMinimized]
     * set until [onPlayerHostStarted] actually runs, retry after the stage
     * finishes closing, and fall back to reordering the existing MainActivity
     * to the front if it still has not returned to the foreground.
     */
    private fun scheduleRestoreMainWindow(context: Context) {
        val target = appContext ?: context
        restoreMainWindowJob?.cancel()
        restoreMainWindowJob = mainScope.launchCoroutine {
            attemptRestoreMainWindow(target, "immediate")
            delay(180L)
            if (!PicoFollowBridge.instance.hostInForeground && mainWindowMinimized) {
                attemptRestoreMainWindow(target, "post-close-180ms")
            }
            delay(320L)
            if (!PicoFollowBridge.instance.hostInForeground && mainWindowMinimized) {
                attemptRestoreMainWindow(target, "post-close-500ms")
                if (!PicoFollowBridge.instance.hostInForeground) {
                    bringHostActivityToFront(target)
                }
                mainWindowMinimized = false
            }
        }
    }

    private suspend fun attemptRestoreMainWindow(context: Context, stage: String): Boolean {
        return runCatching {
            val restored = context.restoreWindowContainer(id = MAIN_WINDOW_CONTAINER_ID)
            Log.d(TAG, "restoreWindowContainer($MAIN_WINDOW_CONTAINER_ID, $stage) -> $restored")
            restored
        }.onFailure { error ->
            Log.w(TAG, "restoreWindowContainer($MAIN_WINDOW_CONTAINER_ID, $stage) failed", error)
        }.getOrDefault(false)
    }

    private fun bringHostActivityToFront(context: Context) {
        runCatching {
            val hostClass = hostActivityRef?.get()?.javaClass
                ?: runCatching { Class.forName("com.xx.blbl.ui.MainActivity") }.getOrNull()
                ?: return
            val intent = Intent(context, hostClass).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_REORDER_TO_FRONT,
                )
            }
            context.startActivity(intent)
            Log.d(TAG, "Brought host activity back to front via REORDER_TO_FRONT")
        }.onFailure { error ->
            Log.w(TAG, "Unable to bring host activity back to front", error)
        }
    }

    private fun maybeAutoEnter(activity: Activity, host: PicoFollowHost?) {
        if (host == null || autoEnterRequested) return
        if (!PicoPreferences.isFollowEnabled(activity)) return
        if (!PicoPreferences.isAutoEnterFollow(activity)) return
        autoEnterRequested = true
        openFollowStage(activity, autoEntered = true)
    }

    /**
     * Suppresses eye-gaze hover churn on the large 2D video surface container
     * without blocking click/pinch interactions. On PICO OS, gaze hover over a
     * 2560x1440 video canvas triggers the 2D spatial hover pass and saturates
     * the 2D compositor thread.
     */
    private fun suppressVideoCanvasHover(activity: Activity, rootView: View?) {
        val root = rootView ?: return
        runCatching {
            val res = activity.resources
            val pkg = activity.packageName
            for (name in listOf("player_view", "exo_content_frame")) {
                val id = res.getIdentifier(name, "id", pkg)
                if (id == 0) continue
                root.findViewById<View>(id)?.setOnHoverListener { _, _ -> true }
            }
        }.onFailure { error ->
            Log.d(TAG, "Skipping video canvas hover suppression", error)
        }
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
        val closeButton = resolveCloseButton(container)
        val res = activity.resources
        val density = res.displayMetrics.density.coerceAtLeast(1f)
        val fallbackSize = resolveDimenPx(activity, PX100_DIMEN, (50f * density).toInt())
        val fallbackPadding = resolveDimenPx(activity, PX22_DIMEN, (11f * density).toInt())

        val button = ImageView(activity).apply {
            tag = FOLLOW_BUTTON_TAG
            contentDescription = "在 PICO 随身屏中播放"
            setImageResource(R.drawable.ic_pico_follow_screen)
            scaleType = ImageView.ScaleType.FIT_CENTER
            isFocusable = true
            isFocusableInTouchMode = false
            isClickable = true
            if (closeButton != null) {
                setPadding(
                    closeButton.paddingLeft,
                    closeButton.paddingTop,
                    closeButton.paddingRight,
                    closeButton.paddingBottom,
                )
                val bgCopy = closeButton.background?.constantState?.newDrawable(res)?.mutate()
                if (bgCopy != null) {
                    background = bgCopy
                } else {
                    applyCellBackground(activity, this)
                }
            } else {
                setPadding(fallbackPadding, fallbackPadding, fallbackPadding, fallbackPadding)
                applyCellBackground(activity, this)
            }
            setOnClickListener { onClick() }
        }

        val lp = closeButton?.layoutParams?.let { src ->
            when (src) {
                is ViewGroup.MarginLayoutParams -> ViewGroup.MarginLayoutParams(src.width, src.height).apply {
                    setMargins(src.leftMargin, src.topMargin, src.rightMargin, src.bottomMargin)
                }
                else -> ViewGroup.LayoutParams(src.width, src.height)
            }
        } ?: ViewGroup.LayoutParams(fallbackSize, fallbackSize)

        val insertIndex = if (closeButton != null) container.indexOfChild(closeButton) else -1
        if (insertIndex >= 0) {
            container.addView(button, insertIndex, lp)
        } else {
            container.addView(button, lp)
        }
    }

    private fun removeFollowButton(rootView: View?) {
        val container = resolveBottomController(rootView) ?: return
        container.findViewWithTag<View>(FOLLOW_BUTTON_TAG)?.let(container::removeView)
    }

    private fun installFollowPlaceholder(
        activity: Activity,
        rootView: View?,
        onReturnClick: () -> Unit,
    ): View? {
        val hostGroup = rootView as? ViewGroup ?: return null
        val existing = hostGroup.findViewWithTag<View>(FOLLOW_PLACEHOLDER_TAG)
        if (existing != null) {
            return existing
        }
        val density = activity.resources.displayMetrics.density.coerceAtLeast(1f)
        fun dp(v: Int): Int = (v * density).toInt()

        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(28), dp(22), dp(28), dp(22))
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(0xD916181F.toInt())
                setStroke(dp(1), 0x44FFFFFF)
            }
        }
        card.addView(
            TextView(activity).apply {
                text = "正在 PICO 随身屏中播放"
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                gravity = Gravity.CENTER
            },
        )
        card.addView(
            Button(activity).apply {
                text = "切回 2D 播放"
                isAllCaps = false
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setPadding(dp(20), dp(8), dp(20), dp(8))
                background = GradientDrawable().apply {
                    cornerRadius = dp(8).toFloat()
                    setColor(0xFF2B6CB0.toInt())
                }
                isFocusable = true
                setOnClickListener { onReturnClick() }
            },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(14) },
        )

        val overlay = FrameLayout(activity).apply {
            tag = FOLLOW_PLACEHOLDER_TAG
            setBackgroundColor(0xCC0C0E14.toInt())
            visibility = View.GONE
            addView(
                card,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER,
                ),
            )
        }
        hostGroup.addView(
            overlay,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
        return overlay
    }

    private fun removeFollowPlaceholder(rootView: View?) {
        val hostGroup = rootView as? ViewGroup ?: return
        hostGroup.findViewWithTag<View>(FOLLOW_PLACEHOLDER_TAG)?.let(hostGroup::removeView)
    }

    private fun resolveBottomController(rootView: View?): ViewGroup? {
        val root = rootView ?: return null
        val context = root.context
        val id = context.resources.getIdentifier(BOTTOM_CONTROLLER_ID, "id", context.packageName)
        if (id == 0) return null
        return root.findViewById<View>(id) as? ViewGroup
    }

    private fun resolveCloseButton(container: ViewGroup): View? {
        val context = container.context
        val id = context.resources.getIdentifier(CLOSE_BUTTON_ID, "id", context.packageName)
        if (id == 0) return null
        return container.findViewById(id)
    }

    private fun applyCellBackground(context: Context, view: View) {
        val bgId = context.resources.getIdentifier(CELL_BACKGROUND_DRAWABLE, "drawable", context.packageName)
        if (bgId != 0) {
            view.setBackgroundResource(bgId)
        }
    }

    private fun resolveDimenPx(context: Context, name: String, fallbackPx: Int): Int {
        val id = context.resources.getIdentifier(name, "dimen", context.packageName)
        return if (id != 0) context.resources.getDimensionPixelSize(id) else fallbackPx
    }
}
