package top.yogiczy.mytv.tv.ui.utils

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import top.yogiczy.mytv.core.data.entities.epg.EpgProgrammeReserveList
import top.yogiczy.mytv.core.data.entities.epgsource.EpgSource
import top.yogiczy.mytv.core.data.entities.epgsource.EpgSourceList
import top.yogiczy.mytv.core.data.entities.iptvsource.IptvSource
import top.yogiczy.mytv.core.data.entities.iptvsource.IptvSourceList
import top.yogiczy.mytv.core.data.entities.vod.VodFavoriteItem
import top.yogiczy.mytv.core.data.entities.vod.VodHistoryItem
import top.yogiczy.mytv.core.data.network.DohDns
import top.yogiczy.mytv.core.data.utils.Constants
import top.yogiczy.mytv.core.data.utils.SP
import top.yogiczy.mytv.tv.ui.screens.videoplayer.VideoPlayerDisplayMode
import java.util.UUID

/**
 * 应用配置
 */
object Configs {
    enum class KEY {
        /** ==================== 应用 ==================== */
        /** 开机自启 */
        APP_BOOT_LAUNCH,

        /** 上一次最新版本 */
        APP_LAST_LATEST_VERSION,

        /** 协议已同意 */
        APP_AGREEMENT_AGREED,

        /** 启动默认进入模式 */
        APP_STARTUP_MODE,

        /** 上一次退出/切换时的模式（live / vod） */
        APP_LAST_MODE,

        /** DNS-over-HTTPS 加密解析开关 */
        NETWORK_DOH_ENABLE,

        /** 允许 DLNA 投屏接收 */
        DLNA_CAST_ENABLE,

        /** DLNA 投屏设备名称 */
        DLNA_DEVICE_NAME,

        /** DLNA 投屏设备持久化 UDN */
        DLNA_DEVICE_UDN,

        /** B站登录 Cookie（解锁真 1080P / 4K DASH 投屏） */
        BILIBILI_COOKIE,

        /** B站登录用户名 */
        BILIBILI_USER_NAME,

        /** ==================== 调式 ==================== */
        /** 显示fps */
        DEBUG_SHOW_FPS,

        /** 播放器详细信息 */
        DEBUG_SHOW_VIDEO_PLAYER_METADATA,

        /** 显示布局网格 */
        DEBUG_SHOW_LAYOUT_GRIDS,

        /** ==================== 点播 ==================== */
        /** 点播订阅地址（TVBox JSON 或苹果 CMS JSON） */
        VOD_SOURCE_URL,

        /** 历史点播订阅地址列表 */
        VOD_SOURCE_LIST,

        /** 点播观看历史与断点续播记录 */
        VOD_HISTORY_LIST,

        /** 点播收藏列表 */
        VOD_FAVORITE_LIST,

        /** 点播跳过片头（秒） */
        VOD_SKIP_INTRO_SEC,

        /** 点播跳过片尾（秒） */
        VOD_SKIP_OUTRO_SEC,

        /** 点播搜索历史关键词 */
        VOD_SEARCH_HISTORY,

        /** 点播自动连播下一集 */
        VOD_AUTO_PLAY_NEXT,

        /** 点播首页显示「继续观看」栏 */
        VOD_CONTINUE_WATCHING_SHOW,

        /** ==================== 直播源 ==================== */
        /** 上一次频道序号 */
        IPTV_LAST_CHANNEL_IDX,

        /** 换台反转 */
        IPTV_CHANNEL_CHANGE_FLIP,

        /** 当前直播源 */
        IPTV_SOURCE_CURRENT,

        /** 直播源列表 */
        IPTV_SOURCE_LIST,

        /** 直播源缓存时间（毫秒） */
        IPTV_SOURCE_CACHE_TIME,

        /** 直播源可播放host列表 */
        IPTV_PLAYABLE_HOST_LIST,

        /** 是否启用数字选台 */
        IPTV_CHANNEL_NO_SELECT_ENABLE,

