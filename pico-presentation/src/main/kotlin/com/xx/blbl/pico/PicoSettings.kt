package com.xx.blbl.pico

import android.app.AlertDialog
import android.content.Context
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale

/**
 * 2D settings entry for the PICO follow screen.
 *
 * The shared TV settings screen calls {@code Presentation.settings(root)} with
 * the about-container root; this object adds a "随身屏设置" button next to the
 * existing entries and opens a remote-friendly dialog. Nothing here touches the
 * spatial runtime, so it is safe to call on the regular 2D player screen.
 */
object PicoSettings {
    private const val TAG = "PicoSettings"
    private const val SETTINGS_BUTTON_TAG = "bbll_pico_settings_btn"
    private const val CONTAINER_ABOUT_ID = "container_about"
    private const val ENTRY_HEIGHT_DP = 54

    @JvmStatic
    fun install(root: View?) {
        val anchor = root ?: return
        runCatching {
            val context = anchor.context
            val containerId = context.resources.getIdentifier(
                CONTAINER_ABOUT_ID,
                "id",
                context.packageName,
            )
            if (containerId == 0) return
            val container = anchor.findViewById<View>(containerId) as? ViewGroup ?: return
            if (container.findViewWithTag<View>(SETTINGS_BUTTON_TAG) != null) return

            val button = Button(context).apply {
                text = "随身屏设置"
                tag = SETTINGS_BUTTON_TAG
                isFocusable = true
                isFocusableInTouchMode = false
                setOnClickListener { show(context) }
            }
            container.addView(
                button,
                0,
                ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(context, ENTRY_HEIGHT_DP)),
            )
        }.onFailure { error ->
            Log.w(TAG, "Unable to install the PICO follow settings entry", error)
        }
    }

    /** Opens the settings dialog. Exposed for verification and direct reuse. */
    @JvmStatic
    fun show(context: Context) {
        PicoFollowBridge.instance.syncPreferences(context)

        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 24), dp(context, 16), dp(context, 24), dp(context, 16))
        }

        val autoEnter = CheckBox(context).apply {
            text = "进入播放页自动打开随身屏"
            isChecked = PicoPreferences.isAutoEnterFollow(context)
            isFocusable = true
            setOnCheckedChangeListener { _, checked ->
                PicoPreferences.setAutoEnterFollow(context, checked)
            }
        }
        content.addView(autoEnter)

        val hud = CheckBox(context).apply {
            text = "显示随身屏控制条（轻点画面切换）"
            isChecked = PicoPreferences.showHudControls(context)
            isFocusable = true
            setOnCheckedChangeListener { _, checked ->
                PicoPreferences.setShowHudControls(context, checked)
                PicoFollowBridge.instance.setShowHud(checked)
            }
        }
        content.addView(hud)

        val distanceLabel = TextView(context).apply {
            textSize = 16f
            gravity = Gravity.CENTER
            minWidth = dp(context, 150)
        }
        content.addView(sectionLabel(context, "观看距离"))
        content.addView(
            stepperRow(
                context,
                distanceLabel,
                onMinus = {
                    PicoPreferences.setDistanceMeters(
                        context,
                        PicoPreferences.nextDistance(PicoPreferences.distanceMeters(context), -1),
                    )
                    PicoFollowBridge.instance.applyDistance(PicoPreferences.distanceMeters(context))
                    renderDistance(context, distanceLabel)
                },
                onPlus = {
                    PicoPreferences.setDistanceMeters(
                        context,
                        PicoPreferences.nextDistance(PicoPreferences.distanceMeters(context), 1),
                    )
                    PicoFollowBridge.instance.applyDistance(PicoPreferences.distanceMeters(context))
                    renderDistance(context, distanceLabel)
                },
            ),
        )
        renderDistance(context, distanceLabel)

        val scaleLabel = TextView(context).apply {
            textSize = 16f
            gravity = Gravity.CENTER
            minWidth = dp(context, 150)
        }
        content.addView(sectionLabel(context, "画面大小"))
        content.addView(
            stepperRow(
                context,
                scaleLabel,
                onMinus = {
                    PicoPreferences.setScale(
                        context,
                        PicoPreferences.nextScale(PicoPreferences.scale(context), -1),
                    )
                    PicoFollowBridge.instance.applyScale(PicoPreferences.scale(context))
                    renderScale(context, scaleLabel)
                },
                onPlus = {
                    PicoPreferences.setScale(
                        context,
                        PicoPreferences.nextScale(PicoPreferences.scale(context), 1),
                    )
                    PicoFollowBridge.instance.applyScale(PicoPreferences.scale(context))
                    renderScale(context, scaleLabel)
                },
            ),
        )
        renderScale(context, scaleLabel)

        val reset = Button(context).apply {
            text = "恢复默认设置"
            isFocusable = true
            setOnClickListener {
                PicoPreferences.reset(context)
                val bridge = PicoFollowBridge.instance
                bridge.setShowHud(PicoPreferences.showHudControls(context))
                bridge.applyDistance(PicoPreferences.distanceMeters(context))
                bridge.applyScale(PicoPreferences.scale(context))
                autoEnter.isChecked = PicoPreferences.isAutoEnterFollow(context)
                hud.isChecked = PicoPreferences.showHudControls(context)
                renderDistance(context, distanceLabel)
                renderScale(context, scaleLabel)
            }
        }
        content.addView(reset, topMarginParams(context, 20))

        val scroll = ScrollView(context).apply {
            isFocusable = false
            addView(content, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        AlertDialog.Builder(context)
            .setTitle("随身屏")
            .setView(scroll)
            .setNegativeButton("关闭", null)
            .create()
            .show()
    }

    private fun stepperRow(
        context: Context,
        value: TextView,
        onMinus: () -> Unit,
        onPlus: () -> Unit,
    ): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(stepButton(context, "－", onMinus))
        addView(value, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        addView(stepButton(context, "＋", onPlus))
    }

    private fun stepButton(context: Context, label: String, onClick: () -> Unit): Button =
        Button(context).apply {
            text = label
            textSize = 20f
            isFocusable = true
            isFocusableInTouchMode = false
            minWidth = dp(context, 64)
            setOnClickListener { onClick() }
        }

    private fun sectionLabel(context: Context, text: String): TextView =
        TextView(context).apply {
            this.text = text
            textSize = 14f
            setPadding(0, dp(context, 16), 0, dp(context, 4))
        }

    private fun renderDistance(context: Context, label: TextView) {
        label.text = String.format(Locale.US, "%.2f m", PicoPreferences.distanceMeters(context))
    }

    private fun renderScale(context: Context, label: TextView) {
        label.text = String.format(Locale.US, "%.2fx", PicoPreferences.scale(context))
    }

    private fun topMarginParams(context: Context, marginDp: Int): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = dp(context, marginDp) }

    private fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()
}
