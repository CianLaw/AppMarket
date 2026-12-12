package com.app.market

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.market.domain.model.install.InstallUserAction
import com.app.market.domain.repository.DownloadRepository
import com.app.market.domain.repository.InstallerPreferencesRepository
import com.app.market.domain.repository.ProfileRepository
import com.app.market.domain.repository.ThemePreferencesRepository
import com.app.market.domain.repository.UpdatePreferencesRepository
import com.app.market.platform.ApplyPredictiveBackPreference
import com.app.market.platform.UiPlatform
import com.app.market.resources.Res
import com.app.market.resources.cancel
import com.app.market.resources.confirm
import com.app.market.resources.go_to_settings
import com.app.market.resources.install_failed_title
import com.app.market.resources.install_permission_message
import com.app.market.resources.install_permission_settings_unavailable
import com.app.market.resources.install_permission_title
import com.app.market.resources.installer_delta_fallback_toast
import com.app.market.ui.component.AppTextButton
import com.app.market.ui.component.ProvideGlassDialog
import com.app.market.ui.component.rememberGlassDialogBackdrop
import com.app.market.ui.component.rememberGlassDialogState
import com.app.market.ui.navigation.AppNavigation
import com.app.market.ui.theme.LocalEnableBlur
import com.app.market.ui.theme.LocalEnableFloatingBottomBar
import com.app.market.ui.theme.LocalEnableFloatingBottomBarBlur
import com.app.market.ui.theme.LocalEnableNavigationBadge
import com.app.market.ui.util.LocalStripAppNameSubtitle
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import com.app.market.ui.component.GlassDialog