        /** 是否启用直播源频道收藏 */
        IPTV_CHANNEL_FAVORITE_ENABLE,

        /** 显示直播源频道收藏列表 */
        IPTV_CHANNEL_FAVORITE_LIST_VISIBLE,

        /** 直播源频道收藏列表 */
        IPTV_CHANNEL_FAVORITE_LIST,

        /** 直播源频道收藏换台边界跳出 */
        IPTV_CHANNEL_FAVORITE_CHANGE_BOUNDARY_JUMP_OUT,

        /** 直播源分组隐藏列表 */
        IPTV_CHANNEL_GROUP_HIDDEN_LIST,

        /** 混合模式 */
        IPTV_HYBRID_MODE,

        /** ==================== 节目单 ==================== */
        /** 启用节目单 */
        EPG_ENABLE,

        /** 当前节目单来源 */
        EPG_SOURCE_CURRENT,

        /** 节目单来源列表 */
        EPG_SOURCE_LIST,

        /** 节目单刷新时间阈值（小时） */
        EPG_REFRESH_TIME_THRESHOLD,

        /** 节目预约列表 */
        EPG_CHANNEL_RESERVE_LIST,

        /** ==================== 界面 ==================== */
        /** 显示节目进度 */
        UI_SHOW_EPG_PROGRAMME_PROGRESS,

        /** 显示常驻节目进度 */
        UI_SHOW_EPG_PROGRAMME_PERMANENT_PROGRESS,

        /** 显示台标 */
        UI_SHOW_CHANNEL_LOGO,

        /** 使用经典选台界面 */
        UI_USE_CLASSIC_PANEL_SCREEN,

        /** 界面密度缩放比例 */
        UI_DENSITY_SCALE_RATIO,

        /** 界面字体缩放比例 */
        UI_FONT_SCALE_RATIO,

        /** 时间显示模式 */
        UI_TIME_SHOW_MODE,

        /** 焦点优化 */
        UI_FOCUS_OPTIMIZE,

        /** 自动关闭界面延时 */
        UI_SCREEN_AUTO_CLOSE_DELAY,

        /** ==================== 更新 ==================== */
        /** 更新强提醒 */
        UPDATE_FORCE_REMIND,

        /** 更新通道 */
        UPDATE_CHANNEL,

        /** ==================== 播放器 ==================== */
        /** 播放器 自定义ua */
        VIDEO_PLAYER_USER_AGENT,

        /** 播放器 加载超时 */
        VIDEO_PLAYER_LOAD_TIMEOUT,

        /** 播放器 显示模式 */
        VIDEO_PLAYER_DISPLAY_MODE,

        /** 播放器 强制音频软解 */
        VIDEO_PLAYER_FORCE_AUDIO_SOFT_DECODE,

        /** 播放器 渲染方式 */
        VIDEO_PLAYER_RENDER_MODE,

        /** 播放器 停止上一媒体项 */
        VIDEO_PLAYER_STOP_PREVIOUS_MEDIA_ITEM,

        /** 播放器 跳过同一VSync渲染多帧 */
        VIDEO_PLAYER_SKIP_MULTIPLE_FRAMES_ON_SAME_VSYNC,
    }

    /** ==================== 应用 ==================== */
    /** 开机自启 */
    var appBootLaunch: Boolean
        get() = SP.getBoolean(KEY.APP_BOOT_LAUNCH.name, false)
        set(value) = SP.putBoolean(KEY.APP_BOOT_LAUNCH.name, value)

    /** 上一次最新版本 */
    var appLastLatestVersion: String
        get() = SP.getString(KEY.APP_LAST_LATEST_VERSION.name, "")
        set(value) = SP.putString(KEY.APP_LAST_LATEST_VERSION.name, value)

    /** 协议已同意 */
    var appAgreementAgreed: Boolean
        get() = SP.getBoolean(KEY.APP_AGREEMENT_AGREED.name, false)
        set(value) = SP.putBoolean(KEY.APP_AGREEMENT_AGREED.name, value)

