package com.app.market.domain.repository

import com.app.market.domain.model.library.AppRef

/** 本地「我的」数据：收藏夹与浏览记录。 */
interface LibraryRepository {
    suspend fun favorites(): List<AppRef>

    suspend fun isFavorite(packageName: String): Boolean

    suspend fun addFavorite(app: AppRef)

    suspend fun removeFavorite(packageName: String)

    /** 返回切换后的状态：true=已收藏。 */
    suspend fun toggleFavorite(app: AppRef): Boolean

    suspend fun history(): List<AppRef>

    suspend fun recordVisit(app: AppRef)

    suspend fun removeVisit(packageName: String)

    suspend fun clearHistory()
}
