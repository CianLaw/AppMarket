package com.app.market.ui.util

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import coil3.Image
import kotlin.math.abs
import kotlin.math.max

/**
 * 应用图标的有效内容区域（0..1 的比例，表示四边被留白占掉多少）。
 *
 * 各家商店的图标有的自带白边、有的上下留白不一致，直接铺满会显得大小不一。
 * 这里采样出内容包围盒，渲染时按它裁切放大，让所有图标视觉大小一致。
 */
data class IconInsets(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val contentWidth: Float get() = (1f - left - right).coerceAtLeast(0.05f)
    val contentHeight: Float get() = (1f - top - bottom).coerceAtLeast(0.05f)

    val isFullBleed: Boolean
        get() = left < 0.02f && top < 0.02f && right < 0.02f && bottom < 0.02f

    companion object {
        val None = IconInsets(0f, 0f, 0f, 0f)
    }
}

/** 图标留白分析结果的内存缓存，避免列表滚动时重复扫描像素。 */
object IconInsetsCache {
    private const val MAX_ENTRIES = 400
    private val cache = LinkedHashMap<String, IconInsets>()

    fun get(key: String): IconInsets? = synchronized(cache) { cache[key] }

    fun put(key: String, value: IconInsets) {
        synchronized(cache) {
            cache[key] = value
            while (cache.size > MAX_ENTRIES) {
                val oldest = cache.keys.firstOrNull() ?: break
                cache.remove(oldest)
            }
        }
    }
}

private const val GRID = 32

/**
 * 计算图标内容包围盒：把四角颜色当作背景，逐格判断哪些格子属于内容。
 * 纯透明或与背景色接近的格子算留白。
 */
internal fun computeIconInsets(image: Image): IconInsets {
    val pixels = sampleImagePixels(image, GRID)
    if (pixels.size < GRID * GRID) return IconInsets.None

    fun px(x: Int, y: Int): Int = pixels[y * GRID + x]

    // 从四角估计背景色（透明则记为 -1）
    val corners = listOf(px(0, 0), px(GRID - 1, 0), px(0, GRID - 1), px(GRID - 1, GRID - 1))
    val opaqueCorners = corners.filter { ((it ushr 24) and 0xff) >= 200 }
    if (opaqueCorners.isEmpty()) {
        // 全透明边角：只有 alpha>16 才算内容
        val bounds = contentBounds { x, y -> ((px(x, y) ushr 24) and 0xff) > 16 }
        return bounds.toInsets()
    }

    val bgR = opaqueCorners.sumOf { (it ushr 16) and 0xff } / opaqueCorners.size
    val bgG = opaqueCorners.sumOf { (it ushr 8) and 0xff } / opaqueCorners.size
    val bgB = opaqueCorners.sumOf { it and 0xff } / opaqueCorners.size

    val bounds = contentBounds { x, y ->
        val argb = px(x, y)
        val alpha = (argb ushr 24) and 0xff
        if (alpha < 24) return@contentBounds false
        val r = (argb ushr 16) and 0xff
        val g = (argb ushr 8) and 0xff
        val b = argb and 0xff
        abs(r - bgR) + abs(g - bgG) + abs(b - bgB) > 36
    }
    return bounds.toInsets()
}

private class Bounds(val minX: Int, val minY: Int, val maxX: Int, val maxY: Int) {
    fun toInsets(): IconInsets {
        // 留 1 格余量，避免把抗锯齿边缘当成内容
        val left = (minX).coerceAtLeast(0) / GRID.toFloat()
        val top = (minY).coerceAtLeast(0) / GRID.toFloat()
        val right = (GRID - 1 - maxX).coerceAtLeast(0) / GRID.toFloat()
        val bottom = (GRID - 1 - maxY).coerceAtLeast(0) / GRID.toFloat()
        return IconInsets(left, top, right, bottom).sanitize(1f / GRID)
    }
}

private fun contentBounds(isContent: (Int, Int) -> Boolean): Bounds {
    var minX = GRID
    var minY = GRID
    var maxX = -1
    var maxY = -1
    for (y in 0 until GRID) {
        for (x in 0 until GRID) {
            if (!isContent(x, y)) continue
            if (x < minX) minX = x
            if (x > maxX) maxX = x
            if (y < minY) minY = y
            if (y > maxY) maxY = y
        }
    }
    if (maxX < 0 || maxY < 0) return Bounds(0, 0, GRID - 1, GRID - 1)
    return Bounds(minX, minY, maxX, maxY)
}

private fun IconInsets.sanitize(step: Float): IconInsets {
    val l = left.coerceIn(0f, 0.45f)
    val t = top.coerceIn(0f, 0.45f)
    val r = right.coerceIn(0f, 0.45f)
    val b = bottom.coerceIn(0f, 0.45f)
    // 组合后内容仍要有足够面积，否则视为误判
    if (1f - l - r < step * 4 || 1f - t - b < step * 4) return IconInsets.None
    return IconInsets(l, t, r, b)
}

/**
 * 让内容恰好铺满 [sizePx] 方框所需的绘制尺寸与偏移。
 */
internal fun IconInsets.fitTo(sizePx: IntSize): Pair<IntSize, IntOffset> {
    if (isFullBleed) return sizePx to IntOffset(0, 0)
    val scale = 1f / max(contentWidth, contentHeight)
    val drawW = (sizePx.width * scale).toInt()
    val drawH = (sizePx.height * scale).toInt()
    val centerX = left + contentWidth / 2f
    val centerY = top + contentHeight / 2f
    val dx = ((0.5f - centerX) * drawW).toInt()
    val dy = ((0.5f - centerY) * drawH).toInt()
    return IntSize(drawW, drawH) to IntOffset(dx, dy)
}