    /** 启动默认进入模式（直播 / 点播 / 记住上次） */
    var appStartupMode: AppStartupMode
        get() = AppStartupMode.fromValue(
            SP.getInt(KEY.APP_STARTUP_MODE.name, AppStartupMode.LIVE.value)
        )
        set(value) = SP.putInt(KEY.APP_STARTUP_MODE.name, value.value)

    /** 上一次所在模式（"live" 或 "vod"） */
    var appLastMode: String
        get() = SP.getString(KEY.APP_LAST_MODE.name, "live").ifBlank { "live" }
        set(value) = SP.putString(KEY.APP_LAST_MODE.name, if (value == "vod") "vod" else "live")

    /** 启用 DNS-over-HTTPS (DoH) 加密解析 */
    var networkDohEnable: Boolean
        get() = SP.getBoolean(KEY.NETWORK_DOH_ENABLE.name, true).also {
            DohDns.enabled = it
        }
        set(value) {
            SP.putBoolean(KEY.NETWORK_DOH_ENABLE.name, value)
            DohDns.enabled = value
        }

    /** 允许 DLNA / UPnP 投屏接收 */
    var dlnaCastEnable: Boolean
        get() = SP.getBoolean(KEY.DLNA_CAST_ENABLE.name, true)
        set(value) = SP.putBoolean(KEY.DLNA_CAST_ENABLE.name, value)

    /** DLNA 投屏设备显示名称 */
    var dlnaDeviceName: String
        get() = SP.getString(KEY.DLNA_DEVICE_NAME.name, "我的电视").trim().ifEmpty { "我的电视" }
        set(value) = SP.putString(KEY.DLNA_DEVICE_NAME.name, value.trim().ifEmpty { "我的电视" })

    /** DLNA 投屏设备持久化 UDN (UUID) */
    var dlnaDeviceUdn: String
        get() {
            val existing = SP.getString(KEY.DLNA_DEVICE_UDN.name, "").trim()
            if (existing.isNotEmpty()) return existing
            val generated = UUID.randomUUID().toString()
            SP.putString(KEY.DLNA_DEVICE_UDN.name, generated)
            return generated
        }
        set(value) {
            val trimmed = value.trim()
            if (trimmed.isNotEmpty()) SP.putString(KEY.DLNA_DEVICE_UDN.name, trimmed)
        }

    /** B站网页登录 Cookie（SESSDATA 等，用于解锁真 1080P / 4K DASH 投屏） */
    var bilibiliCookie: String
        get() = SP.getString(KEY.BILIBILI_COOKIE.name, "").trim()
        set(value) = SP.putString(KEY.BILIBILI_COOKIE.name, value.trim())

    /** B站登录用户昵称 */
    var bilibiliUserName: String
        get() = SP.getString(KEY.BILIBILI_USER_NAME.name, "").trim()
        set(value) = SP.putString(KEY.BILIBILI_USER_NAME.name, value.trim())

    /** ==================== 调式 ==================== */
    /** 显示fps */
    var debugShowFps: Boolean
        get() = SP.getBoolean(KEY.DEBUG_SHOW_FPS.name, false)
        set(value) = SP.putBoolean(KEY.DEBUG_SHOW_FPS.name, value)

    /** 播放器详细信息 */
    var debugShowVideoPlayerMetadata: Boolean
        get() = SP.getBoolean(KEY.DEBUG_SHOW_VIDEO_PLAYER_METADATA.name, false)
        set(value) = SP.putBoolean(KEY.DEBUG_SHOW_VIDEO_PLAYER_METADATA.name, value)

    /** 显示布局网格 */
    var debugShowLayoutGrids: Boolean
        get() = SP.getBoolean(KEY.DEBUG_SHOW_LAYOUT_GRIDS.name, false)
        set(value) = SP.putBoolean(KEY.DEBUG_SHOW_LAYOUT_GRIDS.name, value)

