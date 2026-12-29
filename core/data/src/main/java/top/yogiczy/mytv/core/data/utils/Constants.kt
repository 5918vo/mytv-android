package top.yogiczy.mytv.core.data.utils

import top.yogiczy.mytv.core.data.entities.epgsource.EpgSource
import top.yogiczy.mytv.core.data.entities.epgsource.EpgSourceList
import top.yogiczy.mytv.core.data.entities.iptvsource.IptvSource
import top.yogiczy.mytv.core.data.entities.iptvsource.IptvSourceList
import top.yogiczy.mytv.core.data.entities.vod.VodRepoEntry

/**
 * 常量
 */
object Constants {
    /**
     * 应用 标题
     */
    const val APP_TITLE = "我的电视"

    /**
     * 应用 代码仓库
     */
    const val APP_REPO = "https://github.com/5918vo/mytv-android"

    /**
     * IPTV直播源
     */
    val IPTV_SOURCE_LIST = IptvSourceList(
        listOf(
            IptvSource(
                name = "无效占位订阅源",
                url = "http://1.2.3.4/live.m3u",
            ),
        )
    )

    /**
     * IPTV源缓存时间（毫秒）
     */
    const val IPTV_SOURCE_CACHE_TIME = 1000 * 60 * 60 * 24L // 24小时

    /**
     * 节目单来源
     */
    val EPG_SOURCE_LIST = EpgSourceList(
        listOf(
            EpgSource(
                name = "默认节目单 老张的EPG",
                url = "http://epg.51zmt.top:8000/e.xml.gz",
            ),
        )
    )

    /**
     * 默认点播订阅源（TVBox 配置 JSON 或苹果 CMS JSON API）
     */
    const val DEFAULT_VOD_SOURCE_URL = "http://www.饭太硬.cc/tv"

    /**
     * 内置默认点播订阅源列表（单仓优先）
     */
    val DEFAULT_VOD_REPOS = listOf(
        VodRepoEntry(name = "饭太硬", url = "http://www.饭太硬.cc/tv"),
        VodRepoEntry(name = "饭太硬（备用）", url = "http://www.饭太硬.net/tv"),
        VodRepoEntry(name = "肥猫", url = "http://肥猫.net/"),
        VodRepoEntry(name = "王二小", url = "http://tvbox.王二小放牛娃.top"),
        VodRepoEntry(name = "OK 影视", url = "http://ok213.top/tv"),
        VodRepoEntry(name = "小米", url = "https://www.mpanso.com/小米/DEMO.json"),
        VodRepoEntry(name = "摸鱼儿", url = "http://我不是.摸鱼儿.com"),
        VodRepoEntry(name = "巧儿 / 巧技", url = "http://pandown.pro/tvbox/tvbox.json"),
        VodRepoEntry(name = "菜妮丝", url = "https://tv.xn--yhqu5zs87a.top"),
    )

    /**
     * 节目单刷新时间阈值（小时）
     */
    const val EPG_REFRESH_TIME_THRESHOLD = 2 // 不到2点不刷新

    /**
     * Git最新版本信息
     */
    val GIT_RELEASE_LATEST_URL = mapOf(
        "stable" to "https://api.github.com/repos/5918vo/mytv-android/releases/latest",
        "beta" to "https://api.github.com/repos/5918vo/mytv-android/releases?per_page=10",
    )

    /**
     * GitHub加速代理地址（主代理，兼容旧引用）
     */
    const val GITHUB_PROXY = "https://ghp.ci/"

    /**
     * GitHub多镜像加速代理列表（按优先级顺序尝试，失败后自动回退直连）
     */
    val GITHUB_PROXIES = listOf(
        "https://ghp.ci/",
        "https://gh-proxy.com/",
        "https://mirror.ghproxy.com/",
    )

    /**
     * HTTP请求重试次数
     */
    const val HTTP_RETRY_COUNT = 10L

    /**
     * HTTP请求重试间隔时间（毫秒）
     */
    const val HTTP_RETRY_INTERVAL = 3000L

    /**
     * 播放器 userAgent
     */
    const val VIDEO_PLAYER_USER_AGENT = "ExoPlayer"

    /**
     * 播放器加载超时
     */
    const val VIDEO_PLAYER_LOAD_TIMEOUT = 1000L * 15 // 15秒

    /**
     * 日志历史最大保留条数
     */
    const val LOG_HISTORY_MAX_SIZE = 50

    /**
     * 界面 临时频道界面显示时间
     */
    const val UI_TEMP_CHANNEL_SCREEN_SHOW_DURATION = 1500L // 1.5秒

    /**
     * 界面 超时未操作自动关闭界面
     */
    const val UI_SCREEN_AUTO_CLOSE_DELAY = 1000L * 15 // 15秒

    /**
     * 界面 时间显示前后范围
     */
    const val UI_TIME_SCREEN_SHOW_DURATION = 1000L * 30 // 前后30秒
}