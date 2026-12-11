package com.app.market.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import com.app.market.ui.screen.HomeCategories
import com.app.market.ui.screen.WALLPAPER_CATEGORY_KEY
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.app.market.domain.model.market.MarketAppInfo
import com.app.market.domain.model.download.DownloadMeta
import com.app.market.domain.model.preference.HomePage
import com.app.market.domain.model.update.SelfUpdateInfo
import com.app.market.domain.model.update.SelfUpdateResult
import com.app.market.domain.repository.DownloadRepository
import com.app.market.domain.repository.SelfUpdateRepository
import com.app.market.ui.component.UpdatePromptDialog
import misc.VersionInfo
import com.app.market.domain.repository.ThemePreferencesRepository
import com.app.market.platform.UiPlatform
import com.app.market.resources.Res
import com.app.market.resources.nav_profile
import com.app.market.resources.nav_apps
import com.app.market.resources.nav_github
import com.app.market.resources.nav_search
import com.app.market.resources.nav_settings
import com.app.market.resources.nav_today
import com.app.market.resources.nav_updates
import com.app.market.ui.component.FloatingBottomBar
import com.app.market.ui.component.FloatingBottomBarItem
import com.app.market.ui.component.SearchCircleButton
import com.app.market.ui.component.blur.BlurredBar
import com.app.market.ui.component.blur.rememberBlurBackdrop
import com.app.market.ui.screen.OpenSourceScreen
import com.app.market.ui.component.PersonIcon
import com.app.market.ui.screen.ProfileTab
import com.app.market.ui.theme.LocalEnableFloatingBottomBar
import com.app.market.ui.theme.LocalEnableFloatingBottomBarBlur
import com.app.market.ui.theme.LocalEnableNavigationBadge
import com.app.market.ui.util.rememberIsWideScreen
import com.app.market.viewmodel.InstallerSettingsViewModel
import com.app.market.viewmodel.SearchViewModel
import com.app.market.ui.screen.AppsTab
import com.app.market.viewmodel.AppStreamViewModel
import com.app.market.viewmodel.TodayViewModel
import com.app.market.viewmodel.UpdatesViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import top.yukonga.miuix.kmp.basic.Badge
import top.yukonga.miuix.kmp.basic.BadgedBox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem
import top.yukonga.miuix.kmp.basic.NavigationRailValue
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.rememberNavigationRailState
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Search
import com.app.market.ui.component.GithubMark
import top.yukonga.miuix.kmp.icon.extended.GridView
import top.yukonga.miuix.kmp.icon.extended.Settings
import top.yukonga.miuix.kmp.icon.extended.Update
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs

// 主页签集合按平台能力裁剪：桌面端（无法扫描已装应用 / 安装）不含「更新」。
private enum class MainTab { Apps, Github, Profile }

/** 「帮助与反馈」直接指向仓库的 Issues 列表。 */
private const val FEEDBACK_ISSUES_URL = "https://github.com/YXBwbWFya2V0/AppMarket/issues"

