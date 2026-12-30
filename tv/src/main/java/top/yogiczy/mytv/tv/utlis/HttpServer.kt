package top.yogiczy.mytv.tv.utlis

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.view.KeyEvent
import com.koushikdutta.async.AsyncServer
import com.koushikdutta.async.http.body.JSONObjectBody
import com.koushikdutta.async.http.body.MultipartFormDataBody
import com.koushikdutta.async.http.server.AsyncHttpServer
import com.koushikdutta.async.http.server.AsyncHttpServerRequest
import com.koushikdutta.async.http.server.AsyncHttpServerResponse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.json.JSONArray
import org.json.JSONObject
import top.yogiczy.mytv.core.data.entities.epg.EpgProgrammeReserveList
import top.yogiczy.mytv.core.data.entities.epgsource.EpgSource
import top.yogiczy.mytv.core.data.entities.epgsource.EpgSourceList
import top.yogiczy.mytv.core.data.entities.iptvsource.IptvSource
import top.yogiczy.mytv.core.data.entities.iptvsource.IptvSourceList
import top.yogiczy.mytv.core.data.network.DohDns
import top.yogiczy.mytv.core.data.repositories.vod.VodRepository
import top.yogiczy.mytv.core.data.utils.Constants
import top.yogiczy.mytv.core.data.utils.Globals
import top.yogiczy.mytv.core.data.utils.Loggable
import top.yogiczy.mytv.core.data.utils.Logger
import top.yogiczy.mytv.core.util.utils.ApkInstaller
import top.yogiczy.mytv.tv.dlna.BilibiliCastResolver
import top.yogiczy.mytv.tv.dlna.DlnaBridge
import top.yogiczy.mytv.tv.dlna.DlnaReceiverServer
import top.yogiczy.mytv.tv.dlna.buildDirectPlayHeaders
import top.yogiczy.mytv.tv.ui.material.Snackbar
import top.yogiczy.mytv.tv.ui.material.SnackbarType
import top.yogiczy.mytv.tv.ui.screens.videoplayer.VideoPlayerDisplayMode
import top.yogiczy.mytv.tv.ui.utils.Configs
import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.SocketException

data class VodCastEpisode(
    val name: String,
    val cid: Long,
    val bvid: String = "",
)

data class VodDirectPlayRequest(
    val url: String,
    val title: String = "手机推送视频",
    val headers: Map<String, String> = emptyMap(),
    val audioUrl: String = "",
    val bilibiliBvid: String = "",
    val bilibiliEpisodes: List<VodCastEpisode> = emptyList(),
    val initialEpisodeIdx: Int = 0,
)

object HttpServer : Loggable() {
    private const val SERVER_PORT = 10481
    private val uploadedApkFile = File(Globals.cacheDir, "uploaded_apk.apk")
        .apply { deleteOnExit() }

    val serverUrl: String by lazy { "http://${getLocalIpAddress()}:${SERVER_PORT}" }
    val vodSearchFlow = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val vodDirectPlayFlow = MutableSharedFlow<VodDirectPlayRequest>(extraBufferCapacity = 2)
    val appModeFlow = MutableSharedFlow<String>(extraBufferCapacity = 2)
    val remoteActionFlow = MutableSharedFlow<String>(extraBufferCapacity = 8)

    @Volatile
    var remoteKeyDispatcher: ((Int) -> Unit)? = null

