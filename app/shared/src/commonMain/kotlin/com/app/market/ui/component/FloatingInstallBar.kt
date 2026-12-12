package com.app.market.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.market.domain.model.download.DownloadPhase
import com.app.market.domain.model.download.DownloadState
import com.app.market.resources.Res
import com.app.market.resources.install
import com.app.market.resources.download_resume
import com.app.market.resources.downloading_short
import com.app.market.resources.installing_short
import com.app.market.resources.retry
import com.app.market.ui.model.AppActionKind
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 品牌橙，跟图标和网站同一支色；原来是 iOS 系统绿，深色界面里那块绿最扎眼。 */
private val InstallGreen = Color(0xFFFF5A2B)
private val InstallGreenDark = Color(0xFFC2410F)

private val BarHeight = 54.dp
private val BarShape = RoundedCornerShape(27.dp)

/**
 * 详情页底部的悬浮安装条。
 *
 * 一个控件承担四种角色，不再往页面里塞第二个按钮：
 *  - 未开始：绿色实心「安装 / 更新 / 打开」
 *  - 下载中：整条变成进度条，绿色从左往右长，中间是百分比
 *  - 已暂停：进度条保留，文字换成「继续下载」
 *  - 下载完：绿色「安装」
 *
 * 之所以做悬浮而不是塞在页面里，是因为详情页能滚很长，按钮会滚走——用户看不到进度
 * 就不知道下到哪了。
 */
@Composable
fun FloatingInstallBar(
    state: DownloadState?,
    actionText: String,
    actionKind: AppActionKind,
    enabled: Boolean,
    onAction: () -> Unit,
    onResume: () -> Unit,
    onInstall: () -> Unit,
    onCancel: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val insetBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val phase = state?.phase

    val active = phase == DownloadPhase.QUEUED ||
        phase == DownloadPhase.DOWNLOADING ||
        phase == DownloadPhase.INSTALLING ||
        phase == DownloadPhase.AWAITING_USER_ACTION ||
        phase == DownloadPhase.PAUSED

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 12.dp + insetBottom),
    ) {
        when {
            state != null && active -> {
                val target = ((state.progress ?: 0).coerceIn(0, 100)) / 100f
                val fraction by animateFloatAsState(
                    targetValue = target,
                    animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                    label = "floatingInstallFraction",
                )
                val paused = state.phase == DownloadPhase.PAUSED
                val label = when {
                    paused -> stringResource(Res.string.download_resume)
                    state.phase == DownloadPhase.INSTALLING -> stringResource(Res.string.installing_short)
                    state.progress == null -> stringResource(Res.string.downloading_short)
                    else -> "${state.progress}%"
                }
                // 填充面积过了半，白字才压得住；不到半就用深绿，别让白字漂在浅轨道上
                val contentColor by animateColorAsState(
                    targetValue = if (fraction > 0.45f) Color.White else InstallGreenDark,
                    animationSpec = tween(220),
                    label = "floatingInstallContent",
                )
                val track = InstallGreen.copy(alpha = if (paused) 0.14f else 0.20f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(BarHeight)
                        .clip(BarShape)
                        .background(track)
                        .pressScale(0.975f)
                        .clickable(enabled = true) {
                            if (paused) onResume() else onCancel(state.packageName)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(fraction)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        InstallGreen.copy(alpha = if (paused) 0.55f else 1f),
                                        InstallGreen.copy(alpha = if (paused) 0.45f else 1f),
                                    ),
                                ),
                            ),
                    )
                    Text(
                        text = label,
                        color = contentColor,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            else -> {
                val label = when {
                    !enabled -> actionText
                    state?.isComplete == true -> stringResource(Res.string.install)
                    state?.phase == DownloadPhase.FAILED -> stringResource(Res.string.retry)
                    else -> actionText
                }
                val container by animateColorAsState(
                    targetValue = if (actionKind == AppActionKind.OPEN) {
                        MiuixTheme.colorScheme.surfaceContainer
                    } else {
                        InstallGreen
                    },
                    animationSpec = tween(220),
                    label = "floatingInstallContainer",
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(BarHeight)
                        .clip(BarShape)
                        .background(container)
                        .pressScale(0.975f)
                        .clickable(enabled = enabled || actionKind == AppActionKind.OPEN) {
                            when {
                                state?.isComplete == true -> onInstall()
                                else -> onAction()
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        color = if (actionKind == AppActionKind.OPEN) {
                            MiuixTheme.colorScheme.onSurface
                        } else {
                            Color.White
                        },
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