    /** ==================== 点播 ==================== */
    /** 点播订阅地址（默认 http://www.饭太硬.cc/tv，可通过 :10481 修改） */
    var vodSourceUrl: String
        get() = SP.getString(KEY.VOD_SOURCE_URL.name, Constants.DEFAULT_VOD_SOURCE_URL)
        set(value) = SP.putString(KEY.VOD_SOURCE_URL.name, value)

    /** 历史点播订阅地址列表（自动合并内置单仓并清理已失效旧多仓） */
    var vodSourceList: List<String>
        get() {
            val deprecatedMultiRepos = setOf(
                "http://m.nxog.top/nxog/ou1.php?url=http://tv.nxog.top&b=欧歌",
                "http://影视仓.com/duo",
                "https://哪吒.live/duo",
                "http://xhztv.top/tvbox.txt",
                "https://gitee.com/wxej/wxrj/raw/master/wx.json",
            )
            val defaults = Constants.DEFAULT_VOD_REPOS.map { it.url }
            val saved = runCatching {
                val raw = SP.getString(KEY.VOD_SOURCE_LIST.name, "")
                if (raw.isBlank()) emptyList()
                else Json.decodeFromString<List<String>>(raw)
            }.getOrDefault(emptyList())
            return (saved + defaults).filterNot { it in deprecatedMultiRepos }.distinct()
        }
        set(value) = SP.putString(KEY.VOD_SOURCE_LIST.name, Json.encodeToString(value.distinct()))

    /** 点播观看历史（最多保留 30 条） */
    var vodHistoryList: List<VodHistoryItem>
        get() = runCatching {
            val raw = SP.getString(KEY.VOD_HISTORY_LIST.name, "")
            if (raw.isBlank()) emptyList()
            else Json.decodeFromString<List<VodHistoryItem>>(raw)
        }.getOrDefault(emptyList())
        set(value) = SP.putString(
            KEY.VOD_HISTORY_LIST.name,
            Json.encodeToString(value.take(30)),
        )

    fun upsertVodHistory(item: VodHistoryItem) {
        val updated = buildList {
            add(item.copy(updatedAt = System.currentTimeMillis()))
            for (existing in vodHistoryList) {
                if (existing.siteApi == item.siteApi && existing.vodId == item.vodId) continue
                add(existing)
            }
        }
        vodHistoryList = updated
    }

    /** 点播收藏列表 */
    var vodFavoriteList: List<VodFavoriteItem>
        get() = runCatching {
            val raw = SP.getString(KEY.VOD_FAVORITE_LIST.name, "")
            if (raw.isBlank()) emptyList()
            else Json.decodeFromString<List<VodFavoriteItem>>(raw)
        }.getOrDefault(emptyList())
        set(value) = SP.putString(KEY.VOD_FAVORITE_LIST.name, Json.encodeToString(value))

    fun toggleVodFavorite(item: VodFavoriteItem): Boolean {
        val exists = vodFavoriteList.any { it.siteApi == item.siteApi && it.vodId == item.vodId }
        vodFavoriteList = if (exists) {
            vodFavoriteList.filterNot { it.siteApi == item.siteApi && it.vodId == item.vodId }
        } else {
            listOf(item.copy(addedAt = System.currentTimeMillis())) + vodFavoriteList
        }
        return !exists
    }

    /** 点播跳过片头秒数（0 表示关闭） */
    var vodSkipIntroSec: Int
        get() = SP.getInt(KEY.VOD_SKIP_INTRO_SEC.name, 0)
        set(value) = SP.putInt(KEY.VOD_SKIP_INTRO_SEC.name, value.coerceAtLeast(0))

    /** 点播跳过片尾秒数（0 表示关闭） */
    var vodSkipOutroSec: Int
        get() = SP.getInt(KEY.VOD_SKIP_OUTRO_SEC.name, 0)
        set(value) = SP.putInt(KEY.VOD_SKIP_OUTRO_SEC.name, value.coerceAtLeast(0))

