package top.yogiczy.mytv.tv.dlna

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import top.yogiczy.mytv.core.data.network.DohDns
import top.yogiczy.mytv.core.data.utils.Loggable
import top.yogiczy.mytv.tv.ui.utils.Configs
import top.yogiczy.mytv.tv.utlis.VodCastEpisode
import top.yogiczy.mytv.tv.utlis.VodDirectPlayRequest
import java.io.IOException
import java.net.URI
import java.net.URLDecoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

const val BILIBILI_DESKTOP_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
const val BILIBILI_REFERER = "https://www.bilibili.com/"
const val BILIBILI_ORIGIN = "https://www.bilibili.com"

private val bilibiliHostHints = listOf(
    "bilivideo.com",
    "bilivideo.cn",
    "hdslb.com",
    "bilibili.com",
    "b23.tv",
    "mountaintoys",
    "mcdn",
    "szbdyd",
)

/**
 * 为直链投屏或 DLNA 播放地址自动补全必要请求头（如 B站 CDN 防盗链 Referer / Origin / Desktop UA）。
 */
fun buildDirectPlayHeaders(
    url: String,
    extra: Map<String, String> = emptyMap(),
): Map<String, String> {
    val result = LinkedHashMap<String, String>()
    extra.forEach { (k, v) ->
        if (k.isNotBlank() && v.isNotBlank()) result[k] = v
    }

    val host = runCatching { URI(url.trim()).host?.lowercase().orEmpty() }.getOrDefault("")
    val lowerUrl = url.lowercase()
    val isBilibili = lowerUrl.contains("/upgcxcode/") || bilibiliHostHints.any { hint ->
        host.contains(hint) || lowerUrl.contains(hint)
    }

    if (isBilibili) {
        if (result.keys.none { it.equals("Referer", ignoreCase = true) }) {
            result["Referer"] = BILIBILI_REFERER
        }
        if (result.keys.none { it.equals("Origin", ignoreCase = true) }) {
            result["Origin"] = BILIBILI_ORIGIN
        }
        if (result.keys.none { it.equals("User-Agent", ignoreCase = true) }) {
            result["User-Agent"] = BILIBILI_DESKTOP_UA
        }
    }

    return result
}

data class BilibiliResolveResult(
    val request: VodDirectPlayRequest,
    val quality: Int,
    val qualityLabel: String,
    val width: Int = 0,
    val height: Int = 0,
)

data class BiliQrCode(
    val url: String,
    val qrcodeKey: String,
)

data class BiliQrPollResult(
    val status: String,
    val message: String,
    val cookie: String = "",
    val userName: String = "",
)

/**
 * B站分享链接 / b23.tv 短链 / BV号 / av号 高清投屏解析器与官方 Web 扫码登录客户端。
 *
 * - 未登录：优先 HTML5 直链 MP4（最高 720P），并自动回退非 HTML5 直链与 DASH
 * - 已登录（保存 `SESSDATA`）：优先 DASH `qn=120&fnval=16&fourk=1`（解锁真 1080P / 1080P60 / 4K，搭配 `MergingMediaSource` 音视频同步合流）
 */
object BilibiliCastResolver : Loggable() {
    private val b23Regex = Regex("https?://[^\\s\"'<>]*b23\\.tv/[0-9A-Za-z]+", RegexOption.IGNORE_CASE)
    private val bvidRegex = Regex("BV1[0-9A-Za-z]{9}")
    private val explicitBvidRegex = Regex("(?:[?&]bvid=|/video/)(BV1[0-9A-Za-z]{9})")
    private val aidRegex = Regex("(?i)(?:^|[\\s/?&#])av(\\d{2,})(?:$|[\\s/?&#])")
    private val pageParamRegex = Regex("[?&]p=(\\d+)", RegexOption.IGNORE_CASE)
    private val upgcxCidRegex = Regex("/upgcxcode/[^/]+/[^/]+/(\\d+)/", RegexOption.IGNORE_CASE)
    private val queryCidRegex = Regex("[?&]cid=(\\d+)", RegexOption.IGNORE_CASE)

    private val client = OkHttpClient.Builder()
        .dns(DohDns)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val fastHistoryClient = client.newBuilder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(3, TimeUnit.SECONDS)
        .callTimeout(3_500L, TimeUnit.MILLISECONDS)
        .build()

    private val probeClient = client.newBuilder()
        .connectTimeout(2, TimeUnit.SECONDS)
        .readTimeout(2, TimeUnit.SECONDS)
        .callTimeout(2_500L, TimeUnit.MILLISECONDS)
        .build()

    private data class EpisodeCacheEntry(
        val request: VodDirectPlayRequest,
        val expiresAtMs: Long,
    )

