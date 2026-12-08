package com.app.market.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.blur.highlight.BloomStroke
import top.yukonga.miuix.kmp.blur.highlight.Highlight
import top.yukonga.miuix.kmp.blur.highlight.LightPosition
import top.yukonga.miuix.kmp.blur.highlight.LightSource
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import com.app.market.ui.component.liquid.lens
import com.app.market.ui.component.liquid.vibrancy
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 弹窗统一材质：与底部悬浮导航栏（FloatingBottomBar）**完全同一套**液态玻璃参数 ——
 * 同一组 vibrancy / blur(4dp) / lens(24dp) / 边缘高光，同一份 surfaceContainer 40% 透明底，
 * 只把形状换成 iOS 风格的大圆角。
 *
 * 做法不是「假装半透明」：弹窗和内容在同一个 layer 里，背后内容由 LayerBackdrop 实时采样后
 * 真正模糊 + 折射，所以视觉上和底栏是同一块玻璃。要改材质请只改这个文件里的
 * [GlassHighlight] 与 [glassSurface] 参数，别在各页面里各写一套。
 */

/** 与底栏 indicatorSpecular 同款的边缘高光（BloomStroke 双峰白光）。 */
private val GlassHighlight = Highlight(
    width = 1.dp,
    alpha = 1f,
    style = BloomStroke(
        color = Color.White.copy(alpha = 0.12f),
        innerBlurRadius = 2.dp,
        primaryLight = LightSource(
            position = LightPosition(0.5f, -0.3f, -0.05f),
            color = Color.White,
            intensity = 1f,
        ),
        secondaryLight = LightSource(
            position = LightPosition(0.5f, 0.8f, -0.5f),
            color = Color.White,
            intensity = 0.4f,
        ),
        dualPeak = true,
    ),
)

/** iOS 弹窗同款圆角（30dp，约等于 iOS 的 14pt 视觉圆角）。 */
private val GlassDialogCorner = 30.dp

@Stable
class GlassDialogState {
    internal var content by mutableStateOf<(@Composable ColumnScope.() -> Unit)?>(null)
    internal var title by mutableStateOf<String?>(null)
    internal var summary by mutableStateOf<String?>(null)
    internal var onDismiss by mutableStateOf<(() -> Unit)?>(null)
    internal var insideMargin by mutableStateOf<DpSize?>(null)

    internal fun update(
        title: String?,
        summary: String?,
        onDismiss: () -> Unit,
        insideMargin: DpSize?,
        content: @Composable ColumnScope.() -> Unit,
    ) {
        this.title = title
        this.summary = summary
        this.onDismiss = onDismiss
        this.insideMargin = insideMargin
        this.content = content
    }

    internal fun clear() {
        content = null
        title = null
        summary = null
        onDismiss = null
        insideMargin = null
    }

    internal fun requestDismiss() {
        onDismiss?.invoke()
    }

    val isVisible: Boolean get() = content != null
}

val LocalGlassDialog = compositionLocalOf<GlassDialogState?> { null }

@Composable
fun rememberGlassDialogState(): GlassDialogState = remember { GlassDialogState() }

/**
 * 玻璃弹窗。参数与原来用的 miuix `WindowDialog` / `OverlayDialog` 保持一致，
 * 页面里只要把组件名换掉即可，不需要改任何业务逻辑。
 */
@Composable
fun GlassDialog(
    show: Boolean,
    onDismissRequest: () -> Unit,
    title: String? = null,
    summary: String? = null,
    insideMargin: DpSize? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val state = LocalGlassDialog.current ?: return
    val latestDismiss by rememberUpdatedState(onDismissRequest)
    SideEffect {
        if (show) state.update(title, summary, latestDismiss, insideMargin, content)
    }
    LaunchedEffect(show) {
        if (!show) state.clear()
    }
}

