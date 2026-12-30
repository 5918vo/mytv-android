package top.yogiczy.mytv.tv.dlna

import android.content.Context
import android.media.AudioManager
import android.os.Build
import com.koushikdutta.async.AsyncServer
import com.koushikdutta.async.http.Headers
import com.koushikdutta.async.http.body.AsyncHttpRequestBody
import com.koushikdutta.async.http.body.StringBody
import com.koushikdutta.async.http.server.AsyncHttpServer
import com.koushikdutta.async.http.server.AsyncHttpServerRequest
import com.koushikdutta.async.http.server.AsyncHttpServerResponse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import top.yogiczy.mytv.core.data.utils.Loggable
import top.yogiczy.mytv.tv.ui.utils.Configs
import top.yogiczy.mytv.tv.utlis.HttpServer
import top.yogiczy.mytv.tv.utlis.VodDirectPlayRequest
import java.net.ServerSocket
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt

/**
 * 纯 Kotlin DLNA / UPnP MediaRenderer:1 接收端服务。
 *
 * - 独立监听 `49152..49160` 端口与专属 `AsyncServer("mytv-dlna")`，启停互不影响 `:10481` / `:9978`
 * - 提供 `description.xml`、SCPD 描述、GENA `SUBSCRIBE`/`UNSUBSCRIBE` 与 `AVTransport`/`RenderingControl`/`ConnectionManager` SOAP 控制
 * - 投屏媒体流直接汇入 `HttpServer.vodDirectPlayFlow`，并经由 `DlnaBridge` 与 `VodPlayerOverlay` 双向同步进度/暂停/跳转/停止
 */
object DlnaReceiverServer : Loggable() {
    private const val PORT_RANGE_START = 49152
    private const val PORT_RANGE_END = 49160
    private const val SERVER_HEADER = "Linux/3.14 UPnP/1.0 MyTV/2.4"

    private val lifecycleScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lifecycleMutex = Mutex()

    private var dlnaAsyncServer: AsyncServer? = null
    private var httpServer: AsyncHttpServer? = null
    private var ssdpServer: DlnaSsdpServer? = null

    @Volatile
    private var currentUri: String = ""

    @Volatile
    private var currentMetaData: String = ""

    @Volatile
    private var currentTitle: String = "DLNA 投屏视频"

    @Volatile
    private var currentHeaders: Map<String, String> = emptyMap()

    @Volatile
    private var currentAudioUrl: String = ""

    private val castGeneration = AtomicLong(0L)

    @Volatile
    private var nextUri: String = ""

    @Volatile
    private var nextMetaData: String = ""

    fun start(context: Context) {
        val appContext = context.applicationContext
        lifecycleScope.launch {
            lifecycleMutex.withLock {
                startInternal(appContext)
            }
        }
    }

    fun stop() {
        lifecycleScope.launch {
            lifecycleMutex.withLock {
                stopInternal()
            }
        }
    }

    fun restart(context: Context) {
        val appContext = context.applicationContext
        lifecycleScope.launch {
            lifecycleMutex.withLock {
                stopInternal()
                if (Configs.dlnaCastEnable) {
                    startInternal(appContext)
                }
            }
        }
    }

