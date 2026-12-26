package top.yogiczy.mytv.tv.utlis

import android.annotation.SuppressLint
import android.content.Context
import android.net.http.SslError
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import top.yogiczy.mytv.core.data.entities.vod.VodPlayResult
import kotlin.coroutines.resume

/**
 * 隐藏 WebView 播放地址嗅探器。
 *
 * 用于处理 TVBox `type=3` 爬虫返回的 `parse=1` 网页地址：
 * 在后台加载目标页并拦截首个真实视频流请求（`.m3u8` / `.mp4` / `.flv` / `.mkv`），
 * 同时附带 `User-Agent` / `Referer` / `Cookie` 返回给 ExoPlayer。
 */
object WebViewSniffer {
    private const val DEFAULT_TIMEOUT_MS = 12_000L
    private const val DEFAULT_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"

    private val videoExtensions = listOf(".m3u8", ".mp4", ".flv", ".mkv", ".webm")
    private val ignoredExtensions = listOf(
        ".js", ".css", ".png", ".jpg", ".jpeg", ".gif", ".webp", ".svg", ".ico", ".woff", ".woff2", ".ttf",
    )

    suspend fun sniff(
        context: Context,
        pageUrl: String,
        initialHeaders: Map<String, String> = emptyMap(),
        timeoutMs: Long = DEFAULT_TIMEOUT_MS,
    ): VodPlayResult? = withTimeoutOrNull(timeoutMs) {
        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                var finished = false
                val webView = WebView(context.applicationContext)

                fun cleanup() {
                    runCatching {
                        webView.stopLoading()
                        webView.loadUrl("about:blank")
                        webView.destroy()
                    }
                }

                @SuppressLint("SetJavaScriptEnabled")
                webView.settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    cacheMode = WebSettings.LOAD_DEFAULT
                    userAgentString = initialHeaders.entries
                        .firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }
                        ?.value
                        ?: DEFAULT_UA
                }

                webView.webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): WebResourceResponse? {
                        val reqUrl = request?.url?.toString()?.trim().orEmpty()
                        if (!finished && reqUrl.startsWith("http", ignoreCase = true) && isLikelyVideoUrl(reqUrl)) {
                            finished = true
                            val headers = LinkedHashMap<String, String>()
                            request?.requestHeaders?.forEach { (k, v) ->
                                if (k.isNotBlank() && v.isNotBlank()) headers[k] = v
                            }
                            if (headers.keys.none { it.equals("Referer", ignoreCase = true) }) {
                                headers["Referer"] = pageUrl
                            }
                            runCatching {
                                CookieManager.getInstance().getCookie(reqUrl)?.takeIf { it.isNotBlank() }?.let {
                                    headers["Cookie"] = it
                                }
                            }
                            webView.post { cleanup() }
                            if (cont.isActive) {
                                cont.resume(VodPlayResult(url = reqUrl, headers = headers, parse = 0))
                            }
                        }
                        return super.shouldInterceptRequest(view, request)
                    }

                    @SuppressLint("WebViewClientOnReceivedSslError")
                    override fun onReceivedSslError(
                        view: WebView?,
                        handler: SslErrorHandler?,
                        error: SslError?,
                    ) {
                        handler?.proceed()
                    }
                }

                cont.invokeOnCancellation {
                    finished = true
                    webView.post { cleanup() }
                }

                val extraHeaders = initialHeaders.filterKeys {
                    !it.equals("User-Agent", ignoreCase = true)
                }
                webView.loadUrl(pageUrl, extraHeaders)
            }
        }
    }

    private fun isLikelyVideoUrl(url: String): Boolean {
        val clean = url.substringBefore('?').substringBefore('#').lowercase()
        if (ignoredExtensions.any { clean.endsWith(it) }) return false
        if (videoExtensions.any { clean.endsWith(it) }) return true

        val lower = url.lowercase()
        return lower.contains(".m3u8?") || lower.contains(".mp4?") ||
            lower.contains("type=m3u8") || lower.contains("format=m3u8")
    }
}
