package com.app.market.domain.model.library

import com.app.market.domain.model.market.AppSource
import com.app.market.domain.model.market.MarketAppInfo

/**
 * 收藏与浏览记录里保存的应用快照。
 *
 * 只保留列表展示需要的字段，避免离线/换源后列表空白。
 */
data class AppRef(
    val packageName: String,
    val displayName: String,
    val publisherName: String = "",
    val icon: String = "",
    val versionName: String = "",
    val apkSize: Long = 0L,
    val ratingScore: Double = 0.0,
    val source: AppSource = AppSource.XIAOMI,
    /** 收藏/浏览时间戳（毫秒），用于排序 */
    val stamp: Long = 0L,
)

fun MarketAppInfo.toAppRef(stamp: Long): AppRef = AppRef(
    packageName = packageName,
    displayName = displayName,
    publisherName = publisherName,
    icon = icon,
    versionName = versionName,
    apkSize = apkSize,
    ratingScore = ratingScore,
    source = source,
    stamp = stamp,
)
