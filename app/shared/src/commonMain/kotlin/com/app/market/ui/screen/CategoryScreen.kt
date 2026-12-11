package com.app.market.ui.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.market.domain.model.market.MarketAppInfo
import com.app.market.resources.Res
import com.app.market.resources.category_failed_hint
import com.app.market.resources.category_loading_hint
import com.app.market.resources.no_results
import com.app.market.resources.no_results_hint
import com.app.market.resources.open
import com.app.market.resources.reserve
import com.app.market.resources.retry
import com.app.market.resources.update
import com.app.market.ui.component.PillChip
import com.app.market.ui.component.LinearSweepBar
import com.app.market.ui.component.MarketEmptyState
import com.app.market.ui.component.AppListSkeleton
import com.app.market.ui.component.AppRow
import com.app.market.ui.component.LoadingBox
import com.app.market.ui.component.PageVerticalPadding
import com.app.market.ui.model.AppActionKind
import com.app.market.ui.util.installActionText
import com.app.market.viewmodel.SearchViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.app.market.ui.component.EdgeFadeScaffold

/**
 * 分类浏览页：用商店搜索接口按分类关键词取列表，列表行与搜索页完全同款（含下载/更新/打开）。
 *
 * 商店来源没有公开的"分类/榜单"接口，所以这里走的是关键词检索；换个分类等于换关键词。
 */
@Composable
fun CategoryScreen(
    title: String,
    keyword: String,
    viewModel: SearchViewModel,
    onBack: () -> Unit,
    onOpenDetail: (MarketAppInfo) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val downloadStates = viewModel.downloadStates.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val installText = installActionText()
    val updateText = stringResource(Res.string.update)
    val openText = stringResource(Res.string.open)
    val reserveText = stringResource(Res.string.reserve)
    val noResults = stringResource(Res.string.no_results)
    val retryText = stringResource(Res.string.retry)

    // 「游戏」是唯一有二级分类的品类：进来先按「全部」查，再让用户按子类切。
    val gameTabs = remember(keyword) { if (keyword == GameSectionTitle) GameTabs else emptyList() }
    var selectedTab by remember(keyword) { mutableStateOf(0) }
    val activeQuery = gameTabs.getOrNull(selectedTab)?.query ?: keyword
    LaunchedEffect(activeQuery) { viewModel.searchWith(activeQuery, relaxed = true) }

    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible >= 0 && info.totalItemsCount > 0 && lastVisible >= info.totalItemsCount - 3
        }
            .distinctUntilChanged()
            .collect { atBottom ->
                if (atBottom && state.paging.values.any { it.hasMore } && !state.loading) {
                    viewModel.loadMore()
                }
            }
    }

    EdgeFadeScaffold(
        title = title,
        onBack = onBack,
    ) { innerPadding, backdropModifier ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .then(backdropModifier),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + PageVerticalPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (gameTabs.isNotEmpty()) {
                item(key = "sub-tabs") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(gameTabs) { index, tab ->
                            val selected = index == selectedTab
                            PillChip(
                                text = tab.label,
                                selected = selected,
                                onClick = { selectedTab = index },
                            )
                        }
                    }
                }
            }
            if (state.loading && state.results.isEmpty()) {
                item(key = "loading") {
                    // 骨架之外给一句话：整屏纯灰块会让人以为卡死了，尤其八家源一起查的时候。
                    Column {
                        Text(
                            text = stringResource(Res.string.category_loading_hint),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 12.dp),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            style = MiuixTheme.textStyles.body2,
                        )
                        AppListSkeleton(Modifier.fillParentMaxSize())
                    }
                }
            }
            if (state.errorMessage.isNotBlank() && state.results.isEmpty()) {
                item(key = "error") {
                    Text(
                        text = stringResource(Res.string.category_failed_hint),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.searchWith(keyword, relaxed = true) }
                            .padding(24.dp),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        style = MiuixTheme.textStyles.body2,
                    )
                }
            }
            if (state.showNoResults && state.results.isEmpty()) {
                item(key = "empty") {
                    MarketEmptyState(
                        title = noResults,
                        hint = stringResource(Res.string.no_results_hint),
                    )
                }
            }
            items(state.results, key = { it.app.packageName }) { item ->
                val app = item.app
                val packageName = app.packageName
                val downloadState by remember(packageName) {
                    derivedStateOf { downloadStates.value[packageName] }
                }
                AppRow(
                    app = app,
                    actionText = when (item.actionKind) {
                        AppActionKind.INSTALL -> installText
                        AppActionKind.UPDATE -> updateText
                        AppActionKind.OPEN -> openText
                        AppActionKind.RESERVE -> reserveText
                    },
                    actionKind = item.actionKind,
                    downloadState = downloadState,
                    onOpenDetail = { onOpenDetail(app) },
                    onAction = { viewModel.onAction(item) },
                    onResumeDownload = { viewModel.download(app, item.actionKind == AppActionKind.UPDATE) },
                    onInstallDownloaded = viewModel::installDownloaded,
                    onCancel = viewModel::cancelDownload,
                    showSourceTag = state.sources.size > 1,
                )
            }
            if (state.loadingMore) {
                item(key = "loadmore") {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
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
        }
    }
}

