package com.app.market.ui.navigation

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.graphics.TransformOrigin
import top.yukonga.miuix.kmp.nav.transition.NavMotion
import top.yukonga.miuix.kmp.nav.transition.NavSettleSpec
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransition
import top.yukonga.miuix.kmp.nav.transition.navGraphicsTransition

/**
 * 详情页转场：整页从略小、透明的状态"就地放大"到全屏，取代默认的横向滑入。
 *
 * miuix 的 NavTransition 只暴露 [NavTransitionScope.relativeDepth] 这一个驱动量：
 * 新页面刚从栈里出现时它接近 1（页面还没就位），动画结束后归 0。
 * 因此放大比例写成 `0.90 → 1.00`、透明度 `0 → 1`，随 relativeDepth 归零而收敛。
 *
 * 右滑返回手势保留（dismissDirection = LeftToRight），手势期间 relativeDepth 由手指驱动，
 * 页面会跟着手势往回缩，和系统返回手势的观感一致。
 */
private val DetailZoomMotion = NavMotion(
    // 进场/退场都走同一条曲线，时长贴近 iOS 的共享元素转场
    commit = NavSettleSpec.Tween(340, FastOutSlowInEasing),
    cancel = NavSettleSpec.Tween(220, FastOutSlowInEasing),
    programmatic = NavSettleSpec.Tween(340, FastOutSlowInEasing),
)

/** 未就位时的缩放比例：小一点显得"从远处推近"，太大反而糊。 */
private const val ZoomStartScale = 0.94f

/** 有图标位置时的起始缩放：从图标那么小的地方撑开，视觉上才像"图标长成整页"。 */
private const val IconZoomStartScale = 0.34f

/** 未就位时的透明度：留一点底，避免整页从纯透明里长出来。 */
private const val ZoomStartAlpha = 0.20f

val DetailZoomTransition: NavTransition = navGraphicsTransition(
    opaqueDepth = 0f,
    dismissDirection = NavSwipeDirection.LeftToRight,
    motion = DetailZoomMotion,
    // 底层页面随新页面推进而轻微压暗，让放大的那层有浮起感
    scrim = { scope -> (1f - scope.relativeDepth.coerceIn(0f, 1f)) * 0.18f },
    block = { scope ->
        val depth = scope.relativeDepth.coerceIn(0f, 1f)
        val settled = 1f - depth
        // 有图标位置就从图标那儿长出来（起始更小、完全透明），没有就退回整页居中放大
        val fromIcon = AppLaunchOrigin.hasIconOrigin
        val startScale = if (fromIcon) IconZoomStartScale else ZoomStartScale
        val startAlpha = if (fromIcon) 0f else ZoomStartAlpha
        val scale = startScale + (1f - startScale) * settled
        scaleX = scale
        scaleY = scale
        alpha = startAlpha + (1f - startAlpha) * settled
        transformOrigin = TransformOrigin(AppLaunchOrigin.originX, AppLaunchOrigin.originY)
    },
)
