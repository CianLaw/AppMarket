package com.app.market.ui.screen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.market.domain.model.market.MarketAppInfo
import com.app.market.resources.profile_col_apps_count
import com.app.market.resources.profile_col_tasks
import com.app.market.resources.install
import top.yukonga.miuix.kmp.icon.extended.Search
import top.yukonga.miuix.kmp.icon.extended.Messages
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.app.market.domain.model.update.SelfUpdateInfo
import com.app.market.domain.repository.SelfUpdateRepository
import com.app.market.resources.Res
import com.app.market.resources.about
import com.app.market.resources.about_summary
import com.app.market.resources.app_name
import com.app.market.resources.ic_launcher
import com.app.market.resources.nav_profile
import com.app.market.resources.nav_search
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
import com.app.market.resources.profile_update_latest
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
import kotlinx.coroutines.delay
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
import com.app.market.ui.component.UpdatePromptDialog
import com.app.market.ui.theme.AppRadius
import top.yukonga.miuix.kmp.icon.extended.ChevronForward
import com.app.market.ui.component.MarqueeText

/**
 * 「我的」页：账号卡 + 本地应用管理入口 + 更多。
 * 设置入口收在右上角齿轮里，底部导航的结构与项数保持原样。
 */
@Composable
fun ProfileTab(
    onNavigateSearch: () -> Unit = {},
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
    var favoriteIcons by remember { mutableStateOf<List<String>>(emptyList()) }
    var historyCount by remember { mutableIntStateOf(0) }
    var checking by remember { mutableStateOf(false) }
    var checkResult by remember { mutableStateOf<SelfUpdateResult?>(null) }
    var updateSource by remember { mutableStateOf("") }
    var showSourceDialog by remember { mutableStateOf(false) }
    var selfUpdateStarted by remember { mutableStateOf(false) }
    var showUpToDate by remember { mutableStateOf(false) }
    var promptInfo by remember { mutableStateOf<SelfUpdateInfo?>(null) }

    val currentVersion = VersionInfo.VERSION_NAME
    val checkingText = stringResource(Res.string.profile_update_checking)
    val currentVersionText = stringResource(Res.string.profile_current_version, currentVersion)

    // 自更新：有直链就应用内下载，没挂 APK 就退回发布页
    fun startSelfUpdate(info: SelfUpdateInfo) {
        if (info.apkUrl.isBlank()) {
            if (info.releaseUrl.isNotBlank()) uriHandler.openUri(info.releaseUrl)
            return
        }
        downloads.start(
            DownloadMeta(
                appId = SELF_APP_ID,
                packageName = SELF_PACKAGE_NAME,
                displayName = "万象集",
                versionName = info.versionName,
                versionCode = 0L,
                url = info.apkUrl,
                size = info.apkSize,
                changeLog = info.notes.take(500),
            )
        )
        selfUpdateStarted = true
    }

    // 统一的「查一次」：转圈 → 出结果；已是最新时给一个短暂的对勾，避免查完没反应
    fun runCheck() {
        if (checking) return
        checking = true
        checkResult = null
        scope.launch {
            val result = selfUpdate.checkLatest(currentVersion)
            checkResult = result
            checking = false
            if (result is SelfUpdateResult.Available) {
                if (selfUpdate.ignoredVersion() != result.info.versionName) promptInfo = result.info
            }
            if (result is SelfUpdateResult.UpToDate) {
                showUpToDate = true
                delay(1700)
                showUpToDate = false
            }
        }
    }

    LaunchedEffect(refreshKey) {
        // 首次进入时把本地账号读进状态流，之后登录/退出由状态流自动推送
        github.current()
        val favs = library.favorites()
        favoritesCount = favs.size
        favoriteIcons = favs.take(2).map { it.icon }
        historyCount = library.history().size
        updateSource = selfUpdate.updateSource()
    }

    val updateAvailable = checkResult as? SelfUpdateResult.Available
    val selfApkReady = updateAvailable?.info?.apkUrl?.isNotBlank() == true
    val downloadStates by downloads.states.collectAsState()
    // 概览卡里「下载管理」那一列的角标：只算还没结束的任务
    val activeDownloadCount = remember(downloadStates) {
        downloadStates.values.count {
            it.phase in setOf(DownloadPhase.QUEUED, DownloadPhase.DOWNLOADING, DownloadPhase.PAUSED)
        }
    }
    val activeDownloads = remember(downloadStates) {
        downloadStates.values
            .filter { it.phase in setOf(DownloadPhase.QUEUED, DownloadPhase.DOWNLOADING, DownloadPhase.PAUSED) }
            .sortedByDescending { it.progress ?: 0 }
            .take(2)
            .map { it.icon }
    }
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
            stringResource(Res.string.profile_update_downloading) + " ${selfState?.progress ?: 0}%"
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
        // 查过了且是最新，就别再顶着「还没设置更新源」——内置清单已经能用了
        (checkResult as? SelfUpdateResult.UpToDate) != null ->
            stringResource(
                Res.string.profile_update_latest,
                (checkResult as SelfUpdateResult.UpToDate).currentVersion,
            )
        updateSource.isBlank() -> currentVersionText + stringResource(Res.string.profile_update_no_source_suffix)
        else -> currentVersionText
    }

    MainTabScaffold(
        title = stringResource(Res.string.nav_profile),
        actions = {
            RoundIconButton(
                icon = MiuixIcons.Search,
                description = stringResource(Res.string.nav_search),
                onClick = onNavigateSearch,
            )
            Spacer(Modifier.width(10.dp))
            RoundIconButton(
                icon = MiuixIcons.Messages,
                description = stringResource(Res.string.profile_help_feedback),
                onClick = onNavigateFeedback,
            )
            Spacer(Modifier.width(10.dp))
            RoundIconButton(
                icon = MiuixIcons.Settings,
                description = stringResource(Res.string.nav_settings),
                onClick = onNavigateSettings,
            )
        },
    ) { topPadding, backdropModifier, scrollBehavior ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .then(backdropModifier)
                .scrollEndHaptic()
                .overScrollVertical()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                top = topPadding + PageVerticalPadding,
                bottom = bottomPadding + PageVerticalPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "account") {
                ProfileHeader(
                    account = account,
                    onLogin = onNavigateAccount,
                    onLogout = {
                        scope.launch { github.signOut() }
                    },
                )
            }

            item(key = "overview") {
                // 三列：浏览记录 / 我的收藏 / 我的下载。待更新不在这里——
                // 今日页顶部的「N 个应用可更新」卡片已经是它的唯一入口，避免两处重复。
                OverviewCard(
                    historyCount = historyCount,
                    favoritesCount = favoritesCount,
                    favoriteIcons = favoriteIcons,
                    downloadIcons = activeDownloads,
                    downloadsCount = activeDownloadCount,
                    onHistory = onNavigateHistory,
                    onFavorites = onNavigateFavorites,
                    onDownloads = onNavigateDownloads,
                )
            }

            // 「我的应用」只剩「已安装应用」这一项，桌面端没有包管理能力就直接整组不显示，避免空标题。
            if (appManagementSupported) {
                item(key = "apps_title") { SectionTitle(text = stringResource(Res.string.profile_section_my_apps)) }
                item(key = "apps") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // 浏览记录 / 收藏 / 下载 都在上面的三列概览卡里，这里不再重复列一遍入口。
                        ArrowPreference(
                            title = stringResource(Res.string.installed_apps),
                            summary = stringResource(Res.string.installed_apps_summary),
                            onClick = onNavigateInstalledApps,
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
                    // 这一行的副标题会很长（版本号、进度、失败原因），miuix 的 ArrowPreference
                    // 只吃 String，溢出就直接截断，所以这里自绘一行：文字超宽走跑马灯。
                    val statusSlot: (@Composable () -> Unit)? = when {
                        checking -> { { SpinningRing() } }
                        showUpToDate -> { { CheckMark() } }
                        updateAvailable != null -> { { PulsingDot() } }
                        else -> null
                    }
                    UpdateCheckRow(
                        title = stringResource(Res.string.profile_check_update),
                        summary = checkSummary,
                        onClick = {
                            val available = updateAvailable
                            when {
                                selfUpdateStarted -> onNavigateDownloads()
                                // 没配源也先查一次：内置清单开箱可用，查不到再让用户填
                                available != null && available.info.apkUrl.isNotBlank() ->
                                    startSelfUpdate(available.info)
                                available != null && available.info.releaseUrl.isNotBlank() -> {
                                    uriHandler.openUri(available.info.releaseUrl)
                                }
                                !checking -> runCheck()
                            }
                        },
                        // 右侧状态位：检查中转圈，查到新版本亮红点，都不挡箭头
                        endContent = statusSlot,
                    )
                    ArrowPreference(
                        title = stringResource(Res.string.profile_update_source),
                        summary = updateSource.ifBlank { stringResource(Res.string.profile_update_source_empty) },
                        onClick = { showSourceDialog = true },
                    )
                    // 帮助与反馈已经在右上角的圆形按钮上，关于在「设置」里有；这里都不再重复。
                }
            }
        }
    }

    UpdatePromptDialog(
        info = promptInfo,
        onDismiss = {
            val version = promptInfo?.versionName.orEmpty()
            promptInfo = null
            if (version.isNotBlank()) scope.launch { selfUpdate.setIgnoredVersion(version) }
        },
        onUpdate = {
            promptInfo?.let { startSelfUpdate(it) }
            promptInfo = null
        },
    )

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
                if (saved.isNotBlank()) runCheck()
            }
        },
    )
}

