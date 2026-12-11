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
import com.app.market.resources.opensource_cat_browser
import com.app.market.resources.opensource_cat_filemanager
import com.app.market.resources.opensource_cat_gallery
import com.app.market.resources.opensource_cat_keyboard
import com.app.market.resources.opensource_cat_notes
import com.app.market.resources.opensource_cat_podcast
import com.app.market.resources.opensource_cat_rss
import com.app.market.resources.opensource_cat_terminal
import com.app.market.resources.opensource_cat_video
import com.app.market.resources.opensource_cat_widget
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
import com.app.market.ui.component.PillChip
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
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.app.market.ui.component.EdgeFadeScaffold
import androidx.compose.ui.platform.LocalUriHandler
import com.app.market.ui.component.pressScale
import com.app.market.resources.opensource_list_end
import com.app.market.resources.opensource_open_github
import com.app.market.resources.opensource_load_failed
import com.app.market.resources.opensource_more_on_github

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
    var loadError by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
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
            // 以前这里直接把列表清空、只显示 28 条内置精选，滑两下就见底。
            // 现在「全部」也走真实分页，和其他分类一样能一直往下翻。
            items = emptyList()
            page = 0
            total = 0
            hasMore = false
            loading = true
            scope.launch {
                applyBrowse(repository.browse(ALL_CATEGORY, 1), append = false)
                loading = false
            }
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

    // 首屏就把「全部」的第一页拉回来，别让人先看到一小撮精选
    LaunchedEffect(Unit) {
        if (category == ALL_CATEGORY && items.isEmpty()) {
            loading = true
            applyBrowse(repository.browse(ALL_CATEGORY, 1), append = false)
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
                        // 这里以前没有 try/catch：GitHub 限流或断网时协程直接抛掉，
                        // loadingMore 永远停在 true，底部转圈不停、hasMore 不变，
                        // 表现就是"越滑越到底、但永远滑不到底"。
                        loadError = false
                        runCatching { repository.browse(category, page + 1) }
                            .onSuccess { applyBrowse(it, append = true) }
                            .onFailure { loadError = true }
                        loadingMore = false
                    }
                }
            }
    }

    val visible = when {
        searchMode -> items
        // 网络还没回来 / 离线时，用内置精选兜底，页面不会是空的
        items.isEmpty() && category == ALL_CATEGORY -> featured
        else -> items
    }

    EdgeFadeScaffold(
        title = stringResource(Res.string.opensource_title),
        onBack = onBack,
    ) { innerPadding, backdropModifier ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .then(backdropModifier),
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
                        PillChip(
                            text = categoryLabel(item),
                            selected = selected,
                            onClick = { loadCategory(item) },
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
                        // 只有真的在显示内置精选（离线兜底）时才提这句，
                        // 否则「全部」已经是网络流，还标着「精选 N 个」会自相矛盾
                        category == ALL_CATEGORY && !searchMode && items.isEmpty() ->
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
            if (!loadingMore && !searchMode) {
                item(key = "list_end") {
                    // GitHub 搜索 API 无论如何只给前 1000 条（page × per_page ≤ 1000），
                    // 这不是我们没"搬完"，是接口的硬上限；到底了说清楚，并给一条去 GitHub 的路。
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (loadError) {
                                stringResource(Res.string.opensource_load_failed)
                            } else {
                                stringResource(Res.string.opensource_list_end, "GitHub")
                            },
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            style = MiuixTheme.textStyles.footnote1,
                        )
                        Text(
                            text = stringResource(Res.string.opensource_more_on_github),
                            color = MiuixTheme.colorScheme.primary,
                            style = MiuixTheme.textStyles.body2,
                            modifier = Modifier
                                .pressScale(0.96f)
                                .clickable {
                                    uriHandler.openUri(
                                        "https://github.com/search?q=" +
                                            java.net.URLEncoder.encode(
                                                if (category == ALL_CATEGORY) "stars:>1000" else "topic:$category",
                                                "UTF-8",
                                            ) + "&type=repositories&s=stars&o=desc"
                                    )
                                },
                        )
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
    "browser" -> stringResource(Res.string.opensource_cat_browser)
    "rss" -> stringResource(Res.string.opensource_cat_rss)
    "notes" -> stringResource(Res.string.opensource_cat_notes)
    "filemanager" -> stringResource(Res.string.opensource_cat_filemanager)
    "terminal" -> stringResource(Res.string.opensource_cat_terminal)
    "keyboard" -> stringResource(Res.string.opensource_cat_keyboard)
    "video" -> stringResource(Res.string.opensource_cat_video)
    "gallery" -> stringResource(Res.string.opensource_cat_gallery)
    "podcast" -> stringResource(Res.string.opensource_cat_podcast)
    "widget" -> stringResource(Res.string.opensource_cat_widget)
    else -> key
}

@Composable
private fun OpenSourceRow(app: OpenSourceApp, onClick: () -> Unit) {
    // 把分类写进副标题：原来筛选 chip 选完，列表看不出任何区别，像是没生效。
    val categoryText = if (app.category.isNotBlank()) categoryLabel(app.category) else ""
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
                        if (categoryText.isNotEmpty()) {
                            append(categoryText)
                            append(" · ")
                        }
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
