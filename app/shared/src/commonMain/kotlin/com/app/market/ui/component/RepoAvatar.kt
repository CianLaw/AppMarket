package com.app.market.ui.component

import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import top.yukonga.miuix.kmp.basic.Text

/**
 * GitHub 仓库的头像。
 *
 * GitHub 没有「应用图标」这个概念，能拿到的只有 owner 的组织/用户头像，
 * 而且这个地址在国内网络下经常拉不下来。所以这里做两件事：
 *
 *  1. 底下永远垫一块「首字母 + 哈希配色」的方块，图片没下来（或失败）也不会留空白；
 *  2. 主源失败自动换一个镜像源再试，全部失败就老实显示首字母块。
 */
@Composable
fun RepoAvatar(
    repo: String,
    name: String,
    url: String,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    corner: Dp = 12.dp,
) {
    val shape = remember(corner) { RoundedCornerShape(corner) }
    val palette = remember(repo) { avatarPalette(repo) }
    val initials = remember(repo, name) { avatarInitials(name, repo) }
    val sources = remember(url) { avatarSources(url) }
    var attempt by remember(url) { mutableIntStateOf(0) }

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Brush.linearGradient(listOf(palette.first, palette.second))),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            color = Color.White,
            fontSize = (size.value * 0.38f).sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        if (sources.isNotEmpty() && attempt < sources.size) {
            AsyncImage(
                model = sources[attempt],
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
                onError = { if (attempt < sources.lastIndex) attempt++ },
            )
        }
    }
}

/** 主源之外再给一个镜像：只对 github.com 的头像地址生效，别的一律原样。 */
private fun avatarSources(url: String): List<String> {
    if (url.isBlank()) return emptyList()
    val list = mutableListOf(url)
    if (url.startsWith("https://github.com/") && url.contains(".png")) {
        list += "https://ghproxy.net/$url"
        list += "https://github.moeyy.xyz/$url"
    } else if (url.startsWith("https://avatars.githubusercontent.com/")) {
        list += "https://ghproxy.net/$url"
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

/** 按仓库名哈希挑一组配色，同一个仓库永远是同一个颜色。 */
private fun avatarPalette(key: String): Pair<Color, Color> {
    val palettes = listOf(
        Color(0xFF5B8DEF) to Color(0xFF3A6FD8),
        Color(0xFF7C6BE8) to Color(0xFF5A48C8),
        Color(0xFF4FB3A5) to Color(0xFF2E8C80),
        Color(0xFFE8895B) to Color(0xFFD06A3C),
        Color(0xFFD96A8A) to Color(0xFFB84A6C),
        Color(0xFF6F9BD1) to Color(0xFF4A76AD),
        Color(0xFF9A8C63) to Color(0xFF7A6D46),
        Color(0xFF6C7A89) to Color(0xFF4E5A66),
    )
    val index = (key.hashCode().toLong() and 0x7FFFFFFF).mod(palettes.size.toLong()).toInt()
    return palettes[index]
}
