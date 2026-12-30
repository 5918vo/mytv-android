package top.yogiczy.mytv.tv.dlna

import kotlinx.coroutines.Dispatchers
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
import top.yogiczy.mytv.tv.utlis.VodDirectPlayRequest
import java.io.IOException
import java.net.URI
import java.util.concurrent.TimeUnit

const val BILIBILI_DESKTOP_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
const val BILIBILI_REFERER = "https://www.bilibili.com"

private val bilibiliHostSuffixes = listOf(
    "bilivideo.com",
    "bilivideo.cn",
    "hdslb.com",
    "bilibili.com",
    "b23.tv",
)

/**
 * 为直链投屏或 DLNA 播放地址自动补全必要请求头（如 B站 CDN 防盗链 Referer / Desktop UA）。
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
    val isBilibili = bilibiliHostSuffixes.any { suffix ->
        host == suffix || host.endsWith(".$suffix") || lowerUrl.contains(suffix)
    }

    if (isBilibili) {
        if (result.keys.none { it.equals("Referer", ignoreCase = true) }) {
            result["Referer"] = BILIBILI_REFERER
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
)

/**
 * B站分享链接 / b23.tv 短链 / BV号 / av号 高清投屏解析器。
 *
 * 优先拉取 HTML5 高清直连 MP4（单流含音画，最高 720P/1080P）；
 * 若清晰度低于 720P 或缺失，自动回退非 HTML5 直链与 DASH 音视频分离流（优先 H.264/AVC 保证 TV 硬解兼容）。
 */
object BilibiliCastResolver : Loggable() {
    private val b23Regex = Regex("https?://[^\\s\"'<>]*b23\\.tv/[0-9A-Za-z]+", RegexOption.IGNORE_CASE)
    private val bvidRegex = Regex("BV[0-9A-Za-z]{10}")
    private val aidRegex = Regex("(?i)(?:^|[\\s/?&#])av(\\d{2,})(?:$|[\\s/?&#])")
    private val pageParamRegex = Regex("[?&]p=(\\d+)", RegexOption.IGNORE_CASE)

    private val client = OkHttpClient.Builder()
        .dns(DohDns)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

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

    suspend fun resolve(input: String): VodDirectPlayRequest = resolveDetailed(input).request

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

        // 3) 请求稿件元数据获取 title & cid（支持多 P 分集）
        val viewQuery = if (bvid != null) "bvid=$bvid" else "aid=$aid"
        val viewRoot = fetchBilibiliJson("https://api.bilibili.com/x/web-interface/view?$viewQuery")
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

        val idParam = if (resolvedBvid.isNotEmpty()) "bvid=$resolvedBvid" else "aid=$aid"

        // 4) 优先尝试 HTML5 高清直链 MP4（单流含音画，通常 720P/1080P）
        var best = queryProgressive(
            "https://api.bilibili.com/x/player/playurl?$idParam&cid=$cid&qn=80&fnval=1&platform=html5&high_quality=1"
        )

        // 5) 若 HTML5 返回清晰度 < 720P 或为空，继续尝试非 HTML5 直链与 DASH（优先 AVC/H.264）
        if (best == null || best.quality < 64) {
            val nonHtml5 = queryProgressive(
                "https://api.bilibili.com/x/player/playurl?$idParam&cid=$cid&qn=80&fnval=0"
            )
            if (nonHtml5 != null && (best == null || nonHtml5.quality > best.quality)) {
                best = nonHtml5
            }

            if (best == null || best.quality < 64) {
                val dash = queryDash(
                    "https://api.bilibili.com/x/player/playurl?$idParam&cid=$cid&qn=80&fnval=16&fourk=1"
                )
                if (dash != null && (best == null || dash.quality > best.quality)) {
                    best = dash
                }
            }
        }

        val picked = best ?: throw IOException("无法解析该 B站视频播放流（可能需要大会员或受地区限制）")
        val qualityLabel = qualityToLabel(picked.quality)
        val headers = buildDirectPlayHeaders(picked.videoUrl)

