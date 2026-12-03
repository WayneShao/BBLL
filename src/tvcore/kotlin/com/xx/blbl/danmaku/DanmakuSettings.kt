@file:JvmName("DanmakuSettings")

package com.xx.blbl.danmaku

import com.kuaishou.akdanmaku.DanmakuConfig
import com.kuaishou.akdanmaku.ecs.component.filter.DanmakuDataFilter

// Give the Java settings listener named edits without mutating the player's current config.
fun DanmakuConfig.withAlpha(value: Float) = copy(alpha = value)
fun DanmakuConfig.withDataFilters(filters: List<DanmakuDataFilter>) = copy(dataFilter = filters)
fun DanmakuConfig.withVisibility(value: Boolean) = copy(visibility = value)
fun DanmakuConfig.withScreenPart(value: Float) = copy(screenPart = value)
fun DanmakuConfig.withTextSize(value: Float) = copy(textSizeScale = value)
fun DanmakuConfig.withDuration(value: Long) = copy(durationMs = value, rollingDurationMs = value)