@Composable
fun MainPage(
    navigator: Navigator,
    updatesViewModel: UpdatesViewModel,
    searchViewModel: SearchViewModel,
    installerSettingsViewModel: InstallerSettingsViewModel,
    todayViewModel: TodayViewModel,
    appStreamViewModel: AppStreamViewModel,
    pendingSearchKeyword: String? = null,
    onPendingSearchConsumed: () -> Unit = {},
) {
    val uiPlatform = koinInject<UiPlatform>()
    val themePreferences = koinInject<ThemePreferencesRepository>()
    val selfUpdate = koinInject<SelfUpdateRepository>()
    val selfUpdateScope = rememberCoroutineScope()
    val selfDownloads = koinInject<DownloadRepository>()
    val uriHandler = LocalUriHandler.current
    val preferencesInitialized by themePreferences.initialized.collectAsStateWithLifecycle()
    val enableFloatingBottomBar = LocalEnableFloatingBottomBar.current
    val enableFloatingBottomBarBlur = LocalEnableFloatingBottomBarBlur.current
    val updatesState by updatesViewModel.uiState.collectAsStateWithLifecycle()
    // 「我的」页的推荐区复用应用页那份热门数据，不额外发请求
    val todayState by todayViewModel.uiState.collectAsStateWithLifecycle()
    val appManagementSupported = uiPlatform.packageInstallationSupported
    // 底栏只剩三项：应用 / GitHub / 我的；搜索挪到最右侧的独立圆钮，更新挪进「我的」。
    val tabs = remember { listOf(MainTab.Apps, MainTab.Github, MainTab.Profile) }
    fun homeIndexOf(page: HomePage): Int =
        tabs.indexOf(page.toTab()).takeIf { it >= 0 } ?: 0

    // Initial page reads the seeded value once (no launch jump); reactive for the Back target.
    val homePage by updatesViewModel.homePage.collectAsStateWithLifecycle()
    val pagerState = rememberPagerState(
        initialPage = homeIndexOf(updatesViewModel.homePage.value),
        pageCount = { tabs.size },
    )
    val mainPagerState = rememberMainPagerState(pagerState)
    val selectedPage = mainPagerState.selectedPage
    val isWideScreen = rememberIsWideScreen()
    var notificationPermissionRequested by remember { mutableStateOf(false) }
    // 启动时替用户查一次自更新：查到就邀请，被「以后再说」过的版本不再打扰
    var selfUpdatePrompt by remember { mutableStateOf<SelfUpdateInfo?>(null) }
    LaunchedEffect(Unit) {
        val result = runCatching { selfUpdate.checkLatest(VersionInfo.VERSION_NAME) }.getOrNull()
        if (result is SelfUpdateResult.Available &&
            selfUpdate.ignoredVersion() != result.info.versionName
        ) {
            selfUpdatePrompt = result.info
        }
    }
    fun startSelfUpdate(info: SelfUpdateInfo) {
        if (info.apkUrl.isBlank()) {
            if (info.releaseUrl.isNotBlank()) uriHandler.openUri(info.releaseUrl)
            return
        }
        selfDownloads.start(
            DownloadMeta(
                appId = 0L,
                packageName = "com.app.market",
                displayName = "万象集",
                versionName = info.versionName,
                versionCode = 0L,
                url = info.apkUrl,
                size = info.apkSize,
                changeLog = info.notes.take(500),
            )
        )
        // 以前点完只关弹窗，什么都不发生的样子——失败了也没人告诉你。
        // 直接把下载页顶上来：任务在跑、卡住、还是报错，一眼能看到。
        navigator.push(Route.DownloadingApps)
    }
    var searchFocusRequestId by remember { mutableIntStateOf(0) }
    val onTabClick: (Int, MainTab) -> Unit = { index, _ -> mainPagerState.animateToPage(index) }
    val startInitialCheckAfterAppListPermission = {
        val launched = uiPlatform.requestInstalledAppsPermission {
            updatesViewModel.startInitialCheck()
        }
        if (!launched) updatesViewModel.startInitialCheck()
    }

    LaunchedEffect(pendingSearchKeyword) {
        val keyword = pendingSearchKeyword ?: return@LaunchedEffect
        navigator.push(Route.SearchPage(keyword = keyword))
        onPendingSearchConsumed()
    }

    // Keep selectedPage (nav-bar highlight + per-tab gating) in sync when the user swipes the pager,
    // not just when a tab is tapped (animateToPage).
    LaunchedEffect(mainPagerState.pagerState.currentPage) {
        mainPagerState.syncPage()
    }

    // Update checking (and its permission dance) only applies where app management is supported.
    LaunchedEffect(Unit) {
        if (appManagementSupported && !notificationPermissionRequested) {
            notificationPermissionRequested = true
            val launched = uiPlatform.requestPostNotificationsPermission {
                startInitialCheckAfterAppListPermission()
            }
            if (!launched) startInitialCheckAfterAppListPermission()
        }
    }

    MainScreenBackHandler(mainPagerState, navigator, homeIndexOf(homePage))

    val openDetail: (MarketAppInfo) -> Unit = { app ->
        // 搜索页可能给出 vivo 条目，详情要打对应源的接口
        navigator.push(Route.AppDetail(app.appId, app.packageName, app.displayName, source = app.source))
    }

    val pagerContent: @Composable (Modifier, Dp) -> Unit = { pagerModifier, bottomPadding ->
        HorizontalPager(
            modifier = pagerModifier,
            state = mainPagerState.pagerState,
            overscrollEffect = null,
            verticalAlignment = Alignment.Top,
        ) { page ->
            when (tabs[page]) {
                MainTab.Apps -> AppsTab(
                    viewModel = todayViewModel,
                    streamViewModel = appStreamViewModel,
                    updatesViewModel = updatesViewModel.takeIf { appManagementSupported },
                    bottomPadding = bottomPadding,
                    onClickViewUpdates = { navigator.push(Route.UpdatesPage) },
                    onClickArticle = { article ->
                        navigator.push(Route.TodayArticle(article.rId))
                    },
                    onClickCategory = { title, keyword ->
                        navigator.push(Route.Category(title = title, keyword = keyword))
                    },
                    onClickWallpaper = { navigator.push(Route.Wallpapers) },
                    onClickApp = openDetail,
                )

                MainTab.Github -> OpenSourceScreen(
                    onBack = null,
                    onOpenDetail = { app ->
                        navigator.push(
                            Route.OpenSourceDetail(
                                repo = app.repo,
                                category = app.category,
                                stars = app.stars,
                                name = app.name,
                            )
                        )
                    },
                )

                MainTab.Profile -> ProfileTab(
                    onNavigateSearch = { navigator.push(Route.SearchPage(keyword = "")) },
                    appManagementSupported = appManagementSupported,
                    bottomPadding = bottomPadding,
                    refreshKey = selectedPage,
                    onNavigateSettings = { navigator.push(Route.Settings) },
                    onNavigateAccount = { navigator.push(Route.GithubLogin) },
                    onNavigateDownloads = { navigator.push(Route.DownloadingApps) },
                    onNavigateFavorites = { navigator.push(Route.Favorites) },
                    onNavigateHistory = { navigator.push(Route.BrowsingHistory) },
                    onNavigateInstalledApps = { navigator.push(Route.InstalledApps) },
                    onNavigateUpdates = { navigator.push(Route.UpdatesPage) },
                    onNavigateFeedback = { uriHandler.openUri(FEEDBACK_ISSUES_URL) },
                    onNavigateOpenSource = { navigator.push(Route.OpenSource) },
                    onNavigateAbout = { navigator.push(Route.About) },
                )
            }
        }
    }

    if (isWideScreen) {
        val surfaceColor = MiuixTheme.colorScheme.surface
        val glassBackdrop = rememberLayerBackdrop {
            drawRect(surfaceColor)
            drawContent()
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                // 内容页自己是纯黑，这里用几乎同一个黑，避免中间那块像贴上去的黑板
                .background(Color(0xFF070708)),
        ) {
            // 桌面端：手机版那块悬浮底栏一个参数不改，直接搬到界面顶部居中。
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp, bottom = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FloatingBottomBar(
                        selectedIndex = mainPagerState.selectedPage,
                        onSelected = { index -> onTabClick(index, tabs[index]) },
                        backdrop = glassBackdrop,
                        tabsCount = tabs.size,
                        isBlurEnabled = enableFloatingBottomBarBlur,
                    ) {
                        tabs.forEachIndexed { index, tab ->
                            val label = stringResource(tab.labelRes)
                            FloatingBottomBarItem(
                                modifier = Modifier.defaultMinSize(minWidth = 96.dp),
                                selected = mainPagerState.selectedPage == index,
                                onClick = { onTabClick(index, tab) },
                            ) {
                                val badge = navigationBadge(tab, updatesState.updates.size)
                                val icon: @Composable () -> Unit = {
                                    Icon(
                                        modifier = Modifier.size(22.dp),
                                        imageVector = tab.icon,
                                        contentDescription = null,
                                    )
                                }
                                if (badge != null) {
                                    BadgedBox(badge = { badge() }) { icon() }
                                } else {
                                    icon()
                                }
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.Normal,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    SearchCircleButton(
                        backdrop = glassBackdrop,
                        isBlurEnabled = enableFloatingBottomBarBlur,
                        onClick = { navigator.push(Route.SearchPage(keyword = "")) },
                    )
                }
            }
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                DesktopCategoryRail(
                    onCategory = { title, keyword -> navigator.push(Route.Category(title = title, keyword = keyword)) },
                    onWallpaper = { navigator.push(Route.Wallpapers) },
                    modifier = Modifier
                        .padding(start = 18.dp, top = 2.dp, bottom = 18.dp),
                )
                // 内容区限宽居中：电脑屏幕一米宽，列表拉满整屏会散掉，
                // 留两侧空白反而更像一个正经的桌面应用。
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    pagerContent(
                        Modifier
                            .widthIn(max = 1040.dp)
                            .fillMaxHeight()
                            .layerBackdrop(glassBackdrop),
                        24.dp,
                    )
                }
            }
        }
    } else {
        val blurBackdrop = rememberBlurBackdrop()
        val blurActive = blurBackdrop != null
        val barColor = if (blurActive) Color.Transparent else MiuixTheme.colorScheme.surface
        val surfaceColor = MiuixTheme.colorScheme.surface
        val glassBackdrop = rememberLayerBackdrop {
            drawRect(surfaceColor)
            drawContent()
        }
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            bottomBar = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    if (!enableFloatingBottomBar) {
                        BlurredBar(backdrop = blurBackdrop, blurActive = blurActive) {
                            NavigationBar(color = barColor) {
                                tabs.forEachIndexed { index, tab ->
                                    NavigationBarItem(
                                        modifier = Modifier.weight(1f),
                                        selected = selectedPage == index,
                                        onClick = { onTabClick(index, tab) },
                                        icon = tab.icon,
                                        label = stringResource(tab.labelRes),
                                        badge = navigationBadge(tab, updatesState.updates.size),
                                    )
                                }
                                // 关掉悬浮底栏时没有圆钮了，搜索得在原生栏里补一格，否则入口消失
                                NavigationBarItem(
                                    modifier = Modifier.weight(1f),
                                    selected = false,
                                    onClick = { navigator.push(Route.SearchPage(keyword = "")) },
                                    icon = MiuixIcons.Search,
                                    label = stringResource(Res.string.nav_search),
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    bottom = 12.dp + WindowInsets.navigationBars.asPaddingValues()
                                        .calculateBottomPadding(),
                                ),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FloatingBottomBar(
                                selectedIndex = mainPagerState.selectedPage,
                                onSelected = { index -> onTabClick(index, tabs[index]) },
                                backdrop = glassBackdrop,
                                tabsCount = tabs.size,
                                isBlurEnabled = enableFloatingBottomBarBlur,
                            ) {
                                tabs.forEachIndexed { index, tab ->
                                    val label = stringResource(tab.labelRes)
                                    FloatingBottomBarItem(
                                        modifier = Modifier.defaultMinSize(minWidth = 76.dp),
                                        selected = mainPagerState.selectedPage == index,
                                        onClick = { onTabClick(index, tab) },
                                    ) {
                                        val badge = navigationBadge(tab, updatesState.updates.size)
                                        val icon: @Composable () -> Unit = {
                                            Icon(
                                                modifier = Modifier.size(22.dp),
                                                imageVector = tab.icon,
                                                contentDescription = null,
                                            )
                                        }
                                        if (badge != null) {
                                            BadgedBox(badge = { badge() }) { icon() }
                                        } else {
                                            icon()
                                        }
                                        Text(
                                            text = label,
                                            fontSize = 11.sp,
                                            lineHeight = 14.sp,
                                            fontWeight = FontWeight.Normal,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            SearchCircleButton(
                                backdrop = glassBackdrop,
                                isBlurEnabled = enableFloatingBottomBarBlur,
                                onClick = { navigator.push(Route.SearchPage(keyword = "")) },
                            )
                        }
                    }
                }
            },
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (blurBackdrop != null) Modifier.layerBackdrop(blurBackdrop) else Modifier),
            ) {
                pagerContent(
                    Modifier
                        .fillMaxSize()
                        .then(
                            if (enableFloatingBottomBar && enableFloatingBottomBarBlur) {
                                Modifier.layerBackdrop(glassBackdrop)
                            } else {
                                Modifier
                            },
                        ),
                    padding.calculateBottomPadding(),
                )
            }
        }
    }

    // 启动时查到的版本在这里邀请一次，叉掉就记住版本号，不再重复打扰
    UpdatePromptDialog(
        info = selfUpdatePrompt,
        onDismiss = {
            val version = selfUpdatePrompt?.versionName.orEmpty()
            selfUpdatePrompt = null
            if (version.isNotBlank()) {
                selfUpdateScope.launch { selfUpdate.setIgnoredVersion(version) }
            }
        },
        onUpdate = {
            selfUpdatePrompt?.let { startSelfUpdate(it) }
            selfUpdatePrompt = null
        },
    )
}

