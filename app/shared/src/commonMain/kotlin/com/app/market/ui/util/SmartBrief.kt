package com.app.market.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.app.market.domain.model.market.AppDetail
import com.app.market.domain.model.market.isDownloadBlocked
import com.app.market.domain.model.market.isReservation
import com.app.market.resources.Res
import com.app.market.resources.format_unknown
import org.jetbrains.compose.resources.stringResource

/**
 * 详情页的「智慧简要」。
 *
 * 完全离线、纯规则：不依赖大模型、不点开才生成，进入详情页立刻就有。
 * 目标是用三行讲清「这是什么 / 该不该装 / 注意什么」，替代堆砌的营销文案。
 * 中英各一套句子，跟随界面语言切换。
 */
data class SmartBrief(
    /** 这是什么 */
    val headline: String,
    /** 该不该装 */
    val audience: String,
    /** 注意什么 */
    val caution: String,
)

private data class CategoryProfile(
    val keywords: List<String>,
    val zhLabel: String,
    val enLabel: String,
    val zhAudience: String,
    val enAudience: String,
)

private val categoryProfiles = listOf(
    CategoryProfile(
        keywords = listOf("游戏", "网游", "手游", "休闲", "益智", "角色扮演", "策略", "棋牌", "game"),
        zhLabel = "游戏",
        enLabel = "game",
        zhAudience = "想找游戏打发时间的人",
        enAudience = "anyone looking for a game to kill time",
    ),
    CategoryProfile(
        keywords = listOf("视频", "影音", "影视", "播放", "音乐", "音频", "直播", "K歌", "video", "music", "player"),
        zhLabel = "影音播放",
        enLabel = "video and audio",
        zhAudience = "看剧、听歌、刷视频的人",
        enAudience = "people who stream shows, music and clips",
    ),
    CategoryProfile(
        keywords = listOf("社交", "聊天", "通讯", "交友", "社区", "论坛", "微博", "chat", "social"),
        zhLabel = "社交聊天",
        enLabel = "social",
        zhAudience = "需要日常沟通和社交的人",
        enAudience = "people who need daily messaging and social feeds",
    ),
    CategoryProfile(
        keywords = listOf("购物", "电商", "商城", "优惠", "团购", "外卖", "生鲜", "shop", "store"),
        zhLabel = "购物",
        enLabel = "shopping",
        zhAudience = "经常网购、比价的人",
        enAudience = "frequent online shoppers who compare prices",
    ),
    CategoryProfile(
        keywords = listOf("金融", "银行", "支付", "理财", "证券", "股票", "基金", "保险", "记账", "bank", "finance"),
        zhLabel = "金融理财",
        enLabel = "finance",
        zhAudience = "需要管钱、查账、投资的人",
        enAudience = "people tracking accounts, payments or investments",
    ),
    CategoryProfile(
        keywords = listOf("教育", "学习", "课程", "题库", "单词", "字典", "翻译", "考试", "阅读", "learn", "study"),
        zhLabel = "学习教育",
        enLabel = "learning",
        zhAudience = "学生、备考或自学的人",
        enAudience = "students and self-learners",
    ),
    CategoryProfile(
        keywords = listOf("摄影", "相机", "拍照", "修图", "图片", "美颜", "剪辑", "录屏", "camera", "photo", "edit"),
        zhLabel = "摄影图像",
        enLabel = "photo and video editing",
        zhAudience = "爱拍照、做图、剪视频的人",
        enAudience = "people shooting photos and cutting clips",
    ),
    CategoryProfile(
        keywords = listOf("办公", "效率", "笔记", "文档", "表格", "日程", "邮箱", "扫描", "待办", "office", "note", "mail"),
        zhLabel = "办公效率",
        enLabel = "productivity",
        zhAudience = "需要处理文档、安排工作的人",
        enAudience = "people handling documents and schedules",
    ),
    CategoryProfile(
        keywords = listOf("出行", "地图", "导航", "打车", "公交", "地铁", "机票", "酒店", "旅游", "map", "travel"),
        zhLabel = "出行导航",
        enLabel = "maps and travel",
        zhAudience = "通勤、出差、旅游的人",
        enAudience = "commuters, travellers and drivers",
    ),
    CategoryProfile(
        keywords = listOf("新闻", "资讯", "头条", "阅读", "小说", "漫画", "书", "news", "reader", "book"),
        zhLabel = "资讯阅读",
        enLabel = "news and reading",
        zhAudience = "爱看新闻、小说、漫画的人",
        enAudience = "people who read news, novels or comics",
    ),
    CategoryProfile(
        keywords = listOf("健康", "医疗", "运动", "健身", "睡眠", "经期", "挂号", "问诊", "health", "fitness"),
        zhLabel = "健康医疗",
        enLabel = "health and fitness",
        zhAudience = "关注身体健康、运动记录的人",
        enAudience = "people tracking health and workouts",
    ),
    CategoryProfile(
        keywords = listOf("工具", "系统", "清理", "加速", "文件", "输入法", "浏览器", "安全", "杀毒", "WiFi", "网络", "tool", "file"),
        zhLabel = "系统工具",
        enLabel = "system utility",
        zhAudience = "需要清理、管理手机或上网的人",
        enAudience = "people cleaning up or managing their phone",
    ),
    CategoryProfile(
        keywords = listOf("儿童", "母婴", "育儿", "早教", "kids", "baby"),
        zhLabel = "母婴儿童",
        enLabel = "kids and parenting",
        zhAudience = "带孩子的家长",
        enAudience = "parents with young children",
    ),
)

