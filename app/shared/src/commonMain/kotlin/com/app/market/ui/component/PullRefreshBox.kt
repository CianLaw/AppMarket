package com.app.market.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.market.ui.util.localeIsChinese
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 下拉刷新容器：一条线 + 软件名，走线性动画。
 *
 * 设计取舍：不用圆形菊花，整条指示器只有两样东西——居中的「万象集」三个字，
 * 和它下面一条 2dp 的细线。下拉时线随手指变长，松手后短线在轨道里从左到右
 * 匀速扫过（LinearEasing），刷新结束时线收回、文字淡出。
 *
 * 手势用 NestedScrollConnection 接：列表在顶部时继续下拉，把这部分位移吃掉，
 * 换成指示器的进度；列表没在顶部时完全不拦，正常滚动。
 */
@Composable
fun PullRefreshBox(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    topInset: Dp = 0.dp,
    enabled: Boolean = true,
    previewPull: Float = 0f,
    content: @Composable BoxScope.() -> Unit,
) {
    val density = LocalDensity.current
    val thresholdPx = with(density) { 74.dp.toPx() }
    val maxPullPx = with(density) { 128.dp.toPx() }
    val settle = remember { Animatable(previewPull) }
    val scope = rememberCoroutineScope()
    var armed by remember { mutableFloatStateOf(0f) }

    // 刷新结束 → 线收回去
    LaunchedEffect(refreshing) {
        if (!refreshing && settle.value > 0f && previewPull <= 0f) {
            settle.animateTo(0f, tween(durationMillis = 320, easing = FastOutSlowInEasing))
        }
    }

    val connection = remember(enabled, refreshing) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!enabled) return Offset.Zero
                // 向上滑，先把还没收回去的下拉量吃掉
                if (available.y < 0f && settle.value > 0f) {
                    val target = (settle.value + available.y).coerceAtLeast(0f)
                    val consumed = target - settle.value
                    scope.launch { settle.snapTo(target) }
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (!enabled || refreshing) return Offset.Zero
                // 列表已经到顶，剩下的下拉量拿来做指示器进度，并加阻尼
                if (available.y > 0f && settle.value < maxPullPx) {
                    val damped = available.y * 0.55f
                    val target = (settle.value + damped).coerceAtMost(maxPullPx)
                    val delta = target - settle.value
                    if (delta > 0f) {
                        scope.launch { settle.snapTo(target) }
                        return Offset(0f, available.y)
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (!enabled) return Velocity.Zero
                if (settle.value <= 0f) return Velocity.Zero
                if (refreshing) return Velocity.Zero
                if (settle.value >= thresholdPx * 0.86f) {
                    armed = 1f
                    settle.animateTo(thresholdPx * 0.62f, tween(durationMillis = 240, easing = FastOutSlowInEasing))
                    onRefresh()
                } else {
                    armed = 0f
                    settle.animateTo(0f, tween(durationMillis = 260, easing = FastOutSlowInEasing))
                }
                return Velocity.Zero
            }
        }
    }

    val progress = (settle.value / thresholdPx).coerceIn(0f, 1f)
    val zh = localeIsChinese()

    Box(modifier = modifier.nestedScroll(connection)) {
        // 内容整体跟着下拉量走一点，形成「拉着走」的手感
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = settle.value * 0.45f },
        ) {
            content()
        }

        // 指示器：始终在顶部，随下拉下移
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = topInset + 12.dp)
                .graphicsLayer { translationY = settle.value * 0.55f - 46.dp.toPx() }
                .alpha(if (refreshing) 1f else progress),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            RefreshDisk(progress = progress, refreshing = refreshing)
            Text(
                text = if (refreshing) {
                    if (zh) "正在刷新…" else "Refreshing…"
                } else if (progress >= 0.86f) {
                    if (zh) "松开刷新" else "Release to refresh"
                } else {
                    if (zh) "下拉刷新" else "Pull to refresh"
                },
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                style = MiuixTheme.textStyles.body2,
                fontSize = 11.sp,
            )
        }
    }
}


/**
 * 下拉刷新的圆形指示器：一圈底轨 + 一圈进度弧，刷新时整圈匀速自转。
 *
 * 之前是一条 2dp 的细线加「万象集」三个小字，用户根本看不出是在刷新，
 * 所以改成有明确形状的圆盘 + 下面的文字说明。
 */
