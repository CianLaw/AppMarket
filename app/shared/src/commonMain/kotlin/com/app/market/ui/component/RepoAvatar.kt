package com.app.market.ui.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * GitHub 仓库的头像。
 *
 * 优先级：
 *  1. 包里内置的真头像（精选那 24 个，作者确实上传过，离线可显示）；
 *  2. 从 GitHub CDN 拉（搜索结果走这条），主源失败换镜像；
 *  3. 都不行——**不画假头像**，只留文字（中文前两字 / 英文首字母）。
 *
 * 第 3 条是刻意的：GitHub 对没设头像的账号只会给一张几何图案的默认图，
 * 看着像图片加载失败，也看不出是哪个项目。这种情况直接用文字更清楚。
 */
@Composable
fun RepoAvatar(
    repo: String,
    name: String,
    url: String,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    corner: Dp = 12.dp,
    builtIn: DrawableResource? = builtInAvatar(repo),
) {
    val shape = remember(corner) { RoundedCornerShape(corner) }
    val label = remember(repo, name) { avatarInitials(name, repo) }
    val sources = remember(repo, url) { if (repo in NO_AVATAR_REPOS) emptyList() else avatarSources(url) }
    var attempt by remember(url) { mutableIntStateOf(0) }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        when {
            builtIn != null -> Image(
                painter = painterResource(builtIn),
                contentDescription = null,
                modifier = Modifier
                    .size(size)
                    .clip(shape),
                contentScale = ContentScale.Crop,
            )

            sources.isNotEmpty() && attempt < sources.size -> Box(
                modifier = Modifier.size(size).clip(shape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                    fontSize = (size.value * 0.34f).sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
                AsyncImage(
                    model = sources[attempt],
                    contentDescription = null,
                    modifier = Modifier.matchParentSize(),
                    contentScale = ContentScale.Crop,
                    onError = { if (attempt < sources.lastIndex) attempt++ },
                )
            }

            else -> Text(
                text = label,
                color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                fontSize = (size.value * 0.36f).sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

/**
 * 主源之外再给镜像。只对 GitHub 的头像地址生效。
 *
 * ghproxy.net 和 github.moeyy.xyz 实测已经不通（403 / 超时），换成 gh-proxy.com。
 */
private fun avatarSources(url: String): List<String> {
    if (url.isBlank()) return emptyList()
    val list = mutableListOf(url)
    if (url.startsWith("https://github.com/") || url.startsWith("https://avatars.githubusercontent.com/")) {
        list += "https://gh-proxy.com/$url"
    }
    return list
}

/** 取一两个字符当占位：优先「名字首字」，中文名取前两个字。 */
private fun avatarInitials(name: String, repo: String): String {
    val source = name.trim().ifBlank { repo.substringAfter('/') }
    if (source.isEmpty()) return "#"
    val first = source.first()
    return if (first.code in 0x4E00..0x9FFF) {
        source.take(2)
    } else {
        source.split(' ', '-', '_')
            .filter { it.isNotBlank() }
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
            .ifBlank { first.uppercaseChar().toString() }
    }
}