private val fallbackProfile = CategoryProfile(
    keywords = emptyList(),
    zhLabel = "应用",
    enLabel = "app",
    zhAudience = "有对应使用场景的人",
    enAudience = "anyone who needs this kind of app",
)

/** 从分类名和应用名里推断品类，取第一个命中的规则。 */
private fun resolveProfile(detail: AppDetail): CategoryProfile {
    val haystack = buildString {
        append(detail.category)
        append(' ')
        append(detail.app.displayName)
        append(' ')
        append(detail.app.type)
    }
    return categoryProfiles.firstOrNull { profile ->
        profile.keywords.any { keyword -> haystack.contains(keyword, ignoreCase = true) }
    } ?: fallbackProfile
}

/**
 * 各商店评分口径不一致：小米/OPPO 这类给 10 分制，豌豆荚给 5 分制。
 * 不归一化就会出现「6.3 分 → 口碑很好」这种自相矛盾的摘要。
 */
private fun normalizeRating(score: Double): Double = if (score > 5.0) score / 2.0 else score

private fun ratingPhraseZh(rawScore: Double, commentCount: Long): String {
    val score = normalizeRating(rawScore)
    return when {
        score <= 0.0 -> "目前暂无用户评分"
        score >= 4.5 -> "评分 ${formatRatingValue(score)}，口碑很好"
        score >= 4.0 -> "评分 ${formatRatingValue(score)}，评价不错"
        score >= 3.0 -> "评分 ${formatRatingValue(score)}，评价一般"
        else -> "评分仅 ${formatRatingValue(score)}，口碑偏低"
    }.let { phrase ->
        if (commentCount > 0) "$phrase（${formatCount(commentCount)} 条评价）" else phrase
    }
}

private fun ratingPhraseEn(rawScore: Double, commentCount: Long): String {
    val score = normalizeRating(rawScore)
    return when {
        score <= 0.0 -> "no user rating yet"
        score >= 4.5 -> "rated ${formatRatingValue(score)}, well received"
        score >= 4.0 -> "rated ${formatRatingValue(score)}, decent reviews"
        score >= 3.0 -> "rated ${formatRatingValue(score)}, average reviews"
        else -> "rated only ${formatRatingValue(score)}, weak reviews"
    }.let { phrase ->
        if (commentCount > 0) "$phrase (${formatCount(commentCount)} reviews)" else phrase
    }
}

private fun formatRatingValue(score: Double): String {
    val rounded = (score * 10).toLong()
    val intPart = rounded / 10
    val decimal = rounded % 10
    return "$intPart.$decimal"
}

/** 组合界面可用的智慧简要：应用名与来源名需要走 stringResource，故在这一层取好再算。 */
@Composable
fun rememberSmartBrief(detail: AppDetail): SmartBrief {
    val name = appDisplayName(detail.app.displayName, detail.app.source).ifBlank { detail.app.packageName }
    val sourceLabel = appSourceLabel(detail.app.source)
    val english = !isChineseUi()
    val unknown = stringResource(Res.string.format_unknown)
    return remember(detail, name, sourceLabel, english, unknown) {
        buildSmartBrief(detail, name, sourceLabel, english, unknown)
    }
}

