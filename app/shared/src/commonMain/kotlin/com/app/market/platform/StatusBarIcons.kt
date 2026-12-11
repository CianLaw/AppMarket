package com.app.market.platform

import androidx.compose.runtime.Composable

/**
 * 切换状态栏图标深浅。
 * 关于页铺的是深色碎片背景，浅色主题下系统会给深色图标，压在深紫上几乎看不见，
 * 所以在那个页面强制用浅色图标，离开时恢复。
 */
@Composable
expect fun LightStatusBarIcons(lightIcons: Boolean)
