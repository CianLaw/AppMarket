package com.app.market.domain.repository

import com.app.market.domain.model.update.SelfUpdateResult

/** 检查应用自身是否有新版本。 */
interface SelfUpdateRepository {
    /** [currentVersion] 来自生成代码里的 VERSION_NAME。 */
    suspend fun checkLatest(currentVersion: String): SelfUpdateResult

    /** 当前配置的更新源，格式 `用户名/仓库名`；空串表示还没配。 */
    suspend fun updateSource(): String

    /** 写入更新源；传空串等于清空。 */
    suspend fun setUpdateSource(repo: String)
}
