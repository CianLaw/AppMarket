package com.app.market.data.store

import com.app.market.data.local.PreferencesDataSource
import com.app.market.data.local.StringPreferenceKey
import com.app.market.data.local.preferences.LibraryPreferenceKeys
import com.app.market.domain.model.library.AppRef
import com.app.market.domain.model.market.AppSource
import com.app.market.domain.repository.LibraryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put

/**
 * 收藏夹 / 浏览记录的本地实现：整体以 JSON 数组存放在 DataStore 偏好里。
 * 规模上限（收藏 500、历史 100）足够覆盖个人使用，避免引入数据库迁移成本。
 */
internal class LibraryRepositoryImpl(
    private val preferences: PreferencesDataSource,
    private val json: Json,
) : LibraryRepository {
    private val maxFavorites = 500
    private val maxHistory = 100
    private val mutex = Mutex()

    override suspend fun favorites(): List<AppRef> = read(LibraryPreferenceKeys.Favorites)

    override suspend fun isFavorite(packageName: String): Boolean =
        read(LibraryPreferenceKeys.Favorites).any { it.packageName == packageName }

    override suspend fun addFavorite(app: AppRef) = withContext(Dispatchers.Default) {
        mutex.withLock {
            val current = readNow(LibraryPreferenceKeys.Favorites)
            val next = listOf(app) + current.filterNot { it.packageName == app.packageName }
            writeNow(LibraryPreferenceKeys.Favorites, next.take(maxFavorites))
        }
    }

    override suspend fun removeFavorite(packageName: String) = withContext(Dispatchers.Default) {
        mutex.withLock {
            val current = readNow(LibraryPreferenceKeys.Favorites)
            writeNow(
                LibraryPreferenceKeys.Favorites,
                current.filterNot { it.packageName == packageName },
            )
        }
    }

    override suspend fun toggleFavorite(app: AppRef): Boolean = withContext(Dispatchers.Default) {
        mutex.withLock {
            val current = readNow(LibraryPreferenceKeys.Favorites)
            val exists = current.any { it.packageName == app.packageName }
            val next = if (exists) {
                current.filterNot { it.packageName == app.packageName }
            } else {
                (listOf(app) + current.filterNot { it.packageName == app.packageName })
                    .take(maxFavorites)
            }
            writeNow(LibraryPreferenceKeys.Favorites, next)
            !exists
        }
    }

    override suspend fun history(): List<AppRef> = read(LibraryPreferenceKeys.Browsing)

    override suspend fun recordVisit(app: AppRef) = withContext(Dispatchers.Default) {
        mutex.withLock {
            val current = readNow(LibraryPreferenceKeys.Browsing)
            val next = listOf(app) + current.filterNot { it.packageName == app.packageName }
            writeNow(LibraryPreferenceKeys.Browsing, next.take(maxHistory))
        }
    }

    override suspend fun removeVisit(packageName: String) = withContext(Dispatchers.Default) {
        mutex.withLock {
            val current = readNow(LibraryPreferenceKeys.Browsing)
            writeNow(
                LibraryPreferenceKeys.Browsing,
                current.filterNot { it.packageName == packageName },
            )
        }
    }

    override suspend fun clearHistory() = withContext(Dispatchers.Default) {
        mutex.withLock { preferences.remove(LibraryPreferenceKeys.Browsing) }
    }

    private suspend fun read(key: StringPreferenceKey): List<AppRef> =
        withContext(Dispatchers.Default) { readNow(key) }

    private suspend fun readNow(key: StringPreferenceKey): List<AppRef> {
        val raw = preferences.read(key)?.takeIf { it.isNotBlank() } ?: return emptyList()
        val array = runCatching { json.parseToJsonElement(raw) as? JsonArray }.getOrNull()
            ?: return emptyList()
        return array.mapNotNull { element -> (element as? JsonObject)?.toAppRef() }
    }

    private suspend fun writeNow(key: StringPreferenceKey, items: List<AppRef>) {
        val array = buildJsonArray { items.forEach { add(it.toJson()) } }
        preferences.put(key, array.toString())
    }

    private fun AppRef.toJson(): JsonObject = buildJsonObject {
        put("packageName", packageName)
        put("displayName", displayName)
        put("publisherName", publisherName)
        put("icon", icon)
        put("versionName", versionName)
        put("apkSize", apkSize)
        put("ratingScore", ratingScore)
        put("source", source.name)
        put("stamp", stamp)
    }

    private fun JsonObject.toAppRef(): AppRef? {
        val packageName = string("packageName") ?: return null
        return AppRef(
            packageName = packageName,
            displayName = string("displayName") ?: packageName,
            publisherName = string("publisherName").orEmpty(),
            icon = string("icon").orEmpty(),
            versionName = string("versionName").orEmpty(),
            apkSize = number("apkSize")?.toLong() ?: 0L,
            ratingScore = number("ratingScore") ?: 0.0,
            source = string("source")?.let { name ->
                AppSource.entries.firstOrNull { it.name == name }
            } ?: AppSource.XIAOMI,
            stamp = number("stamp")?.toLong() ?: 0L,
        )
    }

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

    private fun JsonObject.number(key: String): Double? =
        (this[key] as? JsonPrimitive)?.doubleOrNull
}
