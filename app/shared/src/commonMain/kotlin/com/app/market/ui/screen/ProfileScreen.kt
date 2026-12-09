package com.app.market.ui.screen

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.market.domain.model.account.GithubAccount
import com.app.market.domain.model.download.DownloadMeta
import com.app.market.domain.model.download.DownloadPhase
import com.app.market.domain.model.update.SelfUpdateResult
import com.app.market.domain.repository.DownloadRepository
import com.app.market.domain.repository.GithubAccountRepository
import com.app.market.domain.repository.LibraryRepository
import com.app.market.domain.repository.SelfUpdateRepository
import com.app.market.resources.Res
import com.app.market.resources.about
import com.app.market.resources.about_summary
import com.app.market.resources.app_name
import com.app.market.resources.ic_launcher
import com.app.market.resources.nav_profile
import com.app.market.resources.nav_settings
import com.app.market.resources.nav_updates
import com.app.market.resources.profile_browsing_history
import com.app.market.resources.error_unknown
import com.app.market.resources.profile_check_update
import com.app.market.resources.profile_count_item
import com.app.market.resources.profile_count_items
import com.app.market.resources.profile_current_version
import com.app.market.resources.profile_help_feedback
import com.app.market.resources.profile_help_feedback_summary
import com.app.market.resources.profile_my_downloads
import com.app.market.resources.profile_my_downloads_summary
import com.app.market.resources.profile_my_favorites
import com.app.market.resources.profile_not_signed_in
import com.app.market.resources.profile_section_more
import com.app.market.resources.profile_section_my_apps
import com.app.market.resources.profile_sign_in
import com.app.market.resources.profile_sign_in_hint
import com.app.market.resources.profile_sign_out
import com.app.market.resources.profile_signed_in_github
import com.app.market.resources.profile_signed_in_local
import com.app.market.resources.cancel
import com.app.market.resources.opensource_title
import com.app.market.resources.profile_discover
import com.app.market.resources.profile_open_source_summary
import com.app.market.resources.profile_update_downloaded
import com.app.market.resources.profile_update_downloading
import com.app.market.resources.profile_update_failed
import com.app.market.resources.profile_update_found
import com.app.market.resources.profile_update_found_no_size
import com.app.market.resources.profile_update_installing
import com.app.market.resources.profile_update_no_source_suffix
import com.app.market.resources.profile_update_source
import com.app.market.resources.profile_update_source_empty
import com.app.market.resources.profile_update_source_help
import com.app.market.resources.profile_update_source_hint
import com.app.market.resources.profile_update_started
import com.app.market.resources.profile_update_try_again
import com.app.market.resources.profile_update_available
import com.app.market.resources.save
import com.app.market.resources.profile_update_checking
import com.app.market.resources.profile_updates_none
import com.app.market.resources.installed_apps
import com.app.market.resources.installed_apps_summary
import com.app.market.resources.profile_updates_pending
import com.app.market.domain.model.error.AppFailureCode
import com.app.market.ui.component.AppAsyncImage
import com.app.market.ui.component.AppTextButton
import com.app.market.ui.component.MainTabScaffold
import com.app.market.ui.component.PageVerticalPadding
import com.app.market.ui.component.SectionTitle
import com.app.market.ui.util.appFailureText
import kotlinx.coroutines.launch
import misc.VersionInfo
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Settings
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import com.app.market.ui.component.GlassDialog
import com.app.market.ui.component.edgeFade

/**
 * 「我的」页：账号卡 + 本地应用管理入口 + 更多。
 * 设置入口收在右上角齿轮里，底部导航的结构与项数保持原样。
 */
