package com.app.market.domain.model.opensource

/**
 * GitHub 上的开源安卓应用。
 *
 * 这个模型不进入 [com.app.market.domain.model.market.AppSource] 体系：
 * GitHub 没有「商店接口」，只能按仓库 + Release 资产取 APK，属于独立专区。
 */
data class OpenSourceApp(
    /** owner/name */
    val repo: String,
    val name: String,
    val summary: String,
    /** 分类标签：工具 / 影音 / 社交 / 开发 / 系统 / 阅读 / 游戏 */
    val category: String,
    val iconUrl: String,
    val stars: Long = 0,
    /** 预期包名；未知时为空，下载时用 repo 生成占位键 */
    val packageName: String = "",
    val versionName: String = "",
    val apkUrl: String = "",
    val apkSize: Long = 0L,
    val releaseNotes: String = "",
    val homepage: String = "",
    val featured: Boolean = false,
    /** 读取 Release 失败时的原因（限流/网络），非空表示当前拿不到安装包信息 */
    val releaseError: String = "",
) {
    /** 下载、状态键用的稳定标识：有包名用包名，没有就用仓库名生成。 */
    val downloadKey: String
        get() = packageName.ifBlank { "github." + repo.replace('/', '.') }
}

/** 精选清单里的一条，运行时才会去拉最新 Release。 */
data class OpenSourceSeed(
    val repo: String,
    val name: String,
    val summary: String,
    val category: String,
    val packageName: String = "",
    val iconUrlOverride: String = "",
)
