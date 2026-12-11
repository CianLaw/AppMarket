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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.market.resources.Res
import com.app.market.resources.back
import com.app.market.resources.installed_apps
import com.app.market.resources.installed_apps_empty
import com.app.market.resources.installed_apps_error
import com.app.market.resources.installed_apps_open
import com.app.market.resources.installed_apps_search_hint
import com.app.market.resources.installed_apps_show_system
import com.app.market.resources.installed_apps_summary
import com.app.market.resources.installed_apps_uninstall
import com.app.market.resources.retry
import com.app.market.resources.system_app_tag
import com.app.market.ui.component.AppTextButton
import com.app.market.ui.component.CircleBackButton
import com.app.market.ui.component.EdgeFadeScaffold
import com.app.market.ui.component.PageVerticalPadding
import com.app.market.viewmodel.InstalledAppRow
import com.app.market.viewmodel.InstalledAppsUiState
import com.app.market.viewmodel.InstalledAppsViewModel
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.InputField
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import com.app.market.ui.component.UiverseSwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.app.market.ui.theme.AppRadius
import com.app.market.resources.installed_apps_show_system_summary

/**
 * 「已装应用」：本机应用的清单，可打开、跳到商店详情、调起卸载。
 *
 * 只读本地包信息，不请求网络，所以断网也能用；新增/卸载应用由包变化广播驱动刷新。
 */
@Composable
fun InstalledAppsScreen(
    viewModel: InstalledAppsViewModel,
    onBack: () -> Unit,
    onOpenDetail: (InstalledAppRow) -> Unit,
    onOpenApp: (String) -> Unit,
    onUninstall: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    InstalledAppsContent(
        state = state,
        onBack = onBack,
        onQueryChange = viewModel::setQuery,
        onShowSystemChange = viewModel::setShowSystem,
        onRetry = viewModel::refresh,
        onOpenDetail = onOpenDetail,
        onOpenApp = onOpenApp,
        onUninstall = onUninstall,
    )
}

@Composable
private fun InstalledAppsContent(
    state: InstalledAppsUiState,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onShowSystemChange: (Boolean) -> Unit,
    onRetry: () -> Unit,
    onOpenDetail: (InstalledAppRow) -> Unit,
    onOpenApp: (String) -> Unit,
    onUninstall: (String) -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    EdgeFadeScaffold(
        title = stringResource(Res.string.installed_apps),
        onBack = onBack,
    ) { innerPadding, backdropModifier ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().then(backdropModifier),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding(),
                bottom = innerPadding.calculateBottomPadding() + PageVerticalPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "search") {
                InputField(
                    query = state.query,
                    onQueryChange = onQueryChange,
                    onSearch = {},
                    expanded = false,
                    onExpandedChange = {},
                    label = stringResource(Res.string.installed_apps_search_hint),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                )
            }
            item(key = "hint") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = when {
                            state.failed -> stringResource(Res.string.installed_apps_error)
                            state.loading -> stringResource(Res.string.installed_apps_summary)
                            else -> stringResource(Res.string.installed_apps_summary) + " · " + state.total
                        },
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        style = MiuixTheme.textStyles.body2,
                        modifier = Modifier.weight(1f),
                    )
                    if (state.failed) {
                        AppTextButton(text = stringResource(Res.string.retry), onClick = onRetry)
                    }
                }
            }
            item(key = "system") {
                Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp), cornerRadius = AppRadius.card) {
                    UiverseSwitchPreference(
                        title = stringResource(Res.string.installed_apps_show_system),
                        summary = stringResource(Res.string.installed_apps_show_system_summary),
                        checked = state.showSystem,
                        onCheckedChange = onShowSystemChange,
                    )
                }
            }
            if (!state.loading && state.rows.isEmpty()) {
                item(key = "empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(Res.string.installed_apps_empty),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            style = MiuixTheme.textStyles.main,
                        )
                    }
                }
            }
            items(state.rows, key = { it.packageName }) { row ->
                InstalledAppItem(
                    row = row,
                    onOpenDetail = { onOpenDetail(row) },
                    onOpenApp = { onOpenApp(row.packageName) },
                    onUninstall = { onUninstall(row.packageName) },
                )
            }
        }
    }
}

@Composable
private fun InstalledAppItem(
    row: InstalledAppRow,
    onOpenDetail: () -> Unit,
    onOpenApp: () -> Unit,
    onUninstall: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clickable(onClick = onOpenDetail),
        cornerRadius = AppRadius.card,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MiuixTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = row.label.take(1).uppercase(),
                    color = MiuixTheme.colorScheme.onSurface,
                    style = MiuixTheme.textStyles.title3,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = row.label,
                        color = MiuixTheme.colorScheme.onSurface,
                        style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (row.isSystemApp) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(Res.string.system_app_tag),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            style = MiuixTheme.textStyles.footnote1.copy(fontSize = 11.sp),
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append(row.packageName)
                        if (row.versionName.isNotBlank()) {
                            append(" · ")
                            append(row.versionName)
                        }
                    },
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    style = MiuixTheme.textStyles.body2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            AppTextButton(text = stringResource(Res.string.installed_apps_open), onClick = onOpenApp)
            Spacer(Modifier.width(4.dp))
            AppTextButton(text = stringResource(Res.string.installed_apps_uninstall), onClick = onUninstall)
        }
    }
}
