package com.app.market.domain.model.update

/**
 * 应用自身的版本更新信息（不是被管理的第三方应用）。
 *
 * 只做「有没有新版 / 新版的发布页在哪」，真正的下载安装仍交给浏览器或应用商店，
 * 避免应用偷偷给自己换包。
 */
data class SelfUpdateInfo(
    val versionName: String,
    val releaseUrl: String,
    val notes: String = "",
)

sealed interface SelfUpdateResult {
    /** 当前已是最新。 */
    data class UpToDate(val currentVersion: String) : SelfUpdateResult

    /** 有可用更新。 */
    data class Available(val info: SelfUpdateInfo) : SelfUpdateResult

    /** 检查失败（网络、限流、尚未发布正式版等）。 */
    data class Failed(val message: String) : SelfUpdateResult
}
