package com.app.market.data.remote.github

import com.app.market.data.local.PreferencesDataSource
import com.app.market.data.local.preferences.LibraryPreferenceKeys
import com.app.market.domain.model.account.GithubAccount
import com.app.market.domain.repository.GithubAccountRepository
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLPathPart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

/**
 * GitHub 账号：token 只存在本机偏好里，只用于拉取自己的公开资料。
 * 不上传到任何第三方服务器。
 */
internal class GithubAccountRepositoryImpl(
    private val preferences: PreferencesDataSource,
    private val json: Json,
    private val http: HttpClient,
) : GithubAccountRepository {

    private val _account = MutableStateFlow<GithubAccount?>(null)
    override val account: StateFlow<GithubAccount?> = _account.asStateFlow()

    override suspend fun current(): GithubAccount? = withContext(Dispatchers.Default) {
        readAccount().also { _account.value = it }
    }

    override suspend fun signInWithToken(token: String): Result<GithubAccount> =
        withContext(Dispatchers.Default) {
            val trimmed = token.trim()
            if (trimmed.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Token 不能为空"))
            }
            runCatching {
                val response = http.get("https://api.github.com/user") {
                    header(HttpHeaders.Authorization, "Bearer $trimmed")
                    header(HttpHeaders.Accept, "application/vnd.github+json")
                    header(HttpHeaders.UserAgent, "AppMarket")
                }
                if (response.status != HttpStatusCode.OK) {
                    error(
                        when (response.status.value) {
                            401 -> "Token 无效或已过期"
                            403 -> "请求被 GitHub 限流，请稍后再试"
                            else -> "GitHub 返回 ${response.status.value}"
                        }
                    )
                }
                val account = parseProfile(response.bodyAsText(), verified = true)
                    ?: error("未拿到账号信息")
                saveAccount(account, trimmed)
                account
            }
        }

    /**
     * 不填 Token 也能用：只要用户名存在，就去拉一次公开资料，
     * 保证「我的」页显示的是 GitHub 上真实的头像和昵称；失败则退回只用昵称。
     */
    override suspend fun signInLocally(username: String): GithubAccount =
        withContext(Dispatchers.Default) {
            val trimmed = username.trim()
            val remote = if (trimmed.isEmpty()) {
                null
            } else {
                runCatching {
                    val response = http.get("https://api.github.com/users/${trimmed.encodeURLPathPart()}") {
                        header(HttpHeaders.Accept, "application/vnd.github+json")
                        header(HttpHeaders.UserAgent, "AppMarket")
                    }
                    if (response.status == HttpStatusCode.OK) {
                        parseProfile(response.bodyAsText(), verified = false)
                    } else {
                        null
                    }
                }.getOrNull()
            }
            val login = remote?.login?.takeIf { it.isNotBlank() } ?: trimmed
            val account = GithubAccount(
                login = login,
                name = remote?.name.orEmpty(),
                // 头像地址不必走 API（API 未登录每小时只有 60 次，很容易被限流）。
                // github.com/<用户名>.png 是公开头像地址，直接能显示真实头像。
                avatarUrl = remote?.avatarUrl?.takeIf { it.isNotBlank() }
                    ?: publicAvatarUrl(login),
                verified = remote != null,
            )
            saveAccount(account, token = null)
            account
        }

    private fun publicAvatarUrl(login: String): String =
        if (login.isBlank()) "" else "https://github.com/${login.encodeURLPathPart()}.png?size=200"

    private fun parseProfile(body: String, verified: Boolean): GithubAccount? {
        val obj = json.parseToJsonElement(body) as? JsonObject ?: return null
        val login = obj.stringOrNull("login")?.takeIf { it.isNotBlank() } ?: return null
        return GithubAccount(
            login = login,
            name = obj.stringOrNull("name").orEmpty(),
            avatarUrl = obj.stringOrNull("avatar_url").orEmpty(),
            verified = verified,
        )
    }

    override suspend fun signOut() = withContext(Dispatchers.Default) {
        preferences.remove(LibraryPreferenceKeys.GithubUser)
        preferences.remove(LibraryPreferenceKeys.GithubToken)
        _account.value = null
    }

    private suspend fun saveAccount(account: GithubAccount, token: String?) {
        val payload = buildJsonObject {
            put("login", account.login)
            put("name", account.name)
            put("avatarUrl", account.avatarUrl)
            put("verified", account.verified)
        }
        preferences.put(LibraryPreferenceKeys.GithubUser, payload.toString())
        if (token != null) {
            preferences.put(LibraryPreferenceKeys.GithubToken, token)
        } else {
            preferences.remove(LibraryPreferenceKeys.GithubToken)
        }
        _account.value = account
    }

    private suspend fun readAccount(): GithubAccount? {
        val raw = preferences.read(LibraryPreferenceKeys.GithubUser)
            ?.takeIf { it.isNotBlank() } ?: return null
        val obj = runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull()
            ?: return null
        val login = obj.stringOrNull("login")?.takeIf { it.isNotBlank() } ?: return null
        return GithubAccount(
            login = login,
            name = obj.stringOrNull("name").orEmpty(),
            avatarUrl = obj.stringOrNull("avatarUrl").orEmpty(),
            verified = (obj["verified"] as? JsonPrimitive)?.contentOrNull == "true",
        )
    }

    private fun JsonObject.stringOrNull(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull
}
