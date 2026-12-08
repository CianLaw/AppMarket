package com.app.market.data.remote.github

import com.app.market.domain.model.opensource.OpenSourceApp
import com.app.market.domain.model.opensource.OpenSourceSeed
import com.app.market.domain.repository.OpenSourceRepository
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

/**
 * GitHub 开源应用专区。
 *
 * GitHub 不是应用商店，没有「分类接口」，也没有「按包名查更新」。
 * 所以这里只做两件事：
 *   1. 内置一批确认在 Release 里挂了 APK 的仓库（离线可看）；
 *   2. 关键词搜仓库，进详情时再解析 releases/latest 找 apk 资产。
 *
 * 未登录的 GitHub API 每小时只有 60 次请求，搜索 10 次/分钟，
 * 因此结果做了 10 分钟缓存，失败时把原因原样抛给界面。
 */
internal class OpenSourceRepositoryImpl(
    private val http: HttpClient,
    private val json: Json,
) : OpenSourceRepository {

    private val cache = mutableMapOf<String, Pair<kotlin.time.TimeMark, OpenSourceApp>>()

    override fun categories(): List<String> = CATEGORIES

    override fun featured(): List<OpenSourceApp> = SEEDS.map { seed ->
        OpenSourceApp(
            repo = seed.repo,
            name = seed.name,
            summary = seed.summary,
            category = seed.category,
            iconUrl = seed.iconUrlOverride.ifBlank { ownerAvatar(seed.repo) },
            packageName = seed.packageName,
            homepage = "https://github.com/${seed.repo}",
            featured = true,
        )
    }

    override suspend fun search(keyword: String): Result<List<OpenSourceApp>> =
        withContext(Dispatchers.Default) {
            val query = keyword.trim()
            if (query.isBlank()) return@withContext Result.success(emptyList())
            runCatching {
                val response = http.get(
                    "$API_BASE/search/repositories?q=${query.encodeURLParameter()}&sort=stars&order=desc&per_page=20"
                ) {
                    githubHeaders()
                }
                when (response.status) {
                    HttpStatusCode.OK -> parseSearch(response.bodyAsText())
                    HttpStatusCode.Forbidden, HttpStatusCode.TooManyRequests ->
                        error("GitHub 接口限流了（未登录每小时 60 次），过一会儿再搜")
                    else -> error("搜索失败（HTTP ${response.status.value}）")
                }
            }
        }

    override suspend fun resolve(repo: String): Result<OpenSourceApp> =
        withContext(Dispatchers.Default) {
            cache[repo]?.let { (mark, app) ->
                if (mark.elapsedNow() < CACHE_TTL) return@withContext Result.success(app)
            }
            val seed = SEEDS.firstOrNull { it.repo.equals(repo, ignoreCase = true) }
            // 先用不需要 token、也没有每小时 60 次限制的镜像接口，失败再退回官方 API。
            val mirrored = runCatching { fetchUnghRelease(repo, seed) }
            val resolved = mirrored.getOrNull() ?: runCatching { fetchGithubRelease(repo, seed) }
                .getOrElse { cause ->
                    val fallback = seed ?: throw cause
                    return@withContext Result.success(
                        featured().first { it.repo == fallback.repo }
                            .copy(releaseError = cause.message ?: "读取 Release 失败")
                    )
                }
            val withStars = if (mirrored.isSuccess && resolved.stars <= 0) {
                resolved.copy(stars = fetchUnghStars(repo))
            } else {
                resolved
            }
            cache[repo] = kotlin.time.TimeSource.Monotonic.markNow() to withStars
            Result.success(withStars)
        }

    /** ungh.cc 是对 GitHub 公开数据的只读镜像，无需鉴权，也不会按 IP 限流。 */
    private suspend fun fetchUnghRelease(repo: String, seed: OpenSourceSeed?): OpenSourceApp {
        val response = http.get("$UNGH_BASE/repos/$repo/releases/latest")
        if (response.status != HttpStatusCode.OK) {
            error("镜像接口没有返回 Release（HTTP ${response.status.value}）")
        }
        val root = json.parseToJsonElement(response.bodyAsText()) as? JsonObject
            ?: error("返回内容无法解析")
        val release = root["release"] as? JsonObject ?: error("这个仓库还没有发布 Release")
        val tag = release.str("tag").orEmpty()
            .removePrefix("v").removePrefix("V")
        val notes = release.str("markdown").orEmpty()
        val assets = release["assets"] as? JsonArray ?: JsonArray(emptyList())
        val apk = assets.mapNotNull { it as? JsonObject }.firstOrNull { asset ->
            val name = asset.str("downloadUrl").orEmpty().substringAfterLast('/')
            name.endsWith(".apk", ignoreCase = true) &&
                !name.contains("source", ignoreCase = true) &&
                !name.contains("debug", ignoreCase = true)
        }
        return OpenSourceApp(
            repo = repo,
            name = seed?.name ?: repo.substringAfter('/'),
            summary = seed?.summary ?: notes.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty(),
            category = seed?.category ?: "工具",
            iconUrl = ownerAvatar(repo),
            packageName = seed?.packageName.orEmpty(),
            versionName = tag,
            apkUrl = apk?.str("downloadUrl").orEmpty(),
            apkSize = apk?.get("size")?.let { (it as? JsonPrimitive)?.longOrNull } ?: 0L,
            releaseNotes = notes,
            homepage = "https://github.com/$repo/releases",
            featured = seed != null,
        )
    }

    /** 镜像接口顺手补个 star 数，失败就算了，不影响详情展示。 */
    private suspend fun fetchUnghStars(repo: String): Long = runCatching {
        val response = http.get("$UNGH_BASE/repos/$repo")
        if (response.status != HttpStatusCode.OK) return@runCatching 0L
        val root = json.parseToJsonElement(response.bodyAsText()) as? JsonObject
        val element = (root?.get("repo") as? JsonObject)?.get("stars") as? JsonPrimitive
        element?.longOrNull ?: 0L
    }.getOrDefault(0L)

    private suspend fun fetchGithubRelease(repo: String, seed: OpenSourceSeed?): OpenSourceApp {
        val response = http.get("$API_BASE/repos/$repo/releases/latest") { githubHeaders() }
        return when (response.status) {
            HttpStatusCode.OK -> parseRelease(response.bodyAsText(), repo, seed)
            HttpStatusCode.NotFound -> error("这个仓库还没有发布 Release")
            HttpStatusCode.Forbidden, HttpStatusCode.TooManyRequests ->
                error("GitHub 接口限流了，过一会儿再试")
            else -> error("读取 Release 失败（HTTP ${response.status.value}）")
        }
    }

    private fun parseSearch(body: String): List<OpenSourceApp> {
        val root = json.parseToJsonElement(body) as? JsonObject ?: error("返回内容无法解析")
        val items = root["items"] as? JsonArray ?: return emptyList()
        return items.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val fullName = obj.str("full_name") ?: return@mapNotNull null
            if (obj["archived"]?.let { (it as? JsonPrimitive)?.booleanOrNull } == true) return@mapNotNull null
            val owner = (obj["owner"] as? JsonObject)?.str("login").orEmpty()
            val seed = SEEDS.firstOrNull { it.repo.equals(fullName, ignoreCase = true) }
            OpenSourceApp(
                repo = fullName,
                name = seed?.name ?: obj.str("name").orEmpty().ifBlank { fullName.substringAfter('/') },
                summary = obj.str("description").orEmpty().ifBlank { "GitHub 开源项目" },
                category = seed?.category ?: guessCategory(obj.str("language").orEmpty(), fullName),
                iconUrl = ownerAvatar(fullName),
                stars = obj["stargazers_count"]?.let { (it as? JsonPrimitive)?.longOrNull } ?: 0L,
                packageName = seed?.packageName.orEmpty(),
                homepage = obj.str("html_url").orEmpty().ifBlank { "https://github.com/$fullName" },
                featured = false,
            )
        }
    }

    private fun parseRelease(body: String, repo: String, seed: OpenSourceSeed?): OpenSourceApp {
        val obj = json.parseToJsonElement(body) as? JsonObject ?: error("返回内容无法解析")
        val tag = obj.str("tag_name").orEmpty().removePrefix("v").removePrefix("V")
        val notes = obj.str("body").orEmpty()
        val assets: JsonArray = obj["assets"] as? JsonArray ?: JsonArray(emptyList())
        val apk = assets.mapNotNull { it as? JsonObject }
            .firstOrNull { asset ->
                val name = asset.str("name").orEmpty()
                name.endsWith(".apk", ignoreCase = true) &&
                    !name.contains("source", ignoreCase = true) &&
                    !name.contains("debug", ignoreCase = true)
            }
        val apkUrl = apk?.str("browser_download_url").orEmpty()
        val apkSize = apk?.get("size")?.let { (it as? JsonPrimitive)?.longOrNull } ?: 0L
        return OpenSourceApp(
            repo = repo,
            name = seed?.name ?: repo.substringAfter('/'),
            summary = seed?.summary ?: notes.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty(),
            category = seed?.category ?: "工具",
            iconUrl = ownerAvatar(repo),
            packageName = seed?.packageName.orEmpty(),
            versionName = tag,
            apkUrl = apkUrl,
            apkSize = apkSize,
            releaseNotes = notes,
            homepage = "https://github.com/$repo/releases",
            featured = seed != null,
        )
    }

    private fun guessCategory(language: String, repo: String): String = when {
        repo.contains("player", true) || repo.contains("music", true) -> "影音"
        repo.contains("reader", true) || repo.contains("book", true) -> "阅读"
        language.equals("Shell", true) || language.equals("C", true) -> "系统"
        else -> "工具"
    }

    private fun ownerAvatar(repo: String): String {
        val owner = repo.substringBefore('/')
        return "https://github.com/$owner.png?size=200"
    }

    private fun io.ktor.client.request.HttpRequestBuilder.githubHeaders() {
        header(HttpHeaders.Accept, "application/vnd.github+json")
        header(HttpHeaders.UserAgent, "AppMarket")
    }

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull

    private companion object {
        const val API_BASE = "https://api.github.com"
        const val UNGH_BASE = "https://ungh.cc"
        val CACHE_TTL = kotlin.time.Duration.parse("10m")
        val CATEGORIES = listOf("全部", "工具", "影音", "阅读", "系统", "社交", "地图", "开发")

        val SEEDS = listOf(
            OpenSourceSeed("TeamNewPipe/NewPipe", "NewPipe", "第三方 YouTube 前端，可后台播放、只下音频", "影音", "org.schabi.newpipe"),
            OpenSourceSeed("AntennaPod/AntennaPod", "AntennaPod", "播客订阅、下载与变速播放", "影音", "de.danoeh.antennapod"),
            OpenSourceSeed("videolan/vlc-android", "VLC", "全格式视频播放器，支持网络串流", "影音", "org.videolan.vlc"),
            OpenSourceSeed("mpv-android/mpv-android", "mpv", "轻量硬解播放器，支持高级渲染", "影音", "is.xyz.mpv"),
            OpenSourceSeed("libre-tube/LibreTube", "LibreTube", "开源 YouTube 客户端，免账号订阅", "影音", "com.github.libretube"),
            OpenSourceSeed("termux/termux-app", "Termux", "手机里的 Linux 终端，可装各种命令行工具", "工具", "com.termux"),
            OpenSourceSeed("ImranR98/Obtainium", "Obtainium", "直接盯 GitHub 仓库，有新版本自动装", "工具", "dev.imranr.obtainium"),
            OpenSourceSeed("zhanghai/MaterialFiles", "Material Files", "Material 风格文件管理器，支持 root / FTP", "工具", "me.zhanghai.android.files"),
            OpenSourceSeed("localsend/localsend", "LocalSend", "局域网跨设备传文件，不经过服务器", "工具", "org.localsend.localsend_app"),
            OpenSourceSeed("KDE/kdeconnect-android", "KDE Connect", "手机和电脑互传文件、同步通知", "工具", "org.kde.kdeconnect_tp"),
            OpenSourceSeed("beemdevelopment/Aegis", "Aegis", "离线两步验证令牌，支持加密备份", "工具", "com.beemdevelopment.aegis"),
            OpenSourceSeed("Kunzisoft/KeePassDX", "KeePassDX", "KeePass 密码库，完全离线", "工具", "com.kunzisoft.keepass.libre"),
            OpenSourceSeed("mihonapp/mihon", "Mihon", "漫画阅读器，支持本地与在线图源", "阅读", "app.mihon"),
            OpenSourceSeed("ReadYou/ReadYou", "Read You", "Material You 风格的 RSS 阅读器", "阅读", "me.ash.reader"),
            OpenSourceSeed("ankidroid/Anki-Android", "AnkiDroid", "记忆卡片，配合 Anki 桌面端同步", "阅读", "com.ichi2.anki"),
            OpenSourceSeed("laurent22/joplin", "Joplin", "端到端加密笔记，跨端同步", "阅读", "net.cozic.joplin"),
            OpenSourceSeed("f-droid/fdroidclient", "F-Droid", "开源应用商店官方客户端", "系统", "org.fdroid.fdroid"),
            OpenSourceSeed("Droid-ify/client", "Droid-ify", "更快的 F-Droid 客户端，界面更现代", "系统", "com.looker.droidify"),
            OpenSourceSeed("AuroraOSS/AuroraStore", "Aurora Store", "匿名下载 Google Play 应用", "系统", "com.aurora.store"),
            OpenSourceSeed("LawnchairLauncher/lawnchair", "Lawnchair", "类 Pixel 桌面，支持图标包与手势", "系统", "app.lawnchair"),
            OpenSourceSeed("RikkaApps/Shizuku", "Shizuku", "让普通应用借用 shell 权限，免 root", "系统", "moe.shizuku.privileged.api"),
            OpenSourceSeed("topjohnwu/Magisk", "Magisk", "root 与模块管理（需自行解锁 Bootloader）", "系统", "com.topjohnwu.magisk"),
            OpenSourceSeed("tailscale/tailscale-android", "Tailscale", "基于 WireGuard 的组网 VPN", "系统", "com.tailscale.ipn"),
            OpenSourceSeed("signalapp/Signal-Android", "Signal", "端到端加密聊天与通话", "社交", "org.thoughtcrime.securesms"),
            OpenSourceSeed("thunderbird/thunderbird-android", "Thunderbird", "开源邮件客户端，支持多账号", "社交", "net.thunderbird.android"),
            OpenSourceSeed("organicmaps/organicmaps", "Organic Maps", "离线地图与徒步导航，无广告", "地图", "app.organicmaps"),
            OpenSourceSeed("osmandapp/OsmAnd", "OsmAnd", "离线地图、导航与轨迹记录", "地图", "net.osmand.plus"),
            OpenSourceSeed("bitwarden/android", "Bitwarden", "开源密码管理器，可自建服务端", "开发", "com.x8bit.bitwarden"),
        )
    }
}
