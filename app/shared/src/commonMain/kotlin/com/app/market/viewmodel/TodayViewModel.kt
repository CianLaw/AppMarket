package com.app.market.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.market.domain.model.market.AppSource
import com.app.market.domain.model.today.TodayArticle
import com.app.market.domain.model.today.TodayFeaturedItem
import com.app.market.domain.model.today.TodayFeedPage
import com.app.market.domain.repository.MarketSourceRepository
import com.app.market.domain.repository.UpdatePreferencesRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TodayUiState(
    /** 卡片布局的分派依据；聚合模式固定用小米的完全覆盖式，保证混排风格统一。 */
    val source: AppSource = AppSource.XIAOMI,
    val feed: TodayFeedPage = TodayFeedPage(emptyList(), true),
    val article: TodayArticle? = null,
    val articleLoading: Boolean = false,
    val articleError: String = "",
    val feedLoading: Boolean = true,
    val feedLoadingMore: Boolean = false,
    val feedError: String = "",
)

/**
 * 今日页：所有能提供今日内容的商店（小米 / vivo / OPPO / TapTap）并发抓取、按条目去重后混排。
 * 每个条目记住自己来自哪个源，点开文章时回到对应源取正文。
 */
class TodayViewModel(
    private val sources: MarketSourceRepository,
    private val prefs: UpdatePreferencesRepository,
) : ViewModel() {
    // 文章正文含全部区块与 HTML，单篇可达数十 KB；长会话连续浏览需要上限
    private val articleCache = object : LinkedHashMap<String, TodayArticle>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<String, TodayArticle>): Boolean = size > ARTICLE_CACHE_SIZE
    }
    private var loadingArticleId: String? = null
    private var sourceGeneration = 0L

    private val feedSources = AppSource.TodayFeedSources
    private val nextPageBySource = mutableMapOf<AppSource, Int>()
    private val hasMoreBySource = mutableMapOf<AppSource, Boolean>()
    private val articleSourceByTopic = mutableMapOf<String, AppSource>()

    private val _uiState = MutableStateFlow(TodayUiState())
    val uiState = _uiState.asStateFlow()

    init {
        loadTodayData()
    }

    private fun loadTodayData() {
        val generation = sourceGeneration
        viewModelScope.launch {
            _uiState.update { it.copy(feedLoading = true, feedError = "") }
            loadAggregatedPage(generation, replace = true)
        }
    }

    fun loadMore() {
        val snapshot = _uiState.value
        if (snapshot.feedLoading || snapshot.feedLoadingMore || !snapshot.feed.hasMore) return
        _uiState.update { it.copy(feedLoadingMore = true, feedError = "") }
        val generation = sourceGeneration
        viewModelScope.launch { loadAggregatedPage(generation, replace = false) }
    }

    fun retryFeed() {
        val snapshot = _uiState.value
        if (snapshot.feedLoading || snapshot.feedLoadingMore) return
        if (snapshot.feed.items.isEmpty()) loadTodayData() else loadMore()
    }

    /** 下拉刷新：整份 feed 从头拉一遍，旧数据留在屏上直到新数据回来。 */
    fun refresh() {
        val snapshot = _uiState.value
        if (snapshot.feedLoading || snapshot.feedLoadingMore) return
        sourceGeneration += 1
        loadTodayData()
    }

    private suspend fun loadAggregatedPage(generation: Long, replace: Boolean) {
        if (replace) {
            nextPageBySource.clear()
            hasMoreBySource.clear()
            articleSourceByTopic.clear()
        }
        val targets = feedSources.filter { hasMoreBySource[it] != false }
        val fetched = coroutineScope {
            targets.map { source ->
                val page = nextPageBySource[source] ?: 0
                async { source to runCatchingCancellable { sources.goldMiFeed(source, page) } }
            }.awaitAll()
        }
        if (generation != sourceGeneration) return

        val perSource = LinkedHashMap<AppSource, MutableList<TodayFeaturedItem>>()
        var anySuccess = false
        var anyFailure: Throwable? = null
        fetched.forEach { (source, result) ->
            val page = result.getOrNull()
            if (page == null) {
                anyFailure = result.exceptionOrNull()
                return@forEach
            }
            anySuccess = true
            nextPageBySource[source] = (nextPageBySource[source] ?: 0) + 1
            hasMoreBySource[source] = page.hasMore
            val bucket = perSource.getOrPut(source) { ArrayList() }
            page.items.filter { it.isRenderable() }.forEach { item ->
                articleSourceByTopic[item.rId.ifBlank { item.articleLink }] = source
                bucket += item
            }
        }

        // 各源轮流一条，混排后看得出是「多家一起推荐」而不是小米一家的长列表
        val collected = ArrayList<TodayFeaturedItem>()
        var round = 0
        while (true) {
            var progressed = false
            feedSources.forEach { source ->
                val bucket = perSource[source] ?: return@forEach
                if (round < bucket.size) {
                    collected += bucket[round]
                    progressed = true
                }
            }
            if (!progressed) break
            round++
        }

        _uiState.update { before ->
            val existing = if (replace) emptyList() else before.feed.items
            val existingKeys = existing.mapTo(HashSet(), TodayFeaturedItem::feedKey)
            val appended = collected.filter { existingKeys.add(it.feedKey()) }
            before.copy(
                source = AppSource.XIAOMI,
                feed = TodayFeedPage(
                    items = existing + appended,
                    hasMore = hasMoreBySource.values.any { it },
                ),
                feedLoading = false,
                feedLoadingMore = false,
                feedError = if (!anySuccess) anyFailure?.message.orEmpty() else "",
            )
        }
    }

    fun loadArticle(rId: String) {
        val topicId = rId.trim()
        if (topicId.isBlank()) return
        val source = articleSourceByTopic[topicId] ?: AppSource.XIAOMI
        val generation = sourceGeneration
        val cacheKey = "$source:$topicId"

        articleCache[cacheKey]?.let { article ->
            _uiState.update { it.copy(article = article, articleLoading = false, articleError = "") }
            return
        }
        if (loadingArticleId == cacheKey) return

        loadingArticleId = cacheKey
        viewModelScope.launch {
            _uiState.update { it.copy(article = null, articleLoading = true, articleError = "") }
            runCatchingCancellable {
                sources.todayArticle(source, topicId).also { article ->
                    check(article.hasRenderableContent()) { "Today article $topicId has no content" }
                }
            }.onSuccess { article ->
                if (generation != sourceGeneration) return@onSuccess
                articleCache[cacheKey] = article
                if (loadingArticleId == cacheKey) {
                    _uiState.update { it.copy(article = article, articleLoading = false) }
                }
            }.onFailure { error ->
                if (generation == sourceGeneration && loadingArticleId == cacheKey) {
                    _uiState.update {
                        it.copy(
                            articleLoading = false,
                            articleError = error.message ?: "Unable to load article",
                        )
                    }
                }
            }
            if (loadingArticleId == cacheKey) loadingArticleId = null
        }
    }

    private companion object {
        const val ARTICLE_CACHE_SIZE = 20
    }
}

private fun TodayArticle.hasRenderableContent(): Boolean =
    blocks.isNotEmpty() || headerImage.isNotBlank() || richTextHtml.isNotBlank() || apps.isNotEmpty()

private fun TodayFeaturedItem.feedKey(): String = rId.ifBlank { articleLink }

/** 混排时丢掉完全空白的条目（部分源会下发没有封面也没有标题的占位）。 */
private fun TodayFeaturedItem.isRenderable(): Boolean =
    title.isNotBlank() || coverImage.isNotBlank() || summary.isNotBlank() || apps.isNotEmpty()