/** 认「游戏」这一页的标题，出现它就渲染二级分类。 */
private const val GameSectionTitle = "游戏"

private data class GameTab(val label: String, val query: String)

/**
 * Steam / PC 移植手游精选名单。
 *
 * 商店没有「PC 移植」这种标签，纯关键词搜「移植」出来的都是垃圾，所以改成把知名移植作品
 * 逐个当关键词去搜，再由 [orderedApps] 的五档匹配把仿品滤掉。
 * 名单只放确实有安卓正版移植的，宁可少不可乱。
 */
private val SteamPortKeywords = listOf(
    "星露谷物语", "泰拉瑞亚", "饥荒", "死亡细胞", "人类一败涂地",
    "传送门骑士", "模拟农场", "欧洲卡车模拟", "美国卡车模拟", "请出示文件",
    "模拟人生", "桥梁建造师", "冰汽时代", "文明6", "这是我的战争",
    "我的世界", "机械迷城", "暗黑地牢", "挺进地牢", "茶杯头",
    "去月球", "牧场物语", "波西亚时光", "中国式家长",
)

/**
 * 海外游戏，按 5 个类型分开。
 *
 * 用户要的是「四五个类型的国外游戏都能下到」，不是一个大杂烩列表：一个 tab 里
 * 16 个英文名混着排，看不出品类，也没法只挑射击或只挑沙盒。这里按玩法定类，
 * 每个 tab 一个类型，词表用 "|" 串起来走 expandCategory 的多词并搜。
 */
private val OverseasTabs = listOf(
    GameTab("海外·射击", "PUBG MOBILE|Call of Duty Mobile|Free Fire|Arena Breakout"),
    GameTab("海外·对战", "Mobile Legends|Arena of Valor|Brawl Stars|Clash Royale|Clash of Clans"),
    GameTab("海外·沙盒", "Minecraft|Roblox|Terraria"),
    GameTab("海外·休闲", "Among Us|Stumble Guys|Subway Surfers|Candy Crush|Plants vs Zombies 2"),
    GameTab("海外·竞速", "Asphalt 9|Need for Speed|Real Racing"),
)

private val GameTabs: List<GameTab> = listOf(
    GameTab("全部", "游戏"),
    GameTab("角色扮演", "角色扮演|RPG|回合制|仙侠|武侠"),
    GameTab("动作格斗", "动作游戏|格斗|横版闯关|动作冒险"),
    GameTab("策略", "策略游戏|战争策略|塔防|三国|SLG"),
    GameTab("模拟经营", "模拟经营|经营类|建造|农场|餐厅|城市建造"),
    GameTab("休闲", "休闲游戏|益智|消除|跑酷|合成"),
    GameTab("射击", "射击|枪战|FPS|战术竞技"),
    GameTab("竞速驾驶", "竞速|赛车|驾驶模拟|卡车模拟"),
    GameTab("体育", "体育|足球|篮球|台球|网球"),
    GameTab("卡牌", "卡牌|自走棋|卡牌对战|TCG"),
    GameTab("Steam 移植", SteamPortKeywords.joinToString("|")),
) + OverseasTabs