    private val episodePlayCache = ConcurrentHashMap<String, EpisodeCacheEntry>()
    private const val EPISODE_CACHE_TTL_MS = 90_000L

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun isBilibiliInput(input: String): Boolean {
        val text = input.trim()
        if (text.isEmpty()) return false
        val lower = text.lowercase()
        return lower.contains("b23.tv/") ||
            lower.contains("bilibili.com/video/") ||
            bvidRegex.containsMatchIn(text) ||
            aidRegex.containsMatchIn(text)
    }

    suspend fun requestQrCode(): BiliQrCode = withContext(Dispatchers.IO) {
        val root = fetchBilibiliJson("https://passport.bilibili.com/x/passport-login/web/qrcode/generate")
        val code = root.intOrNull("code") ?: -1
        if (code != 0) {
            throw IOException("获取 B站登录二维码失败：${root.str("message").ifEmpty { "错误码 $code" }}")
        }
        val data = root["data"] as? JsonObject
            ?: throw IOException("B站二维码接口返回为空")
        val url = data.str("url")
        val qrcodeKey = data.str("qrcode_key")
        if (url.isEmpty() || qrcodeKey.isEmpty()) {
            throw IOException("B站二维码数据无效")
        }
        BiliQrCode(url = url, qrcodeKey = qrcodeKey)
    }

    suspend fun pollQrCode(qrcodeKey: String): BiliQrPollResult = withContext(Dispatchers.IO) {
        val key = qrcodeKey.trim()
        if (key.isEmpty()) {
            return@withContext BiliQrPollResult(status = "error", message = "qrcodeKey 不能为空")
        }

        val req = Request.Builder()
            .url("https://passport.bilibili.com/x/passport-login/web/qrcode/poll?qrcode_key=$key")
            .header("User-Agent", BILIBILI_DESKTOP_UA)
            .header("Referer", BILIBILI_REFERER)
            .header("Origin", BILIBILI_ORIGIN)
            .get()
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IOException("轮询登录状态失败（HTTP ${resp.code}）")
            }
            val body = resp.body?.string().orEmpty()
            val root = json.parseToJsonElement(body) as? JsonObject
                ?: throw IOException("登录轮询返回格式异常")
            val data = root["data"] as? JsonObject
                ?: return@withContext BiliQrPollResult(status = "error", message = root.str("message").ifEmpty { "轮询响应异常" })

