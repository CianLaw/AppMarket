package com.app.market.domain.repository

import com.app.market.domain.model.installer.InstallerMode

/** Persisted installer settings and availability of platform-dependent installer options. */
interface InstallerPreferencesRepository {
    suspend fun mode(): InstallerMode
    suspend fun setMode(mode: InstallerMode)
    suspend fun thirdPartyInstallerPackage(): String
    suspend fun setThirdPartyInstallerPackage(packageName: String)
    suspend fun saveToDownloads(): Boolean
    suspend fun setSaveToDownloads(enabled: Boolean)
    fun userActionNotRequiredConfigurable(): Boolean
    suspend fun userActionNotRequiredEnabled(): Boolean
    suspend fun setUserActionNotRequiredEnabled(enabled: Boolean)
    fun deltaUpdateSupported(): Boolean
    suspend fun deltaUpdateEnabled(): Boolean
    suspend fun setDeltaUpdateEnabled(enabled: Boolean)

    /** 增量回退全量时弹提示，用于暴露尚未实现的补丁格式分支。 */
    suspend fun deltaFallbackNoticeEnabled(): Boolean
    suspend fun setDeltaFallbackNoticeEnabled(enabled: Boolean)

    /** 设备支持焦点通知（OS2）或超级岛（OS3），控制开关显隐。 */
    fun focusNotificationSupported(): Boolean

    /** 设备为超级岛（OS3 带岛胶囊）模式，控制开关的标题措辞。 */
    fun xiaomiIslandSupported(): Boolean
    suspend fun xiaomiIslandOptimizationEnabled(): Boolean
    suspend fun setXiaomiIslandOptimizationEnabled(enabled: Boolean)

    /** ColorOS 流体云（Android 16 实况通知）是否可用；桌面等环境返回 false。 */
    fun fluidCloudSupported(): Boolean = false

    /** 下载进度是否上流体云。默认开，用户可在设置里关掉。 */
    suspend fun fluidCloudEnabled(): Boolean = true
    suspend fun setFluidCloudEnabled(enabled: Boolean) = Unit
}
