package com.app.market.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.market.domain.model.download.DownloadState
import com.app.market.domain.model.market.AppSource
import com.app.market.domain.model.market.MarketAppInfo
import com.app.market.domain.model.market.SearchPage
import com.app.market.domain.model.market.isDownloadBlocked
import com.app.market.domain.model.market.isReservation
import com.app.market.domain.repository.DownloadRepository
import com.app.market.domain.repository.MarketSourceRepository
import com.app.market.domain.repository.PackageRepository
import com.app.market.domain.repository.SearchHistoryRepository
import com.app.market.domain.repository.UpdatePreferencesRepository
import com.app.market.platform.UiPlatform
import com.app.market.ui.model.AppActionKind
import com.app.market.ui.model.SearchResultItem
import com.app.market.ui.model.resolveActionKind
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull

/** 每个来源独立翻页，各自的结尾位置可能不同。 */
@Immutable
data class SourcePaging(val page: Int = 0, val hasMore: Boolean = false)

@Immutable
data class SearchUiState(
    val keyword: String = "",
    val loading: Boolean = false,
    val errorMessage: String = "",
    val showNoResults: Boolean = false,
    val results: List<SearchResultItem> = emptyList(),
    val history: List<String> = emptyList(),
    val selectedHistory: String? = null,
    /** Keyword the current [results] belong to (may differ from the live input [keyword]). */
    val activeKeyword: String = "",
    val paging: Map<AppSource, SourcePaging> = emptyMap(),
    val loadingMore: Boolean = false,
    /** Bumps on every completed search; used to invalidate an in-flight page load and reset scroll. */
    val searchEpoch: Int = 0,
    val sources: Set<AppSource> = AppSource.Default,
    /**
     * 分类浏览模式：关键词来自分类名（「游戏」「视频」），不是用户手打的搜索词。
     * 这时不能按「名字里有没有这个词」丢弃结果，否则一家商店的整个分类会被清空。
     */
    val relaxed: Boolean = false,
) {
    val hasMore: Boolean get() = paging.values.any { it.hasMore }
}

/** Cap pages fetched per load-more trigger so an all-duplicate tail can't spin indefinitely. */
private const val MAX_PAGES_PER_LOAD = 5

/** 单源搜索超时：一家商店卡住时直接放弃它，其余源照常出结果。 */
private const val SEARCH_SOURCE_TIMEOUT_MILLIS = 8_000L

/** 分类页整批上限：超时就用已回来的源先渲染，不让用户对着骨架干等。 */
private const val CATEGORY_BATCH_TIMEOUT_MILLIS = 10_000L

/** 分类页里单个商店的并发上限：词表长的时候要限流。 */
private const val CATEGORY_PER_SOURCE_CONCURRENCY = 6

/** 相关性最后一档：名字/包名/发布者都没命中，只在分类浏览时保留。 */
private const val LAST_TIER = 5

/**
 * 分类页的关键词扩展。
 *
 * 只搜「游戏」两个字，八家商店返回的全是「游戏中心」「游戏助手」；
 * 加上具体品类和几个头部应用名，才够铺满一屏真应用。
 * 没列到的词按原样搜。
 */
private val CategoryExpansion: Map<String, List<String>> = mapOf(
    // 每类控制在 5 个词：8 家商店 × 5 个词已经够铺满好几屏，
    // 再多只会让首屏从 8 秒变成 20 秒。
    "游戏" to listOf("游戏", "手游", "角色扮演", "腾讯游戏", "网易游戏"),
    "聊天" to listOf("聊天", "社交", "微信", "微博", "交友"),
    "视频" to listOf("视频", "音乐", "播放器", "影视", "直播"),
    "相机" to listOf("相机", "拍照", "美颜", "修图", "相册"),
    "清理" to listOf("清理", "文件管理", "压缩", "输入法", "扫描"),
    "购物" to listOf("购物", "电商", "淘宝", "京东", "拼多多"),
    "英语" to listOf("英语", "背单词", "翻译", "词典", "题库"),
    "地图" to listOf("地图", "导航", "打车", "公交", "出行"),
    "外卖" to listOf("外卖", "天气", "租房", "快递", "美食"),
    "银行" to listOf("银行", "理财", "支付", "保险", "股票"),
)