    /** 点播搜索历史关键词（最多保留 12 条，最近优先） */
    var vodSearchHistory: List<String>
        get() = runCatching {
            val raw = SP.getString(KEY.VOD_SEARCH_HISTORY.name, "")
            if (raw.isBlank()) emptyList()
            else Json.decodeFromString<List<String>>(raw)
        }.getOrDefault(emptyList())
        set(value) = SP.putString(
            KEY.VOD_SEARCH_HISTORY.name,
            Json.encodeToString(value.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(12)),
        )

    fun addVodSearchHistory(keyword: String) {
        val trimmed = keyword.trim()
        if (trimmed.isEmpty()) return
        vodSearchHistory = (listOf(trimmed) + vodSearchHistory.filterNot { it.equals(trimmed, ignoreCase = true) }).take(12)
    }

    fun clearVodSearchHistory() {
        vodSearchHistory = emptyList()
    }

    /** 点播自动连播下一集 */
    var vodAutoPlayNext: Boolean
        get() = SP.getBoolean(KEY.VOD_AUTO_PLAY_NEXT.name, true)
        set(value) = SP.putBoolean(KEY.VOD_AUTO_PLAY_NEXT.name, value)

    /** 点播首页显示「继续观看」栏 */
    var vodContinueWatchingShow: Boolean
        get() = SP.getBoolean(KEY.VOD_CONTINUE_WATCHING_SHOW.name, true)
        set(value) = SP.putBoolean(KEY.VOD_CONTINUE_WATCHING_SHOW.name, value)

    /** ==================== 直播源 ==================== */
    /** 上一次直播源序号 */
    var iptvLastChannelIdx: Int
        get() = SP.getInt(KEY.IPTV_LAST_CHANNEL_IDX.name, 0)
        set(value) = SP.putInt(KEY.IPTV_LAST_CHANNEL_IDX.name, value)

    /** 换台反转 */
    var iptvChannelChangeFlip: Boolean
        get() = SP.getBoolean(KEY.IPTV_CHANNEL_CHANGE_FLIP.name, false)
        set(value) = SP.putBoolean(KEY.IPTV_CHANNEL_CHANGE_FLIP.name, value)

    /** 当前直播源 */
    var iptvSourceCurrent: IptvSource
        get() = Json.decodeFromString(SP.getString(KEY.IPTV_SOURCE_CURRENT.name, "")
            .ifBlank { Json.encodeToString(Constants.IPTV_SOURCE_LIST.first()) })
        set(value) = SP.putString(KEY.IPTV_SOURCE_CURRENT.name, Json.encodeToString(value))

    /** 直播源列表 */
    var iptvSourceList: IptvSourceList
        get() = Json.decodeFromString(
            SP.getString(KEY.IPTV_SOURCE_LIST.name, Json.encodeToString(IptvSourceList()))
        )
        set(value) = SP.putString(KEY.IPTV_SOURCE_LIST.name, Json.encodeToString(value))

    /** 直播源缓存时间（毫秒） */
    var iptvSourceCacheTime: Long
        get() = SP.getLong(KEY.IPTV_SOURCE_CACHE_TIME.name, Constants.IPTV_SOURCE_CACHE_TIME)
        set(value) = SP.putLong(KEY.IPTV_SOURCE_CACHE_TIME.name, value)

    /** 直播源可播放host列表 */
    var iptvPlayableHostList: Set<String>
        get() = SP.getStringSet(KEY.IPTV_PLAYABLE_HOST_LIST.name, emptySet())
        set(value) = SP.putStringSet(KEY.IPTV_PLAYABLE_HOST_LIST.name, value)

    /** 是否启用数字选台 */
    var iptvChannelNoSelectEnable: Boolean
        get() = SP.getBoolean(KEY.IPTV_CHANNEL_NO_SELECT_ENABLE.name, true)
        set(value) = SP.putBoolean(KEY.IPTV_CHANNEL_NO_SELECT_ENABLE.name, value)

    /** 是否启用直播源频道收藏 */
    var iptvChannelFavoriteEnable: Boolean
        get() = SP.getBoolean(KEY.IPTV_CHANNEL_FAVORITE_ENABLE.name, true)
        set(value) = SP.putBoolean(KEY.IPTV_CHANNEL_FAVORITE_ENABLE.name, value)

