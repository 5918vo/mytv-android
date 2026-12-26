package top.yogiczy.mytv.core.data.repositories.vod

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import top.yogiczy.mytv.core.data.entities.vod.VodCategory
import top.yogiczy.mytv.core.data.entities.vod.VodConfig
import top.yogiczy.mytv.core.data.entities.vod.VodDetail
import top.yogiczy.mytv.core.data.entities.vod.VodEpisode
import top.yogiczy.mytv.core.data.entities.vod.VodHomeResult
import top.yogiczy.mytv.core.data.entities.vod.VodItem
import top.yogiczy.mytv.core.data.entities.vod.VodPageResult
import top.yogiczy.mytv.core.data.entities.vod.VodPlayLine
import top.yogiczy.mytv.core.data.entities.vod.VodPlayResult
import top.yogiczy.mytv.core.data.entities.vod.VodRepoEntry
import top.yogiczy.mytv.core.data.entities.vod.VodSearchResult
import top.yogiczy.mytv.core.data.entities.vod.VodSite
import java.io.IOException
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * 点播订阅与苹果 CMS v10 JSON 接口仓库。
 *
 * 支持两种点播订阅地址：
 * 1. TVBox 配置 JSON（自动提取 type=0/1 的直连点播站，统计并跳过需 JAR/Python 插件的 type=3 站点）
 * 2. 直接填入苹果 CMS JSON API 地址（例如 https://xxx/api.php/provide/vod/）
 */
object VodRepository {
    private const val TVBOX_USER_AGENT = "okhttp/3.12.11"

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun fetchConfig(sourceUrl: String): Result<VodConfig> = runCatching {
        val trimmed = sourceUrl.trim()
        if (trimmed.isEmpty()) throw IOException("点播订阅地址为空")

        val raw = fetchText(trimmed)
        val decoded = decodeTvboxPayload(raw)
        val cleaned = stripJsonComments(decoded)
        val root = try {
            json.parseToJsonElement(cleaned) as? JsonObject
                ?: throw IOException("配置不是 JSON 对象")
        } catch (ex: Exception) {
            throw IOException("配置不是有效 JSON（可能返回了网页、加密内容或网关错误）")
        }

        // 情况 0：TVBox 多仓配置（含 urls 数组）
        val urlsArray = root["urls"].asArrayOrNull()
        if (urlsArray != null && urlsArray.isNotEmpty() && !root.containsKey("sites")) {
            val repos = buildList {
                for (el in urlsArray) {
                    val obj = el as? JsonObject ?: continue
                    val repoUrl = obj.str("url")
                    if (repoUrl.startsWith("http", ignoreCase = true)) {
                        add(VodRepoEntry(name = obj.str("name").ifEmpty { repoUrl }, url = repoUrl))
                    }
                }
            }
            return@runCatching VodConfig(
                sourceUrl = trimmed,
                repoEntries = repos,
            )
        }

        // 情况 A：直接是苹果 CMS JSON API（含 list / class 字段）
        if (root.containsKey("list") && (root.containsKey("class") || root.containsKey("pagecount"))) {
            return@runCatching VodConfig(
                sourceUrl = trimmed,
                sites = listOf(
                    VodSite(
                        key = "direct_cms",
                        name = "直连点播源",
                        api = trimmed,
                        type = 1,
                    )
                ),
            )
        }

        // 情况 B：TVBox 配置 JSON（含 sites / lives 字段）
        val spiderSpec = resolveRelativeJarSpec(trimmed, root.str("spider"))
        val sitesArray = root["sites"].asArrayOrNull() ?: JsonArray(emptyList())
        val livesArray = root["lives"].asArrayOrNull() ?: JsonArray(emptyList())

        val directSites = mutableListOf<VodSite>()
        var skippedSpiderCount = 0

        for (element in sitesArray) {
            val obj = element as? JsonObject ?: continue
            val type = obj.intOrNull("type") ?: continue
            val api = obj.str("api")
            val name = obj.str("name")
            val key = obj.str("key").ifEmpty { name }
            val searchable = (obj.intOrNull("searchable") ?: 1) != 0
            val ext = obj["ext"].asRawExtString()
            val siteJar = resolveRelativeJarSpec(trimmed, obj.str("jar")).ifEmpty { spiderSpec }

            if (isUtilitySite(key = key, name = name, api = api)) {
                skippedSpiderCount++
                continue
            }

            if ((type == 1 || type == 0) && api.startsWith("http", ignoreCase = true)) {
                directSites.add(
                    VodSite(
                        key = key,
                        name = name.ifEmpty { key },
                        api = api,
                        type = type,
                        searchable = searchable,
                        ext = ext,
                        jar = siteJar,
                    )
                )
            } else if (type == 3 && api.startsWith("csp_", ignoreCase = true) && siteJar.isNotEmpty()) {
                directSites.add(
                    VodSite(
                        key = key,
                        name = name.ifEmpty { key },
                        api = api,
                        type = 3,
                        searchable = searchable,
                        ext = ext,
                        jar = siteJar,
                    )
                )
            } else if (type == 3) {
                skippedSpiderCount++
            }
        }

        VodConfig(
            sourceUrl = trimmed,
            spider = spiderSpec,
            sites = directSites,
            skippedSpiderCount = skippedSpiderCount,
            liveUrlCount = livesArray.size,
        )
    }

