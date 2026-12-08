package com.app.market.domain.repository

import com.app.market.domain.model.opensource.OpenSourceApp
import com.app.market.domain.model.opensource.OpenSourceBrowsePage

/**
 * GitHub 开源应用专区。
 *
 * 只做三件事：内置精选清单、按关键词搜仓库、把某个仓库解析成带 APK 下载地址的条目。
 * 不接入 AppSource，因此不会出现在「今日 / 更新 / 来源选择」里。
 */
interface OpenSourceRepository {

    /** 内置精选（离线可用，不含下载地址）。 */
    fun featured(): List<OpenSourceApp>

    /** GitHub 仓库搜索；失败时返回 Result.failure，message 已本地化。 */
    suspend fun search(keyword: String): Result<List<OpenSourceApp>>

    /** 拉某个仓库的最新 Release，填好 apkUrl / versionName / apkSize。 */
    suspend fun resolve(repo: String): Result<OpenSourceApp>

    /** 分类顺序（用于 UI 上的筛选 chip）。 */
    fun categories(): List<String>

    /** 可浏览的分类（GitHub 没有分类接口，这里每个 key 对应一条 topic 检索）。 */
    fun browseCategories(): List<String>

    /** 按分类浏览仓库；不按星数过滤，0 星仓库照样出现在结果里。 */
    suspend fun browse(category: String, page: Int = 1): Result<OpenSourceBrowsePage>
}
