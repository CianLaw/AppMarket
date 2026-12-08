package com.app.market.domain.model.opensource

import com.app.market.domain.model.error.AppFailureCode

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
    /** 英文简介；空串表示只有中文（搜索结果里 GitHub 的描述本身就是英文，会填在 summary 里）。 */
    val summaryEn: String = "",
    /** 分类键：tools / media / reading / system / social / maps / dev（不存中文，界面自己翻译） */
    val category: String,
    val iconUrl: String,
    val stars: Long = 0,
    /** 主语言（GitHub 的 language 字段），用于列表副标题。 */
    val language: String = "",
    /** 预期包名；未知时为空，下载时用 repo 生成占位键 */
    val packageName: String = "",
    val versionName: String = "",
    val apkUrl: String = "",
    val apkSize: Long = 0L,
    val releaseNotes: String = "",
    val homepage: String = "",
    val featured: Boolean = false,
    /** 读取 Release 失败的可翻译原因；非空表示当前拿不到安装包信息 */
    val releaseError: AppFailureCode? = null,
) {
    /** 下载、状态键用的稳定标识：有包名用包名，没有就用仓库名生成。 */
    val downloadKey: String
        get() = packageName.ifBlank { "github." + repo.replace('/', '.') }
}

/** 分类浏览的一页结果（GitHub 搜索最多只能翻到 1000 条）。 */
data class OpenSourceBrowsePage(
    val items: List<OpenSourceApp>,
    val hasMore: Boolean,
    val total: Long = 0L,
)

/** 精选清单里的一条，运行时才会去拉最新 Release。 */
data class OpenSourceSeed(
    val repo: String,
    val name: String,
    val summary: String,
    val summaryEn: String,
    val category: String,
    val packageName: String = "",
    val iconUrlOverride: String = "",
)
