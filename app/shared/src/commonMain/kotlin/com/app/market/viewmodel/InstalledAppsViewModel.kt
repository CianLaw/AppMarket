package com.app.market.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.market.domain.repository.InstalledPackagesRepository
import com.app.market.domain.repository.PackageRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class InstalledAppRow(
    val packageName: String,
    val label: String,
    val versionName: String,
    val versionCode: Long,
    val isSystemApp: Boolean,
)

@Immutable
data class InstalledAppsUiState(
    val loading: Boolean = true,
    val rows: List<InstalledAppRow> = emptyList(),
    val total: Int = 0,
    val query: String = "",
    val showSystem: Boolean = true,
    val failed: Boolean = false,
)

/**
 * 「已装应用」列表：只读本地包信息，不请求网络。
 *
 * 与「更新」页的区别是这里不比对应用源，只做本机应用的浏览、打开、卸载与跳详情。
 */
class InstalledAppsViewModel(
    private val installed: InstalledPackagesRepository,
    private val packages: PackageRepository,
) : ViewModel() {

    private val all = MutableStateFlow<List<InstalledAppRow>>(emptyList())
    private val loading = MutableStateFlow(true)
    private val failed = MutableStateFlow(false)
    private val query = MutableStateFlow("")
    private val showSystem = MutableStateFlow(true)

    val uiState: StateFlow<InstalledAppsUiState> = combine(all, loading, failed, query, showSystem) { rows, isLoading, isFailed, keyword, withSystem ->
        val visible = rows
            .asSequence()
            .filter { withSystem || !it.isSystemApp }
            .filter { row ->
                keyword.isBlank() ||
                    row.label.contains(keyword, ignoreCase = true) ||
                    row.packageName.contains(keyword, ignoreCase = true)
            }
            .toList()
        InstalledAppsUiState(
            loading = isLoading,
            rows = visible,
            total = rows.size,
            query = keyword,
            showSystem = withSystem,
            failed = isFailed,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InstalledAppsUiState())

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            loading.value = true
            failed.value = false
            val result = runCatching { installed.installed() }
            result.onSuccess { list ->
                all.value = list
                    .map { pkg ->
                        InstalledAppRow(
                            packageName = pkg.packageName,
                            label = pkg.displayName.ifBlank { pkg.packageName },
                            versionName = pkg.versionName,
                            versionCode = pkg.versionCode,
                            isSystemApp = pkg.isSystemApp,
                        )
                    }
                    .sortedWith(compareBy({ it.isSystemApp }, { it.label.lowercase() }, { it.packageName }))
            }.onFailure {
                failed.value = true
            }
            loading.value = false
        }
    }

    fun setQuery(value: String) {
        query.update { value }
    }

    fun setShowSystem(value: Boolean) {
        showSystem.update { value }
    }

    fun open(packageName: String) {
        packages.openApp(packageName)
    }
}
