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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.app.market.domain.model.download.DownloadMeta
import com.app.market.domain.model.market.AppSource
import com.app.market.domain.model.opensource.OpenSourceApp
import com.app.market.domain.repository.DownloadRepository
import com.app.market.domain.repository.OpenSourceRepository
import com.app.market.platform.UiPlatform
import com.app.market.ui.component.AppAsyncImage
import com.app.market.ui.component.AppButton
import com.app.market.ui.component.CircleBackButton
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 开源专区详情：拉取该仓库的 latest Release，找到 apk 资产后直接交给下载队列，
 * 下载完成沿用应用原本的安装流程。
 */
@Composable
fun OpenSourceDetailScreen(
    repo: String,
    onBack: () -> Unit,
) {
    val repository = koinInject<OpenSourceRepository>()
    val downloads = koinInject<DownloadRepository>()
    val uiPlatform = koinInject<UiPlatform>()
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val scrollBehavior = MiuixScrollBehavior()

    var app by remember { mutableStateOf<OpenSourceApp?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var started by remember { mutableStateOf(false) }

    LaunchedEffect(repo) {
        loading = true
        repository.resolve(repo)
            .onSuccess { app = it }
            .onFailure { error = it.message ?: "读取失败" }
        loading = false
    }

    Scaffold(
        topBar = {
            SmallTopAppBar(
                title = app?.name ?: repo.substringAfter('/'),
                scrollBehavior = scrollBehavior,
                navigationIcon = { CircleBackButton(onClick = onBack) },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    top = innerPadding.calculateTopPadding(),
                    bottom = innerPadding.calculateBottomPadding(),
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                insideMargin = PaddingValues(16.dp),
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppAsyncImage(
                            url = app?.iconUrl.orEmpty(),
                            contentDescription = null,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(14.dp)),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = app?.name ?: "…",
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
                        text = app?.summary?.takeIf { it.isNotBlank() } ?: "GitHub 开源项目",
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
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DetailLine("仓库", repo)
                    DetailLine(
                        "分类",
                        app?.category ?: "—",
                    )
                    DetailLine(
                        "Star",
                        app?.stars?.takeIf { it > 0 }?.let { formatStars(it) } ?: "—",
                    )
                    DetailLine(
                        "最新版本",
                        app?.versionName?.takeIf { it.isNotBlank() } ?: if (loading) "读取中…" else "—",
                    )
                    DetailLine(
                        "安装包大小",
                        app?.apkSize?.takeIf { it > 0 }?.let { formatSizeText(it) } ?: "—",
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val ready = app?.apkUrl?.isNotBlank() == true
                AppButton(
                    text = when {
                        started -> "已开始下载"
                        loading -> "读取 Release…"
                        ready -> "下载 APK"
                        app?.releaseError?.isNotBlank() == true -> "暂时读不到 Release"
                        else -> "该仓库未提供 APK"
                    },
                    onClick = {
                        val target = app ?: return@AppButton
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
                        uiPlatform.showToast("已加入下载，完成后会自动调起安装")
                    },
                    enabled = ready,
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (app?.releaseError?.isNotBlank() == true) {
                    Text(
                        text = "${app?.releaseError}，可以点下面的按钮去 GitHub 手动下载。",
                        color = MiuixTheme.colorScheme.error,
                        style = MiuixTheme.textStyles.body2,
                    )
                }
                if (error.isNotBlank()) {
                    Text(
                        text = error,
                        color = MiuixTheme.colorScheme.error,
                        style = MiuixTheme.textStyles.body2,
                    )
                }
                AppButton(
                    text = "在 GitHub 打开",
                    onClick = { uriHandler.openUri("https://github.com/$repo/releases") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "说明：开源专区的应用来自 GitHub Release 资产，不参与商店的「更新」检测；下载和安装沿用本应用的原有流程。",
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    style = MiuixTheme.textStyles.footnote1,
                )
            }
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
