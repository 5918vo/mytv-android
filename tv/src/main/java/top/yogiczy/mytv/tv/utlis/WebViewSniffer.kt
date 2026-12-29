package top.yogiczy.mytv.tv.utlis

import android.annotation.SuppressLint
import android.content.Context
import android.net.http.SslError
import android.os.Handler
import android.os.Looper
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
import top.yogiczy.mytv.core.data.entities.vod.VodRule
import java.io.ByteArrayInputStream
import java.net.URI
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

/**
 * 隐藏 WebView 播放地址嗅探器。
 *
 * 用于处理 TVBox `type=3` 爬虫或 `parse=1` 网页解析返回的地址：
 * 在后台加载目标页，屏蔽广告域名与非必要静态资源，按需执行 `clickJs`，
 * 拦截首个真实视频流请求（`.m3u8` / `.mp4` / `.flv` / `.mkv` / `.webm` 及 `VodRule` 正则），
 * 同时附带 `User-Agent` / `Referer` / `Origin` / `Cookie` 返回给 ExoPlayer。
 */
object WebViewSniffer {
    private const val DEFAULT_TIMEOUT_MS = 12_000L
    private const val DEFAULT_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"

    private val videoExtensions = listOf(".m3u8", ".mp4", ".flv", ".mkv", ".webm")
    private val blockedAssetExtensions = listOf(
        ".png", ".jpg", ".jpeg", ".gif", ".webp", ".svg", ".ico", ".woff", ".woff2", ".ttf", ".css",
    )
    private val ignoredVideoExtensions = blockedAssetExtensions + ".js"

    private data class CompiledRule(
        val hosts: List<String>,
        val regexes: List<Regex>,
    )

    suspend fun sniff(
        context: Context,
        pageUrl: String,
        initialHeaders: Map<String, String> = emptyMap(),
        ads: List<String> = emptyList(),
        clickJs: String = "",
        timeoutMs: Long = DEFAULT_TIMEOUT_MS,
        rules: List<VodRule> = emptyList(),
    ): VodPlayResult? = withTimeoutOrNull(timeoutMs) {
        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                val finished = AtomicBoolean(false)
                val cleanedUp = AtomicBoolean(false)
                val mainHandler = Handler(Looper.getMainLooper())
                val normalizedAds = ads.mapNotNull { entry ->
                    entry.trim().lowercase().removePrefix("*.").takeIf { it.isNotEmpty() }
                }
                val compiledRules = rules.mapNotNull { rule ->
                    val hosts = rule.hosts.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
                    val regexes = rule.regex.mapNotNull { pat -> runCatching { Regex(pat) }.getOrNull() }
                    if (hosts.isNotEmpty() && regexes.isNotEmpty()) CompiledRule(hosts, regexes) else null
                }
                val pageOrigin = runCatching {
                    val uri = URI(pageUrl)
                    if (!uri.scheme.isNullOrBlank() && !uri.host.isNullOrBlank()) {
                        val portPart = if (uri.port > 0) ":${uri.port}" else ""
                        "${uri.scheme}://${uri.host}$portPart"
                    } else null
                }.getOrNull()

                val webView = try {
                    WebView(context.applicationContext)
                } catch (_: Throwable) {
                    if (cont.isActive) cont.resume(null)
                    return@suspendCancellableCoroutine
                }

                fun cleanup() {
                    if (!cleanedUp.compareAndSet(false, true)) return
                    val destroyAction = Runnable {
                        runCatching {
                            webView.webViewClient = WebViewClient()
                            webView.stopLoading()
                            webView.loadUrl("about:blank")
                            webView.clearHistory()
                            webView.removeAllViews()
                            webView.destroy()
                        }
                    }
                    if (Looper.myLooper() == Looper.getMainLooper()) {
                        destroyAction.run()
                    } else {
                        mainHandler.post(destroyAction)
                    }
                }

                val resolvedUa = initialHeaders.entries
                    .firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }
                    ?.value
                    ?: DEFAULT_UA