private const val SELF_APP_ID = 0L
private const val SELF_PACKAGE_NAME = "com.app.market"

/** 检查更新时的细弧线转圈，2dp 描边、900ms 一圈。 */
@Composable
private fun SpinningRing(
    modifier: Modifier = Modifier,
    size: Dp = 15.dp,
) {
    val transition = rememberInfiniteTransition(label = "update-spin")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "update-spin-angle",
    )
    val color = MiuixTheme.colorScheme.primary
    Canvas(modifier = modifier.size(size)) {
        val stroke = 2.dp.toPx()
        val inset = stroke / 2f
        drawArc(
            color = color.copy(alpha = 0.18f),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = Size(this.size.width - stroke, this.size.height - stroke),
            style = Stroke(width = stroke),
        )
        drawArc(
            color = color,
            startAngle = angle,
            sweepAngle = 240f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = Size(this.size.width - stroke, this.size.height - stroke),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
    }
}

/** 检查完「已是最新」时弹一下的绿色对勾。 */
@Composable
private fun CheckMark(modifier: Modifier = Modifier) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(260))
    }
    val green = Color(0xFF1FA05A)
    Canvas(modifier = modifier.size(16.dp).graphicsLayer { scaleX = 0.7f + 0.3f * progress.value; scaleY = scaleX; alpha = progress.value }) {
        val w = size.width
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.16f, w * 0.54f)
            lineTo(w * 0.40f, w * 0.78f)
            lineTo(w * 0.84f, w * 0.24f)
        }
        drawPath(
            path = path,
            color = green,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}

