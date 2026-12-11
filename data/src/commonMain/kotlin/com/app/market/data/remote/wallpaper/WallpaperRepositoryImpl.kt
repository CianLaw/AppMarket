package com.app.market.data.remote.wallpaper

import com.app.market.domain.model.wallpaper.Wallpaper
import com.app.market.domain.model.wallpaper.WallpaperGenre
import com.app.market.domain.repository.WallpaperRepository
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * 壁纸图库：Unsplash 公开图片，经 picsum 的免费分发接口拿元数据（不需要 key）。
 *
 * 只收真正够大的图——短边至少 2160，横竖都算 4K；小图不要，省得放大了糊。
 * 总计约 10 页、每页 100 条，过滤后仍有几百张。
 */
internal class WallpaperRepositoryImpl(
    private val http: HttpClient,
    private val json: Json,
) : WallpaperRepository {

    override suspend fun page(page: Int, genre: WallpaperGenre): List<Wallpaper> =
        withContext(Dispatchers.Default) {
            when (genre) {
                WallpaperGenre.PHOTO -> photoPage(page)
                WallpaperGenre.ANIME -> animePage(page)
            }
        }

    private suspend fun photoPage(page: Int): List<Wallpaper> {
        if (page < 1 || page > MAX_PAGE) return emptyList()
        val body = runCatching {
            http.get("$LIST_ENDPOINT?page=$page&limit=$PAGE_SIZE") {
                header(HttpHeaders.UserAgent, USER_AGENT)
            }.bodyAsText()
        }.getOrNull() ?: return emptyList()

        val array = runCatching { json.parseToJsonElement(body) as? JsonArray }.getOrNull()
            ?: return emptyList()
        return array.mapNotNull { element ->
            val item = element.jsonObject
            val id = item["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val width = item["width"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
            val height = item["height"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
            // 短边不足 2160 的不要：4K 横竖屏都按这个尺子量
            if (minOf(width, height) < MIN_SHORT_EDGE) return@mapNotNull null
            val author = item["author"]?.jsonPrimitive?.contentOrNull.orEmpty()
            Wallpaper(
                id = id,
                author = author,
                width = width,
                height = height,
                thumbUrl = thumbUrl(id, width, height),
                fullUrl = "https://picsum.photos/id/$id/$width/$height",
                genre = WallpaperGenre.PHOTO,
            )
        }
    }

    /**
     * 二次元插画：nekos.best 的公开接口，不用 key，按分类各取一批。
     * 它不分页，每次调用都是随机抽样，所以每页就是「再来一轮随机」，翻到底为止。
     */
    private suspend fun animePage(page: Int): List<Wallpaper> {
        if (page < 1 || page > ANIME_MAX_PAGE) return emptyList()
        val results = ANIME_CATEGORIES.flatMap { category ->
            val body = runCatching {
                http.get("$ANIME_ENDPOINT/$category?amount=$ANIME_PER_CATEGORY") {
                    header(HttpHeaders.UserAgent, USER_AGENT)
                }.bodyAsText()
            }.getOrNull() ?: return@flatMap emptyList()
            runCatching {
                json.parseToJsonElement(body).jsonObject["results"] as? JsonArray
            }.getOrNull()?.toList().orEmpty()
        }
        return results.mapNotNull { element ->
            val item = runCatching { element.jsonObject }.getOrNull() ?: return@mapNotNull null
            val url = item["url"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val dims = item["dimensions"]?.jsonObject
            val width = dims?.get("width")?.jsonPrimitive?.intOrNull ?: 0
            val height = dims?.get("height")?.jsonPrimitive?.intOrNull ?: 0
            Wallpaper(
                id = url.substringAfterLast('/').substringBeforeLast('.'),
                author = item["artist_name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                width = width,
                height = height,
                thumbUrl = url,
                fullUrl = url,
                genre = WallpaperGenre.ANIME,
            )
        }
    }

    /** 列表缩略图按 480 宽等比缩放，避免一次拉几百张原图把流量打满。 */
    private fun thumbUrl(id: String, width: Int, height: Int): String {
        val thumbWidth = 480
        val thumbHeight = (thumbWidth.toLong() * height / width).toInt().coerceAtLeast(1)
        return "https://picsum.photos/id/$id/$thumbWidth/$thumbHeight"
    }

    private companion object {
        const val LIST_ENDPOINT = "https://picsum.photos/v2/list"
        const val PAGE_SIZE = 100
        const val MAX_PAGE = 10
        const val MIN_SHORT_EDGE = 2160
        const val USER_AGENT = "WanxiangApp/1.0 (wallpaper)"

        const val ANIME_ENDPOINT = "https://nekos.best/api/v2"
        const val ANIME_PER_CATEGORY = 20
        const val ANIME_MAX_PAGE = 5
        val ANIME_CATEGORIES = listOf("neko", "waifu", "kitsune", "husbando")
    }
}