fun buildSmartBrief(
    detail: AppDetail,
    name: String,
    sourceLabel: String,
    english: Boolean = false,
    unknownText: String = "Unknown",
): SmartBrief {
    val app = detail.app
    val profile = resolveProfile(detail)

    val publisher = app.publisherName.trim()
    val sizeText = formatSize(app.apkSize).ifBlank { unknownText }
    val versionText = app.versionName.takeIf { it.isNotBlank() }?.let { "v$it" }

    return if (english) {
        val headline = buildString {
            append("\"")
            append(name)
            append("\" is a ")
            append(detail.category.ifBlank { profile.enLabel })
            append(" app")
            if (publisher.isNotBlank()) {
                append(" from ")
                append(publisher)
            }
            append(". ")
            append(ratingPhraseEn(app.ratingScore, detail.commentCount))
            append(", ")
            append(sizeText)
            append(" package")
            if (versionText != null) {
                append(", currently ")
                append(versionText)
            }
            append(".")
        }
        val downloadsText = detail.downloadCount.takeIf { it > 0 }
            ?.let { ", ${formatCount(it)} downloads so far" }
            .orEmpty()
        val ageText = ageRatingText(detail.ageClassification)
            .takeIf { it.isNotBlank() && it != "3+" && it != "3＋" && it != "0+" }
            ?.let { ", rated $it" }
            .orEmpty()
        val audience = "Made for people who need " + detail.category.ifBlank { profile.enLabel } +
            " apps" + downloadsText + ageText + "."

        val cautions = buildList {
            if (app.isDownloadBlocked()) add("not downloadable right now: ${app.downloadBlockReason}")
            if (app.isReservation()) add("still a reservation, not publicly released")
            if (app.apkSize >= 150L * 1024 * 1024) add("large download, use Wi-Fi to install")
            if (normalizeRating(app.ratingScore) in 0.0..2.9) add("low rating — read the latest reviews first")
            if (detail.updateTime > 0L && isStale(detail.updateTime)) add("no update for over a year, may be unmaintained")
            if (app.versionCode <= 0L) add("no installable version available")
            if (app.isSystemApp) add("a system app — overwriting it carries risk")
            add("data comes from the $sourceLabel source, not the official store")
        }
        SmartBrief(
            headline = headline,
            audience = audience,
            caution = cautions.joinToString("; ") + ".",
        )
    } else {
        val headline = buildString {
            append("「")
            append(name)
            append("」是一款")
            append(detail.category.ifBlank { profile.zhLabel })
            append("应用")
            if (publisher.isNotBlank()) {
                append("，由 ")
                append(publisher)
                append(" 提供")
            }
            append("。")
            append(ratingPhraseZh(app.ratingScore, detail.commentCount))
            append("，安装包 ")
            append(sizeText)
            if (versionText != null) {
                append("，当前版本 ")
                append(versionText)
            }
            append("。")
        }

        val downloadsText = detail.downloadCount.takeIf { it > 0 }?.let { "，累计下载 ${formatCount(it)}" }.orEmpty()
        val ageText = ageRatingText(detail.ageClassification)
            .takeIf { it.isNotBlank() && it != "3+" && it != "3＋" && it != "0+" }
            ?.let { "，适龄提示 $it" }
            .orEmpty()
        val audience = "适合需要" + detail.category.ifBlank { profile.zhLabel } + "的人" + downloadsText + ageText + "。"

        val cautions = buildList {
            if (app.isDownloadBlocked()) add("当前不可下载：${app.downloadBlockReason}")
            if (app.isReservation()) add("仍是预约状态，尚未正式上线")
            if (app.apkSize >= 150L * 1024 * 1024) add("体积较大，建议在 Wi-Fi 下安装")
            if (normalizeRating(app.ratingScore) in 0.0..2.9) add("评分偏低，装前先看最新评论")
            if (detail.updateTime > 0L && isStale(detail.updateTime)) add("距上次更新已超过一年，可能缺少维护")
            if (app.versionCode <= 0L) add("暂无可用版本信息")
            if (app.isSystemApp) add("属于系统应用，覆盖安装有风险")
            add("数据来自${sourceLabel}应用源，非应用官方商店")
        }
        SmartBrief(
            headline = headline,
            audience = audience,
            caution = cautions.joinToString("；") + "。",
        )
    }
}

/** 超过一年未更新。 */
@OptIn(kotlin.time.ExperimentalTime::class)
private fun isStale(updateTimeMillis: Long): Boolean {
    val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
    return now - updateTimeMillis > 365L * 24 * 60 * 60 * 1000
}
