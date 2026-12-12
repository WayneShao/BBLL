package com.xx.blbl.pico

import android.content.Context
import android.graphics.Color
import android.graphics.SurfaceTexture
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.AnchorComponent
import com.pico.spatial.core.ecs.AnchorEntity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.anchor.AnchorTarget
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.content.SpatialViewAttachments
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Content of the PICO follow stage declared by [PicoRuntime.onApplicationCreate].
 *
 * The stage is a camera-anchored panel in front of the viewer. The shared TV
 * player renders into the panel's [TextureView]; a compact overlay provides the
 * remote/touch controls (play-pause, ±10 s, distance, scale, reset, exit).
 *
 * The anchor entity is created once per stage composition. Later distance and
 * scale changes only mutate the existing components, so the panel can never be
 * attached twice.
 */
@Composable
fun PicoFollowStageContent() {
    val bridge = PicoFollowBridge.instance
    val context = LocalContext.current.applicationContext
    val panelSizePx = remember(context) { computePanelSizePx(context) }
    val entities = remember { PicoFollowStageEntities() }
    val panel = remember(context) {
        PicoFollowPanelState(
            context = context,
            bridge = bridge,
            onGeometryChanged = entities::sync,
        ).also { it.refresh() }
    }

    DisposableEffect(Unit) {
        onDispose { bridge.onStageDisposed() }
    }

    SpatialView(
        modifier = Modifier,
        update = { _, _ ->
            // Runs inside the spatial composition; syncing here keeps the panel
            // in place even if a HUD press only updated the state.
            entities.sync(panel.distance, panel.scale)
        },
        attachments = {
            AttachmentPanel(
                id = PANEL_ID,
                size = panelSizePx,
            ) {
                FollowPanelHost(panel, panelSizePx)
            }
        },
        initial = { content, attachments ->
            runCatching {
                entities.install(content, attachments)
            }
        },
    )
}

/**
 * Owns the anchor entity and its components for the lifetime of one stage
 * composition. [install] is suspended on the spatial session, [sync] is safe to
 * call from both the composition and the HUD click handlers.
 */
private class PicoFollowStageEntities {
    private val anchor = AnchorEntity(AnchorTarget.createCameraTarget())
    private var anchorComponent: AnchorComponent? = null
    private var transform: TransformComponent? = null
    private var installed = false
    private var distance = PicoPreferences.DEFAULT_DISTANCE_METERS
    private var scale = PicoPreferences.DEFAULT_SCALE

    suspend fun install(content: SpatialViewContent, attachments: SpatialViewAttachments) {
        if (installed) return
        val panelEntity = attachments.entity(PANEL_ID) ?: return

        val components = anchor.components
        anchorComponent = if (components.has(AnchorComponent::class.java)) {
            components.get(AnchorComponent::class.java)
        } else {
            AnchorComponent(
                AnchorTarget.createCameraTarget(),
                AnchorComponent.TrackingMode.CONTINUOUS,
            ).also { components.set(AnchorComponent::class.java, it) }
        }
        transform = if (components.has(TransformComponent::class.java)) {
            components.get(TransformComponent::class.java)
        } else {
            TransformComponent(Vector3.ZERO, Quat.identity(), Vector3.ONE)
                .also { components.set(TransformComponent::class.java, it) }
        }

        if (!anchor.isParent(panelEntity)) {
            anchor.addChild(panelEntity)
        }
        content.addEntity(anchor)
        installed = true
        applyGeometry()
    }

    /** Applies a new distance/scale pair to the already installed anchor. */
    fun sync(distanceMeters: Float, scaleValue: Float) {
        distance = distanceMeters
        scale = scaleValue
        applyGeometry()
    }

    private fun applyGeometry() {
        anchorComponent?.let { component ->
            component.trackingMode = AnchorComponent.TrackingMode.CONTINUOUS
            component.positionOffset = Vector3(0f, 0f, -distance)
        }
        transform?.let { component ->
            component.scaleVector = Vector3(scale, scale, scale)
        }
    }
}

/**
 * Composes the Android panel view that owns the [TextureView]. The `layout`
 * modifier forces the view to fill the attachment panel, because the spatial
 * Compose build deliberately ships without `androidx.compose.foundation.layout`.
 */
