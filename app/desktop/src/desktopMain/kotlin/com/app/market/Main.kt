package com.app.market

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowScope
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.app.market.data.platform.DebugLogging
import com.app.market.di.dataModules
import com.app.market.di.uiPlatformModule
import com.app.market.di.viewModelModule
import com.app.market.platform.setupImageLoader
import com.app.market.resources.Res
import com.app.market.resources.ic_launcher
import java.awt.Frame
import java.awt.Point
import java.awt.event.WindowEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import org.jetbrains.compose.resources.painterResource
import org.koin.core.context.startKoin

fun main() {
    // macOS：整个 app（含系统标题栏）强制深色 Aqua。
    // 不设的话标题栏跟着系统浅色走，变成一条浅蓝灰压在深色内容上，很割裂。
    if (System.getProperty("os.name").orEmpty().contains("Mac")) {
        System.setProperty("apple.awt.application.appearance", "NSAppearanceNameDarkAqua")
    }
    DebugLogging.enabled = System.getProperty("appmarket.debug")?.toBooleanStrictOrNull() ?: false
    // 桌面端默认中文 + 深色：手机端用户就是用深色，电脑上突然一片白很割裂。
    // 只在本机还没选过主题（system）时落一次 dark，之后用户在设置里改就听用户的。
    runCatching { java.util.Locale.setDefault(java.util.Locale.SIMPLIFIED_CHINESE) }
    val koinApplication = startKoin {
        modules(*dataModules.toTypedArray(), uiPlatformModule, viewModelModule)
    }
    setupImageLoader(koinApplication.koin.get())
    runCatching {
        val theme = koinApplication.koin.get<com.app.market.domain.repository.ThemePreferencesRepository>()
        println("[wm] theme initial=" + theme.colorMode.value)
        if (theme.colorMode.value == "system") {
            kotlinx.coroutines.runBlocking {
                theme.setColorMode(if (System.getProperty("appmarket.light") != null) "light" else "dark")
            }
        }
        println("[wm] theme after=" + theme.colorMode.value)
    }
    application {
        // 桌面走宽屏布局：左侧分类、顶部悬浮导航，所以给一个正常的窗口尺寸，
        // 而不是把手机那套 420×860 的竖屏直接搬过来。
        val state = rememberWindowState(
            size = DpSize(1240.dp, 820.dp),
            position = WindowPosition.Aligned(Alignment.Center),
        )
        val baseIcon = painterResource(Res.drawable.ic_launcher)
        val windowIcon = remember(baseIcon) { RoundedCornerPainter(baseIcon, cornerRadiusFraction = 0.23f) }
        Window(
            state = state,
            onCloseRequest = {
                // 尽力让在途 IO 收尾；桌面端任务状态不持久化，不等它落完
                runCatching { koinApplication.koin.get<CoroutineScope>().cancel() }
                exitApplication()
            },
            title = "",
            icon = windowIcon,
        ) {
            // macOS 原生做法：标题栏透明 + 内容延伸到标题栏，红绿灯浮在内容上。
            // 这样既是系统窗口（可拖拽缩放、绿灯全屏），又不用忍受一条 28px 的实心标题栏。
            LaunchedEffect(Unit) {
                (window as? javax.swing.JFrame)?.rootPane?.let { rp ->
                    rp.putClientProperty("apple.awt.fullWindowContent", true)
                    rp.putClientProperty("apple.awt.transparentTitleBar", true)
                    rp.putClientProperty("apple.awt.windowTitleVisible", false)
                }
            }
            // 窗口底色先铺一层，避免主题切到深色时四周还露白
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0A0A0C)),
            ) {
                App(fallbackColorMode = if (System.getProperty("appmarket.light") != null) "light" else "dark")
            }
        }
    }
}

/**
 * 去掉系统标题栏后，拖动、最小化、最大化、关闭都得自己接。
 * 只在最上面 12dp 铺拖动区，按钮浮在右上角，平时压到 22% 透明度，鼠标进窗口才亮起来。
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun WindowScope.WindowChrome() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        window.location = Point(window.x + drag.x.toInt(), window.y + drag.y.toInt())
                    }
                },
        )
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 9.dp, end = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            LightDot(Color(0xFFFEBC2E)) { (window as? Frame)?.let { it.extendedState = Frame.ICONIFIED } }
            LightDot(Color(0xFF28C840)) {
                (window as? Frame)?.let {
                    it.extendedState =
                        if (it.extendedState == Frame.MAXIMIZED_BOTH) Frame.NORMAL else Frame.MAXIMIZED_BOTH
                }
            }
            LightDot(Color(0xFFFF5F57)) {
                window.dispatchEvent(WindowEvent(window, WindowEvent.WINDOW_CLOSING))
            }
        }
    }
}

@Composable
private fun LightDot(color: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .size(12.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.55f))
            .clickable(onClick = onClick),
    )
}

private class RoundedCornerPainter(
    private val painter: Painter,
    private val cornerRadiusFraction: Float,
) : Painter() {
    override val intrinsicSize: Size get() = painter.intrinsicSize

    override fun DrawScope.onDraw() {
        val radius = size.minDimension * cornerRadiusFraction
        val path = Path().apply {
            addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(radius, radius)))
        }
        clipPath(path) {
            with(painter) { draw(size) }
        }
    }
}
