package com.app.market.ui.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.app.market.ui.theme.AppRadius
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 骨架屏（加载占位）。
 *
 * 思路：网络请求还在路上的时候先按真实布局把「形状」摆出来（图标方块 / 标题条 / 按钮条），
 * 整块做一个很轻的呼吸动画，让用户知道是在加载而不是卡住。内容一到就整体换成真实列表，
 * 不会出现「转圈空白」那种干等的感觉。
 */

/** 骨架统一的呼吸节奏；内容还没出来时靠它表示「还活着」。 */
@Composable
private fun skeletonBreath(): Float {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(760, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "skeletonAlpha",
    )
    return alpha
}

/** 基础灰块：所有骨架元素的原子。alpha 传呼吸值即可。 */
@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    corner: Dp = AppRadius.tiny,
    breath: Float = 1f,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(corner))
            .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.07f * breath)),
    )
}

/** 一行应用：圆角图标 + 名称条 + 副标题条 + 右侧操作胶囊。 */
@Composable
fun SkeletonAppRow(modifier: Modifier = Modifier) {
    val breath = skeletonBreath()
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SkeletonBox(Modifier.size(56.dp), corner = AppRadius.panel, breath = breath)
        Spacer(Modifier.width(14.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            SkeletonBox(Modifier.fillMaxWidth(0.52f).height(14.dp), breath = breath)
            SkeletonBox(Modifier.fillMaxWidth(0.34f).height(11.dp), breath = breath)
        }
        Spacer(Modifier.width(12.dp))
        SkeletonBox(Modifier.size(width = 64.dp, height = 30.dp), corner = 15.dp, breath = breath)
    }
}

/** 整块列表骨架：搜索 / 更新 / 历史这类「一行一个应用」的页面直接用。 */
@Composable
fun SkeletonAppList(count: Int = 6, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        repeat(count) { SkeletonAppRow() }
    }
}

/** 今日页的大卡片：16:9 封面 + 标题 + 摘要。 */
@Composable
fun SkeletonFeaturedCard(modifier: Modifier = Modifier) {
    val breath = skeletonBreath()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SkeletonBox(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f),
            corner = AppRadius.card,
            breath = breath,
        )
        SkeletonBox(Modifier.fillMaxWidth(0.68f).height(16.dp), breath = breath)
        SkeletonBox(Modifier.fillMaxWidth(0.42f).height(12.dp), breath = breath)
    }
}

/** 详情页骨架：大图标 + 标题 + 按钮 + 两段正文。 */
@Composable
fun SkeletonAppDetail(modifier: Modifier = Modifier) {
    val breath = skeletonBreath()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SkeletonBox(Modifier.size(84.dp), corner = AppRadius.card, breath = breath)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SkeletonBox(Modifier.fillMaxWidth(0.6f).height(18.dp), breath = breath)
                SkeletonBox(Modifier.fillMaxWidth(0.4f).height(12.dp), breath = breath)
            }
        }
        SkeletonBox(Modifier.fillMaxWidth().height(44.dp), corner = AppRadius.panel, breath = breath)
        SkeletonBox(Modifier.fillMaxWidth().height(120.dp), corner = AppRadius.card, breath = breath)
        SkeletonBox(Modifier.fillMaxWidth(0.8f).height(12.dp), breath = breath)
        SkeletonBox(Modifier.fillMaxWidth(0.65f).height(12.dp), breath = breath)
    }
}
