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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.app.market.domain.model.error.AppFailure
import com.app.market.domain.model.error.AppFailureCode
import com.app.market.domain.model.opensource.OpenSourceApp
import com.app.market.domain.repository.OpenSourceRepository
import com.app.market.domain.model.opensource.OpenSourceBrowsePage
import com.app.market.resources.Res
import com.app.market.resources.opensource_all
import com.app.market.resources.opensource_cat_ai
import com.app.market.resources.opensource_cat_apps
import com.app.market.resources.opensource_cat_desktop
import com.app.market.resources.opensource_cat_dev
import com.app.market.resources.opensource_cat_game
import com.app.market.resources.opensource_cat_maps
import com.app.market.resources.opensource_cat_media
import com.app.market.resources.opensource_cat_reading
import com.app.market.resources.opensource_cat_security
import com.app.market.resources.opensource_cat_social
import com.app.market.resources.opensource_cat_system
import com.app.market.resources.opensource_cat_tools
import com.app.market.resources.opensource_empty_result
import com.app.market.resources.opensource_featured_note
import com.app.market.resources.opensource_result_count
import com.app.market.resources.opensource_search_hint
import com.app.market.resources.opensource_searching
import com.app.market.resources.opensource_title
import com.app.market.resources.search_button
import com.app.market.ui.component.AppAsyncImage
import com.app.market.ui.component.RepoAvatar
import com.app.market.ui.component.AppButton
import com.app.market.ui.component.CircleBackButton
import com.app.market.ui.util.appFailureText
import com.app.market.ui.util.openSourceSummary
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.InputField
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.app.market.ui.component.edgeFade

/**
 * 开源专区：GitHub 仓库浏览。
 *
 * 结构与商店一致：顶部分类 chip + 列表；只是这里不做安装，点进去跳 GitHub 网页，
 * 仓库自带 Release APK 时才额外给下载。分类不是"排行榜"，是 topic 检索，
 * 因为 GitHub 没有分类/榜单接口；检索不按星数过滤，0 星仓库也能翻到。
 */