    private fun startInternal(appContext: Context) {
        if (DlnaBridge.isRunning) return

        val port = findAvailablePort()
        if (port == null) {
            log.e("DLNA 服务启动失败：端口 $PORT_RANGE_START..$PORT_RANGE_END 均不可用")
            return
        }

        val udn = Configs.dlnaDeviceUdn
        try {
            val asyncServer = AsyncServer("mytv-dlna")
            val server = object : AsyncHttpServer() {
                override fun onUnknownBody(headers: Headers?): AsyncHttpRequestBody<*> {
                    return StringBody()
                }
            }

            // UPnP XML 描述文件
            server.get("/dlna/description.xml") { _, response ->
                sendXml(response, DlnaXmlTemplates.buildDeviceDescriptionXml(udn, Configs.dlnaDeviceName))
            }
            server.get("/dlna/AVTransport.xml") { _, response ->
                sendXml(response, DlnaXmlTemplates.AV_TRANSPORT_SCPD_XML)
            }
            server.get("/dlna/RenderingControl.xml") { _, response ->
                sendXml(response, DlnaXmlTemplates.RENDERING_CONTROL_SCPD_XML)
            }
            server.get("/dlna/ConnectionManager.xml") { _, response ->
                sendXml(response, DlnaXmlTemplates.CONNECTION_MANAGER_SCPD_XML)
            }

            // SOAP 控制入口
            server.post("/dlna/AVTransport/control") { request, response ->
                handleAvTransportControl(request, response)
            }
            server.post("/dlna/RenderingControl/control") { request, response ->
                handleRenderingControl(request, response, appContext)
            }
            server.post("/dlna/ConnectionManager/control") { request, response ->
                handleConnectionManagerControl(request, response)
            }

            // GENA 事件订阅（返回 200 OK + SID 防止腾讯视频/爱奇艺等客户端阻塞）
            val eventPaths = listOf(
                "/dlna/AVTransport/event",
                "/dlna/RenderingControl/event",
                "/dlna/ConnectionManager/event",
            )
            for (path in eventPaths) {
                server.addAction("SUBSCRIBE", path) { request, response ->
                    val existingSid = request.headers.get("SID")?.trim().orEmpty()
                    val sid = existingSid.ifEmpty { "uuid:${UUID.randomUUID()}" }
                    response.code(200)
                    response.headers.set("SID", sid)
                    response.headers.set("TIMEOUT", "Second-1800")
                    response.headers.set("SERVER", SERVER_HEADER)
                    response.send("text/plain", "")
                }
                server.addAction("UNSUBSCRIBE", path) { _, response ->
                    response.code(200)
                    response.headers.set("SERVER", SERVER_HEADER)
                    response.send("text/plain", "")
                }
            }

            server.listen(asyncServer, port)
            dlnaAsyncServer = asyncServer
            httpServer = server

            val ssdp = DlnaSsdpServer()
            ssdp.start(appContext, udn, port)
            ssdpServer = ssdp

            DlnaBridge.listenPort = port
            DlnaBridge.isRunning = true
            log.i("DLNA 投屏接收端已启动: ${Configs.dlnaDeviceName} (port=$port, udn=$udn)")
        } catch (ex: Exception) {
            log.e("DLNA 投屏接收端启动失败: ${ex.message}", ex)
            stopInternal()
        }
    }

    private fun stopInternal() {
        DlnaBridge.isRunning = false
        DlnaBridge.listenPort = 0

        runCatching { ssdpServer?.stop() }
        ssdpServer = null

        runCatching { httpServer?.stop() }
        httpServer = null

        runCatching { dlnaAsyncServer?.stop() }
        dlnaAsyncServer = null

        log.i("DLNA 投屏接收端已停止")
    }

    private fun findAvailablePort(): Int? {
        for (port in PORT_RANGE_START..PORT_RANGE_END) {
            val free = runCatching {
                ServerSocket(port).use {
                    it.reuseAddress = true
                    true
                }
            }.getOrDefault(false)
            if (free) return port
        }
        return null
    }