@Composable
private fun FollowPanelHost(panel: PicoFollowPanelState, panelSizePx: IntSize) {
    // The playback state lives in the shared player, so poll it instead of
    // assuming the stage knows when the user paused on the 2D surface.
    LaunchedEffect(panel) {
        while (true) {
            panel.refresh()
            delay(500L)
        }
    }

    // Auto-hide HUD controls after a period of inactivity, matching the 2D
    // player overlay. Every tap or button press bumps hudInteractionToken to
    // cancel the previous timer and restart the countdown.
    LaunchedEffect(panel.hudVisible, panel.hudInteractionToken) {
        if (panel.hudVisible) {
            val token = panel.hudInteractionToken
            delay(HUD_AUTO_HIDE_MS)
            panel.onAutoHideTimeout(token)
        }
    }

    val ui = PicoPanelUi(
        title = panel.title,
        playing = panel.playing,
        distanceMeters = panel.distance,
        scale = panel.scale,
        hudVisible = panel.hudEnabled && panel.hudVisible,
        videoAspectRatio = panel.videoAspectRatio,
    )
    AndroidView(
        modifier = Modifier.layout { measurable, constraints ->
            val width = if (constraints.hasBoundedWidth) constraints.maxWidth else panelSizePx.width
            val height = if (constraints.hasBoundedHeight) constraints.maxHeight else panelSizePx.height
            val placeable = measurable.measure(Constraints.fixed(width, height))
            layout(width, height) { placeable.place(0, 0) }
        },
        factory = { context -> PicoFollowPanelView(context, panel).also { it.render(ui) } },
        update = { view -> view.render(ui) },
    )
}

/** Immutable snapshot the Android panel renders from. */
private data class PicoPanelUi(
    val title: String,
    val playing: Boolean,
    val distanceMeters: Float,
    val scale: Float,
    val hudVisible: Boolean,
    val videoAspectRatio: Float,
)

/**
 * Fits a video with [videoAspectRatio] (width / height) inside a container of
 * [containerWidth] x [containerHeight] using fit-center without distortion.
 */
internal fun fitVideoAspectSize(
    containerWidth: Int,
    containerHeight: Int,
    videoAspectRatio: Float,
): Pair<Int, Int> {
    if (containerWidth <= 0 || containerHeight <= 0) {
        return containerWidth.coerceAtLeast(0) to containerHeight.coerceAtLeast(0)
    }
    val ratio = if (videoAspectRatio.isFinite() && videoAspectRatio > 0f) {
        videoAspectRatio
    } else {
        PicoFollowHost.DEFAULT_VIDEO_ASPECT_RATIO
    }
    val containerRatio = containerWidth.toFloat() / containerHeight.toFloat()
    return if (containerRatio > ratio) {
        val fittedWidth = kotlin.math.round(containerHeight * ratio).toInt().coerceIn(1, containerWidth)
        fittedWidth to containerHeight
    } else {
        val fittedHeight = kotlin.math.round(containerWidth / ratio).toInt().coerceIn(1, containerHeight)
        containerWidth to fittedHeight
    }
}

/**
 * Pure visibility & auto-hide timer state for the follow-screen HUD overlay.
 *
 * The HUD starts hidden so the spatial video opens clean. Tapping the video
 * toggles visibility; every interaction bumps [interactionToken] so an older
 * auto-hide timer cannot dismiss a freshly interacted overlay.
 */
internal class PicoHudVisibilityState(enabled: Boolean = true) {
    var enabled: Boolean = enabled
        private set
    var visible: Boolean = false
        private set
    var interactionToken: Int = 0
        private set

    fun setEnabled(newEnabled: Boolean) {
        enabled = newEnabled
        if (!newEnabled) {
            visible = false
        }
    }

    fun show() {
        if (!enabled) return
        visible = true
        interactionToken += 1
    }

    fun hide() {
        visible = false
    }

    fun toggle() {
        if (!enabled) return
        if (visible) hide() else show()
    }

    fun onInteraction() {
        if (visible) {
            interactionToken += 1
        }
    }

    fun onAutoHideTimeout(expectedToken: Int) {
        if (visible && interactionToken == expectedToken) {
            visible = false
        }
    }
}

/**
 * Compose-observable mirror of [PicoFollowBridge] plus the panel-local HUD
 * visibility. Every mutation persists through [PicoPreferences] so the next
 * stage opens with the same ergonomics.
 */