@Composable
fun ProfileTab(
    updatesCount: Int,
    appManagementSupported: Boolean,
    bottomPadding: Dp,
    refreshKey: Int,
    onNavigateSettings: () -> Unit,
    onNavigateAccount: () -> Unit,
    onNavigateDownloads: () -> Unit,
    onNavigateFavorites: () -> Unit,
    onNavigateHistory: () -> Unit,
    onNavigateInstalledApps: () -> Unit,
    onNavigateUpdates: () -> Unit,
    onNavigateFeedback: () -> Unit,
    onNavigateOpenSource: () -> Unit,
    onNavigateAbout: () -> Unit,
) {
    val library = koinInject<LibraryRepository>()
    val github = koinInject<GithubAccountRepository>()
    val selfUpdate = koinInject<SelfUpdateRepository>()
    val downloads = koinInject<DownloadRepository>()
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val account by github.account.collectAsState()
    var favoritesCount by remember { mutableIntStateOf(0) }
    var historyCount by remember { mutableIntStateOf(0) }
    var checking by remember { mutableStateOf(false) }
    var checkResult by remember { mutableStateOf<SelfUpdateResult?>(null) }
    var updateSource by remember { mutableStateOf("") }
    var showSourceDialog by remember { mutableStateOf(false) }
    var selfUpdateStarted by remember { mutableStateOf(false) }

    val currentVersion = VersionInfo.VERSION_NAME
    val checkingText = stringResource(Res.string.profile_update_checking)
    val currentVersionText = stringResource(Res.string.profile_current_version, currentVersion)

    LaunchedEffect(refreshKey) {
        // 首次进入时把本地账号读进状态流，之后登录/退出由状态流自动推送
        github.current()
        favoritesCount = library.favorites().size
        historyCount = library.history().size
        updateSource = selfUpdate.updateSource()
    }

    val updateAvailable = checkResult as? SelfUpdateResult.Available
    val selfApkReady = updateAvailable?.info?.apkUrl?.isNotBlank() == true
    val downloadStates by downloads.states.collectAsState()
    val selfState = downloadStates[SELF_PACKAGE_NAME]
    val failedCode = (checkResult as? SelfUpdateResult.Failed)?.code
    val failedText = appFailureText(failedCode)
    val checkSummary = when {
        checking -> checkingText
        selfState?.phase == DownloadPhase.FAILED -> stringResource(
            Res.string.profile_update_failed,
            selfState?.errorMessage?.ifBlank { stringResource(Res.string.profile_update_try_again) }
                ?: stringResource(Res.string.profile_update_try_again),
        )
        selfState?.isComplete == true -> stringResource(Res.string.profile_update_downloaded)
        selfState?.phase == DownloadPhase.INSTALLING -> stringResource(Res.string.profile_update_installing)
        selfState != null && selfState?.phase in setOf(DownloadPhase.DOWNLOADING, DownloadPhase.QUEUED) ->
            stringResource(Res.string.profile_update_downloading, selfState?.progress ?: 0)
        selfUpdateStarted -> stringResource(Res.string.profile_update_started)
        selfApkReady -> {
            val size = updateAvailable?.info?.apkSize ?: 0L
            val version = updateAvailable?.info?.versionName.orEmpty()
            if (size > 0) {
                stringResource(Res.string.profile_update_found, version, formatUpdateSize(size))
            } else {
                stringResource(Res.string.profile_update_found_no_size, version)
            }
        }
        updateAvailable != null -> stringResource(
            Res.string.profile_update_available,
            updateAvailable.info.versionName,
        )
        checkResult is SelfUpdateResult.Failed ->
            if (failedCode != null && failedCode != AppFailureCode.UNKNOWN) failedText
            else (checkResult as SelfUpdateResult.Failed).message
        updateSource.isBlank() -> currentVersionText + stringResource(Res.string.profile_update_no_source_suffix)
        else -> currentVersionText
    }

    MainTabScaffold(
        title = stringResource(Res.string.nav_profile),
        actions = {
            IconButton(onClick = onNavigateSettings) {
                Icon(
                    imageVector = MiuixIcons.Settings,
                    contentDescription = stringResource(Res.string.nav_settings),
                )
            }
        },
    ) { topPadding, backdropModifier, scrollBehavior ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .then(backdropModifier)
                .scrollEndHaptic()
                .overScrollVertical()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .edgeFade(MiuixTheme.colorScheme.surface, top = 6.dp, bottom = 26.dp),
            contentPadding = PaddingValues(
                top = topPadding + PageVerticalPadding,
                bottom = bottomPadding + PageVerticalPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "account") {
                AccountCard(
                    account = account,
                    onLogin = onNavigateAccount,
                    onLogout = {
                        scope.launch { github.signOut() }
                    },
                )
            }

            item(key = "apps_title") { SectionTitle(text = stringResource(Res.string.profile_section_my_apps)) }
            item(key = "apps") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = stringResource(Res.string.profile_my_downloads),
                        summary = stringResource(Res.string.profile_my_downloads_summary),
                        onClick = onNavigateDownloads,
                    )
                    ArrowPreference(
                        title = stringResource(Res.string.profile_my_favorites),
                        summary = stringResource(
                            if (favoritesCount == 1) Res.string.profile_count_item else Res.string.profile_count_items,
                            favoritesCount.toString(),
                        ),
                        onClick = onNavigateFavorites,
                    )
                    ArrowPreference(
                        title = stringResource(Res.string.profile_browsing_history),
                        summary = stringResource(
                            if (historyCount == 1) Res.string.profile_count_item else Res.string.profile_count_items,
                            historyCount.toString(),
                        ),
                        onClick = onNavigateHistory,
                    )
                    if (appManagementSupported) {
                        ArrowPreference(
                            title = stringResource(Res.string.installed_apps),
                            summary = stringResource(Res.string.installed_apps_summary),
                            onClick = onNavigateInstalledApps,
                        )
                        ArrowPreference(
                            title = stringResource(Res.string.nav_updates),
                            summary = if (updatesCount > 0) {
                                stringResource(Res.string.profile_updates_pending, updatesCount.toString())
                            } else {
                                stringResource(Res.string.profile_updates_none)
                            },
                            onClick = onNavigateUpdates,
                        )
                    }
                }
            }

            item(key = "opensource_title") { SectionTitle(text = stringResource(Res.string.profile_discover)) }
            item(key = "opensource") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = stringResource(Res.string.opensource_title),
                        summary = stringResource(Res.string.profile_open_source_summary),
                        onClick = onNavigateOpenSource,
                    )
                }
            }

            item(key = "more_title") { SectionTitle(text = stringResource(Res.string.profile_section_more)) }
            item(key = "more") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = stringResource(Res.string.profile_check_update),
                        summary = checkSummary,
                        onClick = {
                            val available = updateAvailable
                            when {
                                selfUpdateStarted -> onNavigateDownloads()
                                // 没填更新源就直接把输入框递到眼前，别只丢一句「未配置」
                                updateSource.isBlank() -> showSourceDialog = true
                                available != null && available.info.apkUrl.isNotBlank() -> {
                                    downloads.start(
                                        DownloadMeta(
                                            appId = SELF_APP_ID,
                                            packageName = SELF_PACKAGE_NAME,
                                            displayName = "AppMarket",
                                            versionName = available.info.versionName,
                                            versionCode = 0L,
                                            url = available.info.apkUrl,
                                            size = available.info.apkSize,
                                            changeLog = available.info.notes.take(500),
                                        )
                                    )
                                    selfUpdateStarted = true
                                }
                                available != null && available.info.releaseUrl.isNotBlank() -> {
                                    uriHandler.openUri(available.info.releaseUrl)
                                }
                                !checking -> {
                                    checking = true
                                    checkResult = null
                                    scope.launch {
                                        checkResult = selfUpdate.checkLatest(currentVersion)
                                        checking = false
                                    }
                                }
                            }
                        },
                    )
                    ArrowPreference(
                        title = stringResource(Res.string.profile_update_source),
                        summary = updateSource.ifBlank { stringResource(Res.string.profile_update_source_empty) },
                        onClick = { showSourceDialog = true },
                    )
                    ArrowPreference(
                        title = stringResource(Res.string.profile_help_feedback),
                        summary = stringResource(Res.string.profile_help_feedback_summary),
                        onClick = onNavigateFeedback,
                    )
                    ArrowPreference(
                        title = stringResource(Res.string.about),
                        summary = stringResource(Res.string.about_summary),
                        onClick = onNavigateAbout,
                    )
                }
            }
        }
    }

    UpdateSourceDialog(
        show = showSourceDialog,
        initial = updateSource,
        onDismiss = { showSourceDialog = false },
        onSave = { value ->
            showSourceDialog = false
            scope.launch {
                selfUpdate.setUpdateSource(value)
                val saved = selfUpdate.updateSource()
                updateSource = saved
                checkResult = null
                selfUpdateStarted = false
                // 填完顺手查一次，省得再点一下
                if (saved.isNotBlank()) {
                    checking = true
                    checkResult = selfUpdate.checkLatest(currentVersion)
                    checking = false
                }
            }
        },
    )
}