/** 「有新版本」的小红点，轻微呼吸，不抢焦点。 */
@Composable
private fun PulsingDot(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "update-dot")
    val alpha by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), repeatMode = RepeatMode.Reverse),
        label = "update-dot-alpha",
    )
    Box(
        modifier = modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(Color(0xFFE8452C).copy(alpha = alpha)),
    )
}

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
private fun RoundIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MiuixTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            modifier = Modifier.size(20.dp),
            tint = MiuixTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ProfileHeader(
    account: GithubAccount?,
    onLogin: () -> Unit,
    onLogout: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(account, size = 64.dp)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = account?.let { it.name.ifBlank { it.login } }
                    ?: stringResource(Res.string.profile_not_signed_in),
                color = MiuixTheme.colorScheme.onSurface,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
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
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(
                    if (account == null) MiuixTheme.colorScheme.primary
                    else MiuixTheme.colorScheme.surfaceContainer
                )
                .clickable { if (account == null) onLogin() else onLogout() }
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                text = if (account == null) {
                    stringResource(Res.string.profile_sign_in)
                } else {
                    stringResource(Res.string.profile_sign_out)
                },
                color = if (account == null) Color.White else MiuixTheme.colorScheme.onSurface,
                style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.SemiBold),
            )
        }
    }
}