    /** 显示直播源频道收藏列表 */
    var iptvChannelFavoriteListVisible: Boolean
        get() = SP.getBoolean(KEY.IPTV_CHANNEL_FAVORITE_LIST_VISIBLE.name, false)
        set(value) = SP.putBoolean(KEY.IPTV_CHANNEL_FAVORITE_LIST_VISIBLE.name, value)

    /** 直播源频道收藏列表 */
    var iptvChannelFavoriteList: Set<String>
        get() = SP.getStringSet(KEY.IPTV_CHANNEL_FAVORITE_LIST.name, emptySet())
        set(value) = SP.putStringSet(KEY.IPTV_CHANNEL_FAVORITE_LIST.name, value)

    /** 直播源频道收藏换台边界跳出 */
    var iptvChannelFavoriteChangeBoundaryJumpOut: Boolean
        get() = SP.getBoolean(KEY.IPTV_CHANNEL_FAVORITE_CHANGE_BOUNDARY_JUMP_OUT.name, true)
        set(value) = SP.putBoolean(KEY.IPTV_CHANNEL_FAVORITE_CHANGE_BOUNDARY_JUMP_OUT.name, value)

    /** 直播源分组隐藏列表 */
    var iptvChannelGroupHiddenList: Set<String>
        get() = SP.getStringSet(KEY.IPTV_CHANNEL_GROUP_HIDDEN_LIST.name, emptySet())
        set(value) = SP.putStringSet(KEY.IPTV_CHANNEL_GROUP_HIDDEN_LIST.name, value)

    /** 混合模式 */
    var iptvHybridMode: IptvHybridMode
        get() = IptvHybridMode.fromValue(
            SP.getInt(KEY.IPTV_HYBRID_MODE.name, IptvHybridMode.DISABLE.value)
        )
        set(value) = SP.putInt(KEY.IPTV_HYBRID_MODE.name, value.value)

    /** ==================== 节目单 ==================== */
    /** 启用节目单 */
    var epgEnable: Boolean
        get() = SP.getBoolean(KEY.EPG_ENABLE.name, true)
        set(value) = SP.putBoolean(KEY.EPG_ENABLE.name, value)

    /** 当前节目单来源 */
    var epgSourceCurrent: EpgSource
        get() = Json.decodeFromString(SP.getString(KEY.EPG_SOURCE_CURRENT.name, "")
            .ifBlank { Json.encodeToString(Constants.EPG_SOURCE_LIST.first()) })
        set(value) = SP.putString(KEY.EPG_SOURCE_CURRENT.name, Json.encodeToString(value))

    /** 节目单来源列表 */
    var epgSourceList: EpgSourceList
        get() = Json.decodeFromString(
            SP.getString(KEY.EPG_SOURCE_LIST.name, Json.encodeToString(EpgSourceList()))
        )
        set(value) = SP.putString(KEY.EPG_SOURCE_LIST.name, Json.encodeToString(value))

    /** 节目单刷新时间阈值（小时） */
    var epgRefreshTimeThreshold: Int
        get() = SP.getInt(KEY.EPG_REFRESH_TIME_THRESHOLD.name, Constants.EPG_REFRESH_TIME_THRESHOLD)
        set(value) = SP.putInt(KEY.EPG_REFRESH_TIME_THRESHOLD.name, value)

    /** 节目预约列表 */
    var epgChannelReserveList: EpgProgrammeReserveList
        get() = Json.decodeFromString(
            SP.getString(
                KEY.EPG_CHANNEL_RESERVE_LIST.name, Json.encodeToString(EpgProgrammeReserveList())
            )
        )
        set(value) = SP.putString(KEY.EPG_CHANNEL_RESERVE_LIST.name, Json.encodeToString(value))