private fun HomePage.toTab(): MainTab = MainTab.Apps

private val MainTab.icon
    get() = when (this) {
        MainTab.Apps -> MiuixIcons.GridView
        MainTab.Github -> GithubMark
        MainTab.Profile -> PersonIcon
    }

private val MainTab.labelRes
    get() = when (this) {
        MainTab.Apps -> Res.string.nav_apps
        MainTab.Github -> Res.string.nav_github
        MainTab.Profile -> Res.string.nav_profile
    }

@Composable
private fun navigationBadge(
    tab: MainTab,
    updateCount: Int,
): (@Composable () -> Unit)? {
    if (!LocalEnableNavigationBadge.current || tab != MainTab.Profile || updateCount <= 0) return null
    return {
        Badge {
            Text(updateCount.toString())
        }
    }
}

@Stable
class MainPagerState(
    val pagerState: PagerState,
    private val coroutineScope: CoroutineScope,
) {
    var selectedPage by mutableIntStateOf(pagerState.currentPage)
        private set

    var isNavigating by mutableStateOf(false)
        private set

    private var navJob: Job? = null

    fun animateToPage(targetIndex: Int) {
        if (targetIndex == selectedPage) return
        navJob?.cancel()
        selectedPage = targetIndex
        isNavigating = true
        navJob = coroutineScope.launch {
            val myJob = coroutineContext.job
            try {
                pagerState.springAnimateToPage(targetIndex)
            } finally {
                if (navJob == myJob) {
                    isNavigating = false
                    if (pagerState.currentPage != targetIndex) selectedPage = pagerState.currentPage
                }
            }
        }
    }

    /** Sync [selectedPage] to the pager after a manual swipe (when not animating a tab tap). */
    fun syncPage() {
        if (!isNavigating && selectedPage != pagerState.currentPage) selectedPage =
            pagerState.currentPage
    }
}

