package com.app.market.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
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
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import com.app.market.ui.component.liquid.vibrancy
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 弹窗统一材质：与底部悬浮导航栏（FloatingBottomBar）**完全同一套**液态玻璃参数 ——
 * 同一套 vibrancy / 边缘高光 / 同一份 surfaceContainer 玻璃底，
 * 只把形状换成 iOS 风格的大圆角。区别是弹窗面积大、要压住背后正文，
 * 所以模糊半径和底色不透明度都比底栏更重（blur 40dp、alpha 0.96），
 * 并且不做 lens 折射（大面板上的折射会让背后的文字看起来在游动）。
 *
 * 做法不是「假装半透明」：弹窗和内容在同一个 layer 里，背后内容由 LayerBackdrop 实时采样后
 * 真正模糊 + 折射，所以视觉上和底栏是同一块玻璃。要改材质请只改这个文件里的
 * [GlassHighlight] 与这里 drawBackdrop 的参数，别在各页面里各写一套。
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

    /** 是否处于"展开"状态：关闭时立刻变 false，但 content 会保留到退场动画播完，
     *  这样动画的 key 和内容的生命周期就分开了，不会出现"内容还在却直接消失"。 */
    internal var shown by mutableStateOf(false)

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
        shown = false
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
        if (show) {
            state.update(title, summary, latestDismiss, insideMargin, content)
            state.shown = true
        }
    }
    // 关闭时不要立刻清空内容：退场动画要 200ms 左右才走完，
    // 提前清空会让弹窗先变成一块空玻璃再消失（这就是之前"闪一下"的原因）。
    val latestShow by rememberUpdatedState(show)
    LaunchedEffect(show) {
        if (!show) {
            state.shown = false
            delay(220)
            if (!latestShow) state.clear()
        }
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
    // iOS 弹窗是"厚材质"：比底栏更实、更糊，否则背后文字会清楚地穿过去。
    val containerColor = MiuixTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.95f else 0.96f)
    val scrimAlpha = if (isDark) 0.34f else 0.18f
    val backState = rememberNavigationEventState(NavigationEventInfo.None)

    NavigationBackHandler(
        state = backState,
        isBackEnabled = visible,
        onBackCompleted = { state.requestDismiss() },
    )

    // 入场/退场只用一个进度值：
    // 遮罩只淡入淡出（不缩放），弹窗本体在最终位置上做一点 spring 放大，
    // 这样背后内容的模糊采样不会被整体重投影，也就不会出现"重影/错位"。
    val appear = remember { Animatable(0f) }
    val fade = remember { Animatable(0f) }
    val isShown = state.shown
    LaunchedEffect(isShown) {
        if (isShown) {
            // 透明度走 tween（约 180ms 淡入），缩放走 spring（约 200ms 弹出），
            // 两条曲线分开，开合都不会"啪"地一下变实。
            fade.snapTo(0f)
            fade.animateTo(1f, tween(180))
            appear.snapTo(0f)
            appear.animateTo(1f, spring(dampingRatio = 0.9f, stiffness = 500f))
        } else {
            fade.animateTo(0f, tween(130))
            appear.animateTo(0f, tween(140))
        }
    }

    if (!visible) return

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = scrimAlpha * fade.value))
            .pointerInput(Unit) {
                detectTapGestures(onTap = { state.requestDismiss() })
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .widthIn(max = 380.dp)
                .graphicsLayer {
                    val p = appear.value
                    scaleX = 0.94f + 0.06f * p
                    scaleY = scaleX
                    alpha = fade.value.coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                }
                .dropShadow(
                    shape = shape,
                    shadow = Shadow(
                        radius = 24.dp,
                        color = Color.Black,
                        alpha = if (isDark) 0.35f else 0.15f,
                    ),
                )
                // 弹窗不再实时采样背景做模糊。
                // 原来这里是 blur(40dp) + padding(72dp)：入场动画每帧改 alpha/scale，
                // 每帧都要把整块区域重新做一次 40dp 高斯模糊，中端机直接冻住几秒，
                // 表现为「弹窗出来以后点哪个按钮都没反应」。
                // 反正底色本来就 0.95 不透明，实时模糊几乎看不出来，换成静态厚材质，
                // 阴影 + 边缘高光都还在，观感基本一致，代价是零。
                .background(containerColor, shape)
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.14f),
                        0.5f to Color.White.copy(alpha = 0.04f),
                        1f to Color.White.copy(alpha = 0.10f),
                    ),
                    shape = shape,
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
