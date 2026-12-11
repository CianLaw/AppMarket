package com.app.market.ui.screen

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.app.market.domain.model.download.DownloadMeta
import com.app.market.domain.model.error.AppFailure
import com.app.market.domain.model.error.AppFailureCode
import com.app.market.domain.model.market.AppSource
import com.app.market.domain.model.opensource.OpenSourceApp
import com.app.market.domain.repository.DownloadRepository
import com.app.market.domain.repository.OpenSourceRepository
import com.app.market.domain.repository.PackageRepository
import com.app.market.platform.UiPlatform
import com.app.market.resources.Res
import com.app.market.resources.error_unknown
import com.app.market.resources.opensource_apk_size
import com.app.market.resources.opensource_category
import com.app.market.resources.opensource_download
import com.app.market.resources.opensource_generic
import com.app.market.resources.opensource_no_apk
import com.app.market.resources.opensource_note
import com.app.market.resources.opensource_open_github
import com.app.market.resources.opensource_reading
import com.app.market.resources.opensource_release_failed_hint
import com.app.market.resources.opensource_release_unavailable
import com.app.market.resources.opensource_repo
import com.app.market.resources.opensource_started
import com.app.market.resources.opensource_started_toast
import com.app.market.resources.opensource_stars
import com.app.market.resources.opensource_version
import com.app.market.resources.open
import com.app.market.ui.component.EdgeFadeScaffold
import com.app.market.ui.component.AppAsyncImage
import com.app.market.ui.component.RepoAvatar
import com.app.market.ui.component.AppButton
import com.app.market.ui.component.CircleBackButton
import com.app.market.ui.util.appFailureText
import com.app.market.ui.util.openSourceCategoryLabel
import com.app.market.ui.util.openSourceSummary
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.app.market.ui.theme.AppRadius
import androidx.compose.runtime.collectAsState
import com.app.market.ui.component.FloatingInstallBar
import com.app.market.ui.model.AppActionKind
import androidx.compose.foundation.layout.Box

/**
 * 开源专区详情：拉取该仓库的 latest Release，找到 apk 资产后直接交给下载队列，
 * 下载完成沿用应用原本的安装流程。
 */
