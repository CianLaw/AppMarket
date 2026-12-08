package com.app.market.domain.repository

import com.app.market.domain.model.account.GithubAccount
import kotlinx.coroutines.flow.StateFlow

/**
 * GitHub 账号接入。
 *
 * 采用 Personal Access Token 而非 OAuth 跳转：客户端不需要内置 Client Secret，
 * 用户只需在 GitHub 设置里生成一个只读 token 粘贴进来即可。
 */
interface GithubAccountRepository {
    /** 当前账号；登录/退出后立即更新，界面直接收集即可，无需手动刷新。 */
    val account: StateFlow<GithubAccount?>

    suspend fun current(): GithubAccount?

    /** 用 token 校验并登录，失败时返回错误信息。 */
    suspend fun signInWithToken(token: String): Result<GithubAccount>

    /** 仅本地记住昵称（不联网、不校验）。 */
    suspend fun signInLocally(username: String): GithubAccount

    suspend fun signOut()
}
