package com.app.market.domain.model.account

/** GitHub 账号（登录后仅用于展示与后续同步收藏）。 */
data class GithubAccount(
    val login: String,
    val name: String = "",
    val avatarUrl: String = "",
    /** true=用 Personal Access Token 校验过的真实账号，false=仅本地填写的昵称。 */
    val verified: Boolean = false,
)
