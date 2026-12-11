package com.app.market.domain.model.wallpaper

/**
 * 一张壁纸。来源是 Unsplash 的公开图库（经 picsum 分发），
 * 授权允许免费使用，所以只展示作者名，不涉及付费或二次授权。
 */
/** 壁纸题材。图源决定能分哪几类，不硬编。 */
enum class WallpaperGenre {
    /** 摄影实拍（picsum / Unsplash）。 */
    PHOTO,

    /** 二次元插画（nekos.best，含画师信息）。 */
    ANIME,
}

data class Wallpaper(
    val id: String,
    val author: String,
    val width: Int,
    val height: Int,
    /** 列表用的缩略图。 */
    val thumbUrl: String,
    /** 原图，用于保存和设为壁纸。 */
    val fullUrl: String,
    val genre: WallpaperGenre = WallpaperGenre.PHOTO,
) {
    val isLandscape: Boolean get() = width >= height
    val resolutionLabel: String get() = "${width} × ${height}"
}
