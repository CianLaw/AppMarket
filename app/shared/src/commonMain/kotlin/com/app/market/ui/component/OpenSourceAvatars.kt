package com.app.market.ui.component

import com.app.market.resources.Res
import com.app.market.resources.os_ankidroid
import com.app.market.resources.os_antennapod
import com.app.market.resources.os_aurorastore
import com.app.market.resources.os_aegis
import com.app.market.resources.os_bitwarden
import com.app.market.resources.os_droidify
import com.app.market.resources.os_fdroid
import com.app.market.resources.os_kdeconnect
import com.app.market.resources.os_keepassdx
import com.app.market.resources.os_lawnchair
import com.app.market.resources.os_libretube
import com.app.market.resources.os_localsend
import com.app.market.resources.os_materialfiles
import com.app.market.resources.os_mihon
import com.app.market.resources.os_mpv
import com.app.market.resources.os_newpipe
import com.app.market.resources.os_obtainium
import com.app.market.resources.os_organicmaps
import com.app.market.resources.os_osmand
import com.app.market.resources.os_shizuku
import com.app.market.resources.os_signal
import com.app.market.resources.os_termux
import com.app.market.resources.os_thunderbird
import com.app.market.resources.os_vlc
import org.jetbrains.compose.resources.DrawableResource

/**
 * 精选仓库的头像，直接打在包里。
 *
 * 这些头像是从 GitHub 上逐个拉下来确认过的——是作者自己上传的 logo/照片，
 * 不是 GitHub 自动生成的 identicon。放进包里就不依赖网络了，国内也能正常显示。
 *
 * 没进这张表的（Joplin / Read You / Tailscale / Magisk）是作者没设头像，
 * GitHub 只会给一张几何图案的默认图，看着像乱码，所以那几个走文字。
 */
internal val BUILT_IN_AVATARS: Map<String, DrawableResource> = mapOf(
    "TeamNewPipe/NewPipe" to Res.drawable.os_newpipe,
    "AntennaPod/AntennaPod" to Res.drawable.os_antennapod,
    "videolan/vlc-android" to Res.drawable.os_vlc,
    "mpv-android/mpv-android" to Res.drawable.os_mpv,
    "libre-tube/LibreTube" to Res.drawable.os_libretube,
    "termux/termux-app" to Res.drawable.os_termux,
    "ImranR98/Obtainium" to Res.drawable.os_obtainium,
    "zhanghai/MaterialFiles" to Res.drawable.os_materialfiles,
    "localsend/localsend" to Res.drawable.os_localsend,
    "KDE/kdeconnect-android" to Res.drawable.os_kdeconnect,
    "beemdevelopment/Aegis" to Res.drawable.os_aegis,
    "Kunzisoft/KeePassDX" to Res.drawable.os_keepassdx,
    "mihonapp/mihon" to Res.drawable.os_mihon,
    "ankidroid/Anki-Android" to Res.drawable.os_ankidroid,
    "f-droid/fdroidclient" to Res.drawable.os_fdroid,
    "Droid-ify/client" to Res.drawable.os_droidify,
    "AuroraOSS/AuroraStore" to Res.drawable.os_aurorastore,
    "LawnchairLauncher/lawnchair" to Res.drawable.os_lawnchair,
    "RikkaApps/Shizuku" to Res.drawable.os_shizuku,
    "signalapp/Signal-Android" to Res.drawable.os_signal,
    "thunderbird/thunderbird-android" to Res.drawable.os_thunderbird,
    "organicmaps/organicmaps" to Res.drawable.os_organicmaps,
    "osmandapp/OsmAnd" to Res.drawable.os_osmand,
    "bitwarden/android" to Res.drawable.os_bitwarden,
)

internal fun builtInAvatar(repo: String): DrawableResource? = BUILT_IN_AVATARS[repo]

/**
 * 作者没上传头像的仓库。
 *
 * 这几个账号在 GitHub 上没有设头像，接口返回的是 GitHub 自动生成的几何图案（identicon），
 * 拉下来是一张看不出是什么项目的色块，跟"加载失败"长得一样。所以这里不走网络，直接显示文字。
 */
internal val NO_AVATAR_REPOS: Set<String> = setOf(
    "laurent22/joplin",
    "ReadYou/ReadYou",
    "tailscale/tailscale-android",
    "topjohnwu/Magisk",
)
