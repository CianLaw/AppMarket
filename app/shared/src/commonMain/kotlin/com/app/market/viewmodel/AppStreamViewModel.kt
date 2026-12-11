package com.app.market.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.market.domain.model.market.AppSource
import com.app.market.domain.model.market.MarketAppInfo
import com.app.market.domain.repository.MarketSourceRepository
import com.app.market.domain.repository.UpdatePreferencesRepository
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withTimeoutOrNull

/** 首页无限流状态。 */
data class AppStreamState(
    val apps: List<MarketAppInfo> = emptyList(),
    val loading: Boolean = true,
    val appending: Boolean = false,
    val ended: Boolean = false,
    val error: String = "",
)

/**
 * 「热门应用」无限流。
 *
 * 原来这一块是从金米奖 feed 里 `take(12)` 出来的，滑一屏半就到头——那本质上是一个编辑精选位，
 * 不是列表数据源。这里换成多源 × 关键词池的泵：
 *
 * - 每批取 [WORDS_PER_BATCH] 个词，对当前所有搜索源并发打一次 page=0；
 * - 每批有 [BATCH_TIMEOUT_MILLIS] 的硬上限，到点就拿已完成的先渲染（对应分类页「等全量」卡死的老毛病）；
 * - `packageName` 全局去重，词池走完才 `ended = true`。
 *
 * 词池 60 个 × 8 家源 × 单页 ~20 条，去重后足够铺到上千条，正常手感滑不到底。
 */
