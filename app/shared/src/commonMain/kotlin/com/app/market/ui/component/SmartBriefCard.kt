package com.app.market.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.market.resources.Res
import com.app.market.resources.brief_what
import com.app.market.resources.brief_who
import com.app.market.resources.brief_watch
import com.app.market.resources.collapse_change_log
import com.app.market.resources.expand_change_log
import com.app.market.resources.smart_brief_title
import com.app.market.ui.util.SmartBrief
import com.app.market.ui.util.isChineseUi
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.ChevronForward
import top.yukonga.miuix.kmp.icon.extended.MindMap
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.app.market.ui.theme.AppRadius

/**
 * 详情页「智能摘要」折叠卡：默认收起，只露一行标题和「展开」，
 * 点开才展开三行（是什么 / 适合谁 / 注意什么）。
 * 内容由 [com.app.market.ui.util.buildSmartBrief] 离线预生成，进页面就有，不需要等请求。
 */
@Composable
fun SmartBriefCard(
    brief: SmartBrief,
    modifier: Modifier = Modifier,
    extra: (@Composable () -> Unit)? = null,
) {
    var expanded by remember(brief.headline) { mutableStateOf(false) }
    // 桌面宽屏下这一块只有一行字却横跨 940dp，空得发飘。
    // 收起状态压成一条 36dp 的窄条（图标 + 标题 + 展开），点开才铺开三行。
    val labelFontSize = 11.sp
    val labelWidth = if (isChineseUi()) {
        with(LocalDensity.current) { labelFontSize.toDp() * 3 + 2.dp }
    } else {
        96.dp
    }
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) -90f else 90f,
        label = "smartBriefArrow",
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.045f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = MiuixIcons.MindMap,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(Res.string.smart_brief_title),
                color = MiuixTheme.colorScheme.onSurface,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = brief.headline,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = MiuixIcons.ChevronForward,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier
                    .size(15.dp)
                    .rotate(arrowRotation),
            )
        }
        if (expanded) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            ) {
                BriefLine(
                    label = stringResource(Res.string.brief_what),
                    text = brief.headline,
                    emphasis = true,
                    labelWidth = labelWidth,
                    labelSize = labelFontSize,
                )
                BriefLine(
                    label = stringResource(Res.string.brief_who),
                    text = brief.audience,
                    labelWidth = labelWidth,
                    labelSize = labelFontSize,
                )
                BriefLine(
                    label = stringResource(Res.string.brief_watch),
                    text = brief.caution,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    labelWidth = labelWidth,
                    labelSize = labelFontSize,
                )
                if (extra != null) {
                    extra()
                }
            }
        }
    }
}

/**
 * 详情页通用折叠区块：一行「圆形图标 + 标题 + 展开/收起 + 箭头」，展开后是留白内容。
 * 底色压到几乎看不见，跟详情页背景融在一起。
 */
@Composable
fun CollapsibleSection(
    title: String,
    icon: ImageVector,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    // chevron 本身朝右，收起时转到 90°（朝下），展开时 -90°（朝上）
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) -90f else 90f,
        label = "collapseArrow",
    )
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        cornerRadius = AppRadius.card,
        insideMargin = PaddingValues(0.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.10f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = title,
                    color = MiuixTheme.colorScheme.onSurface,
                    style = MiuixTheme.textStyles.title4.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(
                        if (expanded) Res.string.collapse_change_log else Res.string.expand_change_log
                    ),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = MiuixIcons.ChevronForward,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier
                        .size(18.dp)
                        .rotate(arrowRotation),
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 16.dp),
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun BriefLine(
    label: String,
    text: String,
    emphasis: Boolean = false,
    color: Color = MiuixTheme.colorScheme.onSurface,
    labelWidth: Dp = 48.dp,
    labelSize: TextUnit = 12.sp,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        // 标签必须一行写完：之前固定 48dp 卡住「是什么」，折成「是什 / 么」两行，
        // 三行标签高低不齐，看着最脏的就是这个。
        Text(
            text = label,
            color = MiuixTheme.colorScheme.primary,
            fontSize = labelSize,
            lineHeight = 20.sp,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.width(labelWidth),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            color = if (emphasis) MiuixTheme.colorScheme.onSurface else color,
            fontSize = if (emphasis) 15.sp else 14.sp,
            lineHeight = if (emphasis) 21.sp else 20.sp,
            fontWeight = if (emphasis) FontWeight.Medium else FontWeight.Normal,
            modifier = Modifier.weight(1f),
        )
    }
}