@Composable
fun OpenSourceDetailScreen(
    repo: String,
    onBack: () -> Unit,
    categoryHint: String = "",
    starsHint: Long = -1L,
    nameHint: String = "",
) {
    val repository = koinInject<OpenSourceRepository>()
    val downloads = koinInject<DownloadRepository>()
    val packages = koinInject<PackageRepository>()
    val uiPlatform = koinInject<UiPlatform>()
    val uriHandler = LocalUriHandler.current

    var app by remember { mutableStateOf<OpenSourceApp?>(null) }
    var loading by remember { mutableStateOf(true) }
    var failureCode by remember { mutableStateOf<AppFailureCode?>(null) }
    var started by remember { mutableStateOf(false) }

    LaunchedEffect(repo) {
        loading = true
        failureCode = null
        // 兜底：即便数据层意外抛异常，也不能让 Compose 协程崩掉整个应用。
        runCatching { repository.resolve(repo) }
            .getOrElse { Result.failure(it) }
            .onSuccess { app = it }
            .onFailure { error -> failureCode = (error as? AppFailure)?.code ?: AppFailureCode.UNKNOWN }
        loading = false
    }

    val scrollBehavior = MiuixScrollBehavior()
    // 悬浮条要知道这个仓库现在下到哪儿了
    val downloadStates by downloads.states.collectAsState()
    val downloadKey = app?.downloadKey
    val downloadState = downloadKey?.let { downloadStates[it] }
    val startedToast = stringResource(Res.string.opensource_started_toast)
    val fallbackSummary = stringResource(Res.string.opensource_generic)
    val unknownText = "—"
    val ready = app?.apkUrl?.isNotBlank() == true
    // 开源仓库任务一开始只有 github.owner.repo 占位键，装完要能认出真实应用，才谈得上「打开」
    var installedPackage by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(downloadKey, downloadState?.phase, downloadState?.resolvedPackageName, started) {
        val key = downloadKey ?: return@LaunchedEffect
        val real = downloadState?.resolvedPackageName ?: downloads.resolvedPackageName(key)
        installedPackage = real?.takeIf { packages.freshInstalledVersionCode(it) != null }
    }
    val isInstalled = installedPackage != null
    val downloadLabel = when {
        started -> stringResource(Res.string.opensource_started)
        loading -> stringResource(Res.string.opensource_reading)
        ready -> stringResource(Res.string.opensource_download)
        app?.releaseError != null -> stringResource(Res.string.opensource_release_unavailable)
        else -> stringResource(Res.string.opensource_no_apk)
    }
    // 悬浮条和页面共用这一个入口，避免两套参数
    val startDownload: () -> Unit = {
        val target = app
        if (target != null) {
            downloads.start(
                DownloadMeta(
                    appId = target.repo.hashCode().toLong(),
                    packageName = target.downloadKey,
                    displayName = target.name,
                    versionName = target.versionName,
                    versionCode = 0L,
                    url = target.apkUrl,
                    size = target.apkSize,
                    icon = target.iconUrl,
                    changeLog = target.releaseNotes.take(500),
                    source = AppSource.WANDOUJIA,
                )
            )
            started = true
            uiPlatform.showToast(startedToast)
        }
    }

    EdgeFadeScaffold(
        title = app?.name?.takeIf { it.isNotBlank() } ?: nameHint.takeIf { it.isNotBlank() }
            ?: repo.substringAfter('/'),
        onBack = onBack,
    ) { innerPadding, backdropModifier ->
        Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(backdropModifier)
                .verticalScroll(rememberScrollState())
                .padding(
                    top = innerPadding.calculateTopPadding(),
                    // 底部给悬浮下载条留位置
                    bottom = innerPadding.calculateBottomPadding() + 84.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                insideMargin = PaddingValues(16.dp),
                cornerRadius = AppRadius.card,
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RepoAvatar(
                            repo = app?.repo ?: repo,
                            name = app?.name ?: nameHint,
                            url = app?.iconUrl.orEmpty(),
                            size = 56.dp,
                            corner = 14.dp,
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = app?.name?.takeIf { it.isNotBlank() }
                                    ?: nameHint.takeIf { it.isNotBlank() }
                                    ?: repo.substringAfter('/'),
                                color = MiuixTheme.colorScheme.onSurface,
                                style = MiuixTheme.textStyles.title3,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = repo,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                style = MiuixTheme.textStyles.body2,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = app?.let { openSourceSummary(it) }?.takeIf { it.isNotBlank() } ?: fallbackSummary,
                        color = MiuixTheme.colorScheme.onSurface,
                        style = MiuixTheme.textStyles.body1,
                    )
                }
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                insideMargin = PaddingValues(16.dp),
                cornerRadius = AppRadius.card,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DetailLine(stringResource(Res.string.opensource_repo), repo)
                    DetailLine(
                        stringResource(Res.string.opensource_category),
                        (categoryHint.takeIf { it.isNotBlank() } ?: app?.category)
                            ?.takeIf { it.isNotBlank() }
                            ?.let { openSourceCategoryLabel(it) } ?: unknownText,
                    )
                    DetailLine(
                        stringResource(Res.string.opensource_stars),
                        (app?.stars?.takeIf { it > 0 } ?: starsHint.takeIf { it > 0 })
                            ?.let { formatStars(it) } ?: unknownText,
                    )
                    DetailLine(
                        stringResource(Res.string.opensource_version),
                        app?.versionName?.takeIf { it.isNotBlank() }
                            ?: if (loading) stringResource(Res.string.opensource_reading) else unknownText,
                    )
                    DetailLine(
                        stringResource(Res.string.opensource_apk_size),
                        app?.apkSize?.takeIf { it > 0 }?.let { formatSizeText(it) } ?: unknownText,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppButton(
                    text = stringResource(Res.string.opensource_open_github),
                    onClick = {
                        val url = app?.homepage?.takeIf { it.isNotBlank() } ?: "https://github.com/$repo"
                        uriHandler.openUri(url)
                    },
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.fillMaxWidth(),
                )

                val releaseErrorMessage = app?.releaseError?.let { appFailureText(it) }
                val plainError = failureCode?.let { appFailureText(it) }
                when {
                    releaseErrorMessage != null -> Text(
                        text = stringResource(Res.string.opensource_release_failed_hint, releaseErrorMessage),
                        color = MiuixTheme.colorScheme.error,
                        style = MiuixTheme.textStyles.body2,
                    )
                    plainError != null -> Text(
                        text = plainError,
                        color = MiuixTheme.colorScheme.error,
                        style = MiuixTheme.textStyles.body2,
                    )
                }

                Text(
                    text = stringResource(Res.string.opensource_note),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    style = MiuixTheme.textStyles.footnote1,
                )
            }
        }
        FloatingInstallBar(
            state = downloadState,
            actionText = if (isInstalled) stringResource(Res.string.open) else downloadLabel,
            actionKind = if (isInstalled) AppActionKind.OPEN else AppActionKind.INSTALL,
            // 没放出 APK 的仓库，点一下直接去 GitHub 的 Releases 页，不再是个死按钮
            enabled = !loading,
            onAction = {
                val installed = installedPackage
                when {
                    installed != null -> packages.openApp(installed)
                    app?.apkUrl?.isNotBlank() == true -> startDownload()
                    else -> uriHandler.openUri("https://github.com/${app?.repo ?: repo}/releases")
                }
            },
            onResume = { startDownload() },
            onInstall = { downloadKey?.let { downloads.install(it) } },
            onCancel = { name -> downloads.cancel(name) },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            style = MiuixTheme.textStyles.body2,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = value,
            color = MiuixTheme.colorScheme.onSurface,
            style = MiuixTheme.textStyles.body2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun formatSizeText(bytes: Long): String {
    if (bytes <= 0) return "—"
    val mb = bytes / 1024.0 / 1024.0
    return if (mb >= 1) "${((mb * 10).toInt() / 10.0)} MB" else "${bytes / 1024} KB"
}