        log.i("B站解析成功: $fullTitle [$qualityLabel] dash=${picked.audioUrl.isNotEmpty()}")
        BilibiliResolveResult(
            request = VodDirectPlayRequest(
                url = picked.videoUrl,
                title = "$fullTitle [$qualityLabel]",
                headers = headers,
                audioUrl = picked.audioUrl,
            ),
            quality = picked.quality,
            qualityLabel = qualityLabel,
        )
    }

    private data class StreamCandidate(
        val videoUrl: String,
        val audioUrl: String = "",
        val quality: Int = 0,
    )

    private fun queryProgressive(url: String): StreamCandidate? {
        return runCatching {
            val root = fetchBilibiliJson(url)
            if ((root.intOrNull("code") ?: -1) != 0) return null
            val data = root["data"] as? JsonObject ?: return null
            val qn = data.intOrNull("quality") ?: 0
            val durl = data["durl"] as? JsonArray ?: return null
            val first = durl.firstOrNull() as? JsonObject ?: return null
            val streamUrl = first.str("url").ifEmpty {
                (first["backup_url"] as? JsonArray)
                    ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim() }
                    ?.firstOrNull { it.startsWith("http", ignoreCase = true) }
                    .orEmpty()
            }
            if (streamUrl.startsWith("http", ignoreCase = true)) {
                StreamCandidate(videoUrl = streamUrl, quality = qn)
            } else null
        }.getOrNull()
    }

    private fun queryDash(url: String): StreamCandidate? {
        return runCatching {
            val root = fetchBilibiliJson(url)
            if ((root.intOrNull("code") ?: -1) != 0) return null
            val data = root["data"] as? JsonObject ?: return null
            val dash = data["dash"] as? JsonObject ?: return null
            val videos = (dash["video"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
            if (videos.isEmpty()) return null

            // 优先选择清晰度最高且为 AVC/H.264 (codecid=7) 的流以保证电视硬解兼容
            val avcVideos = videos.filter { (it.intOrNull("codecid") ?: 0) == 7 }
            val bestAvc = avcVideos.maxByOrNull { it.intOrNull("id") ?: 0 }
            val bestAny = videos.maxByOrNull { it.intOrNull("id") ?: 0 }
            val chosenVideo = if (bestAvc != null && bestAny != null &&
                (bestAvc.intOrNull("id") ?: 0) >= (bestAny.intOrNull("id") ?: 0)
            ) {
                bestAvc
            } else {
                bestAvc ?: bestAny
            } ?: return null

            val videoUrl = extractDashUrl(chosenVideo)
            if (!videoUrl.startsWith("http", ignoreCase = true)) return null
            val qn = chosenVideo.intOrNull("id") ?: (data.intOrNull("quality") ?: 0)

            val audios = (dash["audio"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
            val chosenAudio = audios.maxByOrNull { it.intOrNull("id") ?: 0 }
            val audioUrl = chosenAudio?.let { extractDashUrl(it) }.orEmpty()

            StreamCandidate(
                videoUrl = videoUrl,
                audioUrl = audioUrl,
                quality = qn,
            )
        }.getOrNull()
    }

    private fun extractDashUrl(obj: JsonObject): String {
        val base = obj.str("baseUrl").ifEmpty { obj.str("base_url") }
        if (base.startsWith("http", ignoreCase = true)) return base
        val backups = (obj["backupUrl"] as? JsonArray) ?: (obj["backup_url"] as? JsonArray)
        return backups?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim() }
            ?.firstOrNull { it.startsWith("http", ignoreCase = true) }
            .orEmpty()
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

    private fun fetchBilibiliJson(url: String): JsonObject {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", BILIBILI_DESKTOP_UA)
            .header("Referer", BILIBILI_REFERER)
            .header("Origin", BILIBILI_REFERER)
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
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
