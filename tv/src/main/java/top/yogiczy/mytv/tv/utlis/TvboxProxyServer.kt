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
import java.io.InputStream

/**
 * 内置 TVBox 本地代理服务（监听 127.0.0.1:9978）。
 *
 * 用于承接 type=3 spider JAR 返回的 `http://127.0.0.1:9978/proxy?...` 请求，
 * 回调 JAR 内的 `Proxy.proxy(Map)` 或 `Spider.proxyLocal(Map)` 完成分片解密与转发。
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
                val bodyStream = result[2] as? InputStream
                val extraHeaders = result.getOrNull(3) as? Map<*, *>

                response.code(statusCode)
                response.headers.set("Access-Control-Allow-Origin", "*")
                extraHeaders?.forEach { (k, v) ->
                    if (k != null && v != null) {
                        response.headers.set(k.toString(), v.toString())
                    }
                }

                if (bodyStream != null) {
                    val bytes = bodyStream.use { it.readBytes() }
                    response.send(contentType, bytes)
                } else {
                    response.send(contentType, "")
                }
            } catch (ex: Exception) {
                log.e("TVBox 本地代理处理失败: ${ex.message}", ex)
                response.code(500)
                response.send("text/plain", ex.message ?: "proxy error")
            }
        }
    }
}