private class PicoFollowPanelState(
    private val context: Context,
    private val bridge: PicoFollowBridge,
    private val onGeometryChanged: (Float, Float) -> Unit,
) {
    private val hudController = PicoHudVisibilityState(enabled = bridge.showHud)

    var distance by mutableStateOf(bridge.distanceMeters)
        private set
    var scale by mutableStateOf(bridge.scale)
        private set
    var title by mutableStateOf(bridge.title)
        private set
    var playing by mutableStateOf(bridge.playing)
        private set
    var videoAspectRatio by mutableStateOf(bridge.aspectRatio)
        private set
    var hudEnabled by mutableStateOf(hudController.enabled)
        private set
    var hudVisible by mutableStateOf(hudController.visible)
        private set
    var hudInteractionToken by mutableStateOf(hudController.interactionToken)
        private set

    private fun syncHudState() {
        hudEnabled = hudController.enabled
        hudVisible = hudController.visible
        hudInteractionToken = hudController.interactionToken
    }

    fun refresh() {
        bridge.refreshFromHost()
        title = bridge.title
        playing = bridge.playing
        if (videoAspectRatio != bridge.aspectRatio) videoAspectRatio = bridge.aspectRatio
        if (distance != bridge.distanceMeters) distance = bridge.distanceMeters
        if (scale != bridge.scale) scale = bridge.scale
    }

    fun togglePlayPause() {
        bridge.togglePlayPause()
        title = bridge.title
        playing = bridge.playing
        bumpHudTimeout()
    }

    fun seekBy(deltaMs: Long) {
        bridge.seekByMs(deltaMs)
        title = bridge.title
        playing = bridge.playing
        bumpHudTimeout()
    }

    fun stepDistance(direction: Int) {
        distance = PicoPreferences.nextDistance(distance, direction)
        PicoPreferences.setDistanceMeters(context, distance)
        bridge.applyDistance(distance)
        onGeometryChanged(distance, scale)
        bumpHudTimeout()
    }

    fun stepScale(direction: Int) {
        scale = PicoPreferences.nextScale(scale, direction)
        PicoPreferences.setScale(context, scale)
        bridge.applyScale(scale)
        onGeometryChanged(distance, scale)
        bumpHudTimeout()
    }

    fun reset() {
        PicoPreferences.reset(context)
        distance = PicoPreferences.distanceMeters(context)
        scale = PicoPreferences.scale(context)
        val enabled = PicoPreferences.showHudControls(context)
        hudController.setEnabled(enabled)
        if (enabled) hudController.onInteraction()
        syncHudState()
        bridge.applyDistance(distance)
        bridge.applyScale(scale)
        bridge.setShowHud(enabled)
        onGeometryChanged(distance, scale)
    }

    fun toggleHud() {
        hudController.toggle()
        syncHudState()
    }

    fun bumpHudTimeout() {
        hudController.onInteraction()
        syncHudState()
    }

    fun onAutoHideTimeout(expectedToken: Int) {
        hudController.onAutoHideTimeout(expectedToken)
        syncHudState()
    }

    fun exit() {
        PicoRuntime.closeFollowStage(context)
    }
}

/**
 * Panel rendered inside the spatial attachment: the external [TextureView] the
 * shared player draws into plus the semi-transparent HUD. Using plain Android
 * views keeps the panel independent of the spatial Compose layout subset.
 */