    suspend fun fetchHome(site: VodSite): Result<VodHomeResult> = runCatching {
        val root = if (site.type == 3) {
            parseJsonObject(SpiderLoader.homeContent(site, filter = false))
        } else {
            fetchJsonObject(appendQuery(site.api, "ac=detail&pg=1"))
        }
        val categories = parseCategories(root)
        val items = parseVodItems(root)
        VodHomeResult(categories = categories, items = items)
    }

    suspend fun fetchCategory(
        site: VodSite,
        typeId: String,
        page: Int = 1,
    ): Result<VodPageResult> = runCatching {
        val root = if (site.type == 3) {
            val raw = if (typeId.isBlank()) {
                SpiderLoader.homeContent(site, filter = false)
            } else {
                SpiderLoader.categoryContent(site, typeId, page.toString(), filter = false)
            }
            parseJsonObject(raw)
        } else {
            val query = if (typeId.isBlank()) {
                "ac=detail&pg=$page"
            } else {
                "ac=detail&t=${encode(typeId)}&pg=$page"
            }
            fetchJsonObject(appendQuery(site.api, query))
        }
        VodPageResult(
            items = parseVodItems(root),
            page = root.intOrNull("page") ?: page,
            pageCount = root.intOrNull("pagecount") ?: 1,
        )
    }

    suspend fun search(
        site: VodSite,
        keyword: String,
        page: Int = 1,
    ): Result<VodPageResult> = runCatching {
        val root = if (site.type == 3) {
            parseJsonObject(SpiderLoader.searchContent(site, keyword.trim(), quick = false))
        } else {
            val url = appendQuery(site.api, "ac=detail&wd=${encode(keyword.trim())}&pg=$page")
            fetchJsonObject(url)
        }
        VodPageResult(
            items = parseVodItems(root),
            page = root.intOrNull("page") ?: page,
            pageCount = root.intOrNull("pagecount") ?: 1,
        )
    }

