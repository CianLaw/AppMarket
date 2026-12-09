package com.app.market.ui.theme

import androidx.compose.ui.unit.dp

/**
 * 全局圆角口径。
 *
 * iOS 的大卡片视觉半径大致是屏宽的 6%，在 390~412dp 的手机上就是 24dp 上下；
 * 卡片里面再小一号的面板用 18dp，角标级别的用 8dp。
 * 之前这些值散落在各处（10/12/14/16/17/18dp），这次统一收在这里。
 */
object AppRadius {
    /** 页面级大卡片：设置分组、概览卡、继续探索卡、详情页大卡 */
    val card = 24.dp

    /** 卡片内部的小面板、应用图标块 */
    val panel = 18.dp

    /** 徽章、很小的色块 */
    val tiny = 8.dp
}
