package com.app.market.platform

interface UiPlatform {
    val packageInstallationSupported: Boolean
    fun showToast(message: String)
    fun openAppSettings(): Boolean
    fun openUnknownSourcesSettings(): Boolean
    fun openInOtherAppStore(packageName: String): Boolean = false
    fun requestInstalledAppsPermission(onResult: (Boolean) -> Unit): Boolean
    fun requestPostNotificationsPermission(onResult: () -> Unit): Boolean
    suspend fun saveImageToPictures(url: String, fileName: String): ImageSaveResult

    /** 调起系统卸载确认。桌面等不支持的环境返回 false。 */
    fun uninstallApp(packageName: String): Boolean = false

    /** 调起系统分享面板。桌面等不支持的环境返回 false。 */
    fun shareText(text: String, subject: String = ""): Boolean = false
}