    /**
     * 跨多个可搜索站点并发聚合搜索。
     */
    suspend fun searchAll(
        sites: List<VodSite>,
        keyword: String,
        maxSites: Int = 8,
    ): List<VodSearchResult> = coroutineScope {
        val targets = sites.filter { it.searchable }.take(maxSites)
        if (targets.isEmpty() || keyword.isBlank()) return@coroutineScope emptyList()

        val semaphore = Semaphore(4)
        targets.map { site ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    search(site, keyword, page = 1).getOrNull()?.items.orEmpty()
                        .map { VodSearchResult(site = site, item = it) }
                }
            }
        }.awaitAll().flatten()
    }

    suspend fun fetchDetail(site: VodSite, vodId: String): Result<VodDetail> = runCatching {
        val root = if (site.type == 3) {
            parseJsonObject(SpiderLoader.detailContent(site, vodId))
        } else {
            val url = appendQuery(site.api, "ac=detail&ids=${encode(vodId)}")
            fetchJsonObject(url)
        }
        val list = root["list"].asArrayOrNull() ?: throw IOException("详情数据为空")
        val obj = list.firstOrNull().asObjectOrNull() ?: throw IOException("未找到该影片详情")

        VodDetail(
            id = obj.str("vod_id").ifEmpty { vodId },
            name = obj.str("vod_name"),
            pic = obj.str("vod_pic"),
            remarks = obj.str("vod_remarks"),
            typeName = obj.str("type_name"),
            year = obj.str("vod_year"),
            area = obj.str("vod_area"),
            actor = obj.str("vod_actor"),
            director = obj.str("vod_director"),
            content = stripHtmlTags(obj.str("vod_content")),
            playLines = parsePlayLines(
                playFromRaw = obj.str("vod_play_from"),
                playUrlRaw = obj.str("vod_play_url"),
                allowNonHttpId = site.type == 3,
            ),
        )
    }

    suspend fun resolvePlayUrl(
        site: VodSite,
        flag: String,
        episodeUrl: String,
        allFlags: List<String>,
    ): Result<VodPlayResult> = runCatching {
        if (site.type != 3) {
            return@runCatching VodPlayResult(url = episodeUrl)
        }

        val root = parseJsonObject(SpiderLoader.playerContent(site, flag, episodeUrl, allFlags))
        val url = root.str("url")
        val parse = root.intOrNull("parse") ?: 0
        val headers = parseHeaders(root["header"])
        VodPlayResult(url = url, headers = headers, parse = parse)
    }

    private fun parseCategories(root: JsonObject): List<VodCategory> {
        val arr = root["class"].asArrayOrNull() ?: return emptyList()
        return buildList {
            for (el in arr) {
                val obj = el as? JsonObject ?: continue
                val id = obj.str("type_id")
                val name = obj.str("type_name")
                if (id.isNotEmpty() && name.isNotEmpty()) {
                    add(VodCategory(id = id, name = name))
                }
            }
        }
    }

    private fun parseVodItems(root: JsonObject): List<VodItem> {
        val arr = root["list"].asArrayOrNull() ?: return emptyList()
        return buildList {
            for (el in arr) {
                val obj = el as? JsonObject ?: continue
                val id = obj.str("vod_id")
                val name = obj.str("vod_name")
                if (id.isNotEmpty() && name.isNotEmpty()) {
                    add(
                        VodItem(
                            id = id,
                            name = name,
                            pic = obj.str("vod_pic"),
                            remarks = obj.str("vod_remarks"),
                            typeName = obj.str("type_name"),
                        )
                    )
                }
            }
        }
    }

    private fun parsePlayLines(
        playFromRaw: String,
        playUrlRaw: String,
        allowNonHttpId: Boolean = false,
    ): List<VodPlayLine> {
        if (playUrlRaw.isBlank()) return emptyList()
        val lineNames = playFromRaw.split("$$$")
        val lineBodies = playUrlRaw.split("$$$")

        return buildList {
            lineBodies.forEachIndexed { idx, body ->
                val episodes = buildList {
                    for (entry in body.split("#")) {
                        val trimmed = entry.trim()
                        if (trimmed.isEmpty()) continue
                        val dollarIdx = trimmed.indexOf('$')
                        val (epName, epUrl) = if (dollarIdx > 0) {
                            trimmed.substring(0, dollarIdx).trim() to trimmed.substring(dollarIdx + 1).trim()
                        } else {
                            "播放" to trimmed
                        }
                        if (epUrl.isNotEmpty() && (allowNonHttpId || epUrl.startsWith("http", ignoreCase = true))) {
                            add(VodEpisode(name = epName.ifEmpty { "第${size + 1}集" }, url = epUrl))
                        }
                    }
                }
                if (episodes.isNotEmpty()) {
                    val name = lineNames.getOrNull(idx)?.trim().orEmpty().ifEmpty { "线路${idx + 1}" }
                    add(VodPlayLine(name = name, episodes = episodes))
                }
            }
        }
    }

    private fun parseHeaders(el: JsonElement?): Map<String, String> {
        val obj = when (el) {
            is JsonObject -> el
            is JsonPrimitive -> el.contentOrNull?.takeIf { it.trimStart().startsWith("{") }?.let {
                runCatching { json.parseToJsonElement(it) as? JsonObject }.getOrNull()
            }
            else -> null
        } ?: return emptyMap()

        return buildMap {
            for ((k, v) in obj) {
                val value = (v as? JsonPrimitive)?.contentOrNull ?: continue
                if (k.isNotBlank() && value.isNotBlank()) put(k, value)
            }
        }
    }

    private suspend fun fetchJsonObject(url: String): JsonObject {
        return parseJsonObject(fetchText(url))
    }

    private fun parseJsonObject(raw: String): JsonObject {
        return try {
            json.parseToJsonElement(raw) as? JsonObject
                ?: throw IOException("接口返回格式异常（非 JSON 对象）")
        } catch (ex: IOException) {
            throw ex
        } catch (_: Exception) {
            throw IOException("接口返回不是有效 JSON")
        }
    }

    private suspend fun fetchText(url: String): String = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", TVBOX_USER_AGENT)
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}: ${response.message}")
            }
            response.body?.string() ?: throw IOException("响应内容为空")
        }
    }

    private fun appendQuery(baseUrl: String, query: String): String {
        val sep = if (baseUrl.contains('?')) '&' else '?'
        return "$baseUrl$sep$query"
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun JsonElement?.asObjectOrNull(): JsonObject? = this as? JsonObject

    private fun JsonElement?.asArrayOrNull(): JsonArray? = this as? JsonArray

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()

    private fun JsonObject.intOrNull(key: String): Int? =
        (this[key] as? JsonPrimitive)?.intOrNull

    private fun JsonElement?.asRawExtString(): String = when (this) {
        null -> ""
        is JsonPrimitive -> contentOrNull?.trim().orEmpty()
        else -> toString()
    }

    private fun isUtilitySite(key: String, name: String, api: String): Boolean {
        val apiLower = api.lowercase()
        val apiKeywords = listOf(
            "csp_config",
            "csp_push",
            "csp_market",
            "csp_local",
            "csp_doudou",
            "csp_mypan",
            "csp_alipush",
            "csp_woggconfig",
        )
        if (apiKeywords.any { apiLower.startsWith(it) }) return true

        val text = "$key $name"
        val nameKeywords = listOf(
            "配置", "云盘", "推送", "切源", "点我", "提示", "说明", "公告", "片单",
            "免费分享", "更新日期", "公众号", "防失联",
        )
        return nameKeywords.any { text.contains(it) }
    }

    private fun resolveRelativeJarSpec(configUrl: String, jarSpec: String): String {
        val trimmed = jarSpec.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("http", ignoreCase = true)) return trimmed
        return runCatching {
            val md5Idx = trimmed.indexOf(";md5;", ignoreCase = true)
            val pathPart = if (md5Idx >= 0) trimmed.substring(0, md5Idx).trim() else trimmed
            val suffix = if (md5Idx >= 0) trimmed.substring(md5Idx) else ""
            val resolved = URI(configUrl).resolve(pathPart).toString()
            resolved + suffix
        }.getOrDefault(trimmed)
    }

    /**
     * 兼容 TVBox 常见的 `任意前缀**<Base64>` 包装格式。
     */
    private fun decodeTvboxPayload(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.startsWith("{")) return trimmed
        val markerIdx = trimmed.indexOf("**")
        if (markerIdx >= 0) {
            val encoded = trimmed.substring(markerIdx + 2).replace("\\s+".toRegex(), "")
            runCatching {
                val decoded = String(Base64.decode(encoded, Base64.DEFAULT), Charsets.UTF_8)
                if (decoded.trimStart().startsWith("{")) return decoded
            }
        }
        return trimmed
    }

    /**
     * 安全去掉 TVBox JSON 中常见的整行 `//` 注释（不破坏字符串里的 `http://`）。
     */
    private fun stripJsonComments(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (line in raw.lineSequence()) {
            val trimmed = line.trimStart()
            if (trimmed.startsWith("//") || trimmed.startsWith("#")) continue
            sb.append(line).append('\n')
        }
        return sb.toString()
    }

    private fun stripHtmlTags(raw: String): String =
        raw.replace(Regex("<[^>]*>"), "").replace("&nbsp;", " ").trim()
}
