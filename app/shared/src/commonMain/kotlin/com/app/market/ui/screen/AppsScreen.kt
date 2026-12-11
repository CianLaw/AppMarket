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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.market.domain.model.market.MarketAppInfo
import com.app.market.domain.model.today.TodayArticle
import com.app.market.domain.model.today.TodayFeaturedItem
import com.app.market.ui.navigation.AppLaunchOrigin
import com.app.market.resources.Res
import com.app.market.resources.apps_categories
import com.app.market.resources.apps_featured
import com.app.market.resources.apps_popular
import com.app.market.resources.category_finance
import com.app.market.resources.wallpaper_title
import com.app.market.resources.category_game
import com.app.market.resources.category_life
import com.app.market.resources.category_photo
import com.app.market.resources.category_shopping
import com.app.market.resources.category_social
import com.app.market.resources.category_study
import com.app.market.resources.category_tools
import com.app.market.resources.category_travel
import com.app.market.resources.category_video
import com.app.market.resources.feed_end_reached
import com.app.market.resources.nav_apps
import com.app.market.ui.component.AppIcon
import com.app.market.ui.component.HidingMainTabScaffold
import com.app.market.ui.component.PageVerticalPadding
import com.app.market.ui.component.PullRefreshBox
import com.app.market.ui.component.LinearSweepBar
import com.app.market.ui.component.MarketListSkeleton
import com.app.market.ui.util.formatCount
import com.app.market.ui.util.formatSize
import com.app.market.ui.util.rememberIsWideScreen
import com.app.market.viewmodel.AppStreamViewModel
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
import top.yukonga.miuix.kmp.icon.extended.GridView
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.app.market.ui.theme.AppRadius

/**
 * 「应用」页签：商店式的分类入口 + 金米奖精选 + 热门应用。
 *
 * 今日页原来的金米奖内容没有丢，被收进「编辑精选」横滑区，点进去依然是原来的文章页；
 * 顶部的待更新提示卡也照旧（它原来就挂在这一页）。
 */
internal data class CategorySpec(
    val label: StringResource,
    val keyword: String,
    val icon: ImageVector,
    val tint: Color,
)

/** 这个分类不是搜索词，点了直接进壁纸墙。 */
internal const val WALLPAPER_CATEGORY_KEY = "__wallpaper__"

internal val HomeCategories = listOf(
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
    CategorySpec(Res.string.wallpaper_title, WALLPAPER_CATEGORY_KEY, MiuixIcons.GridView, Color(0xFFEAF4FF)),
)