/** 概览卡里的图标堆叠：最多两张，第二张压在第一张右边一点。 */
@Composable
private fun IconStack(icons: List<String>) {
    val shown = icons.filter { it.isNotBlank() }.take(2)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (shown.isEmpty()) {
            // 没有可展示的图标时留出等高的空白，三列视觉更整齐
            Spacer(Modifier.height(34.dp))
        } else {
            shown.forEachIndexed { index, url ->
                Box(
                    modifier = Modifier
                        .offset(x = (index * 20 - (if (shown.size == 2) 10 else 0)).dp)
                        .size(34.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MiuixTheme.colorScheme.surface),
                ) {
                    AppAsyncImage(
                        url = url,
                        contentDescription = null,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(16.dp)),
                    )
                }
            }
        }
    }
}

@Composable
private fun OverviewCard(
    historyCount: Int,
    favoritesCount: Int,
    favoriteIcons: List<String>,
    downloadIcons: List<String>,
    downloadsCount: Int,
    onHistory: () -> Unit,
    onFavorites: () -> Unit,
    onDownloads: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        insideMargin = PaddingValues(vertical = 14.dp),
        cornerRadius = AppRadius.card,
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            OverviewColumn(
                modifier = Modifier.weight(1f),
                title = stringResource(Res.string.profile_browsing_history),
                badge = 0,
                count = historyCount,
                icons = emptyList(),
                onClick = onHistory,
            )
            OverviewDivider(modifier = Modifier.align(Alignment.CenterVertically))
            OverviewColumn(
                modifier = Modifier.weight(1f),
                title = stringResource(Res.string.profile_my_favorites),
                badge = 0,
                count = favoritesCount,
                icons = favoriteIcons,
                onClick = onFavorites,
            )
            OverviewDivider(modifier = Modifier.align(Alignment.CenterVertically))
            OverviewColumn(
                modifier = Modifier.weight(1f),
                title = stringResource(Res.string.profile_my_downloads),
                badge = 0,
                count = downloadsCount,
                icons = downloadIcons,
                onClick = onDownloads,
            )
        }
    }
}

@Composable
private fun OverviewDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .width(1.dp)
            .height(52.dp)
            .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.07f)),
    )
}

@Composable
private fun OverviewColumn(
    modifier: Modifier,
    title: String,
    badge: Int,
    count: Int,
    icons: List<String>,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = count.toString(),
                color = MiuixTheme.colorScheme.onSurface,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            if (badge > 0) {
                Spacer(Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFFE8452C))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = badge.toString(),
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = title,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))
        IconStack(icons)
    }
}

private fun formatRating(rawScore: Double): String {
    // 10 分制的商店折算到 5 分制，跟别处保持一致
    val score = if (rawScore > 5.0) rawScore / 2.0 else rawScore
    val rounded = kotlin.math.round(score * 10.0) / 10.0
    return if (rounded == rounded.toLong().toDouble()) rounded.toLong().toString() else rounded.toString()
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
private fun Avatar(account: GithubAccount?, size: Dp = 56.dp) {
    val avatarUrl = account?.avatarUrl.orEmpty()
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(MiuixTheme.colorScheme.surface),
        contentAlignment = Alignment.Center,
    ) {
        // 未登录时的头像就是 App 图标本身：铺满整个圆，不缩成小方块
        Image(
            painter = painterResource(Res.drawable.ic_launcher),
            contentDescription = stringResource(Res.string.app_name),
            modifier = Modifier.matchParentSize().clip(CircleShape),
            contentScale = ContentScale.Crop,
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


/**
 * 「检查应用更新」这一行：副标题里可能塞进版本号、百分比、失败原因，长度完全不可控。
 * miuix 的 ArrowPreference 只接受 String，溢出直接截断把右边箭头挤掉，所以自绘一行，
 * 文字放不下时走跑马灯。
 */
@Composable
private fun UpdateCheckRow(
    title: String,
    summary: String,
    onClick: () -> Unit,
    endContent: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MiuixTheme.textStyles.body1,
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            if (summary.isNotEmpty()) {
                Spacer(Modifier.height(3.dp))
                MarqueeText(
                    text = summary,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        if (endContent != null) {
            Spacer(Modifier.width(8.dp))
            endContent()
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = MiuixIcons.ChevronForward,
            contentDescription = null,
            tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
            modifier = Modifier.size(18.dp),
        )
    }
}