@Composable
fun OpenSourceScreen(
    onOpenDetail: (OpenSourceApp) -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val repository = koinInject<OpenSourceRepository>()
    val scope = rememberCoroutineScope()
    val scrollBehavior = MiuixScrollBehavior()
    val listState = rememberLazyListState()
    val featured = remember { repository.featured() }
    val categories = remember { listOf(ALL_CATEGORY) + repository.browseCategories() }

    var keyword by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(ALL_CATEGORY) }
    var items by remember { mutableStateOf<List<OpenSourceApp>>(emptyList()) }
    var page by remember { mutableIntStateOf(0) }
    var hasMore by remember { mutableStateOf(false) }
    var total by remember { mutableLongStateOf(0L) }
    var loading by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var searchMode by remember { mutableStateOf(false) }
    var emptyResult by remember { mutableStateOf(false) }
    var failureCode by remember { mutableStateOf<AppFailureCode?>(null) }
    val failureText = appFailureText(failureCode)

    fun applyBrowse(result: Result<OpenSourceBrowsePage>, append: Boolean) {
        result
            .onSuccess { browse ->
                items = if (append) items + browse.items.filter { app -> items.none { it.repo == app.repo } } else browse.items
                page = if (append) page + 1 else 1
                hasMore = browse.hasMore
                total = browse.total
                emptyResult = items.isEmpty()
                failureCode = null
            }
            .onFailure { error ->
                failureCode = (error as? AppFailure)?.code ?: AppFailureCode.UNKNOWN
            }
    }

    fun loadCategory(next: String) {
        category = next
        searchMode = false
        keyword = ""
        failureCode = null
        emptyResult = false
        loadingMore = false
        if (next == ALL_CATEGORY) {
            items = emptyList()
            page = 0
            hasMore = false
            total = 0
            return
        }
        loading = true
        scope.launch {
            applyBrowse(repository.browse(next, 1), append = false)
            loading = false
        }
    }

    fun runSearch(text: String) {
        val query = text.trim()
        if (query.isBlank()) return
        searchMode = true
        loading = true
        failureCode = null
        emptyResult = false
        hasMore = false
        scope.launch {
            repository.search(query)
                .onSuccess { list ->
                    items = list
                    emptyResult = list.isEmpty()
                    total = list.size.toLong()
                }
                .onFailure { error ->
                    failureCode = (error as? AppFailure)?.code ?: AppFailureCode.UNKNOWN
                }
            loading = false
        }
    }

    // 滚到底自动翻下一页（GitHub 搜索最多 1000 条）
    LaunchedEffect(listState, hasMore, category, searchMode) {
        snapshotFlow {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible >= 0 && info.totalItemsCount > 0 && lastVisible >= info.totalItemsCount - 3
        }
            .distinctUntilChanged()
            .collect { atBottom ->
                if (atBottom && hasMore && !loading && !loadingMore && !searchMode) {
                    loadingMore = true
                    scope.launch {
                        applyBrowse(repository.browse(category, page + 1), append = true)
                        loadingMore = false
                    }
                }
            }
    }

    val visible = when {
        searchMode -> items
        category == ALL_CATEGORY -> featured
        else -> items
    }

    Scaffold(
        topBar = {
            SmallTopAppBar(
                title = stringResource(Res.string.opensource_title),
                scrollBehavior = scrollBehavior,
                navigationIcon = { onBack?.let { CircleBackButton(onClick = it) } },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .edgeFade(MiuixTheme.colorScheme.surface, top = 6.dp, bottom = 26.dp),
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
                        label = stringResource(Res.string.opensource_search_hint),
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    AppButton(
                        text = stringResource(Res.string.search_button),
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
                        val selected = !searchMode && item == category
                        Text(
                            text = categoryLabel(item),
                            color = if (selected) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onSurface,
                            style = MiuixTheme.textStyles.body2,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (selected) MiuixTheme.colorScheme.primary
                                    else MiuixTheme.colorScheme.surfaceContainer
                                )
                                .clickable { loadCategory(item) }
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                        )
                    }
                }
            }
            item(key = "hint") {
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    val hint = when {
                        loading -> stringResource(Res.string.opensource_searching)
                        failureCode != null -> failureText
                        searchMode && emptyResult -> stringResource(Res.string.opensource_empty_result)
                        category == ALL_CATEGORY && !searchMode ->
                            stringResource(Res.string.opensource_featured_note, featured.size)
                        total > 0 -> stringResource(Res.string.opensource_result_count, total)
                        else -> ""
                    }
                    if (hint.isNotEmpty()) {
                        Text(
                            text = hint,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            style = MiuixTheme.textStyles.body2,
                        )
                    }
                }
            }
            items(visible, key = { it.repo }) { app ->
                OpenSourceRow(app = app, onClick = { onOpenDetail(app) })
            }
            if (loadingMore) {
                item(key = "loadmore") {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        InfiniteProgressIndicator(size = 22.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun categoryLabel(key: String): String = when (key) {
    ALL_CATEGORY -> stringResource(Res.string.opensource_all)
    "apps" -> stringResource(Res.string.opensource_cat_apps)
    "game" -> stringResource(Res.string.opensource_cat_game)
    "tools" -> stringResource(Res.string.opensource_cat_tools)
    "media" -> stringResource(Res.string.opensource_cat_media)
    "reading" -> stringResource(Res.string.opensource_cat_reading)
    "system" -> stringResource(Res.string.opensource_cat_system)
    "social" -> stringResource(Res.string.opensource_cat_social)
    "maps" -> stringResource(Res.string.opensource_cat_maps)
    "dev" -> stringResource(Res.string.opensource_cat_dev)
    "security" -> stringResource(Res.string.opensource_cat_security)
    "ai" -> stringResource(Res.string.opensource_cat_ai)
    "desktop" -> stringResource(Res.string.opensource_cat_desktop)
    else -> key
}

@Composable
private fun OpenSourceRow(app: OpenSourceApp, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        run {
            // 头像是 GitHub 上的 owner 头像，国内不一定拉得到；
            // 拉不到时底下垫的是首字母色块，不会出现空白格子。
            RepoAvatar(
                repo = app.repo,
                name = app.name,
                url = app.iconUrl,
                size = 46.dp,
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
                    text = openSourceSummary(app),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    style = MiuixTheme.textStyles.body2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = buildString {
                        append(app.repo)
                        if (app.stars > 0) {
                            append(" · ★ ")
                            append(formatStars(app.stars))
                        }
                        if (app.language.isNotBlank()) {
                            append(" · ")
                            append(app.language)
                        }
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

internal const val ALL_CATEGORY = "all"

internal fun formatStars(stars: Long): String = when {
    stars >= 10_000 -> "${(stars / 1000)}k"
    stars >= 1_000 -> "${(stars / 100) / 10f}k"
    else -> stars.toString()
}
