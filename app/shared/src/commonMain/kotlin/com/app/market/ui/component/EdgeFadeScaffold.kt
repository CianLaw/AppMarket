package com.app.market.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.TopAppBarDefaults
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.app.market.ui.component.blur.rememberBlurBackdrop

/**
 * 没有折叠大标题的页面用这套：顶栏固定高度，靠一条渐变/渐进模糊带代替分割线和实色底。
 *
 * 和 [MarketScaffold] 的区别只在于顶栏形态（这个不折叠），边缘处理完全一致：
 * 顶栏永远透明，后面压一条「从上往下化开」的带子；底部同样压一条。
 *
 * [content] 拿到的 [Modifier] 必须挂到滚动容器上（`Modifier.then(backdropModifier)`），
 * 否则模糊没有取样源，只有渐变。
 */
@Composable
fun EdgeFadeScaffold(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    topBarOverride: (@Composable (ScrollBehavior) -> Unit)? = null,
    scrollBehavior: ScrollBehavior = MiuixScrollBehavior(),
    content: @Composable (innerPadding: PaddingValues, backdropModifier: Modifier) -> Unit,
) {
    val backdrop = rememberBlurBackdrop()
    val surfaceColor = MiuixTheme.colorScheme.surface
    val density = LocalDensity.current
    val topFadeHeight = with(density) { WindowInsets.statusBars.getTop(density).toDp() } +
        TopAppBarDefaults.CollapsedHeight + 16.dp
    val bottomFadeHeight = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() } + 40.dp

    Scaffold(
        topBar = {
            Box {
                EdgeFade(
                    height = topFadeHeight,
                    top = true,
                    backdrop = backdrop,
                    surfaceColor = surfaceColor,
                )
                if (topBarOverride != null) {
                    topBarOverride(scrollBehavior)
                } else {
                    SmallTopAppBar(
                        title = title,
                        color = Color.Transparent,
                        scrollBehavior = scrollBehavior,
                        navigationIcon = {
                            if (onBack != null) CircleBackButton(onClick = onBack)
                        },
                        actions = actions,
                    )
                }
            }
        },
    ) { innerPadding ->
        val backdropModifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier
        Box(modifier = Modifier.fillMaxSize()) {
            content(innerPadding, backdropModifier)
            EdgeFade(
                height = bottomFadeHeight,
                top = false,
                backdrop = backdrop,
                surfaceColor = surfaceColor,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}
