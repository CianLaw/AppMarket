package com.app.market.ui.component.effect

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * AeroShards 背景：紫色玻璃碎片沿着几条丝带在纵深里流动。
 *
 * 说明（重要）：网页那版是 WebGPU + 自写 WGSL 光线追踪（棱柱求交、三次折射、菲涅尔、景深、bloom），
 * Compose 的绘制层没有等价的逐像素着色管线，做不到一比一。这里是用 Canvas 复刻它的**观感**：
 * 五层纵深的碎片、透视缩放、面片明暗、锐利的高光边、远景变淡、指针视差 + 点击脉冲。
 */
@Composable
fun AeroShardsBackground(
    modifier: Modifier = Modifier,
    shardColor: Color = Color(0xFF896ABD),
    accentColor: Color = Color(0xFFA855F7),
    count: Int = 620,
    paused: Boolean = false,
    content: @Composable BoxScope.() -> Unit = {},
) {
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var time by remember { mutableFloatStateOf(0f) }

    // 指针视差：目标值来自手指/鼠标，平滑值负责阻尼跟随
    var pointerTarget by remember { mutableStateOf(Offset.Zero) }
    var pointerSmooth by remember { mutableStateOf(Offset.Zero) }
    // 点击脉冲：中心点 + 已扩散半径（负数表示当前没有脉冲）
    var pulseCenter by remember { mutableStateOf(Offset.Zero) }
    var pulseRadius by remember { mutableFloatStateOf(-1f) }

    val shards = remember(count) { buildShards(count) }

    LaunchedEffect(paused) {
        if (paused) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) time += ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
                last = now
                pointerSmooth += (pointerTarget - pointerSmooth) * 0.12f
                if (pulseRadius >= 0f) pulseRadius += 1.1f
            }
        }
    }

    Box(
        modifier = modifier
            .onSizeChanged { viewport = it }
            .background(Brush.verticalGradient(listOf(Color(0xFF16111F), Color(0xFF0A0810))))
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { offset ->
                        pulseCenter = offset
                        pulseRadius = 0f
                    },
                )
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val position = event.changes.firstOrNull()?.position
                        if (position != null) {
                            val w = size.width.coerceAtLeast(1)
                            val h = size.height.coerceAtLeast(1)
                            pointerTarget = Offset(
                                (position.x / w - 0.5f) * 2f,
                                (position.y / h - 0.5f) * 2f,
                            )
                        }
                    }
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            if (viewport == IntSize.Zero || size.minDimension <= 0f) return@Canvas
            drawShards(
                shards = shards,
                time = time,
                pointer = pointerSmooth,
                pulseCenter = pulseCenter,
                pulseRadius = pulseRadius,
                shardColor = shardColor,
                accentColor = accentColor,
            )
        }
        // 暗角：把四周压暗，让中间的丝带更聚焦（对应原组件的 vignette）
        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color(0xB30A0810)),
                    center = center,
                    radius = size.maxDimension * 0.66f,
                ),
            )
        }
        content()
    }
}

/** 一条碎片的数据：所在丝带、沿丝带的初始进度、纵深、随机姿态。 */
private class ShardSpec(
    val ribbon: Int,
    val start: Float,
    val drift: Float,
    val depth: Float,
    val fade: Float,
    val size: Float,
    val tilt: Float,
    val spin: Float,
    val phase: Float,
    val stretch: Float,
    val length: Float,
)

/** 五条丝带：方向各不相同，让画面看起来像几股气流交错。 */
private val RIBBON_SLOPES = arrayOf(
    0.34f to -0.86f,
    -0.92f to 0.10f,
    0.78f to -0.14f,
    -0.36f to 0.72f,
    0.96f to 0.40f,
)

/** 纵深分层：越靠后越小越淡（对应原组件的 DEPTHS / FADE）。 */
private val RIBBON_OFFSETS = floatArrayOf(-0.30f, 0.10f, 0.42f, -0.12f, 0.26f)

private val DEPTHS = floatArrayOf(2.7f, 3.9f, 5.6f, 8.1f, 11.6f)
private val DEPTH_FADE = floatArrayOf(1f, 0.84f, 0.62f, 0.42f, 0.28f)

private fun buildShards(count: Int): List<ShardSpec> {
    val random = Random(20261209)
    return List(count) { index ->
        val layer = index % DEPTHS.size
        ShardSpec(
            ribbon = (index + random.nextInt(RIBBON_SLOPES.size)) % RIBBON_SLOPES.size,
            start = random.nextFloat(),
            drift = 0.05f + random.nextFloat() * 0.09f,
            depth = DEPTHS[layer] * (0.9f + random.nextFloat() * 0.2f),
            fade = DEPTH_FADE[layer],
            size = 0.5f + random.nextFloat() * 1.9f,
            tilt = (random.nextFloat() - 0.5f) * 2.8f,
            spin = 0.2f + random.nextFloat() * 0.7f,
            phase = random.nextFloat() * 6.2832f,
            stretch = 0.55f + random.nextFloat() * 0.75f,
            length = 1.0f + random.nextFloat() * 1.5f,
        )
    }
}

