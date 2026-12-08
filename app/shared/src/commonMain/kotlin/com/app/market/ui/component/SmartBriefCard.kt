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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.market.ui.util.SmartBrief
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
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
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            BriefLine(
                label = "是什么",
                text = brief.headline,
                emphasis = true,
            )
            BriefLine(
                label = "适合谁",
                text = brief.audience,
            )
            BriefLine(
                label = "注意",
                text = brief.caution,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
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
) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            color = MiuixTheme.colorScheme.primary,
            style = MiuixTheme.textStyles.body2.copy(lineHeight = 18.sp),
            modifier = Modifier.width(48.dp),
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
