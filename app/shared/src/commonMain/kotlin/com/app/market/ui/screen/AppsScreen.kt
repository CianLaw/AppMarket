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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.market.domain.model.market.MarketAppInfo
import com.app.market.domain.model.today.TodayArticle
import com.app.market.domain.model.today.TodayFeaturedItem
import com.app.market.resources.Res
import com.app.market.resources.apps_categories
import com.app.market.resources.apps_featured
import com.app.market.resources.apps_popular
import com.app.market.resources.category_finance
import com.app.market.resources.category_game
import com.app.market.resources.category_life
import com.app.market.resources.category_photo
import com.app.market.resources.category_shopping
import com.app.market.resources.category_social
import com.app.market.resources.category_study
import com.app.market.resources.category_tools
import com.app.market.resources.category_travel
import com.app.market.resources.category_video
import com.app.market.resources.nav_apps
import com.app.market.ui.component.AppIcon
import com.app.market.ui.component.HidingMainTabScaffold
import com.app.market.ui.component.PageVerticalPadding
import com.app.market.ui.util.formatCount
import com.app.market.ui.util.formatSize
import com.app.market.viewmodel.TodayViewModel
import com.app.market.viewmodel.UpdatesViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.BankCards
import top.yukonga.miuix.kmp.icon.extended.Location
import top.yukonga.miuix.kmp.icon.extended.Messages
import top.yukonga.miuix.kmp.icon.extended.Music
import top.yukonga.miuix.kmp.icon.extended.Notes
import top.yukonga.miuix.kmp.icon.extended.Photos
import top.yukonga.miuix.kmp.icon.extended.Play
import top.yukonga.miuix.kmp.icon.extended.Store
import top.yukonga.miuix.kmp.icon.extended.Tune
import top.yukonga.miuix.kmp.icon.extended.Home
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.app.market.ui.component.edgeFade
import com.app.market.ui.theme.AppRadius

/**
 * 「应用」页签：商店式的分类入口 + 金米奖精选 + 热门应用。
 *
 * 今日页原来的金米奖内容没有丢，被收进「编辑精选」横滑区，点进去依然是原来的文章页；
 * 顶部的待更新提示卡也照旧（它原来就挂在这一页）。
 */
private data class CategorySpec(
    val label: StringResource,
    val keyword: String,
    val icon: ImageVector,
    val tint: Color,
)

private val Categories = listOf(
    CategorySpec(Res.string.category_game, "游戏", MiuixIcons.Play, Color(0xFFF3E6FF)),
    CategorySpec(Res.string.category_social, "聊天", MiuixIcons.Messages, Color(0xFFE4F1FF)),
    CategorySpec(Res.string.category_video, "视频", MiuixIcons.Music, Color(0xFFFFE8EC)),
    CategorySpec(Res.string.category_photo, "相机", MiuixIcons.Photos, Color(0xFFE6F7F0)),
    CategorySpec(Res.string.category_tools, "清理", MiuixIcons.Tune, Color(0xFFEFEFF4)),
    CategorySpec(Res.string.category_shopping, "购物", MiuixIcons.Store, Color(0xFFFFF0DF)),
    CategorySpec(Res.string.category_study, "英语", MiuixIcons.Notes, Color(0xFFE8F1FF)),
    CategorySpec(Res.string.category_travel, "地图", MiuixIcons.Location, Color(0xFFE7F6F9)),
    CategorySpec(Res.string.category_life, "外卖", MiuixIcons.Home, Color(0xFFF6F0E4)),
    CategorySpec(Res.string.category_finance, "银行", MiuixIcons.BankCards, Color(0xFFEFF6E4)),
)

