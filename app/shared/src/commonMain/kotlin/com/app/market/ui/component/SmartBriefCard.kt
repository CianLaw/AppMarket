package com.app.market.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.market.resources.Res
import com.app.market.resources.brief_what
import com.app.market.resources.brief_who
import com.app.market.resources.brief_watch
import com.app.market.ui.util.SmartBrief
import com.app.market.ui.util.isChineseUi
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 详情页「智慧简要」卡片：三行讲清是什么 / 适合谁 / 注意什么。
 * 内容由 [com.app.market.ui.util.buildSmartBrief] 离线预生成，进入页面即有，无需点击等待。
 */
@Composable
fun SmartBriefCard(
    brief: SmartBrief,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        cornerRadius = 16.dp,
        insideMargin = PaddingValues(16.dp),
    ) {
        val labelWidth = if (isChineseUi()) 48.dp else 88.dp
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            BriefLine(
                label = stringResource(Res.string.brief_what),
                text = brief.headline,
                emphasis = true,
                labelWidth = labelWidth,
            )
            BriefLine(
                label = stringResource(Res.string.brief_who),
                text = brief.audience,
                labelWidth = labelWidth,
            )
            BriefLine(
                label = stringResource(Res.string.brief_watch),
                text = brief.caution,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                labelWidth = labelWidth,
            )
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
) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            color = MiuixTheme.colorScheme.primary,
            style = MiuixTheme.textStyles.body2.copy(lineHeight = 18.sp),
            modifier = Modifier.width(labelWidth),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            color = if (emphasis) MiuixTheme.colorScheme.onSurface else color,
            style = (if (emphasis) MiuixTheme.textStyles.main else MiuixTheme.textStyles.body2)
                .copy(lineHeight = if (emphasis) 22.sp else 18.sp),
        )
    }
}