                @SuppressLint("SetJavaScriptEnabled")
                webView.settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    cacheMode = WebSettings.LOAD_DEFAULT
                    userAgentString = resolvedUa
                }

                webView.webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): Boolean {
                        val targetUrl = request?.url?.toString()?.trim().orEmpty()
                        val targetHost = request?.url?.host?.lowercase().orEmpty()
                        if (targetUrl.isNotEmpty() && isAdUrl(targetUrl, targetHost, normalizedAds)) {
                            return true
                        }
                        if (!targetUrl.startsWith("http", ignoreCase = true)) {
                            return true // 拦截意图拉起外部 App 的 scheme 跳转
                        }
                        return false
                    }

                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): WebResourceResponse? {
                        if (finished.get()) return emptyResponse()

                        val reqUrl = request?.url?.toString()?.trim().orEmpty()
                        if (reqUrl.isEmpty()) return super.shouldInterceptRequest(view, request)

                        val reqHost = request?.url?.host?.lowercase().orEmpty()
                        val isMainFrame = request?.isForMainFrame == true

                        if (!isMainFrame && isAdUrl(reqUrl, reqHost, normalizedAds)) {
                            return emptyResponse()
                        }

                        if (!isMainFrame && isBlockedStaticAsset(reqUrl)) {
                            return emptyResponse()
                        }

                        if (reqUrl.startsWith("http", ignoreCase = true) &&
                            isLikelyVideoUrl(reqUrl, reqHost, isMainFrame, compiledRules)
                        ) {
                            if (finished.compareAndSet(false, true)) {
                                val headers = LinkedHashMap<String, String>()
                                initialHeaders.forEach { (k, v) ->
                                    if (k.isNotBlank() && v.isNotBlank()) headers[k] = v
                                }
                                request?.requestHeaders?.forEach { (k, v) ->
                                    if (k.isNotBlank() && v.isNotBlank()) headers[k] = v
                                }
                                if (headers.keys.none { it.equals("User-Agent", ignoreCase = true) }) {
                                    headers["User-Agent"] = resolvedUa
                                }
                                if (headers.keys.none { it.equals("Referer", ignoreCase = true) }) {
                                    headers["Referer"] = pageUrl
                                }
                                if (!pageOrigin.isNullOrBlank() &&
                                    headers.keys.none { it.equals("Origin", ignoreCase = true) }
                                ) {
                                    headers["Origin"] = pageOrigin
                                }
                                runCatching {
                                    CookieManager.getInstance().getCookie(reqUrl)?.takeIf { it.isNotBlank() }?.let {
                                        headers["Cookie"] = it
                                    }
                                }
                                cleanup()
                                if (cont.isActive) {
                                    cont.resume(VodPlayResult(url = reqUrl, headers = headers, parse = 0))
                                }
                            }
                            return emptyResponse()
                        }

                        return super.shouldInterceptRequest(view, request)
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        if (!finished.get() && clickJs.isNotBlank()) {
                            runCatching {
                                view?.evaluateJavascript(clickJs, null)
                            }
                        }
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
                    finished.set(true)
                    cleanup()
                }

                val extraHeaders = initialHeaders.filterKeys {
                    !it.equals("User-Agent", ignoreCase = true)
                }
                try {
                    webView.loadUrl(pageUrl, extraHeaders)
                } catch (_: Throwable) {
                    finished.set(true)
                    cleanup()
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
    }

    private fun emptyResponse(): WebResourceResponse =
        WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))

    private fun isAdUrl(url: String, host: String, normalizedAds: List<String>): Boolean {
        if (normalizedAds.isEmpty()) return false
        val lowerUrl = url.lowercase()
        return normalizedAds.any { ad ->
            (host.isNotEmpty() && host.contains(ad)) || lowerUrl.contains(ad)
        }
    }

    private fun isBlockedStaticAsset(url: String): Boolean {
        val clean = url.substringBefore('?').substringBefore('#').lowercase()
        return blockedAssetExtensions.any { clean.endsWith(it) }
    }

    private fun isLikelyVideoUrl(
        url: String,
        host: String,
        isMainFrame: Boolean,
        compiledRules: List<CompiledRule>,
    ): Boolean {
        val clean = url.substringBefore('?').substringBefore('#').lowercase()
        if (ignoredVideoExtensions.any { clean.endsWith(it) }) return false
        if (videoExtensions.any { clean.endsWith(it) }) return true

        if (isMainFrame || clean.endsWith(".html") || clean.endsWith(".htm")) return false

        val lower = url.lowercase()
        if (lower.contains(".m3u8?") || lower.contains(".mp4?") ||
            lower.contains("type=m3u8") || lower.contains("format=m3u8") ||
            lower.contains("m3u8")
        ) {
            return true
        }

        if (compiledRules.isNotEmpty()) {
            for (rule in compiledRules) {
                val hostMatched = rule.hosts.any { h ->
                    h == "*" || (host.isNotEmpty() && host.contains(h)) || lower.contains(h)
                }
                if (hostMatched && rule.regexes.any { it.containsMatchIn(url) }) {
                    return true
                }
            }
        }

        return false
    }
}