    private fun handleAvTransportControl(
        request: AsyncHttpServerRequest,
        response: AsyncHttpServerResponse,
    ) {
        val body = readBodyString(request)
        val action = extractSoapAction(request, body)

        when (action) {
            "SetAVTransportURI" -> {
                val uri = DlnaXmlTemplates.extractXmlTag(body, "CurrentURI").trim()
                val metaData = DlnaXmlTemplates.extractXmlTag(body, "CurrentURIMetaData")
                if (uri.isBlank()) {
                    sendSoapFault(response, 716, "Resource not found")
                    return
                }
                val title = DlnaXmlTemplates.extractDidlTitle(metaData).ifBlank { "DLNA 投屏视频" }
                val qnHint = Regex("[?&]qn=(\\d+)", RegexOption.IGNORE_CASE).find(uri)?.groupValues?.getOrNull(1)
                    ?: Regex("300(\\d{2})\\.m4s", RegexOption.IGNORE_CASE).find(uri)?.groupValues?.getOrNull(1)
                    ?: "unknown"
                val bvidHint = Regex("(?:[?&]bvid=|/video/)(BV1[0-9A-Za-z]{9})").find("$uri $metaData")
                    ?.groupValues?.getOrNull(1) ?: "none"
                val headers = buildDirectPlayHeaders(uri)
                val gen = castGeneration.incrementAndGet()
                currentUri = uri
                currentMetaData = metaData
                currentTitle = title
                currentHeaders = headers
                currentAudioUrl = ""
                DlnaBridge.playbackState = DlnaPlaybackState(
                    state = "TRANSITIONING",
                    positionMs = 0L,
                    durationMs = 0L,
                    uri = uri,
                    title = title,
                )
                log.i("DLNA 收到投屏: title=$title, qn=$qnHint, bvid=$bvidHint, headers=${headers.keys} -> $uri")
                // 立即返回 SOAP 200 OK，绝不阻塞手机端投屏按钮
                sendSoapOk(response, DlnaXmlTemplates.SERVICE_AV_TRANSPORT, action)

                val fallbackRequest = VodDirectPlayRequest(url = uri, title = title, headers = headers)
                if (Configs.bilibiliCookie.isNotBlank() && BilibiliCastResolver.isBilibiliDlnaUri(uri)) {
                    lifecycleScope.launch {
                        val upgraded = withTimeoutOrNull(4_500L) {
                            BilibiliCastResolver.tryUpgradeDlnaUrl(uri, title)
                        }
                        if (castGeneration.get() != gen) return@launch
                        if (upgraded != null) {
                            currentUri = upgraded.url
                            currentTitle = upgraded.title
                            currentHeaders = upgraded.headers
                            currentAudioUrl = upgraded.audioUrl
                            DlnaBridge.playbackState = DlnaBridge.playbackState.copy(
                                uri = upgraded.url,
                                title = upgraded.title,
                            )
                            log.i("DLNA 自动升级 B站画质: $title -> ${upgraded.title} (dash=${upgraded.audioUrl.isNotEmpty()})")
                            HttpServer.vodDirectPlayFlow.tryEmit(upgraded)
                        } else {
                            HttpServer.vodDirectPlayFlow.tryEmit(fallbackRequest)
                        }
                    }
                } else {
                    HttpServer.vodDirectPlayFlow.tryEmit(fallbackRequest)
                }
            }

            "SetNextAVTransportURI" -> {
                nextUri = DlnaXmlTemplates.extractXmlTag(body, "NextURI").trim()
                nextMetaData = DlnaXmlTemplates.extractXmlTag(body, "NextURIMetaData")
                sendSoapOk(response, DlnaXmlTemplates.SERVICE_AV_TRANSPORT, action)
            }

            "Play" -> {
                val snap = DlnaBridge.playbackState
                if (snap.state == "STOPPED" && currentUri.isNotBlank()) {
                    HttpServer.vodDirectPlayFlow.tryEmit(
                        VodDirectPlayRequest(
                            url = currentUri,
                            title = currentTitle,
                            headers = currentHeaders.ifEmpty { buildDirectPlayHeaders(currentUri) },
                            audioUrl = currentAudioUrl,
                        )
                    )
                } else {
                    DlnaBridge.controlFlow.tryEmit(DlnaControlEvent.Play)
                }
                sendSoapOk(response, DlnaXmlTemplates.SERVICE_AV_TRANSPORT, action)
            }

            "Pause" -> {
                DlnaBridge.controlFlow.tryEmit(DlnaControlEvent.Pause)
                sendSoapOk(response, DlnaXmlTemplates.SERVICE_AV_TRANSPORT, action)
            }

            "Stop" -> {
                castGeneration.incrementAndGet()
                DlnaBridge.playbackState = DlnaPlaybackState(state = "STOPPED")
                DlnaBridge.controlFlow.tryEmit(DlnaControlEvent.Stop)
                sendSoapOk(response, DlnaXmlTemplates.SERVICE_AV_TRANSPORT, action)
            }

            "Seek" -> {
                val target = DlnaXmlTemplates.extractXmlTag(body, "Target")
                val targetMs = DlnaXmlTemplates.parseTimeToMs(target)
                DlnaBridge.controlFlow.tryEmit(DlnaControlEvent.Seek(targetMs))
                sendSoapOk(response, DlnaXmlTemplates.SERVICE_AV_TRANSPORT, action)
            }

            "GetTransportInfo" -> {
                val snap = DlnaBridge.playbackState
                val state = snap.state.ifBlank { "STOPPED" }
                val inner = """
                    <CurrentTransportState>$state</CurrentTransportState>
                    <CurrentTransportStatus>OK</CurrentTransportStatus>
                    <CurrentSpeed>1</CurrentSpeed>
                """.trimIndent()
                sendSoapOk(response, DlnaXmlTemplates.SERVICE_AV_TRANSPORT, action, inner)
            }

            "GetPositionInfo" -> {
                val snap = DlnaBridge.playbackState
                val duration = DlnaXmlTemplates.formatTime(snap.durationMs)
                val relTime = DlnaXmlTemplates.formatTime(snap.positionMs)
                val uri = DlnaXmlTemplates.xmlEscape(snap.uri.ifBlank { currentUri })
                val meta = DlnaXmlTemplates.xmlEscape(currentMetaData)
                val inner = """
                    <Track>1</Track>
                    <TrackDuration>$duration</TrackDuration>
                    <TrackMetaData>$meta</TrackMetaData>
                    <TrackURI>$uri</TrackURI>
                    <RelTime>$relTime</RelTime>
                    <AbsTime>$relTime</AbsTime>
                    <RelCount>2147483647</RelCount>
                    <AbsCount>2147483647</AbsCount>
                """.trimIndent()
                sendSoapOk(response, DlnaXmlTemplates.SERVICE_AV_TRANSPORT, action, inner)
            }

            "GetMediaInfo" -> {
                val snap = DlnaBridge.playbackState
                val duration = DlnaXmlTemplates.formatTime(snap.durationMs)
                val curUriEsc = DlnaXmlTemplates.xmlEscape(snap.uri.ifBlank { currentUri })
                val curMetaEsc = DlnaXmlTemplates.xmlEscape(currentMetaData)
                val nextUriEsc = DlnaXmlTemplates.xmlEscape(nextUri)
                val nextMetaEsc = DlnaXmlTemplates.xmlEscape(nextMetaData)
                val inner = """
                    <NrTracks>1</NrTracks>
                    <MediaDuration>$duration</MediaDuration>
                    <CurrentURI>$curUriEsc</CurrentURI>
                    <CurrentURIMetaData>$curMetaEsc</CurrentURIMetaData>
                    <NextURI>$nextUriEsc</NextURI>
                    <NextURIMetaData>$nextMetaEsc</NextURIMetaData>
                    <PlayMedium>NETWORK</PlayMedium>
                    <RecordMedium>NOT_IMPLEMENTED</RecordMedium>
                    <WriteStatus>NOT_IMPLEMENTED</WriteStatus>
                """.trimIndent()
                sendSoapOk(response, DlnaXmlTemplates.SERVICE_AV_TRANSPORT, action, inner)
            }

            "GetDeviceCapabilities" -> {
                val inner = """
                    <PlayMedia>NETWORK</PlayMedia>
                    <RecMedia>NOT_IMPLEMENTED</RecMedia>
                    <RecQualityModes>NOT_IMPLEMENTED</RecQualityModes>
                """.trimIndent()
                sendSoapOk(response, DlnaXmlTemplates.SERVICE_AV_TRANSPORT, action, inner)
            }

            "GetTransportSettings" -> {
                val inner = """
                    <PlayMode>NORMAL</PlayMode>
                    <RecQualityMode>NOT_IMPLEMENTED</RecQualityMode>
                """.trimIndent()
                sendSoapOk(response, DlnaXmlTemplates.SERVICE_AV_TRANSPORT, action, inner)
            }

            "GetCurrentTransportActions" -> {
                val inner = "<Actions>Play,Pause,Stop,Seek</Actions>"
                sendSoapOk(response, DlnaXmlTemplates.SERVICE_AV_TRANSPORT, action, inner)
            }

            else -> sendSoapFault(response, 401, "Invalid Action: $action")
        }
    }

