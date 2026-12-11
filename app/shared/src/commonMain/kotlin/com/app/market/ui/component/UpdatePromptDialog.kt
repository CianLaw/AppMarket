package com.app.market.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.market.domain.model.update.SelfUpdateInfo
import com.app.market.resources.Res
import com.app.market.resources.update_prompt_later
import com.app.market.resources.update_prompt_notes_title
import com.app.market.resources.update_prompt_now
import com.app.market.resources.update_prompt_title
import com.app.market.resources.update_prompt_version
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 发现自更新时的邀请弹窗。
 *
 * 不拦路：右上角有叉、底部有「以后再说」，点任意一个都只是把版本号记下来，
 * 之后同一个版本不再自动弹（换到更新的版本仍会再问一次）。
 */
@Composable
fun UpdatePromptDialog(
    info: SelfUpdateInfo?,
    onDismiss: () -> Unit,
    onUpdate: () -> Unit,
    onOpenReleasePage: (() -> Unit)? = null,
) {
    val visible = info != null
    GlassDialog(
        show = visible,
        title = stringResource(Res.string.update_prompt_title),
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(Res.string.update_prompt_version, info?.versionName.orEmpty()),
                    color = MiuixTheme.colorScheme.onSurface,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                CloseGlyph(onClick = onDismiss)
            }

            val notes = info?.notes.orEmpty().trim()
            if (notes.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(Res.string.update_prompt_notes_title),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    fontSize = 12.sp,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = notes.take(180),
                    color = MiuixTheme.colorScheme.onSurface,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.height(18.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                AppTextButton(
                    text = stringResource(Res.string.update_prompt_later),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(12.dp))
                AppTextButton(
                    text = stringResource(Res.string.update_prompt_now),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    onClick = onUpdate,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** 弹窗右上角的叉：两条线画出来，不依赖图标库里有没有这个字形。 */
@Composable
private fun CloseGlyph(onClick: () -> Unit) {
    val color = MiuixTheme.colorScheme.onSurfaceVariantSummary
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.06f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(11.dp)) {
            val stroke = 1.6.dp.toPx()
            drawLine(
                color = color,
                start = Offset(0f, 0f),
                end = Offset(size.width, size.height),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = color,
                start = Offset(size.width, 0f),
                end = Offset(0f, size.height),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}
