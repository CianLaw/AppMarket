package com.app.market.ui.navigation

import com.app.market.domain.model.market.AppSource
import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.NavKey

@Serializable
sealed interface Route : NavKey {
    @Serializable
    data object Main : Route

    @Serializable
    data class AppDetail(
        val appId: Long,
        val packageName: String,
        val displayName: String,
        val externalQuery: String? = null,
        val source: AppSource = AppSource.XIAOMI,
    ) : Route

    @Serializable
    data class HistoricalVersions(
        val appId: Long,
        val packageName: String,
        val displayName: String,
    ) : Route

    @Serializable
    data class TodayArticle(val rId: String) : Route

    @Serializable
    data object DeviceProfile : Route

    @Serializable
    data object IgnoredApps : Route

    @Serializable
    data object ManualUpdate : Route

    @Serializable
    data object UpdateHistory : Route

    @Serializable
    data object SavedPackages : Route

    @Serializable
    data object DownloadingApps : Route

    @Serializable
    data object InstallerSettings : Route

    @Serializable
    data object About : Route

    @Serializable
    data object ThemeSettings : Route

    /** 「我的」右上角齿轮进入的设置页（原先由底部导航第 4 项直接展示）。 */
    @Serializable
    data object Settings : Route

    @Serializable
    data object Favorites : Route

    /** 搜索页（从底部栏右侧的搜索圆钮进入）。 */
    @Serializable
    data class SearchPage(val keyword: String = "") : Route

    /** 应用更新页（从「我的」进入，独立整页）。 */
    @Serializable
    data object UpdatesPage : Route

    /** 4K 壁纸墙。 */
    @Serializable
    data object Wallpapers : Route

    /** GitHub 开源专区（独立于商店来源体系）。 */
    @Serializable
    data object OpenSource : Route

    @Serializable
    data class OpenSourceDetail(
        val repo: String,
        val category: String = "",
        val stars: Long = -1L,
        val name: String = "",
    ) : Route

    @Serializable
    data object BrowsingHistory : Route

    @Serializable
    data object GithubLogin : Route

    /** 已装应用清单（本地包管理）。 */
    @Serializable
    data object InstalledApps : Route

    /** 「应用」页的分类浏览：用分类关键词走商店检索。 */
    @Serializable
    data class Category(val title: String, val keyword: String) : Route
}