/** 分类词 → 实际要搜的关键词组。 */
private fun expandCategory(keyword: String): List<String> {
    // 二级分类直接把自己的词表用 "|" 串过来（例如「Steam 移植」那 24 个游戏名），
    // 就不必在 CategoryExpansion 里再登记一份。
    val custom = keyword.split('|').map { it.trim() }.filter { it.isNotEmpty() }
    if (custom.size > 1) return custom
    return CategoryExpansion[keyword.trim()] ?: listOf(keyword)
}

class SearchViewModel(
    private val sources: MarketSourceRepository,
    private val historyStore: SearchHistoryRepository,
    private val updatePrefs: UpdatePreferencesRepository,
    private val packages: PackageRepository,
    private val downloads: DownloadRepository,
    private val uiPlatform: UiPlatform,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    val downloadStates: StateFlow<Map<String, DownloadState>> = downloads.states
    private val pendingDownloads = mutableSetOf<String>()
    private var searchJob: Job? = null

    init {
        viewModelScope.launch { reloadHistory() }
        viewModelScope.launch {
            updatePrefs.searchSources.collect { sources ->
                val changed = _uiState.value.sources != sources
                _uiState.update { it.copy(sources = sources) }
                // 源变了旧结果就不作数，按当前关键词重搜
                if (changed) rerunActiveSearch()
            }
        }
        viewModelScope.launch {
            packages.changes.collect { change ->
                _uiState.update { state ->
                    state.copy(
                        results = state.results.map { item ->
                            if (item.app.packageName != change.packageName) item
                            else {
                                val installedVersionCode = change.installedVersionCode ?: 0L
                                val app = item.app.copy(
                                    installedVersionCode = installedVersionCode,
                                    installedVersionName = change.installedVersionName,
                                )
                                item.copy(
                                    app = app,
                                    actionKind = searchActionKind(app, installedVersionCode),
                                )
                            }
                        }
                    )
                }
            }
        }
    }

    fun setKeyword(value: String) {
        // Clearing the field drops results (history reappears) and resets pagination so infinite-scroll
        // won't refetch the old query; the in-flight search is cancelled so its late result can't repopulate.
        if (value.isBlank()) {
            searchJob?.cancel()
            searchJob = null
            _uiState.update {
                it.copy(
                    keyword = value,
                    loading = false,
                    results = emptyList(),
                    showNoResults = false,
                    errorMessage = "",
                    activeKeyword = "",
                    paging = emptyMap(),
                    loadingMore = false,
                )
            }
        } else {
            _uiState.update { it.copy(keyword = value) }
        }
    }

    fun clearSearch() {
        // Cancel the in-flight search and drop loading; else the spinner stays up and the late result
        // repopulates the just-cancelled search.
        searchJob?.cancel()
        searchJob = null
        _uiState.update {
            it.copy(
                keyword = "",
                loading = false,
                results = emptyList(),
                showNoResults = false,
                errorMessage = "",
                selectedHistory = null,
                activeKeyword = "",
                paging = emptyMap(),
                loadingMore = false,
            )
        }
    }

    fun selectHistory(keyword: String?) = _uiState.update { it.copy(selectedHistory = keyword) }

    fun searchWith(keyword: String, relaxed: Boolean = false) {
        _uiState.update { it.copy(keyword = keyword, relaxed = relaxed) }
        runSearch()
    }

    fun runSearch() {
        val keyword = _uiState.value.keyword.trim()
        if (keyword.isBlank() || _uiState.value.loading) return
        executeSearch(keyword, recordHistory = true, keepResults = keyword == _uiState.value.activeKeyword)
    }

    private fun rerunActiveSearch() {
        val keyword = _uiState.value.activeKeyword
        if (keyword.isBlank()) return
        executeSearch(keyword, recordHistory = false, keepResults = false)
    }

    private fun executeSearch(keyword: String, recordHistory: Boolean, keepResults: Boolean) {
        searchJob?.cancel()
        _uiState.update {
            it.copy(
                loading = true,
                loadingMore = false,
                errorMessage = "",
                showNoResults = false,
                results = if (keepResults) it.results else emptyList(),
                activeKeyword = if (keepResults) it.activeKeyword else "",
                paging = if (keepResults) it.paging else emptyMap(),
            )
        }
        if (recordHistory) {
            // 历史写入独立于 searchJob：清空搜索会取消 searchJob，不应连带丢掉刚搜过的词
            viewModelScope.launch {
                historyStore.add(keyword)
                reloadHistory()
            }
        }
        searchJob = viewModelScope.launch {
            val sources = _uiState.value.sources
            val relaxed = _uiState.value.relaxed
            val fetched = if (relaxed) {
                fetchCategoryPages(expandCategory(keyword), sources)
            } else {
                fetchPages(keyword, sources.associateWith { 0 })
            }
            // 单源故障不该挡住另一源的结果
            if (fetched.values.none { it.isSuccess }) {
                val failure = firstError(fetched)
                _uiState.update { it.copy(loading = false, errorMessage = failure?.message ?: "Search failed") }
                return@launch
            }
            val items = toItems(
                mergeApps(emptyList(), orderedApps(keyword, fetched, relaxed)),
                emptyList(),
            )
            _uiState.update {
                it.copy(
                    loading = false,
                    results = items,
                    activeKeyword = keyword,
                    paging = pagingOf(fetched, pages = sources.associateWith { 0 }),
                    showNoResults = items.isEmpty(),
                    searchEpoch = it.searchEpoch + 1,
                )
            }
        }
    }

    /**
     * Appends the next page(s), skipping all-duplicate pages so each trigger makes progress. Aborts if a
     * newer search supersedes this one (tracked by [SearchUiState.activeKeyword] + [SearchUiState.searchEpoch]).
     */
    fun loadMore() {
        val snapshot = _uiState.value
        if (snapshot.loading || snapshot.loadingMore || !snapshot.hasMore || snapshot.activeKeyword.isBlank()) return
        val baseKeyword = snapshot.activeKeyword
        val baseEpoch = snapshot.searchEpoch
        _uiState.update { it.copy(loadingMore = true) }
        viewModelScope.launch {
            fun superseded() = _uiState.value.let { it.activeKeyword != baseKeyword || it.searchEpoch != baseEpoch }
            var paging = snapshot.paging
            var addedAny = false
            var failed = false
            var attempts = 0
            while (!addedAny && attempts < MAX_PAGES_PER_LOAD && paging.values.any { it.hasMore } && !superseded()) {
                attempts++
                val nextPages = paging.filterValues { it.hasMore }.mapValues { (_, state) -> state.page + 1 }
                val fetched = fetchPages(baseKeyword, nextPages)
                if (fetched.values.none { it.isSuccess }) {
                    failed = true; break
                }
                // 失败的源保留原页码，下次触发重试
                paging = paging + pagingOf(fetched, nextPages)
                val incoming = orderedApps(baseKeyword, fetched, snapshot.relaxed)
                // Dedup + commit under the staleness guard: a superseded search flips it, so its page is dropped.
                val before = _uiState.value
                if (before.activeKeyword != baseKeyword || before.searchEpoch != baseEpoch) break
                val mergedApps = mergeApps(before.results.map { it.app }, incoming)
                addedAny = mergedApps.size > before.results.size
                val resolved = toItems(mergedApps, before.results)
                val committedPaging = paging
                _uiState.update { state ->
                    if (state.activeKeyword != baseKeyword || state.searchEpoch != baseEpoch) state
                    else state.copy(results = resolved, paging = committedPaging)
                }
            }
            // Stop the spinner; keep hasMore on a transient failure (retry), else end pagination when no new items.
            _uiState.update { state ->
                when {
                    state.activeKeyword != baseKeyword || state.searchEpoch != baseEpoch -> state
                    addedAny || failed -> state.copy(loadingMore = false)
                    else -> state.copy(
                        loadingMore = false,
                        paging = state.paging.mapValues { (_, value) -> value.copy(hasMore = false) },
                    )
                }
            }
        }
    }

    /**
     * 分类浏览专用：一个分类词往往只匹配到「XX中心」「XX助手」这类同名工具，
     * 真正的应用（原神、王者荣耀）名字里根本没有「游戏」二字。
     * 所以按分类并发搜多组关键词，把同一家商店的结果拼成一页。
     */
    private suspend fun fetchCategoryPages(
        keywords: List<String>,
        sources: Set<AppSource>,
    ): Map<AppSource, Result<SearchPage>> = supervisorScope {
        // 同源的多个关键词并发，不能串行——串行时 5 个词 × 单次超时 = 首屏几十秒空白。
        val jobs = sources.map { source ->
            source to async {
                // 词表可能很长（Steam 移植 24 个名字），每源最多 6 个并发，避免把商店接口打爆
                val throttle = Semaphore(CATEGORY_PER_SOURCE_CONCURRENCY)
                val outcomes = keywords.map { keyword ->
                    async { throttle.withPermit { runCatchingCancellable { searchSource(source, keyword, 0) } } }
                }.awaitAll()
                val merged = outcomes.mapNotNull { it.getOrNull() }
                    .flatMap { it.items }
                    .distinctBy { it.packageName }
                if (merged.isEmpty() && outcomes.all { it.isFailure }) {
                    Result.failure(outcomes.firstNotNullOfOrNull { it.exceptionOrNull() }!!)
                } else {
                    Result.success(SearchPage(items = merged, hasMore = false))
                }
            }
        }
        // 整批硬上限：到点就先用已经回来的源渲染，剩下的下一轮补，绝不整页干等。
        withTimeoutOrNull(CATEGORY_BATCH_TIMEOUT_MILLIS) { jobs.map { it.second }.awaitAll() }
        jobs.mapNotNull { (source, deferred) ->
            if (!deferred.isCompleted || deferred.isCancelled) null
            else runCatching { source to deferred.getCompleted() }.getOrNull()
        }.toMap()
    }

    /** 各源并发取指定页，单源异常收进 Result 交调用方判定。 */
    private suspend fun fetchPages(keyword: String, pages: Map<AppSource, Int>): Map<AppSource, Result<SearchPage>> =
        coroutineScope {
            pages.map { (source, page) ->
                source to async { runCatchingCancellable { searchSource(source, keyword, page) } }
            }.associate { (source, deferred) -> source to deferred.await() }
        }

    private suspend fun searchSource(source: AppSource, keyword: String, page: Int): SearchPage = when (source) {
        // 全源聚合后同时打 8 个商店，任何一家卡住都不能拖死整个搜索。
        else -> withTimeoutOrNull(SEARCH_SOURCE_TIMEOUT_MILLIS) { sources.search(source, keyword, page) }
            ?: throw IllegalStateException("Search timeout: ${source.token}")
    }

    /**
     * 全源结果的排序与过滤。
     *
     * 分五档：名称完全一致 → 名称前缀 → 名称包含 → 包名包含 → 发布者包含。
     * 五档都不中的条目直接丢掉——各商店的接口对「关键词」的处理非常宽松，
     * 搜一串乱码也能返回一整页无关应用，不过滤的话空状态永远出不来。
     *
     * 同一档内按来源轮流取，避免一家商店连排十几条把别的源埋掉。
     */
    private fun orderedApps(
        keyword: String,
        fetched: Map<AppSource, Result<SearchPage>>,
        relaxed: Boolean = false,
    ): List<MarketAppInfo> {
        val query = keyword.trim().lowercase()
        fun score(app: MarketAppInfo): Int {
            if (query.isEmpty()) return 0
            val name = app.displayName.trim().lowercase()
            val packageName = app.packageName.lowercase()
            val publisher = app.publisherName.trim().lowercase()
            return when {
                name == query -> 0
                name.startsWith(query) -> 1
                name.contains(query) -> 2
                packageName.contains(query) -> 3
                publisher.contains(query) -> 4
                else -> -1
            }
        }
        val matched = ArrayList<Triple<Int, Int, MarketAppInfo>>()
        AppSource.entries.forEachIndexed { index, source ->
            fetched[source]?.getOrNull()?.items.orEmpty().forEach { app ->
                val raw = if (relaxed) 0 else score(app)
                // 分类浏览时未命中的不丢，统一降到最后一档，跟在命中项后面
                val s = if (raw >= 0) raw else if (relaxed) LAST_TIER else -1
                if (s >= 0) matched += Triple(s, index, app)
            }
        }
        val ordered = ArrayList<MarketAppInfo>()
        (0..LAST_TIER).forEach { tier ->
            val buckets = AppSource.entries.indices.map { index ->
                matched.filter { it.first == tier && it.second == index }.map { it.third }
            }
            var round = 0
            while (true) {
                var progressed = false
                buckets.forEach { list ->
                    if (round < list.size) {
                        ordered += list[round]
                        progressed = true
                    }
                }
                if (!progressed) break
                round++
            }
        }
        return ordered.distinctBy { it.packageName }
    }

    private fun pagingOf(
        fetched: Map<AppSource, Result<SearchPage>>,
        pages: Map<AppSource, Int>,
    ): Map<AppSource, SourcePaging> = fetched.mapNotNull { (source, result) ->
        val page = result.getOrNull() ?: return@mapNotNull null
        source to SourcePaging(pages[source] ?: 0, page.hasMore)
    }.toMap()

    private fun firstError(fetched: Map<AppSource, Result<SearchPage>>): Throwable? =
        fetched.values.firstNotNullOfOrNull { it.exceptionOrNull() }

    /** 同包名保留高版本；位置由先入者定，避免翻页补进来的条目把列表重排。 */
    private fun mergeApps(existing: List<MarketAppInfo>, incoming: List<MarketAppInfo>): List<MarketAppInfo> {
        val byPackage = LinkedHashMap<String, MarketAppInfo>(existing.size + incoming.size)
        existing.forEach { byPackage[it.packageName] = it }
        incoming.forEach { app ->
            val current = byPackage[app.packageName]
            if (current == null || app.versionCode > current.versionCode) byPackage[app.packageName] = app
        }
        return byPackage.values.toList()
    }

    /** Resolves each app's install/update/open action off-main (cached PackageManager lookup). */
    private suspend fun toItems(
        apps: List<MarketAppInfo>,
        existing: List<SearchResultItem>,
    ): List<SearchResultItem> {
        if (apps.isEmpty()) return emptyList()
        val known = existing.associateBy { it.app.packageName }
        // 只对新增或被替换的条目重查安装状态，翻页不整表重算
        val changed = apps.filter { known[it.packageName]?.app != it }
        if (changed.isEmpty()) return apps.mapNotNull { known[it.packageName] }
        val installed = packages.installedVersionCodes(changed.map { it.packageName })
        val resolved = changed.associate { app ->
            val cachedVersionCode = installed[app.packageName] ?: 0L
            // A stale package-list cache can make a system app that was just upgraded look older
            // than the store result. Verify only would-be updates with a direct PackageManager
            // lookup before exposing the update action.
            val installedVersionCode = if (cachedVersionCode in 1 until app.versionCode) {
                packages.freshInstalledVersionCode(app.packageName) ?: cachedVersionCode
            } else {
                cachedVersionCode
            }
            val resolvedApp = app.copy(installedVersionCode = installedVersionCode)
            app.packageName to SearchResultItem(
                resolvedApp,
                searchActionKind(resolvedApp, installedVersionCode),
            )
        }
        return apps.mapNotNull { resolved[it.packageName] ?: known[it.packageName] }
    }

    private fun searchActionKind(app: MarketAppInfo, installedVersionCode: Long): AppActionKind =
        if (app.isReservation()) AppActionKind.RESERVE
        else if (installedVersionCode > 0L && app.isDownloadBlocked()) AppActionKind.OPEN
        else resolveActionKind(installedVersionCode, app.versionCode)

    fun removeHistory(keyword: String) {
        _uiState.update { it.copy(selectedHistory = null) }
        viewModelScope.launch {
            historyStore.remove(keyword)
            reloadHistory()
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            historyStore.clear()
            reloadHistory()
        }
    }

    fun onAction(item: SearchResultItem) {
        if (item.actionKind == AppActionKind.RESERVE) return
        if (item.actionKind == AppActionKind.OPEN) {
            // OPPO/三星/华为的 openLink 只是商店深链回退，不是已安装应用的启动目标
            val opened = if (item.app.source.capabilities.prefersOpenLinkLaunch) {
                packages.openLink(item.app.openLink) || packages.openApp(item.app.packageName)
            } else {
                packages.openApp(item.app.packageName) || packages.openLink(item.app.openLink)
            }
            if (!opened) {
                uiPlatform.showToast(item.app.displayName)
            }
            return
        }
        download(item.app, item.actionKind == AppActionKind.UPDATE)
    }

    fun download(app: MarketAppInfo, update: Boolean = false) {
        startDownload(app, update)
    }

    private fun startDownload(app: MarketAppInfo, update: Boolean) {
        if (app.isDownloadBlocked()) return
        if (!pendingDownloads.add(app.packageName)) return
        viewModelScope.launch {
            try {
                runCatchingCancellable {
                    if (update) {
                        sources.downloadUpdateMeta(app.source, app)
                    } else {
                        sources.downloadMeta(app.source, app, _uiState.value.keyword)
                    }
                }
                    .onSuccess { downloads.start(it) }
                    .onFailure { uiPlatform.showToast(it.message ?: "Download failed") }
            } finally {
                pendingDownloads.remove(app.packageName)
            }
        }
    }

    fun installDownloaded(packageName: String) = downloads.install(packageName)
    fun cancelDownload(packageName: String) = downloads.cancel(packageName)
    fun clearDownload(packageName: String) = downloads.clear(packageName)

    private suspend fun reloadHistory() {
        val history = historyStore.load()
        _uiState.update { it.copy(history = history) }
    }
}
