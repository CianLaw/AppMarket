package com.app.market.domain.repository

import com.app.market.domain.model.wallpaper.Wallpaper
import com.app.market.domain.model.wallpaper.WallpaperGenre

/** 壁纸图库。只负责取列表，保存/设为壁纸走平台层。 */
interface WallpaperRepository {
    /** 取第 [page] 页（从 1 开始）；返回空表示没有更多。 */
    suspend fun page(page: Int, genre: WallpaperGenre = WallpaperGenre.PHOTO): List<Wallpaper>
}
