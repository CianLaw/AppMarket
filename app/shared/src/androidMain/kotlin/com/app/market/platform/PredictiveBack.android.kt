package com.app.market.platform

import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay

@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
actual fun isPredictiveBackSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE

@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
actual fun isBlurSettingSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

@Composable
actual fun ApplyPredictiveBackPreference(enabled: Boolean) {
    if (!isPredictiveBackSupported()) return
    val context = LocalContext.current
    val activity = context.findActivity()
    // 冷启动只写标志，不重建——否则每次进应用都多闪一下。
    val applied = remember { mutableStateOf(enabled) }
    LaunchedEffect(enabled) {
        if (enabled == applied.value) return@LaunchedEffect
        // 用户在设置里切换：先让开关动画播完，再写标志 + 重建。
        // 系统只在 Activity 创建时读这个标志，不重建的话开关等于没作用（这就是"摆设"的由来）。
        delay(450)
        setEnableOnBackInvokedCallback(context.applicationContext.applicationInfo, enabled)
        applied.value = enabled
        activity?.recreate()
    }
}

private fun setEnableOnBackInvokedCallback(applicationInfo: ApplicationInfo, enabled: Boolean) {
    runCatching {
        val method = ApplicationInfo::class.java.getDeclaredMethod(
            "setEnableOnBackInvokedCallback",
            Boolean::class.javaPrimitiveType,
        )
        method.isAccessible = true
        method.invoke(applicationInfo, enabled)
    }
}



private tailrec fun Context.findActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}
