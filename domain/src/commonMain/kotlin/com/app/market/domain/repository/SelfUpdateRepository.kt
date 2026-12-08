package com.app.market.domain.repository

import com.app.market.domain.model.update.SelfUpdateResult

/** 检查应用自身是否有新版本。 */
interface SelfUpdateRepository {
    /** [currentVersion] 来自生成代码里的 VERSION_NAME。 */
    suspend fun checkLatest(currentVersion: String): SelfUpdateResult
}
