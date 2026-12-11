// From Uiverse.io by SelfMadeSystem - https://uiverse.io/SelfMadeSystem/old-quail-20
// MIT License, Copyright (c) SelfMadeSystem (SelfMadeSystem)
package com.app.market.ui.component

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Uiverse 的 old-quail-20 开关。
 *
 * 原版不是「圆点平移」，而是一条**自交描边路径 + 虚线相位**：
 *
 * - 路径几何是「左圆绕 1.5 圈 → 底边 → 右圆绕 1.5 圈 → 顶边」，按 viewBox 算总长约 1052；
 * - `pathLength: 360` + `stroke-dasharray: 136 224` 把它归一化，截出的 136/360 段实际长约 397.5，
 *   刚好等于左圆的 1.5 圈 —— 所以未选中时看到的是左端一个**完整粗圆环**；
 * - 选中时 `stroke-dashoffset` 推到 180（前移约 526 = 397.5 + 底边 128），白线落到右圆的
 *   1.5 圈上，圆环「滑」到右端，再配合 `scaleY(-1)` 翻个面。
 *
 * 上一版写成了「小圆环左右平移」，丢掉的就是这段相位滑动，所以只有位移、没有那条白线沿轨道
 * 走一圈的感觉。这一版按原 `d` 重建几何，用 PathMeasure 实测长度当基准，136/360、180/360
 * 都按实测长度换算，不再依赖浏览器的归一化值。
 */
@Composable
fun UiverseSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 18.dp,
) {
    val dark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val trackColor = when {
        !enabled && dark -> Color(0xFF3A3A3E)
        !enabled -> Color(0xFFC9C9CE)
        dark -> Color(0xFF5C5C62)
        else -> Color(0xFFAAAAAA)
    }
    val thumbColor = if (enabled) Color.White else Color(0xCCFFFFFF)

    // CSS: --a: 0.5s ease-out
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "uiverse-switch",
    )

    val aspect = 212.4992f / 84.4688f
    val ring = 0.66f // box-shadow: 0 0 0 0.66em

    Box(
        modifier = modifier
            .size(
                width = height * aspect + height * ring,
                height = height * (1f + ring),
            )
            // 不裁切：原版 path 的描边会略微溢出胶囊上下沿（SVG 是 overflow: visible），
            // 裁掉就变成「被切平的圆环」
            .clickable(
                enabled = enabled,
                role = Role.Switch,
                onClick = { onCheckedChange(!checked) },
            )
            .drawWithCache {
                val pad = size.height * (ring / 2f) / (1f + ring)
                val innerH = size.height - pad * 2f
                val unit = innerH / 84.4688f
                val glyph = buildGlyphPath(unit, pad, pad)
                val measure = PathMeasure().apply { setPath(glyph, false) }
                val length = measure.length
                val strokeWidth = 16f * unit
                val radius = size.height / 2f

                onDrawBehind {
                    // 底板：CSS 里是 background 加 box-shadow 0 0 0 0.66em 同色，视觉上就是个更胖的胶囊
                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset.Zero,
                        size = Size(size.width, size.height),
                        cornerRadius = CornerRadius(radius, radius),
                    )

                    if (length <= 0f) return@onDrawBehind

                    val dashLength = length * 136f / 360f
                    val shift = length * 180f / 360f * progress
                    val start = shift % length
                    val end = start + dashLength

                    val segment = Path()
                    if (end <= length) {
                        measure.getSegment(start, end, segment, true)
                    } else {
                        // 越过路径接缝：拆两段，圆头笔画会把接缝糊住
                        measure.getSegment(start, length, segment, true)
                        measure.getSegment(0f, end - length, segment, false)
                    }
                    drawPath(
                        path = segment,
                        color = thumbColor,
                        style = Stroke(
                            width = strokeWidth,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                }
            },
    )
}

/**
 * 按原 SVG 的 `d` 逐段还原：左圆 1.5 圈 → 底边 → 右圆 1.5 圈 → 顶边。
 *
 * 坐标取自 viewBox（高 84.4688），统一乘 [unit] 缩放成像素，再整体平移 [offsetX] / [offsetY]。
 */
private fun buildGlyphPath(unit: Float, offsetX: Float, offsetY: Float): Path {
    val centerY = 42.2344f * unit + offsetY
    val r = 42.24f * unit
    val leftX = 42.2496f * unit + offsetX
    val rightX = 170.2496f * unit + offsetX
    val top = centerY - r
    val bottom = centerY + r

    val left = Rect(leftX - r, top, leftX + r, bottom)
    val right = Rect(rightX - r, top, rightX + r, bottom)

    return Path().apply {
        moveTo(leftX, top)

        // 左圆：一整圈（顶 → 左 → 底 → 右 → 顶）
        arcTo(left, -90f, -90f, false)
        arcTo(left, 180f, -90f, false)
        arcTo(left, 90f, -90f, false)
        arcTo(left, 0f, -90f, false)
        // 左圆：再来半圈，停在底边起点
        arcTo(left, -90f, -90f, false)
        arcTo(left, 180f, -90f, false)

        lineTo(rightX, bottom)

        // 右圆：一整圈（底 → 右 → 顶 → 左 → 底）
        arcTo(right, 90f, -90f, false)
        arcTo(right, 0f, -90f, false)
        arcTo(right, -90f, -90f, false)
        arcTo(right, 180f, -90f, false)
        // 右圆：再来半圈
        arcTo(right, 90f, -90f, false)
        arcTo(right, 0f, -90f, false)

        lineTo(leftX, top)
    }
}

/**
 * 用 Uiverse 开关的偏好行，签名和 miuix 的 SwitchPreference 对齐，方便整页替换。
 */
@Composable
fun UiverseSwitchPreference(
    title: String,
    summary: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            // 不要默认涟漪：整行是矩形，一点就是一块方形高亮，铺在圆角卡片上特别扎眼。
            // 按压反馈交给开关本身的形变。
            .clickable(
                enabled = enabled,
                role = Role.Switch,
                indication = null,
                interactionSource = interaction,
            ) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (enabled) {
                    MiuixTheme.colorScheme.onSurface
                } else {
                    MiuixTheme.colorScheme.onSurfaceVariantSummary
                },
                style = MiuixTheme.textStyles.main,
            )
            if (!summary.isNullOrBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = summary,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    style = MiuixTheme.textStyles.body2,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        UiverseSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            height = 16.dp,
        )
    }
}
