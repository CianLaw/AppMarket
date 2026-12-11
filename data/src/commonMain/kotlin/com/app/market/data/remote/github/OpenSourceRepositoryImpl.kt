package com.app.market.data.remote.github

import com.app.market.domain.model.error.AppFailure
import com.app.market.domain.model.error.AppFailureCode
import com.app.market.domain.model.opensource.OpenSourceApp
import com.app.market.domain.model.opensource.OpenSourceBrowsePage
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
 * 文案一律不在这里写死：分类只给 key（tools/media/…），简介中英各一份，
 * 出错只给 [AppFailureCode]，由界面查自己的字符串资源。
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
            summaryEn = seed.summaryEn,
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
                        throw AppFailure(AppFailureCode.RATE_LIMIT)
                    else -> throw AppFailure(AppFailureCode.UNKNOWN)
                }
            }
        }

    override fun browseCategories(): List<String> = BROWSE_CATEGORIES.keys.toList()

    override suspend fun browse(category: String, page: Int): Result<OpenSourceBrowsePage> =
        withContext(Dispatchers.Default) {
            // 「全部」不再只铺几十条内置精选，直接走最宽的一条 topic 检索，
            // 这样默认页也能一直往下翻（GitHub 搜索最多 1000 条）。
            val topic = if (category == ALL_BROWSE_KEY) {
                "topic:android"
            } else {
                BROWSE_CATEGORIES[category]
                    ?: return@withContext Result.failure(AppFailure(AppFailureCode.UNKNOWN))
            }
            runCatching {
                val safePage = page.coerceIn(1, MAX_PAGE)
                val response = http.get(
                    "$API_BASE/search/repositories?q=${topic.encodeURLParameter()}" +
                            "&sort=stars&order=desc&per_page=$PER_PAGE&page=$safePage"
                ) { githubHeaders() }
                when (response.status) {
                    HttpStatusCode.OK -> {
                        val body = response.bodyAsText()
                        val items = parseSearch(body, category)
                        val total = totalCount(body)
                        OpenSourceBrowsePage(
                            items = items,
                            // GitHub 搜索页码上限 34（1000 条 / 30 条一页），到底就不再请求
                            hasMore = items.isNotEmpty() && safePage < MAX_PAGE && total > safePage.toLong() * PER_PAGE,
                            total = total,
                        )
                    }
                    HttpStatusCode.Forbidden, HttpStatusCode.TooManyRequests ->
                        throw AppFailure(AppFailureCode.RATE_LIMIT)
                    else -> throw AppFailure(AppFailureCode.UNKNOWN)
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
            val official = if (mirrored.isSuccess) null else runCatching { fetchGithubRelease(repo, seed) }
            val resolved = mirrored.getOrNull() ?: official?.getOrNull()
            // 两个接口都失败时也必须给出可用的详情骨架（至少能跳到仓库主页），
            // 绝不能把异常抛给界面：Compose 的 LaunchedEffect 里抛出会直接闪退。
            resolved ?: return@withContext Result.success(
                basicApp(
                    repo = repo,
                    seed = seed,
                    code = (mirrored.exceptionOrNull() as? AppFailure)?.code
                        ?: (official?.exceptionOrNull() as? AppFailure)?.code
                        ?: AppFailureCode.UNKNOWN,
                )
            )
            val withStars = if (mirrored.isSuccess && resolved.stars <= 0) {
                resolved.copy(stars = fetchUnghStars(repo))
            } else {
                resolved
            }
            cache[repo] = kotlin.time.TimeSource.Monotonic.markNow() to withStars
            Result.success(withStars)
        }

    /** 接口全挂时的最小详情：只有仓库名、主页和错误码，保证页面不崩、可跳转。 */
    private fun basicApp(repo: String, seed: OpenSourceSeed?, code: AppFailureCode): OpenSourceApp =
        OpenSourceApp(
            repo = repo,
            name = seed?.name ?: repo.substringAfter('/'),
            summary = seed?.summary.orEmpty(),
            summaryEn = seed?.summaryEn.orEmpty(),
            category = seed?.category ?: DEFAULT_CATEGORY,
            iconUrl = ownerAvatar(repo),
            packageName = seed?.packageName.orEmpty(),
            homepage = "https://github.com/$repo",
            releaseError = code,
            featured = seed != null,
        )

    /** ungh.cc 是对 GitHub 公开数据的只读镜像，无需鉴权，也不会按 IP 限流。 */
    private suspend fun fetchUnghRelease(repo: String, seed: OpenSourceSeed?): OpenSourceApp {
        val response = http.get("$UNGH_BASE/repos/$repo/releases/latest")
        if (response.status == HttpStatusCode.NotFound) throw AppFailure(AppFailureCode.NO_RELEASE)
        if (response.status != HttpStatusCode.OK) throw AppFailure(AppFailureCode.UNKNOWN)
        val root = json.parseToJsonElement(response.bodyAsText()) as? JsonObject
            ?: throw AppFailure(AppFailureCode.BAD_RESPONSE)
        val release = root["release"] as? JsonObject ?: throw AppFailure(AppFailureCode.NO_RELEASE)
        val tag = release.str("tag").orEmpty()
            .removePrefix("v").removePrefix("V")
        val notes = release.str("markdown").orEmpty()
        val assets = release["assets"] as? JsonArray ?: JsonArray(emptyList())
        val apk = assets.mapNotNull { it as? JsonObject }.firstOrNull { asset ->
            isApkAsset(asset.str("downloadUrl").orEmpty().substringAfterLast('/'))
        }
        return OpenSourceApp(
            repo = repo,
            name = seed?.name ?: repo.substringAfter('/'),
            summary = seed?.summary ?: plainSummary(notes),
            summaryEn = seed?.summaryEn.orEmpty(),
            category = seed?.category ?: DEFAULT_CATEGORY,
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

    /** Release 说明是 Markdown，列表里只需要一句干净的话：去掉标题井号、链接地址和行内标记。 */
    private fun plainSummary(notes: String): String =
        notes.lineSequence()
            .map { it.trim().trimStart('#').trim() }
            .firstOrNull { it.isNotBlank() }
            .orEmpty()
            .replace(Regex("\\[([^\\]]*)]\\([^)]*\\)"), "$1")
            .replace(Regex("[`*_>]"), "")
            .trim()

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
        when (response.status) {
            HttpStatusCode.OK -> Unit
            HttpStatusCode.NotFound -> throw AppFailure(AppFailureCode.NO_RELEASE)
            HttpStatusCode.Forbidden, HttpStatusCode.TooManyRequests ->
                throw AppFailure(AppFailureCode.RATE_LIMIT)
            else -> throw AppFailure(AppFailureCode.UNKNOWN)
        }
        return parseRelease(response.bodyAsText(), repo, seed)
    }

    private fun parseSearch(body: String, category: String = ""): List<OpenSourceApp> {
        val root = json.parseToJsonElement(body) as? JsonObject
            ?: throw AppFailure(AppFailureCode.BAD_RESPONSE)
        val items = root["items"] as? JsonArray ?: return emptyList()
        return items.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val fullName = obj.str("full_name") ?: return@mapNotNull null
            if (obj["archived"]?.let { (it as? JsonPrimitive)?.booleanOrNull } == true) return@mapNotNull null
            val seed = SEEDS.firstOrNull { it.repo.equals(fullName, ignoreCase = true) }
            OpenSourceApp(
                repo = fullName,
                name = seed?.name ?: obj.str("name").orEmpty().ifBlank { fullName.substringAfter('/') },
                summary = seed?.summary ?: obj.str("description").orEmpty(),
                summaryEn = seed?.summaryEn.orEmpty(),
                category = category.ifBlank { seed?.category ?: guessCategory(obj.str("language").orEmpty(), fullName) },
                iconUrl = ownerAvatarOf(obj, fullName),
                stars = obj["stargazers_count"]?.let { (it as? JsonPrimitive)?.longOrNull } ?: 0L,
                language = obj.str("language").orEmpty(),
                packageName = seed?.packageName.orEmpty(),
                homepage = obj.str("html_url").orEmpty().ifBlank { "https://github.com/$fullName" },
                featured = false,
            )
        }
    }

    private fun parseRelease(body: String, repo: String, seed: OpenSourceSeed?): OpenSourceApp {
        val obj = json.parseToJsonElement(body) as? JsonObject
            ?: throw AppFailure(AppFailureCode.BAD_RESPONSE)
        val tag = obj.str("tag_name").orEmpty().removePrefix("v").removePrefix("V")
        val notes = obj.str("body").orEmpty()
        val assets: JsonArray = obj["assets"] as? JsonArray ?: JsonArray(emptyList())
        val apk = assets.mapNotNull { it as? JsonObject }
            .firstOrNull { asset -> isApkAsset(asset.str("name").orEmpty()) }
        return OpenSourceApp(
            repo = repo,
            name = seed?.name ?: repo.substringAfter('/'),
            summary = seed?.summary ?: notes.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty(),
            summaryEn = seed?.summaryEn.orEmpty(),
            category = seed?.category ?: DEFAULT_CATEGORY,
            iconUrl = ownerAvatar(repo),
            packageName = seed?.packageName.orEmpty(),
            versionName = tag,
            apkUrl = apk?.str("browser_download_url").orEmpty(),
            apkSize = apk?.get("size")?.let { (it as? JsonPrimitive)?.longOrNull } ?: 0L,
            releaseNotes = notes,
            homepage = "https://github.com/$repo/releases",
            featured = seed != null,
        )
    }

    private fun isApkAsset(name: String): Boolean =
        name.endsWith(".apk", ignoreCase = true) &&
            !name.contains("source", ignoreCase = true) &&
            !name.contains("debug", ignoreCase = true)

    private fun guessCategory(language: String, repo: String): String = when {
        repo.contains("player", true) || repo.contains("music", true) -> "media"
        repo.contains("reader", true) || repo.contains("book", true) -> "reading"
        language.equals("Shell", true) || language.equals("C", true) -> "system"
        else -> "tools"
    }

    private fun ownerAvatar(repo: String): String {
        val owner = repo.substringBefore('/')
        // 直连头像域名，少一次 github.com 的 302（国内这一步经常卡住）
        return "https://avatars.githubusercontent.com/$owner?s=200"
    }

    /**
     * 搜索结果本身就带 `owner.avatar_url`（avatars.githubusercontent.com 的 CDN 地址），
     * 比我们自己拼的 github.com/<owner>.png 少一次跳转，也更容易拉下来。
     * 拿不到再退回拼地址。
     */
    private fun ownerAvatarOf(obj: JsonObject, repo: String): String {
        val owner = obj["owner"] as? JsonObject
        val avatar = owner?.str("avatar_url").orEmpty()
        return avatar.ifBlank { ownerAvatar(repo) }
    }

    private fun io.ktor.client.request.HttpRequestBuilder.githubHeaders() {
        header(HttpHeaders.Accept, "application/vnd.github+json")
        header(HttpHeaders.UserAgent, "AppMarket")
    }

    private fun totalCount(body: String): Long =
        (json.parseToJsonElement(body) as? JsonObject)
            ?.get("total_count")
            ?.let { (it as? JsonPrimitive)?.longOrNull }
            ?: 0L

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull

    private companion object {
        const val API_BASE = "https://api.github.com"
        const val UNGH_BASE = "https://ungh.cc"
        const val DEFAULT_CATEGORY = "tools"
        val CACHE_TTL = kotlin.time.Duration.parse("10m")

        /** 分类键，界面负责翻译成中文/英文。 */
        val CATEGORIES = listOf("tools", "media", "reading", "system", "social", "maps", "dev")

        /** 分类浏览：每个 key 对应一条 GitHub topic 检索，按星数降序，0 星仓库也会出现在后面。 */
        val BROWSE_CATEGORIES = linkedMapOf(
            "apps" to "topic:android-app",
            "game" to "topic:android-game",
            "media" to "topic:music-player",
            "video" to "topic:video-player",
            "reading" to "topic:ebook",
            "rss" to "topic:rss",
            "notes" to "topic:note-taking",
            "tools" to "topic:android-tools",
            "filemanager" to "topic:file-manager",
            "terminal" to "topic:terminal",
            "keyboard" to "topic:keyboard",
            "gallery" to "topic:image-gallery",
            "podcast" to "topic:podcast",
            "widget" to "topic:android-widget",
            "browser" to "topic:browser",
            "dev" to "topic:android-library",
            "system" to "topic:android-customization",
            "desktop" to "topic:android-launcher",
            "security" to "topic:android-security",
            "social" to "topic:chat",
            "maps" to "topic:maps",
            "ai" to "topic:llm",
        )

        /** 与界面里的 ALL_CATEGORY 取值一致。 */
        const val ALL_BROWSE_KEY = "all"

        const val PER_PAGE = 100
        const val MAX_PAGE = 10

        val SEEDS = listOf(
            OpenSourceSeed(
                "TeamNewPipe/NewPipe", "NewPipe",
                "第三方 YouTube 前端，可后台播放、只下音频",
                "Third-party YouTube client with background playback and audio-only download",
                "media", "org.schabi.newpipe",
            ),
            OpenSourceSeed(
                "AntennaPod/AntennaPod", "AntennaPod",
                "播客订阅、下载与变速播放",
                "Podcast subscriptions with downloads and variable speed",
                "media", "de.danoeh.antennapod",
            ),
            OpenSourceSeed(
                "videolan/vlc-android", "VLC",
                "全格式视频播放器，支持网络串流",
                "Plays almost any format, including network streams",
                "media", "org.videolan.vlc",
            ),
            OpenSourceSeed(
                "mpv-android/mpv-android", "mpv",
                "轻量硬解播放器，支持高级渲染",
                "Lightweight player with hardware decoding and advanced rendering",
                "media", "is.xyz.mpv",
            ),
            OpenSourceSeed(
                "libre-tube/LibreTube", "LibreTube",
                "开源 YouTube 客户端，免账号订阅",
                "Open-source YouTube front-end, subscribe without an account",
                "media", "com.github.libretube",
            ),
            OpenSourceSeed(
                "termux/termux-app", "Termux",
                "手机里的 Linux 终端，可装各种命令行工具",
                "A Linux terminal on your phone with most CLI tools",
                "tools", "com.termux",
            ),
            OpenSourceSeed(
                "ImranR98/Obtainium", "Obtainium",
                "直接盯 GitHub 仓库，有新版本自动装",
                "Watches GitHub repos and installs new releases automatically",
                "tools", "dev.imranr.obtainium",
            ),
            OpenSourceSeed(
                "zhanghai/MaterialFiles", "Material Files",
                "Material 风格文件管理器，支持 root / FTP",
                "Material-style file manager with root and FTP support",
                "tools", "me.zhanghai.android.files",
            ),
            OpenSourceSeed(
                "localsend/localsend", "LocalSend",
                "局域网跨设备传文件，不经过服务器",
                "Share files across nearby devices without a server",
                "tools", "org.localsend.localsend_app",
            ),
            OpenSourceSeed(
                "KDE/kdeconnect-android", "KDE Connect",
                "手机和电脑互传文件、同步通知",
                "Move files and sync notifications between phone and PC",
                "tools", "org.kde.kdeconnect_tp",
            ),
            OpenSourceSeed(
                "beemdevelopment/Aegis", "Aegis",
                "离线两步验证令牌，支持加密备份",
                "Offline two-factor authenticator with encrypted backups",
                "tools", "com.beemdevelopment.aegis",
            ),
            OpenSourceSeed(
                "Kunzisoft/KeePassDX", "KeePassDX",
                "KeePass 密码库，完全离线",
                "KeePass password vault that stays completely offline",
                "tools", "com.kunzisoft.keepass.libre",
            ),
            OpenSourceSeed(
                "mihonapp/mihon", "Mihon", "漫画阅读器，支持本地与在线图源",
                "Manga reader with local and online sources", "reading", "app.mihon",
            ),
            OpenSourceSeed(
                "ReadYou/ReadYou", "Read You", "Material You 风格的 RSS 阅读器",
                "RSS reader built with Material You", "reading", "me.ash.reader",
            ),
            OpenSourceSeed(
                "ankidroid/Anki-Android", "AnkiDroid", "记忆卡片，配合 Anki 桌面端同步",
                "Flashcards that sync with Anki on desktop", "reading", "com.ichi2.anki",
            ),
            OpenSourceSeed(
                "laurent22/joplin", "Joplin", "端到端加密笔记，跨端同步",
                "End-to-end encrypted notes with cross-device sync", "reading", "net.cozic.joplin",
            ),
            OpenSourceSeed(
                "f-droid/fdroidclient", "F-Droid", "开源应用商店官方客户端",
                "Official client for the F-Droid catalogue", "system", "org.fdroid.fdroid",
            ),
            OpenSourceSeed(
                "Droid-ify/client", "Droid-ify", "更快的 F-Droid 客户端，界面更现代",
                "A faster F-Droid client with a modern UI", "system", "com.looker.droidify",
            ),
            OpenSourceSeed(
                "AuroraOSS/AuroraStore", "Aurora Store", "匿名下载 Google Play 应用",
                "Download Play Store apps without a Google account", "system", "com.aurora.store",
            ),
            OpenSourceSeed(
                "LawnchairLauncher/lawnchair", "Lawnchair", "类 Pixel 桌面，支持图标包与手势",
                "Pixel-like launcher with icon packs and gestures", "system", "app.lawnchair",
            ),
            OpenSourceSeed(
                "RikkaApps/Shizuku", "Shizuku", "让普通应用借用 shell 权限，免 root",
                "Lets normal apps use shell permission without root", "system", "moe.shizuku.privileged.api",
            ),
            OpenSourceSeed(
                "topjohnwu/Magisk", "Magisk", "root 与模块管理（需自行解锁 Bootloader）",
                "Root and module manager (requires an unlocked bootloader)", "system", "com.topjohnwu.magisk",
            ),
            OpenSourceSeed(
                "tailscale/tailscale-android", "Tailscale", "基于 WireGuard 的组网 VPN",
                "WireGuard-based mesh VPN", "system", "com.tailscale.ipn",
            ),
            OpenSourceSeed(
                "signalapp/Signal-Android", "Signal", "端到端加密聊天与通话",
                "End-to-end encrypted messaging and calls", "social", "org.thoughtcrime.securesms",
            ),
            OpenSourceSeed(
                "thunderbird/thunderbird-android", "Thunderbird", "开源邮件客户端，支持多账号",
                "Open-source mail client with multiple accounts", "social", "net.thunderbird.android",
            ),
            OpenSourceSeed(
                "organicmaps/organicmaps", "Organic Maps", "离线地图与徒步导航，无广告",
                "Offline maps and hiking navigation without ads", "maps", "app.organicmaps",
            ),
            OpenSourceSeed(
                "osmandapp/OsmAnd", "OsmAnd", "离线地图、导航与轨迹记录",
                "Offline maps, navigation and track recording", "maps", "net.osmand.plus",
            ),
            OpenSourceSeed(
                "bitwarden/android", "Bitwarden", "开源密码管理器，可自建服务端",
                "Open-source password manager that can self-host", "dev", "com.x8bit.bitwarden",
            ),
        )
    }
}