class AppStreamViewModel(
    private val sources: MarketSourceRepository,
    private val prefs: UpdatePreferencesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AppStreamState())
    val uiState: StateFlow<AppStreamState> = _uiState.asStateFlow()

    private val seen = mutableSetOf<String>()
    private var wordCursor = 0
    private var replaceOnNextBatch = false
    private var pumpJob: Job? = null
    private var generation = 0L
    private var activeSources: Set<AppSource> = emptySet()

    init {
        viewModelScope.launch {
            prefs.searchSources.collect { picked ->
                restart(picked)
            }
        }
    }

    /** 下拉刷新：词池回到开头，列表清空重泵。 */
    fun refresh() {
        // 下拉刷新保留当前列表：以前这里把 apps 清空，整屏立刻变骨架，
        // 要等 4 轮抓取（最慢五六秒）才恢复，看着像卡死。
        restart(activeSources, keepOld = _uiState.value.apps.isNotEmpty())
    }

    /** 滚到底时调用；自身有重入保护。 */
    fun loadMore() {
        val snapshot = _uiState.value
        if (snapshot.loading || snapshot.appending || snapshot.ended) return
        if (pumpJob?.isActive == true) return
        _uiState.value = snapshot.copy(appending = true)
        launchPump(generation)
    }

    private fun restart(srcs: Set<AppSource>, keepOld: Boolean = false) {
        generation += 1
        pumpJob?.cancel()
        pumpJob = null
        seen.clear()
        wordCursor = 0
        activeSources = if (srcs.isEmpty()) AppSource.Default else srcs
        replaceOnNextBatch = keepOld
        _uiState.value = if (keepOld) {
            _uiState.value.copy(loading = true, appending = false, ended = false, error = "")
        } else {
            AppStreamState(loading = true)
        }
        launchPump(generation)
    }

    private fun launchPump(gen: Long) {
        pumpJob = viewModelScope.launch {
            if (activeSources.isEmpty()) activeSources = AppSource.Default
            var rounds = 0
            // 首批条数不够就继续补，最多补 4 轮，避免首屏空着
            while (rounds < MAX_FIRST_ROUNDS) {
                val batch = nextWords()
                if (batch.isEmpty()) {
                    if (gen == generation) {
                        _uiState.value = _uiState.value.copy(
                            loading = false,
                            appending = false,
                            ended = true,
                        )
                    }
                    return@launch
                }
                val fetched = fetchBatch(batch)
                if (gen != generation) return@launch
                val fresh = ArrayList<MarketAppInfo>(fetched.size)
                fetched.forEach { app ->
                    if (app.packageName.isNotBlank() && seen.add(app.packageName)) fresh += app
                }
                val current = _uiState.value
                // 刷新场景：第一批新数据到了就整体替换旧列表，而不是接在后面
                val base = if (replaceOnNextBatch) emptyList() else current.apps
                replaceOnNextBatch = false
                _uiState.value = current.copy(
                    apps = base + interleave(fresh),
                    loading = false,
                    appending = false,
                    ended = wordCursor >= WORDS.size,
                    error = if (fresh.isEmpty() && current.apps.isEmpty()) "暂时没有取到应用" else "",
                )
                rounds += 1
                if (_uiState.value.apps.size >= MIN_FIRST_BATCH || _uiState.value.ended) return@launch
            }
        }
    }

    private fun nextWords(): List<String> {
        if (wordCursor >= WORDS.size) return emptyList()
        val end = minOf(wordCursor + WORDS_PER_BATCH, WORDS.size)
        val batch = WORDS.subList(wordCursor, end)
        wordCursor = end
        return batch
    }

    /**
     * 并发打所有源，最多等 [BATCH_TIMEOUT_MILLIS]。超时后已经回来的结果照用，没回来的直接丢，
     * 下一批再说——这样首屏永远不会被某一家慢源拖住。
     */
    private suspend fun fetchBatch(words: List<String>): List<MarketAppInfo> = supervisorScope {
        val jobs: List<Deferred<List<MarketAppInfo>>> = activeSources.flatMap { source ->
            words.map { word -> async { searchOne(source, word) } }
        }
        withTimeoutOrNull(BATCH_TIMEOUT_MILLIS) { jobs.awaitAll() }
        jobs.mapNotNull { job ->
            if (!job.isCompleted || job.isCancelled) null
            else runCatching { job.getCompleted() }.getOrNull()
        }.flatten()
    }

    private suspend fun searchOne(source: AppSource, word: String): List<MarketAppInfo> =
        withTimeoutOrNull(PER_CALL_TIMEOUT_MILLIS) {
            runCatching { sources.search(source, word, 0).items }.getOrDefault(emptyList())
        } ?: emptyList()

    /** 按来源轮转，避免一屏全是同一家商店的结果。 */
    private fun interleave(apps: List<MarketAppInfo>): List<MarketAppInfo> {
        if (apps.size <= 1) return apps
        val buckets = LinkedHashMap<AppSource, ArrayDeque<MarketAppInfo>>()
        apps.forEach { app -> buckets.getOrPut(app.source) { ArrayDeque() }.addLast(app) }
        val out = ArrayList<MarketAppInfo>(apps.size)
        while (buckets.values.any { it.isNotEmpty() }) {
            buckets.values.forEach { queue -> if (queue.isNotEmpty()) out += queue.removeFirst() }
        }
        return out
    }

    private companion object {
        const val WORDS_PER_BATCH = 2
        const val BATCH_TIMEOUT_MILLIS = 3_500L
        const val PER_CALL_TIMEOUT_MILLIS = 6_000L
        const val MIN_FIRST_BATCH = 30
        const val MAX_FIRST_ROUNDS = 4

        val WORDS = listOf(
            "热门", "必备", "推荐", "精选", "应用",
            "游戏", "手游", "角色扮演", "休闲游戏", "策略游戏",
            "社交", "聊天交友", "短视频", "直播", "社区",
            "视频", "音乐", "播放器", "影视", "电台",
            "工具", "清理", "文件管理", "扫描", "压缩",
            "相机", "拍照", "修图", "壁纸", "主题",
            "购物", "电商", "优惠券", "比价", "团购",
            "小说", "阅读", "漫画", "听书", "书城",
            "学习", "英语", "翻译", "词典", "题库",
            "出行", "地图", "导航", "打车", "公交",
            "外卖", "天气", "快递", "租房", "旅行",
            "办公", "笔记", "邮箱", "网盘", "文档",
            "输入法", "浏览器", "下载", "投屏", "远程",
            "记账", "银行", "股票", "基金", "保险",
            "健身", "健康", "睡眠", "跑步", "瑜伽",
            "儿童", "教育", "早教", "益智",
            "新闻", "资讯", "论坛", "播客", "有声",
            "摄影", "剪辑", "录音", "配音", "字幕",
        )
    }
}