            val pollCode = data.intOrNull("code") ?: -1
            return@withContext when (pollCode) {
                86101 -> BiliQrPollResult(status = "waiting", message = "等待扫码或手机确认")
                86090 -> BiliQrPollResult(status = "scanned", message = "已扫码，请在 B站 App 点击确认登录")
                86038 -> BiliQrPollResult(status = "expired", message = "二维码已失效，请重新获取")
                0 -> {
                    val cookieMap = LinkedHashMap<String, String>()
                    // 1) 从 Set-Cookie 响应头提取
                    for (rawCookie in resp.headers("Set-Cookie")) {
                        val pair = rawCookie.substringBefore(';').trim()
                        val eqIdx = pair.indexOf('=')
                        if (eqIdx > 0) {
                            val k = pair.substring(0, eqIdx).trim()
                            val v = pair.substring(eqIdx + 1).trim()
                            if (k.isNotEmpty() && v.isNotEmpty()) cookieMap[k] = v
                        }
                    }
                    // 2) 兜底从 data.url 查询参数提取 SESSDATA / bili_jct / DedeUserID
                    val crossUrl = data.str("url")
                    if (crossUrl.contains('?')) {
                        val query = crossUrl.substringAfter('?')
                        for (part in query.split('&')) {
                            val eqIdx = part.indexOf('=')
                            if (eqIdx > 0) {
                                val k = part.substring(0, eqIdx).trim()
                                val rawVal = part.substring(eqIdx + 1).trim()
                                if (k in setOf("SESSDATA", "bili_jct", "DedeUserID", "DedeUserID__ckMd5", "sid") &&
                                    !cookieMap.containsKey(k) && rawVal.isNotEmpty()
                                ) {
                                    val decoded = runCatching { URLDecoder.decode(rawVal, "UTF-8") }.getOrDefault(rawVal)
                                    cookieMap[k] = decoded
                                }
                            }
                        }
                    }

                    val cookieHeader = cookieMap.entries.joinToString("; ") { "${it.key}=${it.value}" }
                    if (cookieHeader.isBlank() || !cookieMap.containsKey("SESSDATA")) {
                        BiliQrPollResult(status = "error", message = "登录成功但未获取到 SESSDATA，请重试")
                    } else {
                        val userName = fetchUserDisplayName(cookieHeader)
                        log.i("B站扫码登录成功: user=$userName, keys=${cookieMap.keys}")
                        BiliQrPollResult(
                            status = "confirmed",
                            message = "登录成功：$userName",
                            cookie = cookieHeader,
                            userName = userName,
                        )
                    }
                }
                else -> BiliQrPollResult(
                    status = "error",
                    message = data.str("message").ifEmpty { "登录状态异常（$pollCode）" },
                )
            }
        }
    }

    private fun fetchUserDisplayName(cookie: String): String {
        return runCatching {
            val navRoot = fetchBilibiliJson("https://api.bilibili.com/x/web-interface/nav", cookie)
            val navData = navRoot["data"] as? JsonObject ?: return@runCatching "B站用户"
            val uname = navData.str("uname").ifEmpty { "B站用户" }
            val vipStatus = navData.intOrNull("vipStatus") ?: 0
            if (vipStatus == 1) "$uname (大会员)" else uname
        }.getOrDefault("B站用户")
    }

    suspend fun resolve(input: String): VodDirectPlayRequest = resolveDetailed(input).request

    /**
     * 按 `(bvid, cid)` 懒解析单集（分P / 合集）真实 1080P+ / 4K DASH 流，内置 90s 短缓存供预取零等待切集。
     */
    suspend fun resolveEpisode(
        bvid: String,
        cid: Long,
        episodeName: String = "",
    ): VodDirectPlayRequest = withContext(Dispatchers.IO) {
        val cleanBvid = bvid.trim()
        if (cleanBvid.isEmpty() || cid <= 0L) {
            throw IOException("无效的 B站分集参数 (bvid=$cleanBvid, cid=$cid)")
        }
        val cookie = Configs.bilibiliCookie
        val cacheKey = "$cleanBvid|$cid|${cookie.isNotBlank()}"
        val now = System.currentTimeMillis()
        episodePlayCache[cacheKey]?.let { entry ->
            if (now < entry.expiresAtMs) {
                return@withContext entry.request
            }
            episodePlayCache.remove(cacheKey, entry)
        }

        val idParam = if (cleanBvid.startsWith("BV", ignoreCase = true)) {
            "bvid=$cleanBvid"
        } else {
            "aid=${cleanBvid.removePrefix("av").removePrefix("AV")}"
        }
        val title = episodeName.trim().ifEmpty { cleanBvid }
        val resolved = resolveStreamsForCid(
            idParam = idParam,
            cid = cid,
            fullTitle = title,
            cookie = cookie,
        ).request.copy(bilibiliBvid = cleanBvid)

        if (episodePlayCache.size >= 16) {
            val iter = episodePlayCache.entries.iterator()
            while (iter.hasNext()) {
                if (now >= iter.next().value.expiresAtMs) iter.remove()
            }
            while (episodePlayCache.size >= 16) {
                val oldestKey = episodePlayCache.entries.minByOrNull { it.value.expiresAtMs }?.key ?: break
                episodePlayCache.remove(oldestKey)
            }
        }
        episodePlayCache[cacheKey] = EpisodeCacheEntry(
            request = resolved,
            expiresAtMs = now + EPISODE_CACHE_TTL_MS,
        )
        resolved
    }

    fun isBilibiliDlnaUri(uri: String): Boolean {
        val lower = uri.lowercase()
        return lower.contains("/upgcxcode/") ||
            lower.contains("bilivideo") ||
            lower.contains("proj_source=bilibili")
    }

    /**
     * 当用户通过 B站 App 正常点击「TV 投屏」发来受限画质（360P/720P）的 DLNA 链接时：
     * 若电视端已登录 B站账号，从 `/upgcxcode/<xx>/<yy>/<cid>/` 提取精确 `cid`，
     * 查最近播放历史 `/x/web-interface/history/cursor?ps=20` 反查对应 `(bvid, cid)`，
     * 并自动升级为真 1080P+ / 4K DASH 流（失败或未命中时返回 `null` 无缝回退原链接）。
     */
    suspend fun tryUpgradeDlnaUrl(dlnaUri: String, title: String): VodDirectPlayRequest? =
        withContext(Dispatchers.IO) {
            val cookie = Configs.bilibiliCookie
            if (cookie.isBlank() || !isBilibiliDlnaUri(dlnaUri)) return@withContext null

            runCatching {
                val cid = upgcxCidRegex.find(dlnaUri)?.groupValues?.getOrNull(1)?.toLongOrNull()
                    ?: queryCidRegex.find(dlnaUri)?.groupValues?.getOrNull(1)?.toLongOrNull()
                val directBvid = explicitBvidRegex.find(dlnaUri)?.groupValues?.getOrNull(1)

                // 仅当 URL 显式携带 /video/BV1... 或 bvid=BV1... 时才走快捷路径；失败则继续回落到历史记录反查
                if (directBvid != null && cid != null && cid > 0L) {
                    runCatching {
                        resolveWithEpisodes(
                            idParam = "bvid=$directBvid",
                            bvidHint = directBvid,
                            cid = cid,
                            fallbackTitle = title.ifBlank { directBvid },
                            cookie = cookie,
                        )
                    }.getOrNull()?.let { return@runCatching it }
                }

                // 调用最近播放历史接口（3s 快速超时）匹配精确 cid（兜底按片名匹配）
                val historyRoot = fetchBilibiliJson(
                    url = "https://api.bilibili.com/x/web-interface/history/cursor?ps=20",
                    cookie = cookie,
                    httpClient = fastHistoryClient,
                )
                if ((historyRoot.intOrNull("code") ?: -1) != 0) return@runCatching null
                val list = (historyRoot["data"] as? JsonObject)?.get("list") as? JsonArray
                    ?: return@runCatching null

                val items = list.mapNotNull { it as? JsonObject }
                if (items.isEmpty()) return@runCatching null

                val matchedByCid = if (cid != null && cid > 0L) {
                    items.firstOrNull { item ->
                        val hist = item["history"] as? JsonObject
                        (hist?.longOrNull("cid") ?: 0L) == cid
                    }
                } else null

                val cleanTitle = title.trim()
                val isGenericTitle = cleanTitle.isEmpty() ||
                    cleanTitle == "DLNA 投屏视频" ||
                    cleanTitle.startsWith("http", ignoreCase = true)

                val matched = matchedByCid ?: if (!isGenericTitle) {
                    items.firstOrNull { item ->
                        val hTitle = item.str("title")
                        val hPart = (item["history"] as? JsonObject)?.str("part").orEmpty()
                        (hTitle.isNotEmpty() && (
                            hTitle.equals(cleanTitle, ignoreCase = true) ||
                                hTitle.contains(cleanTitle, ignoreCase = true) ||
                                cleanTitle.contains(hTitle, ignoreCase = true)
                            )) || (hPart.isNotEmpty() && hPart.equals(cleanTitle, ignoreCase = true))
                    }
                } else null

                if (matched == null) {
                    log.d("DLNA B站历史未命中: cid=$cid, title=$title")
                    return@runCatching null
                }

                val hist = matched["history"] as? JsonObject ?: return@runCatching null
                val resolvedCid = if (cid != null && cid > 0L) cid else (hist.longOrNull("cid") ?: 0L)
                if (resolvedCid <= 0L) return@runCatching null

                val hBvid = hist.str("bvid")
                val hOid = hist.longOrNull("oid") ?: 0L
                val hEpid = hist.longOrNull("epid") ?: 0L
                val business = hist.str("business")
                val matchedTitle = matched.str("title").ifBlank { cleanTitle.ifBlank { "B站视频" } }
                val hPart = hist.str("part")
                val fullTitle = if (hPart.isNotBlank() && !matchedTitle.contains(hPart)) {
                    "$matchedTitle · $hPart"
                } else {
                    matchedTitle
                }

                if (hBvid.isNotEmpty()) {
                    return@runCatching resolveWithEpisodes(
                        idParam = "bvid=$hBvid",
                        bvidHint = hBvid,
                        cid = resolvedCid,
                        fallbackTitle = fullTitle,
                        cookie = cookie,
                    )
                }
                if (business.equals("pgc", ignoreCase = true) && hEpid > 0L) {
                    val pgcDash = queryPgcDash(
                        "https://api.bilibili.com/pgc/player/web/playurl?ep_id=$hEpid&cid=$resolvedCid&qn=120&fnval=16&fourk=1",
                        cookie,
                    )
                    if (pgcDash != null) {
                        val baseQ = qualityToLabel(pgcDash.quality)
                        val qLabel = if (pgcDash.width > 0 && pgcDash.height > 0) {
                            "$baseQ ${pgcDash.width}x${pgcDash.height}"
                        } else baseQ
                        log.i("DLNA 自动升级 B站番剧画质: $fullTitle [$qLabel]")
                        return@runCatching VodDirectPlayRequest(
                            url = pgcDash.videoUrl,
                            title = "$fullTitle [$qLabel]",
                            headers = buildDirectPlayHeaders(pgcDash.videoUrl),
                            audioUrl = pgcDash.audioUrl,
                        )
                    }
                }
                if (hOid > 0L) {
                    return@runCatching resolveWithEpisodes(
                        idParam = "aid=$hOid",
                        bvidHint = "av$hOid",
                        cid = resolvedCid,
                        fallbackTitle = fullTitle,
                        cookie = cookie,
                    )
                }
                null
            }.onFailure { ex ->
                log.w("DLNA B站画质自动升级跳过: ${ex.message}")
            }.getOrNull()
        }

    private suspend fun resolveWithEpisodes(
        idParam: String,
        bvidHint: String,
        cid: Long,
        fallbackTitle: String,
        cookie: String,
    ): VodDirectPlayRequest = coroutineScope {
        val streamDeferred = async(Dispatchers.IO) {
            resolveStreamsForCid(
                idParam = idParam,
                cid = cid,
                fullTitle = fallbackTitle,
                cookie = cookie,
            )
        }
        val viewDeferred = async(Dispatchers.IO) {
            runCatching {
                val viewRoot = fetchBilibiliJson(
                    url = "https://api.bilibili.com/x/web-interface/view?$idParam",
                    cookie = cookie,
                    httpClient = fastHistoryClient,
                )
                if ((viewRoot.intOrNull("code") ?: -1) == 0) {
                    viewRoot["data"] as? JsonObject
                } else null
            }.getOrNull()
        }

        val resolved = streamDeferred.await()
        val viewData = viewDeferred.await()
        val resolvedBvid = viewData?.str("bvid")?.ifEmpty { bvidHint } ?: bvidHint
        val (episodes, initialIdx) = if (viewData != null) {
            extractEpisodesFromView(viewData, resolvedBvid, cid)
        } else {
            emptyList<VodCastEpisode>() to 0
        }

        val finalReq = resolved.request.copy(
            bilibiliBvid = resolvedBvid,
            bilibiliEpisodes = episodes,
            initialEpisodeIdx = initialIdx,
        )
        if (episodes.size > 1) {
            log.i("DLNA B站已加载选集: bvid=$resolvedBvid, count=${episodes.size}, initialIdx=$initialIdx")
        }
        finalReq
    }

    suspend fun resolveDetailed(input: String): BilibiliResolveResult = withContext(Dispatchers.IO) {
        val rawText = input.trim()
        if (rawText.isEmpty()) throw IOException("请输入 B站链接或 BV 号")

        // 1) 若含 b23.tv 短链，先跟随重定向展开为真实 bilibili.com/video/BV...
        val b23Url = b23Regex.find(rawText)?.value
        val expandedText = if (b23Url != null) {
            expandShortUrl(b23Url) ?: rawText
        } else {
            rawText
        }

        // 2) 提取 bvid / aid 与分 P 参数 (?p=N)
        val bvid = bvidRegex.find(expandedText)?.value ?: bvidRegex.find(rawText)?.value
        val aid = if (bvid == null) {
            aidRegex.find(expandedText)?.groupValues?.getOrNull(1)
                ?: aidRegex.find(rawText)?.groupValues?.getOrNull(1)
        } else null
        if (bvid == null && aid == null) {
            throw IOException("未识别到有效的 B站 BV 号或 av 号")
        }

        val pageNum = (pageParamRegex.find(expandedText)?.groupValues?.getOrNull(1)
            ?: pageParamRegex.find(rawText)?.groupValues?.getOrNull(1))
            ?.toIntOrNull()
            ?.coerceAtLeast(1)
            ?: 1

        val cookie = Configs.bilibiliCookie
        val isLoggedIn = cookie.isNotBlank()

        // 3) 请求稿件元数据获取 title & cid（支持多 P 分集）
        val viewQuery = if (bvid != null) "bvid=$bvid" else "aid=$aid"
        val viewRoot = fetchBilibiliJson("https://api.bilibili.com/x/web-interface/view?$viewQuery", cookie)
        val viewCode = viewRoot.intOrNull("code") ?: -1
        if (viewCode != 0) {
            val msg = viewRoot.str("message").ifEmpty { "错误码 $viewCode" }
            throw IOException("获取 B站视频信息失败：$msg")
        }
        val viewData = viewRoot["data"] as? JsonObject
            ?: throw IOException("B站视频信息为空")

        val resolvedBvid = viewData.str("bvid").ifEmpty { bvid.orEmpty() }
        val baseTitle = viewData.str("title").ifEmpty { resolvedBvid.ifEmpty { "B站视频" } }
        val pages = viewData["pages"] as? JsonArray
        val selectedPage = pages?.getOrNull(pageNum - 1) as? JsonObject
        val cid = selectedPage?.longOrNull("cid")
            ?: viewData.longOrNull("cid")
            ?: throw IOException("未找到该视频的播放分集 cid")

        val partTitle = selectedPage?.str("part").orEmpty()
        val fullTitle = if (pages != null && pages.size > 1 && partTitle.isNotBlank()) {
            "$baseTitle · P$pageNum $partTitle"
        } else {
            baseTitle
        }

        val (episodes, initialIdx) = extractEpisodesFromView(viewData, resolvedBvid, cid)
        val idParam = if (resolvedBvid.isNotEmpty()) "bvid=$resolvedBvid" else "aid=$aid"
        val result = resolveStreamsForCid(
            idParam = idParam,
            cid = cid,
            fullTitle = fullTitle,
            cookie = cookie,
        )
        result.copy(
            request = result.request.copy(
                bilibiliBvid = resolvedBvid,
                bilibiliEpisodes = episodes,
                initialEpisodeIdx = initialIdx,
            ),
        )
    }

    /**
     * 从 `/x/web-interface/view` 的 `data` 提取完整分集列表：
     * 1) 优先多P `pages`（同 `bvid` 不同 `cid`）
     * 2) 其次合集 `ugc_season.sections[].episodes`（各集自带独立 `bvid` + `cid`）
     */
    private fun extractEpisodesFromView(
        viewData: JsonObject,
        bvid: String,
        targetCid: Long,
    ): Pair<List<VodCastEpisode>, Int> {
        val pages = (viewData["pages"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
        if (pages.size > 1) {
            val eps = pages.mapIndexedNotNull { idx, pObj ->
                val pCid = pObj.longOrNull("cid") ?: return@mapIndexedNotNull null
                val pNum = pObj.intOrNull("page") ?: (idx + 1)
                val part = pObj.str("part")
                val name = if (part.isNotBlank()) part else "P$pNum"
                VodCastEpisode(name = name, cid = pCid, bvid = bvid)
            }
            if (eps.size > 1) {
                val initIdx = eps.indexOfFirst { it.cid == targetCid }.coerceAtLeast(0)
                return eps to initIdx
            }
        }

        // 兜底：若非多P稿件，检查是否属于合集 ugc_season
        val season = viewData["ugc_season"] as? JsonObject
        val sections = (season?.get("sections") as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
        for (sec in sections) {
            val rawEps = (sec["episodes"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
            if (rawEps.size <= 1) continue
            val containsTarget = rawEps.any { ep ->
                (ep.longOrNull("cid") ?: 0L) == targetCid ||
                    (bvid.isNotEmpty() && ep.str("bvid").equals(bvid, ignoreCase = true))
            }
            if (!containsTarget) continue
            val eps = rawEps.mapIndexedNotNull { idx, ep ->
                val epCid = ep.longOrNull("cid") ?: return@mapIndexedNotNull null
                val epBvid = ep.str("bvid").ifEmpty { bvid }
                val epTitle = ep.str("title").ifEmpty {
                    (ep["arc"] as? JsonObject)?.str("title").orEmpty()
                }.ifEmpty { "第${idx + 1}集" }
                VodCastEpisode(name = epTitle, cid = epCid, bvid = epBvid)
            }
            if (eps.size > 1) {
                val initIdx = eps.indexOfFirst {
                    it.cid == targetCid || (bvid.isNotEmpty() && it.bvid.equals(bvid, ignoreCase = true))
                }.coerceAtLeast(0)
                return eps to initIdx
            }
        }

        return emptyList<VodCastEpisode>() to 0
    }

    private fun resolveStreamsForCid(
        idParam: String,
        cid: Long,
        fullTitle: String,
        cookie: String,
    ): BilibiliResolveResult {
        val isLoggedIn = cookie.isNotBlank()
        var best: StreamCandidate? = null

        if (isLoggedIn) {
            // 4A) 已登录：优先请求 DASH (qn=120&fnval=16&fourk=1) 以解锁真 1080P / 1080P60 / 4K！
            best = queryDash(
                "https://api.bilibili.com/x/player/playurl?$idParam&cid=$cid&qn=120&fnval=16&fourk=1",
                cookie,
            )
            // 若 DASH 失败，再回退直链 MP4
            if (best == null) {
                best = queryProgressive(
                    "https://api.bilibili.com/x/player/playurl?$idParam&cid=$cid&qn=80&fnval=1&platform=html5&high_quality=1",
                    cookie,
                ) ?: queryProgressive(
                    "https://api.bilibili.com/x/player/playurl?$idParam&cid=$cid&qn=80&fnval=0",
                    cookie,
                )
            }
        } else {
            // 4B) 未登录：优先 HTML5 高清直链 MP4（单流含音画，通常 720P），失败或低于 720P 再试非 HTML5 与 DASH
            best = queryProgressive(
                "https://api.bilibili.com/x/player/playurl?$idParam&cid=$cid&qn=80&fnval=1&platform=html5&high_quality=1",
                cookie,
            )
            if (best == null || best.quality < 64) {
                val nonHtml5 = queryProgressive(
                    "https://api.bilibili.com/x/player/playurl?$idParam&cid=$cid&qn=80&fnval=0",
                    cookie,
                )
                if (nonHtml5 != null && (best == null || nonHtml5.quality > best.quality)) {
                    best = nonHtml5
                }

                if (best == null || best.quality < 64) {
                    val dash = queryDash(
                        "https://api.bilibili.com/x/player/playurl?$idParam&cid=$cid&qn=80&fnval=16&fourk=1",
                        cookie,
                    )
                    if (dash != null && (best == null || dash.quality > best.quality)) {
                        best = dash
                    }
                }
            }
        }

        val picked = best ?: throw IOException("无法解析该 B站视频播放流（可能需要登录/大会员或受地区限制）")
        val baseQualityLabel = qualityToLabel(picked.quality)
        val qualityLabel = if (picked.width > 0 && picked.height > 0) {
            "$baseQualityLabel ${picked.width}x${picked.height}"
        } else {
            baseQualityLabel
        }
        val headers = buildDirectPlayHeaders(picked.videoUrl)

        val videoHost = runCatching { URI(picked.videoUrl).host.orEmpty() }.getOrDefault("")
        val audioHost = if (picked.audioUrl.isNotEmpty()) {
            runCatching { URI(picked.audioUrl).host.orEmpty() }.getOrDefault("")
        } else "none"
        log.i("B站解析成功: $fullTitle [$qualityLabel] qn=${picked.quality} codec=${picked.codecId} videoHost=$videoHost audioHost=$audioHost dash=${picked.audioUrl.isNotEmpty()} loggedIn=$isLoggedIn")
        return BilibiliResolveResult(
            request = VodDirectPlayRequest(
                url = picked.videoUrl,
                title = "$fullTitle [$qualityLabel]",
                headers = headers,
                audioUrl = picked.audioUrl,
            ),
            quality = picked.quality,
            qualityLabel = qualityLabel,
            width = picked.width,
            height = picked.height,
        )
    }

    private data class StreamCandidate(
        val videoUrl: String,
        val audioUrl: String = "",
        val quality: Int = 0,
        val width: Int = 0,
        val height: Int = 0,
        val codecId: Int = 0,
    )

    private fun queryProgressive(url: String, cookie: String = ""): StreamCandidate? {
        return runCatching {
            val root = fetchBilibiliJson(url, cookie)
            if ((root.intOrNull("code") ?: -1) != 0) return null
            val data = root["data"] as? JsonObject ?: return null
            val qn = data.intOrNull("quality") ?: 0
            val durl = data["durl"] as? JsonArray ?: return null
            val first = durl.firstOrNull() as? JsonObject ?: return null
            val candidates = collectSortedBiliCdnUrls(first)
            val streamUrl = probePlayableUrl(candidates) ?: candidates.firstOrNull().orEmpty()
            if (streamUrl.startsWith("http", ignoreCase = true)) {
                StreamCandidate(videoUrl = streamUrl, quality = qn)
            } else null
        }.getOrNull()
    }

    private fun queryDash(url: String, cookie: String = ""): StreamCandidate? {
        return runCatching {
            val root = fetchBilibiliJson(url, cookie)
            if ((root.intOrNull("code") ?: -1) != 0) return null
            val data = root["data"] as? JsonObject ?: return null
            extractDashFromContainer(data)
        }.getOrNull()
    }

    private fun queryPgcDash(url: String, cookie: String = ""): StreamCandidate? {
        return runCatching {
            val root = fetchBilibiliJson(url, cookie)
            if ((root.intOrNull("code") ?: -1) != 0) return null
            val result = root["result"] as? JsonObject ?: return null
            extractDashFromContainer(result)
        }.getOrNull()
    }

    private fun extractDashFromContainer(container: JsonObject): StreamCandidate? {
        val dash = container["dash"] as? JsonObject ?: return null
        val videos = (dash["video"] as? JsonArray)?.mapNotNull { it as? JsonObject }
            ?.filter { (it.intOrNull("id") ?: 0) <= 120 }
            .orEmpty()
        if (videos.isEmpty()) return null

        // 最高清晰度优先；同清晰度优先 H.264/AVC (7)，其次 HEVC (12) 以兼容 4K，最后其他编码（如 AV1 13）
        val maxId = videos.maxOf { it.intOrNull("id") ?: 0 }
        val topTier = videos.filter { (it.intOrNull("id") ?: 0) == maxId }
            .sortedBy {
                when (it.intOrNull("codecid") ?: 0) {
                    7 -> 0
                    12 -> 1
                    else -> 2
                }
            }

        var chosenVideo: JsonObject? = null
        var videoUrl = ""
        for (vObj in topTier) {
            val candidates = collectSortedBiliCdnUrls(vObj)
            val probed = probePlayableUrl(candidates)
            if (probed != null) {
                chosenVideo = vObj
                videoUrl = probed
                break
            }
        }
        if (chosenVideo == null) {
            chosenVideo = topTier.firstOrNull() ?: return null
            videoUrl = collectSortedBiliCdnUrls(chosenVideo).firstOrNull().orEmpty()
        }
        if (!videoUrl.startsWith("http", ignoreCase = true)) return null

        val qn = chosenVideo.intOrNull("id") ?: (container.intOrNull("quality") ?: 0)
        val width = chosenVideo.intOrNull("width") ?: 0
        val height = chosenVideo.intOrNull("height") ?: 0
        val codecId = chosenVideo.intOrNull("codecid") ?: 0

        // 音频按码率降序（30280 -> 30232 -> 30216），逐条探测 baseUrl + backupUrl 直至命中 HTTP 200/206
        val audios = (dash["audio"] as? JsonArray)?.mapNotNull { it as? JsonObject }
            ?.sortedByDescending { it.intOrNull("id") ?: 0 }
            .orEmpty()
        var audioUrl = ""
        for (aObj in audios) {
            val candidates = collectSortedBiliCdnUrls(aObj)
            val probed = probePlayableUrl(candidates)
            if (probed != null) {
                audioUrl = probed
                break
            }
        }
        if (audioUrl.isEmpty() && audios.isNotEmpty()) {
            audioUrl = audios.asSequence()
                .flatMap { collectSortedBiliCdnUrls(it).asSequence() }
                .firstOrNull()
                .orEmpty()
        }

        return StreamCandidate(
            videoUrl = videoUrl,
            audioUrl = audioUrl,
            quality = qn,
            width = width,
            height = height,
            codecId = codecId,
        )
    }

    /**
     * 收集 `url`/`baseUrl`/`backupUrl` 全部候选并按 CDN 质量排序（不篡改任何已签名 URL 的 Host，避免破坏 `upsig` 校验）。
     */
    private fun collectSortedBiliCdnUrls(obj: JsonObject): List<String> {
        val candidates = LinkedHashSet<String>()
        listOf("url", "baseUrl", "base_url").forEach { key ->
            val v = obj.str(key)
            if (v.startsWith("http", ignoreCase = true)) candidates.add(v)
        }
        listOf("backupUrl", "backup_url").forEach { key ->
            (obj[key] as? JsonArray)?.forEach { el ->
                val v = (el as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                if (v.startsWith("http", ignoreCase = true)) candidates.add(v)
            }
        }
        return candidates.sortedBy { biliCdnPriority(it) }
    }

    /**
     * 使用 `Range: bytes=0-1` 快速探测候选流地址，返回首个可直连播放（HTTP 200/206）的 URL。
     */
    private fun probePlayableUrl(candidates: List<String>): String? {
        for (url in candidates.take(6)) {
            val ok = runCatching {
                val builder = Request.Builder()
                    .url(url)
                    .header("Range", "bytes=0-1")
                    .get()
                buildDirectPlayHeaders(url).forEach { (k, v) -> builder.header(k, v) }
                probeClient.newCall(builder.build()).execute().use { resp ->
                    val code = resp.code
                    if (code == 200 || code == 206) {
                        true
                    } else {
                        val h = runCatching { URI(url).host.orEmpty() }.getOrDefault("")
                        log.d("B站 CDN 探测跳过 HTTP $code ($h)")
                        false
                    }
                }
            }.getOrDefault(false)
            if (ok) return url
        }
        return null
    }

    private fun biliCdnPriority(url: String): Int {
        val host = runCatching { URI(url).host?.lowercase().orEmpty() }.getOrDefault("")
        val lower = url.lowercase()
        val isPcdnOrMcdn = host.contains("mcdn") ||
            host.contains("mountaintoys") ||
            host.contains("szbdyd") ||
            host.startsWith("xy") ||
            lower.contains("os=mcdn")
        val isBiliVideo = host.endsWith("bilivideo.com") || host.endsWith("bilivideo.cn")
        return when {
            isBiliVideo && !isPcdnOrMcdn && (host.contains("upos-sz-mirror") || host.contains("upos-hz-mirror")) -> 0
            isBiliVideo && !isPcdnOrMcdn && host.contains("upos") -> 1
            isBiliVideo && !isPcdnOrMcdn -> 2
            !isPcdnOrMcdn -> 3
            else -> 4
        }
    }

    private fun expandShortUrl(shortUrl: String): String? {
        return runCatching {
            val req = Request.Builder()
                .url(shortUrl)
                .header("User-Agent", BILIBILI_DESKTOP_UA)
                .header("Referer", BILIBILI_REFERER)
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                resp.request.url.toString()
            }
        }.getOrNull()
    }

    private fun fetchBilibiliJson(
        url: String,
        cookie: String = "",
        httpClient: OkHttpClient = client,
    ): JsonObject {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", BILIBILI_DESKTOP_UA)
            .header("Referer", BILIBILI_REFERER)
            .header("Origin", BILIBILI_ORIGIN)
            .get()
        if (cookie.isNotBlank()) {
            builder.header("Cookie", cookie)
        }
        httpClient.newCall(builder.build()).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IOException("B站接口请求失败（HTTP ${resp.code}）")
            }
            val body = resp.body?.string().orEmpty()
            return json.parseToJsonElement(body) as? JsonObject
                ?: throw IOException("B站接口返回格式异常")
        }
    }

    private fun qualityToLabel(qn: Int): String = when {
        qn >= 120 -> "4K"
        qn >= 116 -> "1080P60"
        qn >= 112 -> "1080P+"
        qn >= 80 -> "1080P"
        qn >= 64 -> "720P"
        qn >= 32 -> "480P"
        else -> "360P"
    }

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()

    private fun JsonObject.intOrNull(key: String): Int? =
        (this[key] as? JsonPrimitive)?.intOrNull

    private fun JsonObject.longOrNull(key: String): Long? =
        (this[key] as? JsonPrimitive)?.longOrNull
}
