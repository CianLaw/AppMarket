package com.app.market.ui.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.app.market.domain.model.library.AppRef
import com.app.market.domain.repository.LibraryRepository
import com.app.market.resources.Res
import com.app.market.resources.profile_browsing_history
import com.app.market.resources.profile_favorites_empty
import com.app.market.resources.profile_history_empty
import com.app.market.resources.profile_my_favorites
import com.app.market.ui.navigation.Route
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** 收藏夹与浏览记录的页面壳：只负责取数据、删除和跳转，列表外观复用 [LibraryListScreen]。 */
@Composable
fun FavoritesScreen(
    onOpenApp: (AppRef) -> Unit,
    onBack: () -> Unit,
) {
    val library = koinInject<LibraryRepository>()
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf(emptyList<AppRef>()) }

    LaunchedEffect(Unit) { items = library.favorites() }

    LibraryListScreen(
        title = stringResource(Res.string.profile_my_favorites),
        emptyText = stringResource(Res.string.profile_favorites_empty),
        items = items,
        onOpenApp = onOpenApp,
        onRemove = { app ->
            // 先更新界面再落盘，删一条不该有等待感
            items = items.filterNot { it.packageName == app.packageName }
            scope.launch { library.removeFavorite(app.packageName) }
        },
        onBack = onBack,
    )
}

@Composable
fun BrowsingHistoryScreen(
    onOpenApp: (AppRef) -> Unit,
    onBack: () -> Unit,
) {
    val library = koinInject<LibraryRepository>()
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf(emptyList<AppRef>()) }

    LaunchedEffect(Unit) { items = library.history() }

    LibraryListScreen(
        title = stringResource(Res.string.profile_browsing_history),
        emptyText = stringResource(Res.string.profile_history_empty),
        items = items,
        onOpenApp = onOpenApp,
        onRemove = { app ->
            items = items.filterNot { it.packageName == app.packageName }
            scope.launch { library.removeVisit(app.packageName) }
        },
        onBack = onBack,
    )
}

/** 收藏/历史里存的是快照，可能不在当前搜索源里，因此按包名走外部查询打开详情。 */
internal fun AppRef.toDetailRoute(): Route.AppDetail = Route.AppDetail(
    appId = 0L,
    packageName = packageName,
    displayName = displayName,
    externalQuery = "id=$packageName",
    source = source,
)