private class PicoFollowPanelView(
    context: Context,
    private val state: PicoFollowPanelState,
) : FrameLayout(context) {

    private val textureView = TextureView(context)
    private val hud = LinearLayout(context)
    private val titleView = TextView(context)
    private val distanceView = valueView()
    private val scaleView = valueView()
    private val playView = actionView("播放") { state.togglePlayPause() }
    private var currentVideoAspectRatio: Float = PicoFollowHost.DEFAULT_VIDEO_ASPECT_RATIO

    init {
        setBackgroundColor(Color.BLACK)
        setOnClickListener { state.toggleHud() }

        textureView.layoutParams = LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
            Gravity.CENTER,
        )
        textureView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(
                surface: SurfaceTexture,
                width: Int,
                height: Int,
            ) {
                PicoFollowBridge.instance.onStageTextureAvailable(textureView)
            }

            override fun onSurfaceTextureSizeChanged(
                surface: SurfaceTexture,
                width: Int,
                height: Int,
            ) = Unit

            override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                PicoFollowBridge.instance.onStageTextureDestroyed()
                return true
            }

            override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
        }
        textureView.setOnClickListener { state.toggleHud() }
        addView(textureView)
        if (textureView.isAvailable) {
            PicoFollowBridge.instance.onStageTextureAvailable(textureView)
        }

        hud.orientation = LinearLayout.VERTICAL
        hud.gravity = Gravity.BOTTOM
        hud.setBackgroundColor(HUD_BACKGROUND)
        hud.setPadding(dp(10), dp(6), dp(10), dp(6))
        hud.isClickable = true
        hud.setOnClickListener { state.bumpHudTimeout() }
        hud.layoutParams = LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM,
        )
        buildHud()
        addView(hud)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        applyVideoAspectBounds(w, h)
    }

    fun render(ui: PicoPanelUi) {
        hud.visibility = if (ui.hudVisible) View.VISIBLE else View.GONE
        titleView.text = ui.title.ifBlank { FOLLOW_TITLE_FALLBACK }
        playView.text = if (ui.playing) "暂停" else "播放"
        distanceView.text = String.format(Locale.US, "距离 %.2f m", ui.distanceMeters)
        scaleView.text = String.format(Locale.US, "大小 %.2fx", ui.scale)
        if (ui.videoAspectRatio.isFinite() && ui.videoAspectRatio > 0f &&
            kotlin.math.abs(ui.videoAspectRatio - currentVideoAspectRatio) > 0.005f
        ) {
            currentVideoAspectRatio = ui.videoAspectRatio
            applyVideoAspectBounds(width, height)
        }
    }

    private fun applyVideoAspectBounds(containerWidth: Int, containerHeight: Int) {
        if (containerWidth <= 0 || containerHeight <= 0) return
        val (fittedW, fittedH) = fitVideoAspectSize(containerWidth, containerHeight, currentVideoAspectRatio)
        val lp = (textureView.layoutParams as? LayoutParams)
            ?: LayoutParams(fittedW, fittedH, Gravity.CENTER)
        if (lp.width != fittedW || lp.height != fittedH || lp.gravity != Gravity.CENTER) {
            lp.width = fittedW
            lp.height = fittedH
            lp.gravity = Gravity.CENTER
            textureView.layoutParams = lp
        }
    }

    private fun buildHud() {
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        titleView.setTextColor(Color.WHITE)
        titleView.isSingleLine = true
        titleView.ellipsize = TextUtils.TruncateAt.MIDDLE
        titleView.setPadding(dp(2), 0, dp(2), dp(4))
        hud.addView(titleView)

        hud.addView(
            row(
                playView,
                actionView("-10s") { state.seekBy(-10_000L) },
                actionView("+10s") { state.seekBy(10_000L) },
            ),
        )
        hud.addView(
            row(
                actionView("距离-") { state.stepDistance(-1) },
                distanceView,
                actionView("距离+") { state.stepDistance(1) },
            ),
        )
        hud.addView(
            row(
                actionView("大小-") { state.stepScale(-1) },
                scaleView,
                actionView("大小+") { state.stepScale(1) },
            ),
        )
        hud.addView(
            row(
                actionView("恢复默认") { state.reset() },
                actionView("退出随身屏") { state.exit() },
            ),
        )
    }

    private fun row(vararg views: View): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            views.forEach {
                addView(it, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            }
        }

    private fun actionView(label: String, onClick: () -> Unit): TextView =
        TextView(context).apply {
            text = label
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            isFocusable = true
            isFocusableInTouchMode = false
            setPadding(dp(4), dp(5), dp(4), dp(5))
            background = focusableBackground()
            setOnClickListener { onClick() }
        }

    private fun valueView(): TextView =
        TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(5), dp(4), dp(5))
        }

    private fun focusableBackground(): StateListDrawable = StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_focused), rounded(FOCUS_COLOR))
        addState(intArrayOf(android.R.attr.state_pressed), rounded(PRESS_COLOR))
        addState(intArrayOf(), rounded(REST_COLOR))
    }

    private fun rounded(color: Int): GradientDrawable = GradientDrawable().apply {
        cornerRadius = dp(6).toFloat()
        setColor(color)
        setStroke(dp(1), STROKE_COLOR)
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private companion object {
        const val HUD_BACKGROUND = 0xB3000000.toInt()
        const val REST_COLOR = 0x66000000
        const val FOCUS_COLOR = 0xE642A5F5.toInt()
        const val PRESS_COLOR = 0xE61E88E5.toInt()
        const val STROKE_COLOR = 0x88FFFFFF.toInt()
    }
}

private fun computePanelSizePx(context: Context): IntSize {
    val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
    val rawWidth = (PicoPreferences.BASE_PANEL_WIDTH_DP * density).toInt()
    val rawHeight = (PicoPreferences.BASE_PANEL_HEIGHT_DP * density).toInt()
    val scaleDown = minOf(1f, MAX_PANEL_SURFACE_PX.toFloat() / maxOf(rawWidth, rawHeight).coerceAtLeast(1))
    return IntSize(
        width = (rawWidth * scaleDown).toInt().coerceAtLeast(PicoPreferences.BASE_PANEL_WIDTH_DP),
        height = (rawHeight * scaleDown).toInt().coerceAtLeast(PicoPreferences.BASE_PANEL_HEIGHT_DP),
    )
}

private const val PANEL_ID = "bbll_follow_panel"
private const val MAX_PANEL_SURFACE_PX = 3200
private const val FOLLOW_TITLE_FALLBACK = "随身屏"
internal const val HUD_AUTO_HIDE_MS = 4_000L