    fun start(context: Context) {
        DohDns.enabled = Configs.networkDohEnable
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val server = AsyncHttpServer()
                server.listen(AsyncServer.getDefault(), SERVER_PORT)

                server.get("/") { _, response ->
                    handleAssetsResource(response, context, "text/html", "web_push.html")
                }
                server.get("/web_push_css.css") { _, response ->
                    handleAssetsResource(response, context, "text/css", "web_push_css.css")
                }
                server.get("/web_push_js.js") { _, response ->
                    handleAssetsResource(response, context, "text/javascript", "web_push_js.js")
                }

                server.get("/api/info") { _, response ->
                    handleGetInfo(response)
                }

                server.post("/api/iptv-source/push") { request, response ->
                    handleIptvSourcePush(request, response)
                }

                server.post("/api/iptv-source/check") { request, response ->
                    handleIptvSourceCheck(request, response)
                }

                server.post("/api/epg-source/push") { request, response ->
                    handleEpgSourcePush(request, response)
                }

                server.post("/api/vod-source/push") { request, response ->
                    handleVodSourcePush(request, response)
                }

                server.post("/api/vod/search") { request, response ->
                    handleVodSearch(request, response)
                }

                server.post("/api/vod/play") { request, response ->
                    handleVodDirectPlay(request, response)
                }

                server.post("/api/vod/cache/clear") { _, response ->
                    handleVodCacheClear(response)
                }

                server.get("/api/vod/state") { _, response ->
                    handleVodStateGet(response)
                }

                server.post("/api/app/mode") { request, response ->
                    handleAppModeSwitch(request, response)
                }

                server.post("/api/remote/key") { request, response ->
                    handleRemoteKey(request, response, context)
                }

                server.post("/api/dlna/config") { request, response ->
                    handleDlnaConfig(request, response, context)
                }

                server.get("/api/bilibili/qr") { _, response ->
                    handleBilibiliQrGenerate(response)
                }

                server.get("/api/bilibili/poll") { request, response ->
                    handleBilibiliQrPoll(request, response)
                }

                server.post("/api/bilibili/logout") { _, response ->
                    handleBilibiliLogout(response)
                }

                server.post("/api/video-player-user-agent/push") { request, response ->
                    handleVideoPlayerUserAgentPush(request, response)
                }

                server.get("/api/configs") { _, response ->
                    handleConfigsGet(response)
                }

                server.post("/api/configs") { request, response ->
                    handleConfigsPush(request, response)
                }

                server.post("/api/upload/apk") { request, response ->
                    handleUploadApk(request, response, context)
                }

                log.i("设置服务已启动: $serverUrl")
            } catch (ex: Exception) {
                log.e("设置服务启动失败: ${ex.message}", ex)
                launch(Dispatchers.Main) {
                    Snackbar.show("设置服务启动失败", type = SnackbarType.ERROR)
                }
            }
        }
    }

    private fun wrapResponse(response: AsyncHttpServerResponse) = response.apply {
        headers.set("Access-Control-Allow-Methods", "POST, GET, DELETE, PUT, OPTIONS")
        headers.set("Access-Control-Allow-Origin", "*")
        headers.set("Access-Control-Allow-Headers", "Origin, Content-Type, X-Auth-Token")
    }

    private fun handleAssetsResource(
        response: AsyncHttpServerResponse,
        context: Context,
        contentType: String,
        filename: String,
    ) {
        wrapResponse(response).apply {
            setContentType(contentType)
            send(context.assets.open(filename).reader().readText())
        }
    }

    private fun handleGetInfo(response: AsyncHttpServerResponse) {
        wrapResponse(response).apply {
            setContentType("application/json")
            send(
                Json.encodeToString(
                    AppInfo(
                        appTitle = Constants.APP_TITLE,
                        appRepo = Constants.APP_REPO,
                        vodSourceUrl = Configs.vodSourceUrl,
                        logHistory = Logger.history,
                    )
                )
            )
        }
    }

    private fun handleIptvSourcePush(
        request: AsyncHttpServerRequest,
        response: AsyncHttpServerResponse,
    ) {
        val body = request.getBody<JSONObjectBody>().get()
        val name = body.optString("name", "")
        val type = body.optString("type", "url")
        val url = body.optString("url", "")
        val filePath = body.optString("filePath", "")
        val content = body.optString("content", "")

        var newIptvSource: IptvSource? = null

        when (type) {
            "url" -> {
                newIptvSource = IptvSource(name, url)
            }

            "file" -> {
                newIptvSource = IptvSource(name, filePath, true)
            }

            "content" -> {
                val file =
                    File(Globals.cacheDir, "iptv-${System.currentTimeMillis()}.txt")
                file.writeText(content)
                newIptvSource = IptvSource(name, file.path, true)
            }
        }

        newIptvSource?.let {
            Configs.iptvSourceList = IptvSourceList(Configs.iptvSourceList + it)
            Configs.iptvSourceCurrent = it
        }

        wrapResponse(response).send("success")
    }

    private fun handleIptvSourceCheck(
        request: AsyncHttpServerRequest,
        response: AsyncHttpServerResponse,
    ) {
        val body = request.getBody<JSONObjectBody>().get()
        val type = body.optString("type", "url")
        val url = body.optString("url", "")
        val filePath = body.optString("filePath", "")
        val content = body.optString("content", "")
        val ua = body.optString("ua", "").ifBlank { Configs.videoPlayerUserAgent }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val report = IptvSourceChecker.check(
                    type = type,
                    url = url,
                    filePath = filePath,
                    content = content,
                    userAgent = ua,
                )
                wrapResponse(response).apply {
                    setContentType("application/json")
                    send(Json.encodeToString(report))
                }
            } catch (ex: Exception) {
                log.e("订阅源测速失败: ${ex.message}", ex)
                wrapResponse(response).apply {
                    code(500)
                    setContentType("application/json")
                    send(JSONObject().put("error", ex.message ?: "测速失败").toString())
                }
            }
        }
    }

    private fun handleEpgSourcePush(
        request: AsyncHttpServerRequest,
        response: AsyncHttpServerResponse,
    ) {
        val body = request.getBody<JSONObjectBody>().get()
        val name = body.optString("name", "")
        val url = body.optString("url", "")

        EpgSource(name, url).let {
            Configs.epgSourceList = EpgSourceList(Configs.epgSourceList + it)
            Configs.epgSourceCurrent = it
        }

        wrapResponse(response).send("success")
    }

    private fun handleVodSourcePush(
        request: AsyncHttpServerRequest,
        response: AsyncHttpServerResponse,
    ) {
        val body = request.getBody<JSONObjectBody>()?.get()
        val url = body?.optString("url", "")?.trim().orEmpty()
        if (url.isEmpty() || !url.startsWith("http", ignoreCase = true)) {
            wrapResponse(response).apply {
                code(400)
                setContentType("application/json")
                send(JSONObject().put("error", "点播订阅地址须以 http:// 或 https:// 开头").toString())
            }
            return
        }
        Configs.vodSourceUrl = url
        Configs.vodSourceList = (listOf(url) + Configs.vodSourceList).distinct().take(10)
        wrapResponse(response).send("success")
    }

    private fun handleVodSearch(
        request: AsyncHttpServerRequest,
        response: AsyncHttpServerResponse,
    ) {
        val body = runCatching { request.getBody<JSONObjectBody>()?.get() }.getOrNull()
        val keyword = body?.optString("keyword", "")?.trim().orEmpty()
        if (keyword.isEmpty()) {
            wrapResponse(response).apply {
                code(400)
                setContentType("application/json")
                send(JSONObject().put("error", "搜索关键词不能为空").toString())
            }
            return
        }
        Configs.addVodSearchHistory(keyword)
        vodSearchFlow.tryEmit(keyword)
        wrapResponse(response).send("success")
    }

    private fun handleVodDirectPlay(
        request: AsyncHttpServerRequest,
        response: AsyncHttpServerResponse,
    ) {
        val body = runCatching { request.getBody<JSONObjectBody>()?.get() }.getOrNull()
        val rawUrl = body?.optString("url", "")?.trim().orEmpty()
        val titleOverride = body?.optString("title", "")?.trim().orEmpty()
        val extraHeaders = LinkedHashMap<String, String>()
        val headersObj = body?.optJSONObject("headers")
        if (headersObj != null) {
            val keys = headersObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = headersObj.optString(k, "").trim()
                if (k.isNotBlank() && v.isNotEmpty()) extraHeaders[k] = v
            }
        }

        if (rawUrl.isEmpty()) {
            wrapResponse(response).apply {
                code(400)
                setContentType("application/json")
                send(JSONObject().put("error", "请输入视频直链或 B站分享链接 / BV号").toString())
            }
            return
        }

        // B站分享链接 / b23.tv 短链 / BV号 / av号：自动异步解析高清流
        if (BilibiliCastResolver.isBilibiliInput(rawUrl)) {
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val resolved = BilibiliCastResolver.resolveDetailed(rawUrl)
                    val mergedHeaders = buildDirectPlayHeaders(
                        resolved.request.url,
                        resolved.request.headers + extraHeaders,
                    )
                    val finalReq = resolved.request.copy(
                        title = titleOverride.ifEmpty { resolved.request.title },
                        headers = mergedHeaders,
                    )
                    vodDirectPlayFlow.tryEmit(finalReq)
                    val resJson = JSONObject()
                        .put("ok", true)
                        .put("title", finalReq.title)
                        .put("quality", resolved.qualityLabel)
                        .put("url", finalReq.url)
                        .put("hasAudioTrack", finalReq.audioUrl.isNotEmpty())
                        .put("episodeCount", finalReq.bilibiliEpisodes.size)
                        .put("initialEpisodeIdx", finalReq.initialEpisodeIdx)
                    wrapResponse(response).apply {
                        setContentType("application/json")
                        send(resJson.toString())
                    }
                } catch (ex: Exception) {
                    log.e("B站高清投屏解析失败: ${ex.message}", ex)
                    wrapResponse(response).apply {
                        code(400)
                        setContentType("application/json")
                        send(JSONObject().put("error", ex.message ?: "B站视频解析失败").toString())
                    }
                }
            }
            return
        }

        if (!rawUrl.startsWith("http", ignoreCase = true)) {
            wrapResponse(response).apply {
                code(400)
                setContentType("application/json")
                send(JSONObject().put("error", "直链播放地址须以 http:// 或 https:// 开头，或输入 B站链接 / BV号").toString())
            }
            return
        }

        val title = titleOverride.ifEmpty { "手机推送视频" }
        val headers = buildDirectPlayHeaders(rawUrl, extraHeaders)
        vodDirectPlayFlow.tryEmit(VodDirectPlayRequest(url = rawUrl, title = title, headers = headers))
        wrapResponse(response).send("success")
    }

    private fun handleVodCacheClear(response: AsyncHttpServerResponse) {
        VodRepository.clearCache()
        remoteActionFlow.tryEmit("cache_clear")
        wrapResponse(response).send("success")
    }

    private fun handleVodStateGet(response: AsyncHttpServerResponse) {
        val obj = JSONObject()
            .put("currentMode", Configs.appLastMode)
            .put("startupMode", Configs.appStartupMode.label)
            .put("vodSourceUrl", Configs.vodSourceUrl)
            .put("historyCount", Configs.vodHistoryList.size)
            .put("favoriteCount", Configs.vodFavoriteList.size)
            .put("networkDohEnable", Configs.networkDohEnable)
            .put("dlnaCastEnable", Configs.dlnaCastEnable)
            .put("dlnaDeviceName", Configs.dlnaDeviceName)
            .put("dlnaRunning", DlnaBridge.isRunning)
            .put("dlnaPort", DlnaBridge.listenPort)
            .put("bilibiliLoggedIn", Configs.bilibiliCookie.isNotBlank())
            .put("bilibiliUserName", Configs.bilibiliUserName)

        val historyArr = JSONArray()
        Configs.vodHistoryList.take(10).forEach { h ->
            historyArr.put(
                JSONObject()
                    .put("vodName", h.vodName)
                    .put("siteName", h.siteName)
                    .put("episodeName", h.episodeName)
                    .put("positionMs", h.positionMs)
                    .put("durationMs", h.durationMs)
            )
        }
        obj.put("recentHistory", historyArr)

        val favArr = JSONArray()
        Configs.vodFavoriteList.take(10).forEach { f ->
            favArr.put(
                JSONObject()
                    .put("vodName", f.vodName)
                    .put("siteName", f.siteName)
                    .put("remarks", f.remarks)
            )
        }
        obj.put("recentFavorites", favArr)

        val searchArr = JSONArray()
        Configs.vodSearchHistory.forEach { searchArr.put(it) }
        obj.put("searchHistory", searchArr)

        wrapResponse(response).apply {
            setContentType("application/json")
            send(obj.toString())
        }
    }

    private fun handleAppModeSwitch(
        request: AsyncHttpServerRequest,
        response: AsyncHttpServerResponse,
    ) {
        val body = runCatching { request.getBody<JSONObjectBody>()?.get() }.getOrNull()
        val mode = body?.optString("mode", "")?.trim()?.lowercase().orEmpty()
        if (mode != "live" && mode != "vod") {
            wrapResponse(response).apply {
                code(400)
                setContentType("application/json")
                send(JSONObject().put("error", "模式须为 live 或 vod").toString())
            }
            return
        }
        Configs.appLastMode = mode
        appModeFlow.tryEmit(mode)
        remoteActionFlow.tryEmit(mode)
        wrapResponse(response).send("success")
    }

    @Suppress("DEPRECATION")
    private fun handleRemoteKey(
        request: AsyncHttpServerRequest,
        response: AsyncHttpServerResponse,
        context: Context,
    ) {
        val body = runCatching { request.getBody<JSONObjectBody>()?.get() }.getOrNull()
        val action = body?.optString("action", "")?.trim()?.lowercase().orEmpty()
        if (action.isEmpty()) {
            wrapResponse(response).apply {
                code(400)
                setContentType("application/json")
                send(JSONObject().put("error", "遥控指令不能为空").toString())
            }
            return
        }

        when (action) {
            "up" -> remoteKeyDispatcher?.invoke(KeyEvent.KEYCODE_DPAD_UP)
            "down" -> remoteKeyDispatcher?.invoke(KeyEvent.KEYCODE_DPAD_DOWN)
            "left" -> remoteKeyDispatcher?.invoke(KeyEvent.KEYCODE_DPAD_LEFT)
            "right" -> remoteKeyDispatcher?.invoke(KeyEvent.KEYCODE_DPAD_RIGHT)
            "ok", "center", "enter" -> remoteKeyDispatcher?.invoke(KeyEvent.KEYCODE_DPAD_CENTER)
            "back" -> remoteKeyDispatcher?.invoke(KeyEvent.KEYCODE_BACK)
            "menu" -> remoteKeyDispatcher?.invoke(KeyEvent.KEYCODE_MENU)
            "play_pause" -> {
                remoteKeyDispatcher?.invoke(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                remoteActionFlow.tryEmit("play_pause")
            }
            "vol_up" -> runCatching {
                val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                am?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
            }
            "vol_down" -> runCatching {
                val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                am?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
            }
            "mute" -> runCatching {
                val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                if (am != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, AudioManager.FLAG_SHOW_UI)
                    } else {
                        am.setStreamMute(AudioManager.STREAM_MUSIC, true)
                    }
                }
            }
            "live", "vod" -> {
                Configs.appLastMode = action
                appModeFlow.tryEmit(action)
                remoteActionFlow.tryEmit(action)
            }
            "cache_clear" -> {
                VodRepository.clearCache()
                remoteActionFlow.tryEmit("cache_clear")
            }
            else -> {
                wrapResponse(response).apply {
                    code(400)
                    setContentType("application/json")
                    send(JSONObject().put("error", "不支持的遥控指令: $action").toString())
                }
                return
            }
        }

        wrapResponse(response).send("success")
    }

    private fun handleDlnaConfig(
        request: AsyncHttpServerRequest,
        response: AsyncHttpServerResponse,
        context: Context,
    ) {
        val body = runCatching { request.getBody<JSONObjectBody>()?.get() }.getOrNull()
        if (body == null) {
            wrapResponse(response).apply {
                code(400)
                setContentType("application/json")
                send(JSONObject().put("error", "请求参数不能为空").toString())
            }
            return
        }

        val hadEnabled = body.has("enabled")
        val hadName = body.has("name")
        if (hadEnabled) {
            Configs.dlnaCastEnable = body.optBoolean("enabled", Configs.dlnaCastEnable)
        }
        if (hadName) {
            val newName = body.optString("name", "").trim()
            if (newName.isNotEmpty()) {
                Configs.dlnaDeviceName = newName
            }
        }

        if (!Configs.dlnaCastEnable) {
            DlnaReceiverServer.stop()
        } else if (hadName || !DlnaBridge.isRunning) {
            DlnaReceiverServer.restart(context)
        }

        val res = JSONObject()
            .put("ok", true)
            .put("dlnaCastEnable", Configs.dlnaCastEnable)
            .put("dlnaDeviceName", Configs.dlnaDeviceName)
            .put("dlnaRunning", DlnaBridge.isRunning)
            .put("dlnaPort", DlnaBridge.listenPort)
            .put("bilibiliLoggedIn", Configs.bilibiliCookie.isNotBlank())
            .put("bilibiliUserName", Configs.bilibiliUserName)

        wrapResponse(response).apply {
            setContentType("application/json")
            send(res.toString())
        }
    }

    private fun handleBilibiliQrGenerate(response: AsyncHttpServerResponse) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val qr = BilibiliCastResolver.requestQrCode()
                val res = JSONObject()
                    .put("url", qr.url)
                    .put("qrcodeKey", qr.qrcodeKey)
                wrapResponse(response).apply {
                    setContentType("application/json")
                    send(res.toString())
                }
            } catch (ex: Exception) {
                log.e("生成 B站登录二维码失败: ${ex.message}", ex)
                wrapResponse(response).apply {
                    code(500)
                    setContentType("application/json")
                    send(JSONObject().put("error", ex.message ?: "生成 B站登录二维码失败").toString())
                }
            }
        }
    }

    private fun handleBilibiliQrPoll(
        request: AsyncHttpServerRequest,
        response: AsyncHttpServerResponse,
    ) {
        val key = request.query?.getString("key")?.trim().orEmpty()
        if (key.isEmpty()) {
            wrapResponse(response).apply {
                code(400)
                setContentType("application/json")
                send(JSONObject().put("error", "缺少参数 key").toString())
            }
            return
        }
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val poll = BilibiliCastResolver.pollQrCode(key)
                if (poll.status == "confirmed" && poll.cookie.isNotBlank()) {
                    Configs.bilibiliCookie = poll.cookie
                    Configs.bilibiliUserName = poll.userName
                }
                val res = JSONObject()
                    .put("status", poll.status)
                    .put("message", poll.message)
                    .put("userName", poll.userName.ifEmpty { Configs.bilibiliUserName })
                    .put("loggedIn", Configs.bilibiliCookie.isNotBlank())
                wrapResponse(response).apply {
                    setContentType("application/json")
                    send(res.toString())
                }
            } catch (ex: Exception) {
                log.e("轮询 B站登录状态失败: ${ex.message}", ex)
                wrapResponse(response).apply {
                    code(500)
                    setContentType("application/json")
                    send(JSONObject().put("error", ex.message ?: "轮询登录状态失败").toString())
                }
            }
        }
    }

    private fun handleBilibiliLogout(response: AsyncHttpServerResponse) {
        Configs.bilibiliCookie = ""
        Configs.bilibiliUserName = ""
        wrapResponse(response).apply {
            setContentType("application/json")
            send(JSONObject().put("ok", true).toString())
        }
    }

    private fun handleVideoPlayerUserAgentPush(
        request: AsyncHttpServerRequest,
        response: AsyncHttpServerResponse,
    ) {
        val body = request.getBody<JSONObjectBody>().get()
        val ua = body.optString("ua", "")

        Configs.videoPlayerUserAgent = ua

        wrapResponse(response).send("success")
    }

    private fun handleConfigsGet(response: AsyncHttpServerResponse) {
        wrapResponse(response).apply {
            setContentType("application/json")
            val json = Json { encodeDefaults = true }
            send(
                json.encodeToString(
                    AllSettings(
                        appBootLaunch = Configs.appBootLaunch,
                        appLastLatestVersion = Configs.appLastLatestVersion,
                        appAgreementAgreed = Configs.appAgreementAgreed,
                        appStartupMode = Configs.appStartupMode,
                        vodAutoPlayNext = Configs.vodAutoPlayNext,
                        vodContinueWatchingShow = Configs.vodContinueWatchingShow,
                        networkDohEnable = Configs.networkDohEnable,
                        dlnaCastEnable = Configs.dlnaCastEnable,
                        dlnaDeviceName = Configs.dlnaDeviceName,
                        debugShowFps = Configs.debugShowFps,
                        debugShowVideoPlayerMetadata = Configs.debugShowVideoPlayerMetadata,
                        debugShowLayoutGrids = Configs.debugShowLayoutGrids,
                        iptvLastChannelIdx = Configs.iptvLastChannelIdx,
                        iptvChannelChangeFlip = Configs.iptvChannelChangeFlip,
                        iptvSourceCurrent = Configs.iptvSourceCurrent,
                        iptvSourceList = Configs.iptvSourceList,
                        iptvSourceCacheTime = Configs.iptvSourceCacheTime,
                        iptvPlayableHostList = Configs.iptvPlayableHostList,
                        iptvChannelNoSelectEnable = Configs.iptvChannelNoSelectEnable,
                        iptvChannelFavoriteEnable = Configs.iptvChannelFavoriteEnable,
                        iptvChannelFavoriteListVisible = Configs.iptvChannelFavoriteListVisible,
                        iptvChannelFavoriteList = Configs.iptvChannelFavoriteList,
                        iptvChannelFavoriteChangeBoundaryJumpOut = Configs.iptvChannelFavoriteChangeBoundaryJumpOut,
                        iptvChannelGroupHiddenList = Configs.iptvChannelGroupHiddenList,
                        iptvHybridMode = Configs.iptvHybridMode,
                        epgEnable = Configs.epgEnable,
                        epgSourceCurrent = Configs.epgSourceCurrent,
                        epgSourceList = Configs.epgSourceList,
                        epgRefreshTimeThreshold = Configs.epgRefreshTimeThreshold,
                        epgChannelReserveList = Configs.epgChannelReserveList,
                        uiShowEpgProgrammeProgress = Configs.uiShowEpgProgrammeProgress,
                        uiShowEpgProgrammePermanentProgress = Configs.uiShowEpgProgrammePermanentProgress,
                        uiShowChannelLogo = Configs.uiShowChannelLogo,
                        uiUseClassicPanelScreen = Configs.uiUseClassicPanelScreen,
                        uiDensityScaleRatio = Configs.uiDensityScaleRatio,
                        uiFontScaleRatio = Configs.uiFontScaleRatio,
                        uiTimeShowMode = Configs.uiTimeShowMode,
                        uiFocusOptimize = Configs.uiFocusOptimize,
                        uiScreenAutoCloseDelay = Configs.uiScreenAutoCloseDelay,
                        updateForceRemind = Configs.updateForceRemind,
                        updateChannel = Configs.updateChannel,
                        videoPlayerUserAgent = Configs.videoPlayerUserAgent,
                        videoPlayerLoadTimeout = Configs.videoPlayerLoadTimeout,
                        videoPlayerDisplayMode = Configs.videoPlayerDisplayMode,
                    )
                )
            )
        }
    }

    private fun handleConfigsPush(
        request: AsyncHttpServerRequest,
        response: AsyncHttpServerResponse,
    ) {
        val body = request.getBody<JSONObjectBody>().get()
        val configs = Json.decodeFromString<AllSettings>(body.toString())

        Configs.appBootLaunch = configs.appBootLaunch
        Configs.appLastLatestVersion = configs.appLastLatestVersion
        Configs.appAgreementAgreed = configs.appAgreementAgreed
        Configs.appStartupMode = configs.appStartupMode
        Configs.vodAutoPlayNext = configs.vodAutoPlayNext
        Configs.vodContinueWatchingShow = configs.vodContinueWatchingShow
        Configs.networkDohEnable = configs.networkDohEnable
        Configs.dlnaCastEnable = configs.dlnaCastEnable
        Configs.dlnaDeviceName = configs.dlnaDeviceName
        Configs.debugShowFps = configs.debugShowFps
        Configs.debugShowVideoPlayerMetadata = configs.debugShowVideoPlayerMetadata
        Configs.debugShowLayoutGrids = configs.debugShowLayoutGrids
        Configs.iptvLastChannelIdx = configs.iptvLastChannelIdx
        Configs.iptvChannelChangeFlip = configs.iptvChannelChangeFlip
        Configs.iptvSourceCurrent = configs.iptvSourceCurrent
        Configs.iptvSourceList = configs.iptvSourceList
        Configs.iptvSourceCacheTime = configs.iptvSourceCacheTime
        Configs.iptvPlayableHostList = configs.iptvPlayableHostList
        Configs.iptvChannelNoSelectEnable = configs.iptvChannelNoSelectEnable
        Configs.iptvChannelFavoriteEnable = configs.iptvChannelFavoriteEnable
        Configs.iptvChannelFavoriteListVisible = configs.iptvChannelFavoriteListVisible
        Configs.iptvChannelFavoriteList = configs.iptvChannelFavoriteList
        Configs.iptvChannelFavoriteChangeBoundaryJumpOut =
            configs.iptvChannelFavoriteChangeBoundaryJumpOut
        Configs.iptvChannelGroupHiddenList = configs.iptvChannelGroupHiddenList
        Configs.iptvHybridMode = configs.iptvHybridMode
        Configs.epgEnable = configs.epgEnable
        Configs.epgSourceCurrent = configs.epgSourceCurrent
        Configs.epgSourceList = configs.epgSourceList
        Configs.epgRefreshTimeThreshold = configs.epgRefreshTimeThreshold
        Configs.epgChannelReserveList = configs.epgChannelReserveList
        Configs.uiShowEpgProgrammeProgress = configs.uiShowEpgProgrammeProgress
        Configs.uiShowEpgProgrammePermanentProgress = configs.uiShowEpgProgrammePermanentProgress
        Configs.uiShowChannelLogo = configs.uiShowChannelLogo
        Configs.uiUseClassicPanelScreen = configs.uiUseClassicPanelScreen
        Configs.uiDensityScaleRatio = configs.uiDensityScaleRatio
        Configs.uiFontScaleRatio = configs.uiFontScaleRatio
        Configs.uiTimeShowMode = configs.uiTimeShowMode
        Configs.uiFocusOptimize = configs.uiFocusOptimize
        Configs.uiScreenAutoCloseDelay = configs.uiScreenAutoCloseDelay
        Configs.updateForceRemind = configs.updateForceRemind
        Configs.updateChannel = configs.updateChannel
        Configs.videoPlayerUserAgent = configs.videoPlayerUserAgent
        Configs.videoPlayerLoadTimeout = configs.videoPlayerLoadTimeout
        Configs.videoPlayerDisplayMode = configs.videoPlayerDisplayMode

        wrapResponse(response).send("success")
    }

    private fun handleUploadApk(
        request: AsyncHttpServerRequest,
        response: AsyncHttpServerResponse,
        context: Context,
    ) {
        val body = request.getBody<MultipartFormDataBody>()

        val os = uploadedApkFile.outputStream()
        val contentLength = request.headers["Content-Length"]?.toLong() ?: 1
        var hasReceived = 0L

        body.setMultipartCallback { part ->
            if (part.isFile) {
                body.setDataCallback { _, bb ->
                    val byteArray = bb.allByteArray
                    hasReceived += byteArray.size
                    Snackbar.show(
                        "正在接收文件: ${(hasReceived * 100f / contentLength).toInt()}%",
                        leadingLoading = true,
                        id = "uploading_apk",
                    )
                    os.write(byteArray)
                }
            }
        }

        body.setEndCallback {
            Snackbar.show("文件接收完成")
            body.dataEmitter.close()
            os.flush()
            os.close()
            ApkInstaller.installApk(context, uploadedApkFile.path)
        }

        wrapResponse(response).send("success")
    }

    fun getAllLocalIpAddresses(): List<String> {
        val ips = mutableListOf<String>()
        try {
            val en = NetworkInterface.getNetworkInterfaces()
            while (en.hasMoreElements()) {
                val intf = en.nextElement()
                val enumIpAddr = intf.inetAddresses
                while (enumIpAddr.hasMoreElements()) {
                    val inetAddress = enumIpAddr.nextElement()
                    if (!inetAddress.isLoopbackAddress && inetAddress is Inet4Address) {
                        val ip = inetAddress.hostAddress ?: continue
                        if (!ip.endsWith(".0") && ip !in ips) {
                            ips.add(ip)
                        }
                    }
                }
            }
        } catch (ex: SocketException) {
            log.e("IP Address: ${ex.message}", ex)
        }
        return ips
    }

    private fun getLocalIpAddress(): String {
        val defaultIp = "127.0.0.1"

        try {
            val en = NetworkInterface.getNetworkInterfaces()
            while (en.hasMoreElements()) {
                val intf = en.nextElement()
                val enumIpAddr = intf.inetAddresses
                while (enumIpAddr.hasMoreElements()) {
                    val inetAddress = enumIpAddr.nextElement()
                    if (!inetAddress.isLoopbackAddress && inetAddress is Inet4Address) {
                        val ip = inetAddress.hostAddress ?: defaultIp
                        if ((ip.startsWith("192.168.") || ip.startsWith("10."))
                            && !ip.endsWith(".1") && !ip.endsWith(".0")
                        )
                            return ip
                    }
                }
            }
            return defaultIp
        } catch (ex: SocketException) {
            log.e("IP Address: ${ex.message}", ex)
            return defaultIp
        }
    }
}