@Composable
private fun RefreshDisk(progress: Float, refreshing: Boolean) {
    val color = MiuixTheme.colorScheme.primary
    val track = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val spin = rememberInfiniteTransition(label = "refresh-spin")
    val angle by spin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "refresh-angle",
    )
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(MiuixTheme.colorScheme.surfaceContainer),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(5.dp)
                .graphicsLayer { if (refreshing) rotationZ = angle },
        ) {
            val stroke = 2.5.dp.toPx()
            drawArc(
                color = track,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            val sweep = if (refreshing) 288f else 360f * progress.coerceIn(0f, 1f)
            if (sweep > 0f) {
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }
    }
}

/** 一条线：下拉时按进度变长，刷新时一小段匀速从左扫到右。 */
@Composable
fun LinearSweepBar(
    progress: Float,
    active: Boolean,
    color: androidx.compose.ui.graphics.Color,
    trackColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    width: Dp = 132.dp,
    height: Dp = 2.5.dp,
) {
    val radius = RoundedCornerShape(height / 2)
    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .clip(radius)
            .background(trackColor),
    ) {
        if (active) {
            val transition = rememberInfiniteTransition(label = "sweep")
            val sweep by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1150, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "sweepX",
            )
            val segment = 0.34f
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(segment)
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        layout(placeable.width, placeable.height) {
                            val travel = (constraints.maxWidth - placeable.width).coerceAtLeast(0)
                            placeable.placeRelative((travel * sweep).toInt(), 0)
                        }
                    }
                    .background(color, radius),
            )
        } else {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .background(color, radius),
            )
        }
    }
}

/** 骨架块：一个柔和的圆角矩形，带呼吸。 */
@Composable
fun SkeletonBlock(
    modifier: Modifier = Modifier,
    corner: Dp = 10.dp,
    baseAlpha: Float = 0.07f,
) {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val pulse by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 820, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )
    Box(
        modifier
            .clip(RoundedCornerShape(corner))
            .background(MiuixTheme.colorScheme.onSurface.copy(alpha = baseAlpha * pulse)),
    )
}

/** 列表骨架：分类宫格 + 若干行「图标 + 两条线」的轮廓。 */
@Composable
fun MarketListSkeleton(
    modifier: Modifier = Modifier,
    topPadding: Dp = 0.dp,
    rows: Int = 7,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = topPadding),
    ) {
        Spacer(Modifier.height(4.dp))
        SkeletonBlock(Modifier.padding(start = 16.dp).width(56.dp).height(20.dp))
        Spacer(Modifier.height(14.dp))
        // 两排分类圆角块
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            repeat(2) {
                Row(Modifier.fillMaxWidth()) {
                    repeat(5) {
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            SkeletonBlock(Modifier.size(46.dp), corner = 16.dp)
                            Spacer(Modifier.height(7.dp))
                            SkeletonBlock(Modifier.width(26.dp).height(9.dp), corner = 4.dp)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        SkeletonBlock(Modifier.padding(start = 16.dp).width(72.dp).height(20.dp))
        Spacer(Modifier.height(14.dp))
        repeat(rows) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SkeletonBlock(Modifier.size(52.dp), corner = 14.dp)
                Spacer(Modifier.width(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    SkeletonBlock(Modifier.width(150.dp).height(13.dp), corner = 5.dp)
                    SkeletonBlock(Modifier.width(96.dp).height(10.dp), corner = 4.dp)
                }
            }
        }
    }
}

/** 纯列表骨架：只画「图标 + 两条线」，给分类页、历史版本、已保存包这类列表用。 */
@Composable
fun AppListSkeleton(
    modifier: Modifier = Modifier,
    rows: Int = 9,
) {
    Column(modifier.fillMaxSize()) {
        repeat(rows) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SkeletonBlock(Modifier.size(52.dp), corner = 14.dp)
                Spacer(Modifier.width(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    SkeletonBlock(Modifier.width(140.dp).height(13.dp), corner = 5.dp)
                    SkeletonBlock(Modifier.width(92.dp).height(10.dp), corner = 4.dp)
                }
            }
        }
    }
}