    @Suppress("DEPRECATION")
    private fun handleRenderingControl(
        request: AsyncHttpServerRequest,
        response: AsyncHttpServerResponse,
        context: Context,
    ) {
        val body = readBodyString(request)
        val action = extractSoapAction(request, body)
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

        when (action) {
            "GetVolume" -> {
                val percent = if (am != null) {
                    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                    val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
                    ((cur.toFloat() / max.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
                } else 50
                sendSoapOk(
                    response,
                    DlnaXmlTemplates.SERVICE_RENDERING_CONTROL,
                    action,
                    "<CurrentVolume>$percent</CurrentVolume>",
                )
            }

            "SetVolume" -> {
                val desired = DlnaXmlTemplates.extractXmlTag(body, "DesiredVolume").toIntOrNull()
                if (am != null && desired != null) {
                    runCatching {
                        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                        val target = ((desired.coerceIn(0, 100) / 100f) * max).roundToInt().coerceIn(0, max)
                        am.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
                    }
                }
                sendSoapOk(response, DlnaXmlTemplates.SERVICE_RENDERING_CONTROL, action)
            }

            "GetMute" -> {
                val isMuted = if (am != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        am.isStreamMute(AudioManager.STREAM_MUSIC)
                    } else {
                        am.getStreamVolume(AudioManager.STREAM_MUSIC) == 0
                    }
                } else false
                sendSoapOk(
                    response,
                    DlnaXmlTemplates.SERVICE_RENDERING_CONTROL,
                    action,
                    "<CurrentMute>${if (isMuted) 1 else 0}</CurrentMute>",
                )
            }

            "SetMute" -> {
                val raw = DlnaXmlTemplates.extractXmlTag(body, "DesiredMute").trim()
                val mute = raw == "1" || raw.equals("true", ignoreCase = true)
                if (am != null) {
                    runCatching {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            val dir = if (mute) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE
                            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, AudioManager.FLAG_SHOW_UI)
                        } else {
                            am.setStreamMute(AudioManager.STREAM_MUSIC, mute)
                        }
                    }
                }
                sendSoapOk(response, DlnaXmlTemplates.SERVICE_RENDERING_CONTROL, action)
            }

            else -> sendSoapFault(response, 401, "Invalid Action: $action")
        }
    }

    private fun handleConnectionManagerControl(
        request: AsyncHttpServerRequest,
        response: AsyncHttpServerResponse,
    ) {
        val body = readBodyString(request)
        val action = extractSoapAction(request, body)
        when (action) {
            "GetProtocolInfo" -> {
                val sink = DlnaXmlTemplates.xmlEscape(DlnaXmlTemplates.PROTOCOL_INFO_SINK)
                val inner = "<Source></Source><Sink>$sink</Sink>"
                sendSoapOk(response, DlnaXmlTemplates.SERVICE_CONNECTION_MANAGER, action, inner)
            }

            "GetCurrentConnectionIDs" -> {
                sendSoapOk(
                    response,
                    DlnaXmlTemplates.SERVICE_CONNECTION_MANAGER,
                    action,
                    "<ConnectionIDs>0</ConnectionIDs>",
                )
            }

            "GetCurrentConnectionInfo" -> {
                val inner = """
                    <RcsID>0</RcsID>
                    <AVTransportID>0</AVTransportID>
                    <ProtocolInfo></ProtocolInfo>
                    <PeerConnectionManager></PeerConnectionManager>
                    <PeerConnectionID>-1</PeerConnectionID>
                    <Direction>Input</Direction>
                    <Status>OK</Status>
                """.trimIndent()
                sendSoapOk(response, DlnaXmlTemplates.SERVICE_CONNECTION_MANAGER, action, inner)
            }

            else -> sendSoapFault(response, 401, "Invalid Action: $action")
        }
    }

    private fun extractSoapAction(request: AsyncHttpServerRequest, body: String): String {
        val header = request.headers.get("SOAPACTION").orEmpty().trim().trim('"')
        if (header.isNotEmpty()) {
            val hashIdx = header.indexOf('#')
            return if (hashIdx >= 0) header.substring(hashIdx + 1).trim() else header
        }
        val bodyActionRegex = Regex(
            "<(?:[a-zA-Z0-9_-]+:)?Body[^>]*>\\s*<(?:[a-zA-Z0-9_-]+:)?([a-zA-Z0-9_]+)",
            setOf(RegexOption.IGNORE_CASE),
        )
        return bodyActionRegex.find(body)?.groupValues?.getOrNull(1)?.trim().orEmpty()
    }

    private fun readBodyString(request: AsyncHttpServerRequest): String {
        return runCatching {
            val bodyObj = request.getBody<AsyncHttpRequestBody<*>>()
            val raw = bodyObj?.get()
            when (raw) {
                is String -> raw
                is ByteArray -> String(raw, Charsets.UTF_8)
                else -> raw?.toString().orEmpty()
            }
        }.getOrDefault("")
    }

    private fun sendXml(response: AsyncHttpServerResponse, xml: String) {
        response.code(200)
        response.headers.set("SERVER", SERVER_HEADER)
        response.headers.set("EXT", "")
        response.send("text/xml; charset=\"utf-8\"", xml)
    }

    private fun sendSoapOk(
        response: AsyncHttpServerResponse,
        serviceType: String,
        action: String,
        innerXml: String = "",
    ) {
        sendXml(response, DlnaXmlTemplates.buildSoapResponse(serviceType, action, innerXml))
    }

    private fun sendSoapFault(response: AsyncHttpServerResponse, code: Int, description: String) {
        response.code(500)
        response.headers.set("SERVER", SERVER_HEADER)
        response.send("text/xml; charset=\"utf-8\"", DlnaXmlTemplates.buildSoapFault(code, description))
    }
}
