package com.app.market.data.remote.github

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
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * 用 GitHub Releases 当更新源。
 *
 * 改了自己的分支就把 [RELEASE_OWNER] / [RELEASE_REPO] 换成自己的仓库，
 * 发布时打个 `vX.Y.Z` 的 tag 即可被这里发现。
 */
internal class SelfUpdateRepositoryImpl(
    private val http: HttpClient,
    private val json: Json,
) : SelfUpdateRepository {

    override suspend fun checkLatest(currentVersion: String): SelfUpdateResult =
        withContext(Dispatchers.Default) {
            runCatching {
                val response = http.get(RELEASE_API) {
                    header(HttpHeaders.Accept, "application/vnd.github+json")
                    header(HttpHeaders.UserAgent, "AppMarket")
                }
                when (response.status) {
                    HttpStatusCode.OK -> parse(response.bodyAsText(), currentVersion)
                    HttpStatusCode.NotFound -> SelfUpdateResult.Failed("上游还没有发布正式版")
                    HttpStatusCode.Forbidden -> SelfUpdateResult.Failed("GitHub 接口限流，请稍后再试")
                    HttpStatusCode.TooManyRequests -> SelfUpdateResult.Failed("请求太频繁，请稍后再试")
                    else -> SelfUpdateResult.Failed("检查失败（HTTP ${response.status.value}）")
                }
            }.getOrElse { error ->
                SelfUpdateResult.Failed("网络不可用：${error.message ?: "未知错误"}")
            }
        }

    private fun parse(body: String, currentVersion: String): SelfUpdateResult {
        val obj = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull()
            ?: return SelfUpdateResult.Failed("返回内容无法解析")
        val tag = (obj["tag_name"] as? JsonPrimitive)?.contentOrNull
            ?.trim()
            ?.removePrefix("v")
            ?.removePrefix("V")
            ?.takeIf { it.isNotBlank() }
            ?: return SelfUpdateResult.Failed("发布信息缺少版本号")
        val url = (obj["html_url"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        val notes = (obj["body"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        return if (isNewer(tag, currentVersion)) {
            SelfUpdateResult.Available(
                SelfUpdateInfo(versionName = tag, releaseUrl = url, notes = notes)
            )
        } else {
            SelfUpdateResult.UpToDate(currentVersion)
        }
    }

    private companion object {
        const val RELEASE_OWNER = "YXBwbWFya2V0"
        const val RELEASE_REPO = "AppMarket"
        const val RELEASE_API = "https://api.github.com/repos/$RELEASE_OWNER/$RELEASE_REPO/releases/latest"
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