@Composable
fun AppsTab(
    @Suppress("UNUSED_PARAMETER") viewModel: TodayViewModel,
    streamViewModel: AppStreamViewModel,
    updatesViewModel: UpdatesViewModel? = null,
    bottomPadding: Dp,
    onClickArticle: (TodayArticle) -> Unit,
    onClickCategory: (title: String, keyword: String) -> Unit,
    onClickWallpaper: () -> Unit = {},
    onClickApp: (MarketAppInfo) -> Unit,
    onClickViewUpdates: () -> Unit = {},
) {
    val stream by streamViewModel.uiState.collectAsStateWithLifecycle()
    val updateState = updatesViewModel?.uiState?.collectAsStateWithLifecycle()?.value
    val listState = rememberLazyListState()
    val pendingUpdates = if (updateState != null && !updateState.loading) updateState.updates else emptyList()
    val showUpdatesCard = pendingUpdates.isNotEmpty()

    // 滚到底自动续一批：词池没走完就一直有，正常手感滑不到底。
    LaunchedEffect(listState, streamViewModel) {
        snapshotFlow {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible >= 0 && info.totalItemsCount > 0 && lastVisible >= info.totalItemsCount - 4
        }
            .distinctUntilChanged()
            .collect { nearEnd -> if (nearEnd) streamViewModel.loadMore() }
    }

    HidingMainTabScaffold(
        title = stringResource(Res.string.nav_apps),
        bottomTransitionHeight = bottomPadding + PageVerticalPadding,
    ) { topPadding, backdropModifier, scrollBehavior ->
        val initialLoading = stream.loading && stream.apps.isEmpty()
        if (initialLoading) {
            // 先出轮廓，再慢慢填内容：不再是一块空白等转圈
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MiuixTheme.colorScheme.surface)
                    .then(backdropModifier),
            ) {
                MarketListSkeleton(topPadding = topPadding + PageVerticalPadding)
            }
            return@HidingMainTabScaffold
        }
        PullRefreshBox(
            refreshing = stream.loading && stream.apps.isNotEmpty(),
            onRefresh = streamViewModel::refresh,
            modifier = Modifier.fillMaxSize(),
            topInset = topPadding,
        ) {
        // 桌面宽屏下分类已经在左侧栏里，内容区不再重复画一遍，直接进热门应用
        val isWideScreen = rememberIsWideScreen()
        LazyColumn(
            state = listState,
            // 把滚动交给顶栏，大标题才会跟着收起；不接的话标题一直停在展开态，
            // 内容就从它底下穿过去，看着像两个「应用」叠在一起。
            modifier = Modifier
                .fillMaxSize()
                .background(MiuixTheme.colorScheme.surface)
                .then(backdropModifier)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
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

            if (!isWideScreen) {
                item(key = "categories") {
                    SectionTitle(stringResource(Res.string.apps_categories))
                    CategoryGrid(
                        onSelect = { title, keyword -> onClickCategory(title, keyword) },
                        onClickWallpaper = onClickWallpaper,
                    )
                }
            }

            if (stream.apps.isNotEmpty()) {
                item(key = "popular") {
                    Spacer(Modifier.height(20.dp))
                    SectionTitle(stringResource(Res.string.apps_popular))
                }
                if (isWideScreen) {
                    // 桌面宽屏：三列在 1240px 下每张卡被拉得很长、一屏只放得下三行多；
                    // 改四列 + 更紧的行距，同样的窗口能多看到近一倍的 App。
                    items(items = stream.apps.chunked(4), key = { "wide-${it.first().packageName}" }) { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 3.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            row.forEach { app ->
                                WideAppCard(
                                    app = app,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onClickApp(app) },
                                )
                            }
                            // 最后一行不满四列时用空位撑住，卡片宽度才不会跳
                            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                } else {
                    items(items = stream.apps, key = { "popular-${it.packageName}" }) { app ->
                        PopularAppRow(
                            app = app,
                            onClick = { onClickApp(app) },
                        )
                    }
                }
            }

            if (stream.appending) {
                item(key = "loading-more") {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        // 分页加载也用同一根线，不再出现第二个转圈
                        LinearSweepBar(
                            progress = 1f,
                            active = true,
                            color = MiuixTheme.colorScheme.primary,
                            trackColor = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                            width = 96.dp,
                        )
                    }
                }
            }
            if (stream.ended && stream.apps.isNotEmpty() && !stream.appending) {
                item(key = "feed-end") {
                    Text(
                        text = stringResource(Res.string.feed_end_reached, stream.apps.size),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 22.dp, bottom = 6.dp),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            if (stream.error.isNotBlank() && stream.apps.isEmpty()) {
                item(key = "feed-error") {
                    Text(
                        text = stream.error,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = streamViewModel::refresh)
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
}

/** 10 分制的商店折算到 5 分制，避免列表里出现「★ 6.3」这种越界分。 */
private fun formatRatingScore(rawScore: Double): Double {
    val score = if (rawScore > 5.0) rawScore / 2.0 else rawScore
    return kotlin.math.round(score * 10.0) / 10.0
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
private fun CategoryGrid(
    onSelect: (title: String, keyword: String) -> Unit,
    onClickWallpaper: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        HomeCategories.chunked(5).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { spec ->
                    CategoryCell(
                        spec = spec,
                        modifier = Modifier.weight(1f),
                        onClick = { label ->
                            if (spec.keyword == WALLPAPER_CATEGORY_KEY) {
                                onClickWallpaper()
                            } else {
                                onSelect(label, spec.keyword)
                            }
                        },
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

/**
 * 桌面宽屏用的方块卡片。手机那条 [PopularAppRow] 是「图标 + 两行文字」的横条，
 * 放到 1240px 窗口里每行要横跨近 800px，右边一大片空白；这里换成竖排卡片，三列铺开。
 */
@Composable
private fun WideAppCard(
    app: MarketAppInfo,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.05f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 外层再套一层固定尺寸：个别图标加载失败时 AppAsyncImage 会按原始尺寸撑开，
        // 单张卡片突然比其他高一截（真跑时在第 2 行遇到过），这里兜住。
        Box(
            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                url = app.icon,
                contentDescription = app.displayName,
                size = 38.dp,
            )
        }
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = app.displayName,
                color = MiuixTheme.colorScheme.onSurface,
                fontSize = 12.5.sp,
                lineHeight = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = if (app.ratingScore > 0) "★ ${formatRatingScore(app.ratingScore)}" else "",
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontSize = 10.5.sp,
                lineHeight = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PopularAppRow(
    app: MarketAppInfo,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val windowInfo = LocalWindowInfo.current
    var iconRect by remember(app.packageName) { mutableStateOf(Rect.Zero) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable {
                AppLaunchOrigin.prepare(iconRect, windowInfo.containerSize)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        run {
            AppIcon(
                url = app.icon,
                contentDescription = app.displayName,
                size = 48.dp,
                modifier = Modifier.onGloballyPositioned {
                    iconRect = Rect(it.localToRoot(Offset.Zero), it.size.toSize())
                },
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
                            append(formatRatingScore(app.ratingScore))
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