    /** ==================== 界面 ==================== */
    /** 显示节目进度 */
    var uiShowEpgProgrammeProgress: Boolean
        get() = SP.getBoolean(KEY.UI_SHOW_EPG_PROGRAMME_PROGRESS.name, true)
        set(value) = SP.putBoolean(KEY.UI_SHOW_EPG_PROGRAMME_PROGRESS.name, value)

    /** 显示常驻节目进度 */
    var uiShowEpgProgrammePermanentProgress: Boolean
        get() = SP.getBoolean(KEY.UI_SHOW_EPG_PROGRAMME_PERMANENT_PROGRESS.name, false)
        set(value) = SP.putBoolean(KEY.UI_SHOW_EPG_PROGRAMME_PERMANENT_PROGRESS.name, value)

    /** 显示台标 */
    var uiShowChannelLogo: Boolean
        get() = SP.getBoolean(KEY.UI_SHOW_CHANNEL_LOGO.name, false)
        set(value) = SP.putBoolean(KEY.UI_SHOW_CHANNEL_LOGO.name, value)

    /** 使用经典选台界面 */
    var uiUseClassicPanelScreen: Boolean
        get() = SP.getBoolean(KEY.UI_USE_CLASSIC_PANEL_SCREEN.name, false)
        set(value) = SP.putBoolean(KEY.UI_USE_CLASSIC_PANEL_SCREEN.name, value)

    /** 界面密度缩放比例 */
    var uiDensityScaleRatio: Float
        get() = SP.getFloat(KEY.UI_DENSITY_SCALE_RATIO.name, 0f)
        set(value) = SP.putFloat(KEY.UI_DENSITY_SCALE_RATIO.name, value)

    /** 界面字体缩放比例 */
    var uiFontScaleRatio: Float
        get() = SP.getFloat(KEY.UI_FONT_SCALE_RATIO.name, 1f)
        set(value) = SP.putFloat(KEY.UI_FONT_SCALE_RATIO.name, value)

    /** 时间显示模式 */
    var uiTimeShowMode: UiTimeShowMode
        get() = UiTimeShowMode.fromValue(
            SP.getInt(KEY.UI_TIME_SHOW_MODE.name, UiTimeShowMode.HIDDEN.value)
        )
        set(value) = SP.putInt(KEY.UI_TIME_SHOW_MODE.name, value.value)

    /** 焦点优化 */
    var uiFocusOptimize: Boolean
        get() = SP.getBoolean(KEY.UI_FOCUS_OPTIMIZE.name, true)
        set(value) = SP.putBoolean(KEY.UI_FOCUS_OPTIMIZE.name, value)

    /** 自动关闭界面延时 */
    var uiScreenAutoCloseDelay: Long
        get() =
            SP.getLong(KEY.UI_SCREEN_AUTO_CLOSE_DELAY.name, Constants.UI_SCREEN_AUTO_CLOSE_DELAY)
        set(value) = SP.putLong(KEY.UI_SCREEN_AUTO_CLOSE_DELAY.name, value)

    /** ==================== 更新 ==================== */
    /** 更新强提醒 */
    var updateForceRemind: Boolean
        get() = SP.getBoolean(KEY.UPDATE_FORCE_REMIND.name, false)
        set(value) = SP.putBoolean(KEY.UPDATE_FORCE_REMIND.name, value)

    /** 更新通道 */
    var updateChannel: String
        get() = SP.getString(KEY.UPDATE_CHANNEL.name, "stable")
        set(value) = SP.putString(KEY.UPDATE_CHANNEL.name, value)

    /** ==================== 播放器 ==================== */
    /** 播放器 自定义ua */
    var videoPlayerUserAgent: String
        get() = SP.getString(KEY.VIDEO_PLAYER_USER_AGENT.name, "").ifBlank {
            Constants.VIDEO_PLAYER_USER_AGENT
        }
        set(value) = SP.putString(KEY.VIDEO_PLAYER_USER_AGENT.name, value)

    /** 播放器 加载超时 */
    var videoPlayerLoadTimeout: Long
        get() = SP.getLong(KEY.VIDEO_PLAYER_LOAD_TIMEOUT.name, Constants.VIDEO_PLAYER_LOAD_TIMEOUT)
        set(value) = SP.putLong(KEY.VIDEO_PLAYER_LOAD_TIMEOUT.name, value)

