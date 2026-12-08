package com.app.market.data.remote.github

import com.app.market.data.local.PreferencesDataSource
import com.app.market.data.local.preferences.UpdatePreferenceKeys
import com.app.market.domain.model.error.AppFailure
import com.app.market.domain.model.error.AppFailureCode
import com.app.market.domain.model.update.SelfUpdateInfo
import com.app.market.domain.model.update.SelfUpdateResult
import com.app.market.domain.repository.SelfUpdateRepository
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

/**
 * 用 GitHub Releases 当更新源，支持在应用内下载并安装新版本。
 *
 * 更新源由用户在「我的 → 更新源」里填 `用户名/仓库名`，不写死仓库：
 * 换仓库、换账号都不用重新发版。读取顺序是
 *   1. ungh.cc 镜像（免 token、不按 IP 限流）；
 *   2. GitHub 官方 API（镜像挂了才用，未登录每小时 60 次）。
 *
 * 只在 Release 里确实挂着 `.apk` 资产且版本号比当前新时才提示更新；
 * 没挂 APK 就退回「去发布页」的老行为。
 */
internal class SelfUpdateRepositoryImpl(
    private val http: HttpClient,
    private val json: Json,
    private val preferences: PreferencesDataSource,
) : SelfUpdateRepository {

    override suspend fun updateSource(): String =
        normalizeRepo(preferences.read(UpdatePreferenceKeys.SelfUpdateRepo).orEmpty())

    override suspend fun setUpdateSource(repo: String) {
        val normalized = normalizeRepo(repo)
        if (normalized.isBlank()) {
            preferences.remove(UpdatePreferenceKeys.SelfUpdateRepo)
        } else {
            preferences.put(UpdatePreferenceKeys.SelfUpdateRepo, normalized)
        }
    }

    override suspend fun checkLatest(currentVersion: String): SelfUpdateResult =
        withContext(Dispatchers.Default) {
            val repo = updateSource()
            if (repo.isBlank()) {
                return@withContext SelfUpdateResult.Failed(
                    "update source not configured",
                    AppFailureCode.NOT_CONFIGURED,
                )
            }
            runCatching {
                val release = runCatching { fetchMirror(repo) }.getOrNull() ?: fetchApi(repo)
                if (isNewer(release.tag, currentVersion)) {
                    SelfUpdateResult.Available(
                        SelfUpdateInfo(
                            versionName = release.tag,
                            releaseUrl = "https://github.com/$repo/releases/latest",
                            notes = release.notes,
                            apkUrl = release.apkUrl,
                            apkSize = release.apkSize,
                        )
                    )
                } else {
                    SelfUpdateResult.UpToDate(currentVersion)
                }
            }.getOrElse { error ->
                val code = (error as? AppFailure)?.code
                    ?: if (error is kotlinx.io.IOException || error is io.ktor.client.plugins.HttpRequestTimeoutException) {
                        AppFailureCode.NETWORK
                    } else {
                        AppFailureCode.UNKNOWN
                    }
                SelfUpdateResult.Failed(error.message ?: code.name, code)
            }
        }

    /** 对返回内容做统一抽象，镜像和官方 API 的字段名不同。 */
    private data class ReleaseSnapshot(
        val tag: String,
        val notes: String,
        val apkUrl: String,
        val apkSize: Long,
    )

    private suspend fun fetchMirror(repo: String): ReleaseSnapshot {
        val response = http.get("$UNGH_BASE/repos/$repo/releases/latest")
        if (response.status != HttpStatusCode.OK) {
            throw AppFailure(AppFailureCode.NO_RELEASE)
        }
        val root = json.parseToJsonElement(response.bodyAsText()) as? JsonObject
            ?: throw AppFailure(AppFailureCode.BAD_RESPONSE)
        val release = root["release"] as? JsonObject ?: throw AppFailure(AppFailureCode.NO_RELEASE)
        val tag = release.str("tag").orEmpty().trim().removePrefix("v").removePrefix("V")
        if (tag.isBlank()) throw AppFailure(AppFailureCode.BAD_RESPONSE)
        val assets = release["assets"] as? JsonArray ?: JsonArray(emptyList())
        val apk = assets.mapNotNull { it as? JsonObject }.firstOrNull { asset ->
            isApkAsset(asset.str("downloadUrl").orEmpty().substringAfterLast('/'))
        }
        return ReleaseSnapshot(
            tag = tag,
            notes = release.str("markdown").orEmpty(),
            apkUrl = apk?.str("downloadUrl").orEmpty(),
            apkSize = apk?.get("size")?.let { (it as? JsonPrimitive)?.longOrNull } ?: 0L,
        )
    }

    private suspend fun fetchApi(repo: String): ReleaseSnapshot {
        val response = http.get("$API_BASE/repos/$repo/releases/latest") {
            header(HttpHeaders.Accept, "application/vnd.github+json")
            header(HttpHeaders.UserAgent, "AppMarket")
        }
        when (response.status) {
            HttpStatusCode.OK -> Unit
            HttpStatusCode.NotFound -> throw AppFailure(AppFailureCode.NO_RELEASE)
            HttpStatusCode.Forbidden, HttpStatusCode.TooManyRequests ->
                throw AppFailure(AppFailureCode.RATE_LIMIT)
            else -> throw AppFailure(AppFailureCode.UNKNOWN)
        }
        val obj = json.parseToJsonElement(response.bodyAsText()) as? JsonObject
            ?: throw AppFailure(AppFailureCode.BAD_RESPONSE)
        val tag = obj.str("tag_name").orEmpty().trim().removePrefix("v").removePrefix("V")
        if (tag.isBlank()) throw AppFailure(AppFailureCode.BAD_RESPONSE)
        val assets = obj["assets"] as? JsonArray ?: JsonArray(emptyList())
        val apk = assets.mapNotNull { it as? JsonObject }.firstOrNull { asset ->
            isApkAsset(asset.str("name").orEmpty())
        }
        return ReleaseSnapshot(
            tag = tag,
            notes = obj.str("body").orEmpty(),
            apkUrl = apk?.str("browser_download_url").orEmpty(),
            apkSize = apk?.get("size")?.let { (it as? JsonPrimitive)?.longOrNull } ?: 0L,
        )
    }

    private fun isApkAsset(name: String): Boolean =
        name.endsWith(".apk", ignoreCase = true) &&
            !name.contains("source", ignoreCase = true) &&
            !name.contains("debug", ignoreCase = true)

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull

    /** 允许粘整条链接，只留 `owner/name` 两段。 */
    private fun normalizeRepo(raw: String): String {
        val cleaned = raw.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removePrefix("github.com/")
            .removeSuffix(".git")
            .trim('/')
            .replace(" ", "")
        val parts = cleaned.split('/').filter { it.isNotBlank() }
        return if (parts.size == 2) parts.joinToString("/") else ""
    }

    private companion object {
        const val API_BASE = "https://api.github.com"
        const val UNGH_BASE = "https://ungh.cc"
    }
}

/** 逐段比较版本号：只比较数字段，非数字尾部忽略。 */
internal fun isNewer(candidate: String, current: String): Boolean {
    val left = candidate.split('.', '-', '+').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
    val right = current.split('.', '-', '+').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
    for (index in 0 until maxOf(left.size, right.size)) {
        val a = left.getOrElse(index) { 0 }
        val b = right.getOrElse(index) { 0 }
        if (a != b) return a > b
    }
    return false
}