@Composable
fun AppsTab(
    viewModel: TodayViewModel,
    updatesViewModel: UpdatesViewModel? = null,
    bottomPadding: Dp,
    onClickArticle: (TodayArticle) -> Unit,
    onClickCategory: (title: String, keyword: String) -> Unit,
    onClickApp: (MarketAppInfo) -> Unit,
    onClickViewUpdates: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val updateState = updatesViewModel?.uiState?.collectAsStateWithLifecycle()?.value
    val listState = rememberLazyListState()
    val currentState by rememberUpdatedState(state)
    val pendingUpdates = if (updateState != null && !updateState.loading) updateState.updates else emptyList()
    val showUpdatesCard = pendingUpdates.isNotEmpty()

    // 精选区与热门区都来自同一份金米奖 feed，滚到底部继续翻页的逻辑与原来一致。
    LaunchedEffect(listState, viewModel) {
        snapshotFlow {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            val nearEnd = lastVisible >= 0 &&
                    info.totalItemsCount > 0 &&
                    lastVisible >= info.totalItemsCount - 3
            nearEnd &&
                    !currentState.feedLoading &&
                    !currentState.feedLoadingMore &&
                    currentState.feed.hasMore &&
                    currentState.feedError.isBlank()
        }
            .distinctUntilChanged()
            .collect { shouldLoadMore -> if (shouldLoadMore) viewModel.loadMore() }
    }

    HidingMainTabScaffold(
        title = stringResource(Res.string.nav_apps),
        bottomTransitionHeight = bottomPadding + PageVerticalPadding,
    ) { topPadding, backdropModifier, scrollBehavior ->
        val initialLoading = state.feedLoading && state.feed.items.isEmpty()
        if (initialLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MiuixTheme.colorScheme.surface)
                    .then(backdropModifier),
            )
            return@HidingMainTabScaffold
        }
        val popular = remember(state.feed.items) { popularApps(state.feed.items) }
        LazyColumn(
            state = listState,
            // 把滚动交给顶栏，大标题才会跟着收起；不接的话标题一直停在展开态，
            // 内容就从它底下穿过去，看着像两个「应用」叠在一起。
            modifier = Modifier
                .fillMaxSize()
                .background(MiuixTheme.colorScheme.surface)
                .then(backdropModifier)
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .edgeFade(MiuixTheme.colorScheme.surface, top = 6.dp, bottom = 26.dp),
            contentPadding = PaddingValues(
                top = topPadding + PageVerticalPadding,
                bottom = bottomPadding + PageVerticalPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            if (showUpdatesCard) {
                item(key = "updates") {
                    PendingUpdatesCard(
                        updates = pendingUpdates,
                        onClick = onClickViewUpdates,
                        modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 20.dp),
                    )
                }
            }

            item(key = "categories") {
                SectionTitle(stringResource(Res.string.apps_categories))
                CategoryGrid(
                    onSelect = { title, keyword -> onClickCategory(title, keyword) },
                )
            }

            if (state.feed.items.isNotEmpty()) {
                item(key = "featured") {
                    Spacer(Modifier.height(20.dp))
                    SectionTitle(stringResource(Res.string.apps_featured))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(
                            items = state.feed.items,
                            key = { "award-${it.rId.ifBlank { it.articleLink }}" },
                        ) { item ->
                            FeaturedAwardCard(item = item) { openAwardArticle(item, onClickArticle) }
                        }
                    }
                }
            }

            if (popular.isNotEmpty()) {
                item(key = "popular") {
                    Spacer(Modifier.height(20.dp))
                    SectionTitle(stringResource(Res.string.apps_popular))
                }
                items(items = popular, key = { "popular-${it.packageName}" }) { app ->
                    PopularAppRow(
                        app = app,
                        onClick = { onClickApp(app) },
                    )
                }
            }

            if (state.feedLoadingMore) {
                item(key = "loading-more") {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator(size = 24.dp)
                    }
                }
            }
            if (state.feedError.isNotBlank()) {
                item(key = "feed-error") {
                    Text(
                        text = state.feedError,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = viewModel::retryFeed)
                            .padding(16.dp),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        style = MiuixTheme.textStyles.body2.copy(lineHeight = 18.sp),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
        color = MiuixTheme.colorScheme.onSurface,
        style = MiuixTheme.textStyles.title2,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun CategoryGrid(onSelect: (title: String, keyword: String) -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Categories.chunked(5).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { spec ->
                    CategoryCell(
                        spec = spec,
                        modifier = Modifier.weight(1f),
                        onClick = { label -> onSelect(label, spec.keyword) },
                    )
                }
                repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun CategoryCell(
    spec: CategorySpec,
    modifier: Modifier = Modifier,
    onClick: (label: String) -> Unit,
) {
    val label = stringResource(spec.label)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable { onClick(label) }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(spec.tint),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = spec.icon,
                contentDescription = null,
                tint = Color(0xFF4A4A4F),
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            color = MiuixTheme.colorScheme.onSurface,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FeaturedAwardCard(item: TodayFeaturedItem, onClick: () -> Unit) {
    val app = item.app ?: item.apps.firstOrNull()
    Card(
        modifier = Modifier.width(262.dp),
        cornerRadius = AppRadius.card,
        insideMargin = PaddingValues(10.dp),
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (app != null) {
                AppIcon(
                    url = app.icon,
                    contentDescription = app.displayName,
                    size = 48.dp,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = app?.displayName?.takeIf { it.isNotBlank() } ?: item.title,
                    color = MiuixTheme.colorScheme.onSurface,
                    style = MiuixTheme.textStyles.body1,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = listOf(item.title, item.awardName, app?.publisherName.orEmpty())
                        .firstOrNull { it.isNotBlank() }
                        .orEmpty(),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PopularAppRow(
    app: MarketAppInfo,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        run {
            AppIcon(
                url = app.icon,
                contentDescription = app.displayName,
                size = 48.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = app.displayName,
                    color = MiuixTheme.colorScheme.onSurface,
                    style = MiuixTheme.textStyles.headline1,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = buildString {
                        if (app.ratingScore > 0) {
                            append("★ ")
                            append((app.ratingScore * 10).toInt() / 10.0)
                            append("  ")
                        }
                        if (app.category.isNotBlank()) {
                            append(app.category)
                            append("  ")
                        }
                        if (app.apkSize > 0) append(formatSize(app.apkSize))
                        if (app.downloadCount > 0) {
                            append("  ")
                            append(formatCount(app.downloadCount))
                        }
                    },
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun popularApps(items: List<TodayFeaturedItem>): List<MarketAppInfo> =
    items
        .flatMap { it.apps }
        .filter { it.packageName.isNotBlank() }
        .distinctBy { it.packageName }
        .take(12)

/** 与今日页一致：把 feed 条目包装成文章对象再跳文章页，保持原入口行为不变。 */
private fun openAwardArticle(item: TodayFeaturedItem, onClickArticle: (TodayArticle) -> Unit) {
    val articleId = item.rId.ifBlank { return }
    onClickArticle(
        TodayArticle(
            rId = articleId,
            title = item.title,
            awardName = item.awardName,
            headerImage = item.coverImage,
            richTextHtml = item.summary,
            app = item.app ?: item.apps.singleOrNull(),
            apps = item.apps,
            showTitleLabel = item.showTitleLabel,
            showCoverText = item.showCoverText,
        ),
    )
}
