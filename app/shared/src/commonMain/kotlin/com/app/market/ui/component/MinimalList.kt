package com.app.market.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 极简列表行：没有卡片、没有描边、没有底色，只靠留白把内容排开。
 * 按下去只会有内容的轻微反馈，不会浮出一块背景色。
 */
@Composable
fun MinimalRow(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    horizontalPadding: Dp = 16.dp,
    verticalPadding: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val clickable = when {
        onClick != null && onLongClick != null -> Modifier.combinedClickable(
            onClick = onClick,
            onLongClick = onLongClick,
        )
        onClick != null -> Modifier.combinedClickable(onClick = onClick)
        else -> Modifier
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(clickable)
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        content = content,
    )
}

/**
 * 列表上下边缘的渐隐遮罩：用背景色到透明的渐变盖住滚动出去的内容，
 * 替代分割线/提示横线，滚动时不会出现一条硬边。
 */
fun Modifier.edgeFade(
    color: Color,
    top: Dp = 12.dp,
    bottom: Dp = 28.dp,
): Modifier = drawWithContent {
    drawContent()
    if (top > 0.dp) {
        val h = top.toPx()
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(color, color.copy(alpha = 0f)),
                startY = 0f,
                endY = h,
            ),
            size = Size(size.width, h),
        )
    }
    if (bottom > 0.dp) {
        val h = bottom.toPx()
        val top0 = size.height - h
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(color.copy(alpha = 0f), color),
                startY = top0,
                endY = size.height,
            ),
            topLeft = Offset(0f, top0),
            size = Size(size.width, h),
        )
    }
}

/** 给整块内容垫上页面底色，渐变遮罩要跟它同一个色才不会出现色差。 */
@Composable
fun Modifier.pageSurface(color: Color): Modifier = this.background(color)