/**
 * 宿主：放在导航容器根部，自己不做窗口，直接覆盖在页面之上，
 * 这样它的 Backdrop 能采到真实页面内容，模糊才是真的。
 */
@Composable
fun GlassDialogHost(
    state: GlassDialogState,
    backdrop: LayerBackdrop,
    modifier: Modifier = Modifier,
) {
    val content = state.content
    val visible = content != null
    val isDark = isSystemInDarkTheme()
    val shape = remember { RoundedCornerShape(GlassDialogCorner) }
    val containerColor = MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.4f)
    val backState = rememberNavigationEventState(NavigationEventInfo.None)

    NavigationBackHandler(
        state = backState,
        isBackEnabled = visible,
        onBackCompleted = { state.requestDismiss() },
    )

    AnimatedVisibility(
        visible = visible,
        modifier = modifier.fillMaxSize(),
        enter = fadeIn(tween(160)) + scaleIn(initialScale = 0.94f, animationSpec = tween(200)),
        exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.97f, animationSpec = tween(120)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (isDark) 0.42f else 0.26f))
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { state.requestDismiss() })
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .widthIn(max = 380.dp)
                    .dropShadow(
                        shape = shape,
                        shadow = Shadow(
                            radius = 24.dp,
                            color = Color.Black,
                            alpha = if (isDark) 0.35f else 0.15f,
                        ),
                    )
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { shape },
                        effects = {
                            padding = 60.dp.toPx()
                            vibrancy()
                            blur(4.dp.toPx(), 4.dp.toPx())
                            lens(
                                refractionHeight = 24.dp.toPx(),
                                refractionAmount = 24.dp.toPx(),
                            )
                        },
                        highlight = { GlassHighlight.copy(alpha = 0.75f) },
                        onDrawSurface = { drawRect(containerColor) },
                    )
                    .pointerInput(Unit) { detectTapGestures(onTap = {}) },
            ) {
                Column(
                    modifier = Modifier
                        .heightIn(max = 560.dp)
                        .padding(
                            horizontal = state.insideMargin?.width ?: 20.dp,
                            vertical = state.insideMargin?.height ?: 18.dp,
                        ),
                ) {
                    state.title?.takeIf { it.isNotBlank() }?.let { title ->
                        Text(
                            text = title,
                            color = MiuixTheme.colorScheme.onSurface,
                            style = MiuixTheme.textStyles.title3,
                        )
                    }
                    if (state.title != null && state.summary != null) {
                        Box(modifier = Modifier.heightIn(min = 4.dp))
                    }
                    state.summary?.takeIf { it.isNotBlank() }?.let { summary ->
                        Text(
                            text = summary,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            style = MiuixTheme.textStyles.body2,
                        )
                    }
                    if (state.title != null || state.summary != null) {
                        Box(modifier = Modifier.heightIn(min = 12.dp))
                    }
                    content?.invoke(this)
                }
            }
        }
    }
}

/**
 * 在根部铺一层 layerBackdrop，弹窗玻璃采样这一层（包含整页内容）。
 * 用法：`Modifier.glassDialogBackdrop(backdrop)` 包住页面容器。
 */
fun Modifier.glassDialogBackdrop(backdrop: LayerBackdrop): Modifier = this.layerBackdrop(backdrop)

@Composable
fun rememberGlassDialogBackdrop(): LayerBackdrop {
    val surfaceColor = MiuixTheme.colorScheme.surface
    return rememberLayerBackdrop {
        drawRect(surfaceColor)
        drawContent()
    }
}

/** 给需要覆盖整个导航栈的宿主用：一次性提供 state + backdrop + 宿主。 */
@Composable
fun ProvideGlassDialog(
    state: GlassDialogState,
    backdrop: LayerBackdrop,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalGlassDialog provides state) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxSize().glassDialogBackdrop(backdrop)) {
                content()
            }
            GlassDialogHost(state = state, backdrop = backdrop)
        }
    }
}