@Composable
fun App(
    externalDetailPackageName: String? = null,
    externalDetailQuery: String? = null,
    onExternalDetailConsumed: (String) -> Unit = {},
    externalSearchKeyword: String? = null,
    onExternalSearchConsumed: (String) -> Unit = {},
    externalOpenDownloads: Boolean = false,
    onExternalDownloadsConsumed: () -> Unit = {},
    /** 桌面端用：本机没主动选过主题时默认落深色，手机那套深色界面搬过来才不割裂。 */
    fallbackColorMode: String? = null,
) {
    val profileStore = koinInject<ProfileRepository>()
    val downloads = koinInject<DownloadRepository>()
    val uiPlatform = koinInject<UiPlatform>()
    val updatePrefs = koinInject<UpdatePreferencesRepository>()
    val themePrefs = koinInject<ThemePreferencesRepository>()
    val enableBlur by themePrefs.enableBlur.collectAsStateWithLifecycle()
    val enableFloatingBottomBar by themePrefs.enableFloatingBottomBar.collectAsStateWithLifecycle()
    val enableFloatingBottomBarBlur by themePrefs.enableFloatingBottomBarBlur.collectAsStateWithLifecycle()
    val enableNavigationBadge by themePrefs.enableNavigationBadge.collectAsStateWithLifecycle()
    val enablePredictiveBack by themePrefs.enablePredictiveBack.collectAsStateWithLifecycle()
    val pageScale by themePrefs.pageScale.collectAsStateWithLifecycle()
    val colorMode by themePrefs.colorMode.collectAsStateWithLifecycle()
    val stripAppNameSubtitle by updatePrefs.stripAppNameSubtitle.collectAsStateWithLifecycle()
    val pendingUserAction by downloads.pendingUserAction.collectAsStateWithLifecycle(
        minActiveState = Lifecycle.State.RESUMED,
    )
    val failureMessage = (pendingUserAction as? InstallUserAction.InstallationFailed)?.message
    var retainedFailureMessage by remember { mutableStateOf("") }
    LaunchedEffect(failureMessage) {
        if (failureMessage != null) retainedFailureMessage = failureMessage
    }
    val settingsUnavailableMessage = stringResource(Res.string.install_permission_settings_unavailable)
    val installerPrefs = koinInject<InstallerPreferencesRepository>()
    LaunchedEffect(Unit) {
        downloads.deltaFallbacks.collect { fallback ->
            if (!installerPrefs.deltaFallbackNoticeEnabled()) return@collect
            uiPlatform.showToast(
                getString(Res.string.installer_delta_fallback_toast, fallback.artifactName, fallback.reason)
            )
        }
    }
    LaunchedEffect(Unit) { runCatching { profileStore.syncFromServerIfDue() } }
    // 桌面端直接定死深色：这套界面本来就是照手机深色版调出来的，
    // 浅色下玻璃和渐变全部失真，不如不给这个选项。
    val resolvedColorMode = fallbackColorMode ?: colorMode
    val schemeMode = when (resolvedColorMode) {
        "light" -> ColorSchemeMode.Light
        "dark" -> ColorSchemeMode.Dark
        else -> ColorSchemeMode.System
    }
    // 品牌色钉死成图标那一抹橙。Miuix 默认主色是蓝/绿系，
    // 深色界面里主按钮、选中态整片泛蓝泛绿，用户第一眼就当成渲染 Bug。
    val brand = androidx.compose.ui.graphics.Color(0xFFFF5A2B)
    val brandDeep = androidx.compose.ui.graphics.Color(0xFFC2410F)
    val controller = remember(schemeMode) {
        val base = ThemeController(schemeMode)
        ThemeController(
            colorSchemeMode = schemeMode,
            lightColors = base.lightColors.copy(primary = brand, primaryVariant = brandDeep),
            darkColors = base.darkColors.copy(primary = brand, primaryVariant = brandDeep),
            keyColor = brand,
        )
    }
    ApplyPredictiveBackPreference(enablePredictiveBack)
    MiuixTheme(controller = controller) {
        val systemDensity = LocalDensity.current
        val scaledDensity = remember(systemDensity, pageScale) {
            Density(systemDensity.density * pageScale, systemDensity.fontScale)
        }
        CompositionLocalProvider(
            LocalContentColor provides MiuixTheme.colorScheme.onBackground,
            LocalStripAppNameSubtitle provides stripAppNameSubtitle,
            LocalDensity provides scaledDensity,
            LocalEnableBlur provides enableBlur,
            LocalEnableFloatingBottomBar provides enableFloatingBottomBar,
            LocalEnableFloatingBottomBarBlur provides enableFloatingBottomBarBlur,
            LocalEnableNavigationBadge provides enableNavigationBadge,
        ) {
            // 所有弹窗共用同一套液态玻璃材质（与底部悬浮导航栏完全同款），
            // 因此宿主放在导航栈之外，覆盖整页。
            val glassState = rememberGlassDialogState()
            val glassBackdrop = rememberGlassDialogBackdrop()
            ProvideGlassDialog(state = glassState, backdrop = glassBackdrop) {
                AppNavigation(
                    externalDetailPackageName = externalDetailPackageName,
                    externalDetailQuery = externalDetailQuery,
                    onExternalDetailConsumed = onExternalDetailConsumed,
                    externalSearchKeyword = externalSearchKeyword,
                    onExternalSearchConsumed = onExternalSearchConsumed,
                    externalOpenDownloads = externalOpenDownloads,
                    onExternalDownloadsConsumed = onExternalDownloadsConsumed,
                )
                InstallFailureDialog(
                    show = failureMessage != null,
                    message = failureMessage ?: retainedFailureMessage,
                    onDismiss = downloads::consumePendingUserAction,
                )
                UnknownSourcesPermissionDialog(
                    show = pendingUserAction == InstallUserAction.GrantUnknownSourcesPermission,
                    onDismiss = downloads::consumePendingUserAction,
                    onOpenSettings = {
                        downloads.consumePendingUserAction()
                        if (!uiPlatform.openUnknownSourcesSettings()) {
                            uiPlatform.showToast(settingsUnavailableMessage)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun InstallFailureDialog(
    show: Boolean,
    message: String,
    onDismiss: () -> Unit,
) {
    GlassDialog(
        show = show,
        title = stringResource(Res.string.install_failed_title),
        onDismissRequest = onDismiss,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SelectionContainer(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = message,
                    color = MiuixTheme.colorScheme.onSurface,
                )
            }
            AppTextButton(
                modifier = Modifier.fillMaxWidth(),
                text = stringResource(Res.string.confirm),
                colors = ButtonDefaults.textButtonColorsPrimary(),
                onClick = onDismiss,
            )
        }
    }
}

@Composable
private fun UnknownSourcesPermissionDialog(
    show: Boolean,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    GlassDialog(
        show = show,
        title = stringResource(Res.string.install_permission_title),
        onDismissRequest = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(Res.string.install_permission_message),
                color = MiuixTheme.colorScheme.onSurface,
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                AppTextButton(
                    modifier = Modifier.weight(1f),
                    text = stringResource(Res.string.cancel),
                    onClick = onDismiss,
                )
                Spacer(Modifier.width(16.dp))
                AppTextButton(
                    modifier = Modifier.weight(1f),
                    text = stringResource(Res.string.go_to_settings),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    onClick = onOpenSettings,
                )
            }
        }
    }
}
