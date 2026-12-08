package com.app.market.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.app.market.domain.model.market.AppDetail
import com.app.market.domain.model.market.isDownloadBlocked
import com.app.market.domain.model.market.isReservation

/**
 * 详情页的「智慧简要」。
 *
 * 完全离线、纯规则：不依赖大模型、不点开才生成，进入详情页立刻就有。
 * 目标是用三行讲清「这是什么 / 该不该装 / 注意什么」，替代堆砌的营销文案。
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
    val label: String,
    val audience: String,
)

private val categoryProfiles = listOf(
    CategoryProfile(
        keywords = listOf("游戏", "网游", "手游", "休闲", "益智", "角色扮演", "策略", "棋牌"),
        label = "游戏",
        audience = "想找游戏打发时间的人",
    ),
    CategoryProfile(
        keywords = listOf("视频", "影音", "影视", "播放", "音乐", "音频", "直播", "K歌"),
        label = "影音播放",
        audience = "看剧、听歌、刷视频的人",
    ),
    CategoryProfile(
        keywords = listOf("社交", "聊天", "通讯", "交友", "社区", "论坛", "微博"),
        label = "社交聊天",
        audience = "需要日常沟通和社交的人",
    ),
    CategoryProfile(
        keywords = listOf("购物", "电商", "商城", "优惠", "团购", "外卖", "生鲜"),
        label = "购物",
        audience = "经常网购、比价的人",
    ),
    CategoryProfile(
        keywords = listOf("金融", "银行", "支付", "理财", "证券", "股票", "基金", "保险", "记账"),
        label = "金融理财",
        audience = "需要管钱、查账、投资的人",
    ),
    CategoryProfile(
        keywords = listOf("教育", "学习", "课程", "题库", "单词", "字典", "翻译", "考试", "阅读"),
        label = "学习教育",
        audience = "学生、备考或自学的人",
    ),
    CategoryProfile(
        keywords = listOf("摄影", "相机", "拍照", "修图", "图片", "美颜", "剪辑", "录屏"),
        label = "摄影图像",
        audience = "爱拍照、做图、剪视频的人",
    ),
    CategoryProfile(
        keywords = listOf("办公", "效率", "笔记", "文档", "表格", "日程", "邮箱", "扫描", "待办"),
        label = "办公效率",
        audience = "需要处理文档、安排工作的人",
    ),
    CategoryProfile(
        keywords = listOf("出行", "地图", "导航", "打车", "公交", "地铁", "机票", "酒店", "旅游"),
        label = "出行导航",
        audience = "通勤、出差、旅游的人",
    ),
    CategoryProfile(
        keywords = listOf("新闻", "资讯", "头条", "阅读", "小说", "漫画", "书"),
        label = "资讯阅读",
        audience = "爱看新闻、小说、漫画的人",
    ),
    CategoryProfile(
        keywords = listOf("健康", "医疗", "运动", "健身", "睡眠", "经期", "挂号", "问诊"),
        label = "健康医疗",
        audience = "关注身体健康、运动记录的人",
    ),
    CategoryProfile(
        keywords = listOf("工具", "系统", "清理", "加速", "文件", "输入法", "浏览器", "安全", "杀毒", "WiFi", "网络"),
        label = "系统工具",
        audience = "需要清理、管理手机或上网的人",
    ),
    CategoryProfile(
        keywords = listOf("儿童", "母婴", "育儿", "早教"),
        label = "母婴儿童",
        audience = "带孩子的家长",
    ),
)

private val fallbackProfile = CategoryProfile(
    keywords = emptyList(),
    label = "应用",
    audience = "有对应使用场景的人",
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

private fun ratingPhrase(score: Double, commentCount: Long): String = when {
    score <= 0.0 -> "目前暂无用户评分"
    score >= 4.5 -> "评分 ${formatRatingValue(score)}，口碑很好"
    score >= 4.0 -> "评分 ${formatRatingValue(score)}，评价不错"
    score >= 3.0 -> "评分 ${formatRatingValue(score)}，评价一般"
    else -> "评分仅 ${formatRatingValue(score)}，口碑偏低"
}.let { phrase ->
    if (commentCount > 0) "$phrase（${formatCount(commentCount)} 条评价）" else phrase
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
    return remember(detail, name, sourceLabel) { buildSmartBrief(detail, name, sourceLabel) }
}

fun buildSmartBrief(
    detail: AppDetail,
    name: String,
    sourceLabel: String,
): SmartBrief {
    val app = detail.app
    val profile = resolveProfile(detail)

    val publisher = app.publisherName.trim()
    val sizeText = formatSize(app.apkSize).ifBlank { "未知" }
    val versionText = app.versionName.takeIf { it.isNotBlank() }?.let { "v$it" }

    val headline = buildString {
        append("「")
        append(name)
        append("」是一款")
        append(profile.label)
        append("类应用")
        if (publisher.isNotBlank()) {
            append("，由 ")
            append(publisher)
            append(" 提供")
        }
        append("。")
        append(ratingPhrase(app.ratingScore, detail.commentCount))
        append("，安装包 ")
        append(sizeText)
        if (versionText != null) {
            append("，当前版本 ")
            append(versionText)
        }
        append("。")
    }

    val downloadsText = detail.downloadCount.takeIf { it > 0 }?.let { "，累计下载 ${formatCount(it)}" }.orEmpty()
    val ageText = detail.ageClassification.trim()
        .takeIf { it.isNotBlank() && it != "3+" && it != "3＋" && it != "0+" }
        ?.let { "，适龄提示 $it" }
        .orEmpty()
    val audience = "适合" + profile.audience + downloadsText + ageText + "。"

    val cautions = buildList {
        if (app.isDownloadBlocked()) add("当前不可下载：${app.downloadBlockReason}")
        if (app.isReservation()) add("仍是预约状态，尚未正式上线")
        if (app.apkSize >= 150L * 1024 * 1024) add("体积较大，建议在 Wi-Fi 下安装")
        if (app.ratingScore in 0.0..2.9) add("评分偏低，装前先看最新评论")
        if (detail.updateTime > 0L && isStale(detail.updateTime)) add("距上次更新已超过一年，可能缺少维护")
        if (app.versionCode <= 0L) add("暂无可用版本信息")
        if (app.isSystemApp) add("属于系统应用，覆盖安装有风险")
        add("数据来自${sourceLabel}应用源，非应用官方商店")
    }
    val caution = cautions.joinToString("；") + "。"

    return SmartBrief(headline = headline, audience = audience, caution = caution)
}

/** 超过一年未更新。 */
@OptIn(kotlin.time.ExperimentalTime::class)
private fun isStale(updateTimeMillis: Long): Boolean {
    val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
    return now - updateTimeMillis > 365L * 24 * 60 * 60 * 1000
}