    /** 播放器 显示模式 */
    var videoPlayerDisplayMode: VideoPlayerDisplayMode
        get() = VideoPlayerDisplayMode.fromValue(
            SP.getInt(KEY.VIDEO_PLAYER_DISPLAY_MODE.name, VideoPlayerDisplayMode.ORIGINAL.value)
        )
        set(value) = SP.putInt(KEY.VIDEO_PLAYER_DISPLAY_MODE.name, value.value)

    /** 播放器 强制音频软解 */
    var videoPlayerForceAudioSoftDecode: Boolean
        get() = SP.getBoolean(KEY.VIDEO_PLAYER_FORCE_AUDIO_SOFT_DECODE.name, false)
        set(value) = SP.putBoolean(KEY.VIDEO_PLAYER_FORCE_AUDIO_SOFT_DECODE.name, value)

    /** 播放器 渲染方式 */
    var videoPlayerRenderMode: VideoPlayerRenderMode
        get() = VideoPlayerRenderMode.fromValue(
            SP.getInt(KEY.VIDEO_PLAYER_RENDER_MODE.name, VideoPlayerRenderMode.SURFACE_VIEW.value)
        )
        set(value) = SP.putInt(KEY.VIDEO_PLAYER_RENDER_MODE.name, value.value)

    /** 播放器 停止上一媒体项 */
    var videoPlayerStopPreviousMediaItem: Boolean
        get() = SP.getBoolean(KEY.VIDEO_PLAYER_STOP_PREVIOUS_MEDIA_ITEM.name, true)
        set(value) = SP.putBoolean(KEY.VIDEO_PLAYER_STOP_PREVIOUS_MEDIA_ITEM.name, value)

    /** 播放器 跳过同一VSync渲染多帧 */
    var videoPlayerSkipMultipleFramesOnSameVSync: Boolean
        get() = SP.getBoolean(KEY.VIDEO_PLAYER_SKIP_MULTIPLE_FRAMES_ON_SAME_VSYNC.name, false)
        set(value) = SP.putBoolean(KEY.VIDEO_PLAYER_SKIP_MULTIPLE_FRAMES_ON_SAME_VSYNC.name, value)

    enum class AppStartupMode(val value: Int, val label: String) {
        /** 直播 */
        LIVE(0, "直播"),

        /** 点播 */
        VOD(1, "点播"),

        /** 记住上次 */
        REMEMBER_LAST(2, "记住上次");

        companion object {
            fun fromValue(v: Int): AppStartupMode = entries.firstOrNull { it.value == v } ?: LIVE
        }
    }

    enum class UiTimeShowMode(val value: Int) {
        /** 隐藏 */
        HIDDEN(0),

        /** 常显 */
        ALWAYS(1),

        /** 整点 */
        EVERY_HOUR(2),

        /** 半点 */
        HALF_HOUR(3);

        companion object {
            fun fromValue(value: Int): UiTimeShowMode {
                return entries.firstOrNull { it.value == value } ?: ALWAYS
            }
        }
    }

    enum class IptvHybridMode(val value: Int) {
        /** 禁用 */
        DISABLE(0),

        /** 直播源优先 */
        IPTV_FIRST(1),

        /** 混合优先 */
        HYBRID_FIRST(2);

        companion object {
            fun fromValue(value: Int): IptvHybridMode {
                return entries.firstOrNull { it.value == value } ?: DISABLE
            }
        }
    }

    enum class VideoPlayerRenderMode(val value: Int, val label: String) {
        /** SurfaceView */
        SURFACE_VIEW(0, "SurfaceView"),

        /** TextureView */
        TEXTURE_VIEW(1, "TextureView");

        companion object {
            fun fromValue(value: Int): VideoPlayerRenderMode {
                return entries.firstOrNull { it.value == value } ?: SURFACE_VIEW
            }
        }
    }
}