private suspend fun PagerState.springAnimateToPage(target: Int) {
    if (target !in 0 until pageCount) return
    var shouldSnapToTarget = false
    scroll(MutatePriority.UserInput) {
        val pageSize = layoutInfo.pageSize + layoutInfo.pageSpacing
        val distance = target - currentPage - currentPageOffsetFraction
        val scrollPixels = distance * pageSize
        if (abs(scrollPixels) <= 0.5f) return@scroll

        var consumedScroll = 0f
        var skipScroll = false
        Animatable(0f).animateTo(
            targetValue = scrollPixels,
            animationSpec = PagerNavigationSpringSpec,
        ) {
            if (skipScroll) return@animateTo

            val delta = value - consumedScroll
            if (abs(delta) > 0.5f) {
                val consumed = scrollBy(delta)
                consumedScroll += consumed
                if (abs(delta - consumed) > 0.1f) {
                    shouldSnapToTarget = true
                    skipScroll = true
                }
            } else {
                consumedScroll = value
            }

            if (abs(velocity) < 0.1f && abs(scrollPixels - consumedScroll) < 1.0f) {
                skipScroll = true
            }
        }

        val remaining = scrollPixels - consumedScroll
        if (abs(remaining) > 0.5f) {
            scrollBy(remaining)
        }
    }

    if (shouldSnapToTarget || currentPage != target) {
        scrollToPage(target)
    }
}

