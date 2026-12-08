package com.app.market.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.app.market.domain.model.opensource.OpenSourceApp
import com.app.market.domain.repository.OpenSourceRepository
import com.app.market.ui.component.AppAsyncImage
import com.app.market.ui.component.AppButton
import com.app.market.ui.component.CircleBackButton
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.InputField
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 开源专区：GitHub 上挂了 Release APK 的项目集合。
 * 与商店来源完全独立——不参与「今日 / 更新 / 来源选择」。
 */
@Composable
fun OpenSourceScreen(
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit,
) {
    val repository = koinInject<OpenSourceRepository>()
    val scope = rememberCoroutineScope()
    val scrollBehavior = MiuixScrollBehavior()
    val featured = remember { repository.featured() }
    val categories = remember { repository.categories() }

    var keyword by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(categories.first()) }
    var results by remember { mutableStateOf<List<OpenSourceApp>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    fun runSearch(text: String) {
        val query = text.trim()
        if (query.isBlank()) {
            results = emptyList()
            message = ""
            return
        }
        searching = true
        message = ""
        scope.launch {
            repository.search(query)
                .onSuccess { list ->
                    results = list
                    if (list.isEmpty()) message = "没有搜到项目"
                }
                .onFailure { message = it.message ?: "搜索失败" }
            searching = false
        }
    }

    val listSource = if (keyword.isBlank()) featured else results
    val visible = if (category == categories.first()) listSource else listSource.filter { it.category == category }

    Scaffold(
        topBar = {
            SmallTopAppBar(
                title = "开源专区",
                scrollBehavior = scrollBehavior,
                navigationIcon = { CircleBackButton(onClick = onBack) },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding(),
                bottom = innerPadding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "search") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    InputField(
                        query = keyword,
                        onQueryChange = { keyword = it },
                        onSearch = { runSearch(keyword) },
                        expanded = false,
                        onExpandedChange = {},
                        label = "搜 GitHub 仓库，例如 newpipe",
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    AppButton(
                        text = "搜索",
                        onClick = { runSearch(keyword) },
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    )
                }
            }
            item(key = "categories") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(categories) { item ->
                        val selected = item == category
                        Text(
                            text = item,
                            color = if (selected) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onSurface,
                            style = MiuixTheme.textStyles.body2,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (selected) MiuixTheme.colorScheme.primary
                                    else MiuixTheme.colorScheme.surfaceContainer
                                )
                                .clickable { category = item }
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                        )
                    }
                }
            }
            item(key = "hint") {
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    Text(
                        text = if (searching) "正在搜索…" else message.ifBlank {
                            if (keyword.isBlank()) {
                                "精选 ${featured.size} 个在 GitHub 上直接发 APK 的开源应用；搜不到的应用，多半是只发源码没打包。"
                            } else {
                                "搜索结果 ${results.size} 个，点进去能看到最新版本与下载"
                            }
                        },
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        style = MiuixTheme.textStyles.body2,
                    )
                }
            }
            items(visible, key = { it.repo }) { app ->
                OpenSourceRow(app = app, onClick = { onOpenDetail(app.repo) })
            }
        }
    }
}

@Composable
private fun OpenSourceRow(app: OpenSourceApp, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clickable(onClick = onClick),
        insideMargin = PaddingValues(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppAsyncImage(
                url = app.iconUrl,
                contentDescription = null,
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp)),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = app.name,
                    color = MiuixTheme.colorScheme.onSurface,
                    style = MiuixTheme.textStyles.title4,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = app.summary,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    style = MiuixTheme.textStyles.body2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = buildString {
                        append(app.repo)
                        if (app.stars > 0) append(" · ★ ${formatStars(app.stars)}")
                    },
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    style = MiuixTheme.textStyles.footnote1,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

internal fun formatStars(stars: Long): String = when {
    stars >= 10_000 -> "${(stars / 1000)}k"
    stars >= 1_000 -> "${(stars / 100) / 10f}k"
    else -> stars.toString()
}
