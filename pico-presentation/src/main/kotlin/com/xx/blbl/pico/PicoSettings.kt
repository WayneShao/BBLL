package com.xx.blbl.pico

import android.app.AlertDialog
import android.content.Context
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import java.util.Locale

/**
 * 2D settings entry for the PICO follow screen.
 *
 * Installs a sidebar navigation item directly below {@code button_setting_device}
 * in the shared TV settings screen (matching the exact style of the built-in
 * sidebar tabs) so PICO users can spot and open follow-screen settings right
 * away without digging into the hidden "About" subpage.
 */
object PicoSettings {
    private const val TAG = "PicoSettings"
    private const val SETTINGS_BUTTON_TAG = "bbll_pico_settings_btn"
    private const val DEVICE_TAB_ID = "button_setting_device"
    private const val CONTAINER_ABOUT_ID = "container_about"
    private const val ENTRY_HEIGHT_DP = 54

    @JvmStatic
    fun install(root: View?) {
        val anchor = root ?: return
        runCatching {
            if (anchor.findViewWithTag<View>(SETTINGS_BUTTON_TAG) != null) return
            if (installSidebarTab(anchor)) return
            installAboutFallback(anchor)
        }.onFailure { error ->
            Log.w(TAG, "Unable to install the PICO follow settings entry", error)
        }
    }

    private fun installSidebarTab(root: View): Boolean {
        val context = root.context
        val deviceTabId = context.resources.getIdentifier(DEVICE_TAB_ID, "id", context.packageName)
        if (deviceTabId == 0) return false
        val deviceTab = root.findViewById<ViewGroup>(deviceTabId) ?: return false
        val parent = deviceTab.parent as? ConstraintLayout ?: return false

        val sampleIcon = firstChildOfType<ImageView>(deviceTab)
        val sampleText = firstChildOfType<TextView>(deviceTab)
        val deviceLp = deviceTab.layoutParams as? ConstraintLayout.LayoutParams

        val entryId = View.generateViewId()
        val entry = LinearLayout(context).apply {
            id = entryId
            tag = SETTINGS_BUTTON_TAG
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isFocusable = true
            isClickable = true
            setPadding(
                deviceTab.paddingLeft,
                deviceTab.paddingTop,
                deviceTab.paddingRight,
                deviceTab.paddingBottom,
            )
            deviceTab.background?.constantState?.newDrawable(context.resources)?.mutate()?.let {
                background = it
            }
            contentDescription = "随身屏设置"
            setOnClickListener { show(context) }
        }

        val iconSize = sampleIcon?.layoutParams?.width?.takeIf { it > 0 } ?: dp(context, 25)
        val iconView = ImageView(context).apply {
            setImageResource(R.drawable.ic_pico_follow_screen)
            scaleType = ImageView.ScaleType.FIT_CENTER
            sampleIcon?.imageTintList?.let { imageTintList = it }
        }
        entry.addView(iconView, LinearLayout.LayoutParams(iconSize, iconSize))

        val labelStartMargin = (sampleText?.layoutParams as? ViewGroup.MarginLayoutParams)?.marginStart
            ?: dp(context, 10)
        val labelView = TextView(context).apply {
            text = "随身屏"
            if (sampleText != null) {
                setTextSize(TypedValue.COMPLEX_UNIT_PX, sampleText.textSize)
                setTextColor(sampleText.textColors)
                typeface = sampleText.typeface
            } else {
                textSize = 16f
            }
        }
        val labelLp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = labelStartMargin
        }
        entry.addView(labelView, labelLp)

        val lp = ConstraintLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            startToStart = deviceTabId
            endToEnd = deviceTabId
            topToBottom = deviceTabId
            topMargin = deviceLp?.topMargin?.takeIf { it > 0 } ?: dp(context, 10)
        }
        parent.addView(entry, lp)

        deviceTab.nextFocusDownId = entryId
        entry.nextFocusUpId = deviceTabId
        return true
    }

    private fun installAboutFallback(anchor: View) {
        val context = anchor.context
        val containerId = context.resources.getIdentifier(
            CONTAINER_ABOUT_ID,
            "id",
            context.packageName,
        )
        if (containerId == 0) return
        val container = anchor.findViewById<View>(containerId) as? ViewGroup ?: return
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
    }

    private inline fun <reified T : View> firstChildOfType(group: ViewGroup): T? {
        for (i in 0 until group.childCount) {
            val child = group.getChildAt(i)
            if (child is T) return child
        }
        return null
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
            text = "点击视频自动进入随身屏（隐藏大窗，退出小窗返回列表）"
            isChecked = PicoPreferences.isAutoEnterFollow(context)
            isFocusable = true
            setOnCheckedChangeListener { _, checked ->
                PicoPreferences.setAutoEnterFollow(context, checked)
            }
        }
        content.addView(autoEnter)

        val hud = CheckBox(context).apply {
            text = "允许轻点随身屏画面显示控制条"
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

        val scroll = ScrollView(context).apply { addView(content) }
        AlertDialog.Builder(context)
            .setTitle("PICO 空间随身屏")
            .setView(scroll)
            .setNeutralButton("恢复默认") { _, _ ->
                PicoPreferences.reset(context)
                PicoFollowBridge.instance.syncPreferences(context)
            }
            .setPositiveButton("完成", null)
            .show()
    }

    private fun sectionLabel(context: Context, title: String): TextView =
        TextView(context).apply {
            text = title
            textSize = 15f
            setPadding(0, dp(context, 14), 0, dp(context, 6))
        }

    private fun stepperRow(
        context: Context,
        valueView: TextView,
        onMinus: () -> Unit,
        onPlus: () -> Unit,
    ): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(
                Button(context).apply {
                    text = "-"
                    isFocusable = true
                    setOnClickListener { onMinus() }
                },
                LinearLayout.LayoutParams(dp(context, 64), ViewGroup.LayoutParams.WRAP_CONTENT),
            )
            addView(
                valueView,
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
            )
            addView(
                Button(context).apply {
                    text = "+"
                    isFocusable = true
                    setOnClickListener { onPlus() }
                },
                LinearLayout.LayoutParams(dp(context, 64), ViewGroup.LayoutParams.WRAP_CONTENT),
            )
        }

    private fun renderDistance(context: Context, view: TextView) {
        view.text = String.format(Locale.US, "%.2f m", PicoPreferences.distanceMeters(context))
    }

    private fun renderScale(context: Context, view: TextView) {
        view.text = String.format(Locale.US, "%.1fx", PicoPreferences.scale(context))
    }

    private fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density + 0.5f).toInt()
}
