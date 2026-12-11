package com.app.market.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.market.domain.model.wallpaper.Wallpaper
import com.app.market.domain.model.wallpaper.WallpaperGenre
import com.app.market.domain.repository.WallpaperRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 壁纸墙：按页拉，滚到底续一页。
 *
 * 图库里合格的只有几百张，所以到末尾就把 [WallpaperUiState.end] 置起来，
 * 界面据此显示「已经到底了」，而不是一直转圈。
 */
class WallpaperViewModel(
    private val repository: WallpaperRepository,
) : ViewModel() {

    /** 壁纸墙的筛选维度。图源没有题材标签，方向与分辨率是能真筛出来的两种。 */
    enum class WallpaperFilter {
        ALL, LANDSCAPE, PORTRAIT, HIGH_RES;

        fun matches(wallpaper: Wallpaper): Boolean = when (this) {
            ALL -> true
            LANDSCAPE -> wallpaper.width >= wallpaper.height
            PORTRAIT -> wallpaper.height > wallpaper.width
            HIGH_RES -> minOf(wallpaper.width, wallpaper.height) >=
                if (wallpaper.genre == WallpaperGenre.ANIME) 1440 else 2880
        }
    }

    data class WallpaperUiState(
        val loading: Boolean = false,
        val items: List<Wallpaper> = emptyList(),
        val end: Boolean = false,
        val failed: Boolean = false,
        val initialized: Boolean = false,
        val filter: WallpaperFilter = WallpaperFilter.ALL,
        val genre: WallpaperGenre = WallpaperGenre.PHOTO,
    ) {
        val visibleItems: List<Wallpaper>
            get() = items.filter(filter::matches)
    }

    private val _state = MutableStateFlow(WallpaperUiState())
    val state: StateFlow<WallpaperUiState> = _state.asStateFlow()

    private var nextPage = 1
    private var loading = false

    /** 换题材时自增；旧题材的请求回来对不上号就丢掉，避免两种图混在一起。 */
    private var requestToken = 0

    init {
        loadMore()
    }

    fun loadMore() {
        if (loading || _state.value.end) return
        loading = true
        val token = requestToken
        _state.update { it.copy(loading = true, failed = false) }
        viewModelScope.launch {
            val page = runCatching { repository.page(nextPage, _state.value.genre) }.getOrNull()
            if (token != requestToken) return@launch
            loading = false
            if (page == null) {
                _state.update { it.copy(loading = false, failed = true) }
                return@launch
            }
            if (page.isEmpty()) {
                _state.update { it.copy(loading = false, end = true, initialized = true) }
                return@launch
            }
            nextPage += 1
            _state.update { current ->
                val known = current.items.mapTo(HashSet()) { it.id }
                current.copy(
                    loading = false,
                    initialized = true,
                    items = current.items + page.filterNot { it.id in known },
                    end = nextPage > MAX_PAGE,
                )
            }
        }
    }

    fun setFilter(filter: WallpaperFilter) {
        _state.update { it.copy(filter = filter) }
    }

    /** 切题材要整墙换掉：清空列表、页码归零，再拉第一页。 */
    fun setGenre(genre: WallpaperGenre) {
        if (_state.value.genre == genre) return
        nextPage = 1
        loading = false
        requestToken += 1
        _state.update {
            it.copy(genre = genre, items = emptyList(), end = false, failed = false, initialized = false, loading = false)
        }
        loadMore()
    }

    fun retry() {
        _state.update { it.copy(failed = false) }
        loadMore()
    }

    private companion object {
        const val MAX_PAGE = 10
    }
}
