package com.app.market.data.local.preferences

import com.app.market.data.local.StringPreferenceKey

/** 「我的」页面的本地数据键：收藏夹、浏览记录（均为 JSON 数组字符串）。 */
object LibraryPreferenceKeys {
    val Favorites = StringPreferenceKey("market_library", "favorites")
    val Browsing = StringPreferenceKey("market_library", "browsing")
    val GithubUser = StringPreferenceKey("market_library", "github_user")
    val GithubToken = StringPreferenceKey("market_library", "github_token")
}