@Serializable
private data class AppInfo(
    val appTitle: String,
    val appRepo: String,
    val vodSourceUrl: String = Constants.DEFAULT_VOD_SOURCE_URL,
    val logHistory: List<Logger.HistoryItem>,
)

@Serializable
private data class AllSettings(
    val appBootLaunch: Boolean = false,
    val appLastLatestVersion: String = "",
    val appAgreementAgreed: Boolean = false,
    val appStartupMode: Configs.AppStartupMode = Configs.AppStartupMode.LIVE,
    val vodAutoPlayNext: Boolean = true,
    val vodContinueWatchingShow: Boolean = true,
    val networkDohEnable: Boolean = true,
    val dlnaCastEnable: Boolean = true,
    val dlnaDeviceName: String = "我的电视",
    val debugShowFps: Boolean = false,
    val debugShowVideoPlayerMetadata: Boolean = false,
    val debugShowLayoutGrids: Boolean = false,
    val iptvLastChannelIdx: Int = 0,
    val iptvChannelChangeFlip: Boolean = false,
    val iptvSourceCurrent: IptvSource = IptvSource(),
    val iptvSourceList: IptvSourceList = IptvSourceList(),
    val iptvSourceCacheTime: Long = 0,
    val iptvPlayableHostList: Set<String> = emptySet(),
    val iptvChannelNoSelectEnable: Boolean = false,
    val iptvChannelFavoriteEnable: Boolean = false,
    val iptvChannelFavoriteListVisible: Boolean = false,
    val iptvChannelFavoriteList: Set<String> = emptySet(),
    val iptvChannelFavoriteChangeBoundaryJumpOut: Boolean = false,
    val iptvChannelGroupHiddenList: Set<String> = emptySet(),
    val iptvHybridMode: Configs.IptvHybridMode = Configs.IptvHybridMode.DISABLE,
    val epgEnable: Boolean = false,
    val epgSourceCurrent: EpgSource = EpgSource(),
    val epgSourceList: EpgSourceList = EpgSourceList(),
    val epgRefreshTimeThreshold: Int = 0,
    val epgChannelReserveList: EpgProgrammeReserveList = EpgProgrammeReserveList(),
    val uiShowEpgProgrammeProgress: Boolean = false,
    val uiShowEpgProgrammePermanentProgress: Boolean = false,
    val uiShowChannelLogo: Boolean = false,
    val uiUseClassicPanelScreen: Boolean = false,
    val uiDensityScaleRatio: Float = 0f,
    val uiFontScaleRatio: Float = 1f,
    val uiTimeShowMode: Configs.UiTimeShowMode = Configs.UiTimeShowMode.HIDDEN,
    val uiFocusOptimize: Boolean = false,
    val uiScreenAutoCloseDelay: Long = 0,
    val updateForceRemind: Boolean = false,
    val updateChannel: String = "",
    val videoPlayerUserAgent: String = "",
    val videoPlayerLoadTimeout: Long = 0,
    val videoPlayerDisplayMode: VideoPlayerDisplayMode = VideoPlayerDisplayMode.ORIGINAL,
)