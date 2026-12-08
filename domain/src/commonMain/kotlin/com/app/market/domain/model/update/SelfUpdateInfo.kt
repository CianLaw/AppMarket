package com.app.market.domain.model.update

import com.app.market.domain.model.error.AppFailureCode

/**
 * 应用自身的版本更新信息（不是被管理的第三方应用）。
 *
 * 只做「有没有新版 / 新版装在哪」，是否真的下载安装由界面那一层决定：
 * 自己设了更新源才走应用内下载，没设就只提示，不会偷偷给自己换包。
 */
data class SelfUpdateInfo(
    val versionName: String,
    val releaseUrl: String,
    val notes: String = "",
    /** Release 里挂着的 APK 直链；为空表示这次发布没传安装包，只能去发布页手动下。 */
    val apkUrl: String = "",
    val apkSize: Long = 0L,
)

sealed interface SelfUpdateResult {
    /** 当前已是最新。 */
    data class UpToDate(val currentVersion: String) : SelfUpdateResult

    /** 有可用更新。 */
    data class Available(val info: SelfUpdateInfo) : SelfUpdateResult

    /**
     * 检查失败。[code] 用于界面翻译，[message] 只留给日志；
     * 界面优先按 code 取文案，取不到才退回 message。
     */
    data class Failed(
        val message: String,
        val code: AppFailureCode = AppFailureCode.UNKNOWN,
    ) : SelfUpdateResult
}