private fun DrawScope.drawShards(
    shards: List<ShardSpec>,
    time: Float,
    pointer: Offset,
    pulseCenter: Offset,
    pulseRadius: Float,
    shardColor: Color,
    accentColor: Color,
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f
    val minSide = size.minDimension
    val path = Path()

    // 底色烟雾：原图里丝带后面有一团紫色雾，不是纯黑
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x664A2C86), Color(0x1A2A1B4D), Color.Transparent),
            center = Offset(w * 0.32f, h * 0.42f),
            radius = minSide * 0.95f,
        ),
    )

    // 相机随指针轻微偏转（视差）
    val camX = pointer.x * 0.2f
    val camY = pointer.y * 0.14f
    val pulseMax = minSide * 0.62f

    for (spec in shards) {
        val scale = 3.3f / spec.depth
        val (sx, sy) = RIBBON_SLOPES[spec.ribbon]

        // 沿丝带流动：进度循环 0..1，越深的层流得越慢
        val flow = (spec.start + time * spec.drift) % 1f
        val along = flow * 2.9f - 1.45f
        val wobble = sin(flow * 5.2f + spec.phase + time * 0.55f) * 0.1f * spec.stretch

        val dirX = sx
        val dirY = sy
        val nx = -dirY
        val ny = dirX

        val worldX = dirX * along + nx * wobble + RIBBON_OFFSETS[spec.ribbon]
        val worldY = dirY * along + ny * wobble + 0.18f

        val px = cx + (worldX + camX) * scale * w * 0.62f
        val py = cy + (worldY + camY) * scale * h * 0.5f

        val overshoot = minSide * 0.55f
        if (px < -overshoot || px > w + overshoot) continue
        if (py < -overshoot || py > h + overshoot) continue

        // 前景层更大，远景层收得很小，靠这个撑出纵深
        val unit = spec.size * scale * minSide * 0.026f
        if (unit < 1.2f) continue

        // 姿态：自转只压扁宽度，长度基本不变，像薄玻璃片在翻面
        val angle = spec.tilt + time * spec.spin * 0.4f
        val squash = 0.22f + 0.78f * abs(cos(angle))

        val halfLength = unit * spec.length * (0.65f + 0.35f * squash)
        val halfWidth = unit * spec.stretch * squash

        // 明暗：假设光从左上打过来，翻到正面时最亮
        val light = 0.5f + 0.5f * cos(angle * 1.25f + spec.phase)
        val tint = mixColors(shardColor, accentColor, 0.2f + 0.7f * light)

        var alpha = (0.16f + 0.34f * light) * spec.fade
        var edge = (0.2f + 0.46f * light) * spec.fade

        if (pulseRadius >= 0f) {
            val distance = (Offset(px, py) - pulseCenter).getDistance()
            val band = 1f - (abs(distance - pulseRadius) / (minSide * 0.1f)).coerceIn(0f, 1f)
            if (band > 0f) {
                val energy = band * (1f - (pulseRadius / pulseMax).coerceIn(0f, 1f))
                alpha += energy * 0.55f
                edge += energy * 0.6f
            }
        }

        // 四角带一点不规则，避免所有碎片都是一个模子的菱形
        val jag = 0.78f + 0.34f * abs(sin(spec.phase * 3.1f))
        val ax = dirX * halfLength
        val ay = dirY * halfLength
        val bx = nx * halfWidth * jag
        val by = ny * halfWidth * jag

        path.reset()
        path.moveTo(px + ax * 0.9f + bx * 0.25f, py + ay * 0.9f + by * 0.25f)
        path.lineTo(px - ax * 0.55f + bx, py - ay * 0.55f + by)
        path.lineTo(px - ax - bx * 0.2f, py - ay - by * 0.2f)
        path.lineTo(px + ax * 0.45f - bx, py + ay * 0.45f - by)
        path.close()

        drawPath(path, color = tint.copy(alpha = alpha.coerceIn(0f, 0.7f)))

        // 玻璃边缘：细高光，是这套效果最抓眼的细节
        if (edge > 0.05f) {
            drawPath(
                path = path,
                color = Color.White.copy(alpha = edge.coerceIn(0f, 0.6f)),
                style = Stroke(width = (unit * 0.12f).coerceIn(0.5f, 1.6f)),
            )
        }
    }

    // 测绘标记：原组件的 markers="plus"，很便宜的细节，但辨识度很高
    drawMarkers(time, w, h, minSide)
}

private val MARKER_PHASES = floatArrayOf(0.37f, 0.83f, 0.21f, 0.66f, 0.05f, 0.52f, 0.94f, 0.13f)

private fun DrawScope.drawMarkers(time: Float, w: Float, h: Float, minSide: Float) {
    for (index in MARKER_PHASES.indices) {
        val phaseA = MARKER_PHASES[index]
        val phaseB = MARKER_PHASES[(index + 3) % MARKER_PHASES.size]
        val x = w * (0.12f + 0.76f * phaseA) + sin(time * 0.18f + index) * minSide * 0.02f
        val y = h * (0.1f + 0.8f * phaseB) + cos(time * 0.15f + index) * minSide * 0.02f
        val arm = minSide * (0.006f + 0.006f * (index % 3))
        // 每隔几个标记让它闪一下
        val blink = if (index % 3 == 0) (0.35f + 0.65f * abs(sin(time * 0.7f + index))) else 1f
        val alpha = 0.16f * blink
        val color = Color.White.copy(alpha = alpha)
        drawLine(color, Offset(x - arm, y), Offset(x + arm, y), strokeWidth = 1f)
        drawLine(color, Offset(x, y - arm), Offset(x, y + arm), strokeWidth = 1f)
    }
}

private fun mixColors(a: Color, b: Color, t: Float): Color {
    val k = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * k,
        green = a.green + (b.green - a.green) * k,
        blue = a.blue + (b.blue - a.blue) * k,
        alpha = 1f,
    )
}