@Composable
fun rememberMainPagerState(
    pagerState: PagerState,
    coroutineScope: CoroutineScope = rememberCoroutineScope(),
): MainPagerState =
    remember(pagerState, coroutineScope) { MainPagerState(pagerState, coroutineScope) }

@Composable
private fun MainScreenBackHandler(
    mainState: MainPagerState,
    navigator: Navigator,
    homeIndex: Int,
) {
    val isPagerBackHandlerEnabled by remember(homeIndex) {
        derivedStateOf {
            navigator.current() is Route.Main &&
                    navigator.backStackSize() == 1 &&
                    mainState.selectedPage != homeIndex
        }
    }
    val navEventState = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(
        state = navEventState,
        isBackEnabled = isPagerBackHandlerEnabled,
        onBackCompleted = { mainState.animateToPage(homeIndex) },
    )
}






/**
 * 桌面端左侧的分类选择栏。
 * 手机版这排是首页里的横向图标，电脑上宽度够，改成竖排常驻，少一次进出分类页。
 */
@Composable
private fun DesktopCategoryRail(
    onCategory: (title: String, keyword: String) -> Unit,
    onWallpaper: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .width(168.dp)
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(end = 6.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Text(
            text = stringResource(Res.string.nav_apps),
            fontSize = 11.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            // 标题栏透明后红绿灯浮在左上角，这里让出安全区，别被压住
            modifier = Modifier.padding(start = 8.dp, top = 40.dp, bottom = 8.dp),
        )
        HomeCategories.forEach { spec ->
            val title = stringResource(spec.label)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        if (spec.keyword == WALLPAPER_CATEGORY_KEY) onWallpaper()
                        else onCategory(title, spec.keyword)
                    }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(spec.tint),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        modifier = Modifier.size(13.dp),
                        imageVector = spec.icon,
                        contentDescription = null,
                        tint = Color(0xFF1B1B1F),
                    )
                }
                Spacer(Modifier.width(9.dp))
                Text(
                    text = title,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
