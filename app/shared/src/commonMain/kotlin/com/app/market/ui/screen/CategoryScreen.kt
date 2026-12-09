package com.app.market.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.market.domain.model.market.MarketAppInfo
import com.app.market.resources.Res
import com.app.market.resources.no_results
import com.app.market.resources.open
import com.app.market.resources.reserve
import com.app.market.resources.retry
import com.app.market.resources.update
import com.app.market.ui.component.AppRow
import com.app.market.ui.component.CircleBackButton
import com.app.market.ui.component.LoadingBox
import com.app.market.ui.component.PageVerticalPadding
import com.app.market.ui.model.AppActionKind
import com.app.market.ui.util.installActionText
import com.app.market.viewmodel.SearchViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.app.market.ui.component.edgeFade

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

    LaunchedEffect(keyword) { viewModel.searchWith(keyword) }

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

    val scrollBehavior = MiuixScrollBehavior()
    Scaffold(
        topBar = {
            SmallTopAppBar(
                title = title,
                scrollBehavior = scrollBehavior,
                navigationIcon = { CircleBackButton(onClick = onBack) },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .edgeFade(MiuixTheme.colorScheme.surface, top = 4.dp, bottom = 26.dp),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + PageVerticalPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (state.loading && state.results.isEmpty()) {
                item(key = "loading") { LoadingBox(Modifier.fillParentMaxSize()) }
            }
            if (state.errorMessage.isNotBlank() && state.results.isEmpty()) {
                item(key = "error") {
                    Text(
                        text = retryText,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        style = MiuixTheme.textStyles.body2,
                    )
                }
            }
            if (state.showNoResults && state.results.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = noResults,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        style = MiuixTheme.textStyles.body2,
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
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        LoadingBox()
                    }
                }
            }
        }
    }
}
