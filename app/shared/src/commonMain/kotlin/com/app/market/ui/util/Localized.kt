package com.app.market.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.intl.Locale
import com.app.market.domain.model.error.AppFailureCode
import com.app.market.domain.model.opensource.OpenSourceApp
import com.app.market.resources.Res
import com.app.market.resources.error_bad_response
import com.app.market.resources.error_network
import com.app.market.resources.error_no_release
import com.app.market.resources.error_not_configured
import com.app.market.resources.error_rate_limit
import com.app.market.resources.error_unknown
import com.app.market.resources.opensource_cat_ai
import com.app.market.resources.opensource_cat_apps
import com.app.market.resources.opensource_cat_desktop
import com.app.market.resources.opensource_cat_dev
import com.app.market.resources.opensource_cat_game
import com.app.market.resources.opensource_cat_maps
import com.app.market.resources.opensource_cat_media
import com.app.market.resources.opensource_cat_reading
import com.app.market.resources.opensource_cat_security
import com.app.market.resources.opensource_cat_social
import com.app.market.resources.opensource_cat_system
import com.app.market.resources.opensource_cat_tools
import org.jetbrains.compose.resources.stringResource

/** 当前界面语言是否是中文（ViewModel 等非 Composable 场景也能用）。 */
fun localeIsChinese(): Boolean = Locale.current.language.startsWith("zh")

/** 当前界面语言是否是中文（用于选中英双份的数据文案）。 */
@Composable
fun isChineseUi(): Boolean = localeIsChinese()

/** 数据层只给错误码，这里翻译成当前语言。 */
@Composable
fun appFailureText(code: AppFailureCode?): String = when (code) {
    AppFailureCode.RATE_LIMIT -> stringResource(Res.string.error_rate_limit)
    AppFailureCode.NO_RELEASE -> stringResource(Res.string.error_no_release)
    AppFailureCode.NETWORK -> stringResource(Res.string.error_network)
    AppFailureCode.BAD_RESPONSE -> stringResource(Res.string.error_bad_response)
    AppFailureCode.NOT_CONFIGURED -> stringResource(Res.string.error_not_configured)
    AppFailureCode.UNKNOWN, null -> stringResource(Res.string.error_unknown)
}

/** 开源专区的分类键 -> 当前语言标签。 */
@Composable
fun openSourceCategoryLabel(key: String): String = when (key) {
    "apps" -> stringResource(Res.string.opensource_cat_apps)
    "game" -> stringResource(Res.string.opensource_cat_game)
    "security" -> stringResource(Res.string.opensource_cat_security)
    "ai" -> stringResource(Res.string.opensource_cat_ai)
    "desktop" -> stringResource(Res.string.opensource_cat_desktop)
    "tools" -> stringResource(Res.string.opensource_cat_tools)
    "media" -> stringResource(Res.string.opensource_cat_media)
    "reading" -> stringResource(Res.string.opensource_cat_reading)
    "system" -> stringResource(Res.string.opensource_cat_system)
    "social" -> stringResource(Res.string.opensource_cat_social)
    "maps" -> stringResource(Res.string.opensource_cat_maps)
    "dev" -> stringResource(Res.string.opensource_cat_dev)
    else -> key
}

/** 中英双份简介：英文界面优先取英文，缺了才回落中文。 */
@Composable
fun openSourceSummary(app: OpenSourceApp): String =
    if (!isChineseUi() && app.summaryEn.isNotBlank()) app.summaryEn else app.summary

private val ageRatingRegex = Regex("年满(\\d+)周岁")

/** 应用源返回的适龄文案（如「年满12周岁」）在英文界面归一化成「12+」。 */
fun ageRatingText(raw: String): String {
    val text = raw.trim()
    if (text.isBlank()) return text
    if (localeIsChinese()) return text
    val match = ageRatingRegex.find(text)
    return match?.let { it.groupValues[1] + "+" } ?: text
}
