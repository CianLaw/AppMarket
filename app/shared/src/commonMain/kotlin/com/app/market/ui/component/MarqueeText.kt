package com.app.market.ui.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Text

/**
 * 单行跑马灯：文字放得下就老实待着，放不下才从左滚到右。
 *
 * 节奏是「停 18% → 匀速走过中间 64% → 停 18%」，然后回到开头重来。用 [clipToBounds]
 * 裁掉溢出部分，所以不会盖住右边的箭头或开关。
 */
@Composable
fun MarqueeText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = TextStyle.Default,
    secondsPerCycle: Int = 7,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth().clipToBounds()) {
        val density = LocalDensity.current
        val containerWidthPx = with(density) { maxWidth.toPx() }
        var textWidthPx by remember(text) { mutableStateOf(0f) }

        val overflow = textWidthPx > containerWidthPx + 1f && containerWidthPx > 0f
        val distance = (textWidthPx - containerWidthPx).coerceAtLeast(0f)

        val transition = rememberInfiniteTransition(label = "marquee")
        val progress by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = secondsPerCycle * 1000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "marqueeProgress",
        )

        // 两端各留一段静止，中间匀速平移
        val travel = ((progress - 0.18f) / 0.64f).coerceIn(0f, 1f)
        val shiftX = if (overflow) -distance * travel else 0f

        Text(
            text = text,
            color = color,
            style = style,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Visible,
            onTextLayout = { layout -> textWidthPx = layout.size.width.toFloat() },
            modifier = Modifier
                .wrapContentWidth(unbounded = true)
                .graphicsLayer { translationX = shiftX },
        )
    }
}
