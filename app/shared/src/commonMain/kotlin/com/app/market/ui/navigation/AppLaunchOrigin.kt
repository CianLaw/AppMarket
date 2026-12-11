package com.app.market.ui.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize

/**
 * 「从图标放大」的起点。
 *
 * 列表行在布局时把自己的应用图标在窗口里的位置记进来；点开详情时，详情页转场把缩放原点
 * 挪到这颗图标上，看起来就是图标自己长成了整页，而不是从屏幕右侧滑进来。
 *
 * 记的是归一化坐标（0..1），因为转场回调里拿不到屏幕尺寸，而列表那边拿得到。
 */
object AppLaunchOrigin {

    /** 缩放原点（归一化）。默认屏幕中心，等于退回「整页居中放大」。 */
    var originX by mutableStateOf(0.5f)
        private set
    var originY by mutableStateOf(0.5f)
        private set

    /** 是否有真实的图标位置可用。 */
    var hasIconOrigin by mutableStateOf(false)
        private set

    /** 点击详情页之前调用：把该应用的图标位置换算成归一化原点。 */
    fun prepare(iconRect: Rect, container: IntSize) {
        val width = container.width.toFloat()
        val height = container.height.toFloat()
        if (iconRect.width <= 0f || width <= 0f || height <= 0f) {
            hasIconOrigin = false
            originX = 0.5f
            originY = 0.5f
            return
        }
        originX = (iconRect.center.x / width).coerceIn(0f, 1f)
        originY = (iconRect.center.y / height).coerceIn(0f, 1f)
        hasIconOrigin = true
    }

    /** 没有图标位置时退回居中放大。 */
    fun reset() {
        hasIconOrigin = false
        originX = 0.5f
        originY = 0.5f
    }
}
