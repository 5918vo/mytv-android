package top.yogiczy.mytv.tv.utlis

import com.koushikdutta.async.AsyncServer
import com.koushikdutta.async.http.server.AsyncHttpServer
import com.koushikdutta.async.http.server.AsyncHttpServerRequest
import com.koushikdutta.async.http.server.AsyncHttpServerResponse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import top.yogiczy.mytv.core.data.repositories.vod.SpiderLoader
import top.yogiczy.mytv.core.data.utils.Loggable
import java.io.ByteArrayInputStream
import java.io.FileInputStream
import java.io.InputStream

/**
 * 内置 TVBox 本地代理服务（监听 127.0.0.1:9978）。
 *
 * 完整支持：
 * - `GET /proxy?do=ck` 健康检查（CatVod `Proxy.init()` 必须返回 `200 "ok"`）
 * - `GET / POST /proxy?...` 回调 JAR 的 `Proxy.proxy(Map)` 或 `Spider.proxyLocal(Map)`
 * - 响应状态码、Content-Type、额外 Header（如 302 Location）及 `InputStream` 流式转发
 */
object TvboxProxyServer : Loggable() {
    const val PROXY_PORT = 9978

    @Volatile
    private var started = false

    fun start() {
        if (started) return
        started = true
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val server = AsyncHttpServer()
                server.listen(AsyncServer.getDefault(), PROXY_PORT)
                server.get("/proxy") { request, response ->
                    handleProxy(request, response)
                }
                server.post("/proxy") { request, response ->
                    handleProxy(request, response)
                }
                log.i("TVBox 本地代理服务已启动: http://127.0.0.1:$PROXY_PORT")
            } catch (ex: Exception) {
                started = false
                log.e("TVBox 本地代理服务启动失败: ${ex.message}", ex)
            }
        }
    }

    private fun handleProxy(
        request: AsyncHttpServerRequest,
        response: AsyncHttpServerResponse,
    ) {
        val params = LinkedHashMap<String, String>()
        val query = request.query
        if (query != null) {
            for (name in query.keys) {
                params[name] = query.getString(name).orEmpty()
            }
        }

        // CatVod / FongMi 约定：`GET /proxy?do=ck` 用于检测 9978 宿主代理是否存活
        if (params["do"].equals("ck", ignoreCase = true)) {
            response.code(200)
            response.headers.set("Access-Control-Allow-Origin", "*")
            response.send("text/plain", "ok")
            return
        }

        // 将请求头一并透传给 spider（部分爬虫需要 Range / User-Agent / Cookie）
        val hdrs = request.headers?.multiMap
        if (hdrs != null) {
            for (k in hdrs.keys) {
                val v = hdrs.getString(k)
                val lk = k.lowercase()
                if (k.isNotBlank() && !v.isNullOrBlank() && !params.containsKey(lk)) {
                    params[lk] = v
                }
            }
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val result = SpiderLoader.proxyLocal(params)
                if (result == null || result.size < 3) {
                    response.code(404)
                    response.send("text/plain", "proxy handler not found")
                    return@launch
                }

                val statusCode = (result[0] as? Int) ?: 200
                val contentType = (result[1] as? String)?.ifBlank { "application/octet-stream" }
                    ?: "application/octet-stream"
                val body = result[2]
                val extraHeaders = result.getOrNull(3) as? Map<*, *>

                response.code(statusCode)
                response.headers.set("Access-Control-Allow-Origin", "*")
                extraHeaders?.forEach { (k, v) ->
                    if (k != null && v != null) {
                        response.headers.set(k.toString(), v.toString())
                    }
                }

                when (body) {
                    is InputStream -> {
                        // 仅 ByteArrayInputStream / FileInputStream 的 available() 可靠代表总字节数；
                        // 网络/分块流调用 available() 往往仅返回首个 TCP 分包长度，传给 sendStream 会导致截断
                        val exactLength = if (body is ByteArrayInputStream || body is FileInputStream) {
                            runCatching { body.available() }.getOrDefault(-1)
                        } else {
                            -1
                        }
                        if (exactLength > 0) {
                            response.headers.set("Content-Type", contentType)
                            response.sendStream(body, exactLength.toLong())
                        } else {
                            val bytes = body.use { it.readBytes() }
                            response.send(contentType, bytes)
                        }
                    }
                    is ByteArray -> response.send(contentType, body)
                    is String -> response.send(contentType, body)
                    else -> response.send(contentType, "")
                }
            } catch (ex: Exception) {
                log.e("TVBox 本地代理处理失败: ${ex.message}", ex)
                response.code(500)
                response.send("text/plain", ex.message ?: "proxy error")
            }
        }
    }
}