private const val SELF_APP_ID = 1L
private const val SELF_PACKAGE_NAME = "com.app.market"

private fun formatUpdateSize(bytes: Long): String {
    val mb = bytes / 1024.0 / 1024.0
    return if (mb >= 1) "${((mb * 10).toInt() / 10.0)} MB" else "${bytes / 1024} KB"
}

/**
 * 填更新源：粘 `owner/repo` 或整条仓库链接都行，保存时后端会归一化。
 */
@Composable
private fun UpdateSourceDialog(
    show: Boolean,
    initial: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var value by remember(show, initial) { mutableStateOf(initial) }
    GlassDialog(
        show = show,
        title = stringResource(Res.string.profile_update_source),
        onDismissRequest = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(Res.string.profile_update_source_help),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                style = MiuixTheme.textStyles.body2,
            )
            TextField(
                value = value,
                onValueChange = { value = it },
                label = stringResource(Res.string.profile_update_source_hint),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                AppTextButton(
                    text = stringResource(Res.string.cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(12.dp))
                AppTextButton(
                    text = stringResource(Res.string.save),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    onClick = { onSave(value) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun AccountCard(
    account: GithubAccount?,
    onLogin: () -> Unit,
    onLogout: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        run {
            Avatar(account)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = account?.let { it.name.ifBlank { it.login } }
                        ?: stringResource(Res.string.profile_not_signed_in),
                    color = MiuixTheme.colorScheme.onSurface,
                    style = MiuixTheme.textStyles.main.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = when {
                        account == null -> stringResource(Res.string.profile_sign_in_hint)
                        account.verified -> stringResource(Res.string.profile_signed_in_github, account.login)
                        else -> stringResource(Res.string.profile_signed_in_local, account.login)
                    },
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    style = MiuixTheme.textStyles.body2.copy(lineHeight = 18.sp),
                    maxLines = 2,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (account == null) {
                    stringResource(Res.string.profile_sign_in)
                } else {
                    stringResource(Res.string.profile_sign_out)
                },
                color = MiuixTheme.colorScheme.primary,
                style = MiuixTheme.textStyles.main,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { if (account == null) onLogin() else onLogout() }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun Avatar(account: GithubAccount?) {
    val avatarUrl = account?.avatarUrl.orEmpty()
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(MiuixTheme.colorScheme.surface),
        contentAlignment = Alignment.Center,
    ) {
        // 图标兜底打底：头像地址 404 或断网时不会留一个空白圆圈
        Image(
            painter = painterResource(Res.drawable.ic_launcher),
            contentDescription = stringResource(Res.string.app_name),
            modifier = Modifier.size(40.dp),
        )
        if (avatarUrl.isNotBlank()) {
            AppAsyncImage(
                url = avatarUrl,
                contentDescription = null,
                modifier = Modifier.matchParentSize().clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
        }
    }
}
