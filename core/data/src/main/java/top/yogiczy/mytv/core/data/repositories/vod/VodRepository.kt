package top.yogiczy.mytv.core.data.repositories.vod

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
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
import top.yogiczy.mytv.core.data.entities.vod.VodSite
import java.io.IOException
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
        val cleaned = stripJsonComments(raw)
        val root = try {
            json.parseToJsonElement(cleaned).jsonObject
        } catch (ex: Exception) {
            throw IOException("配置不是有效 JSON（可能返回了网页、加密内容或网关错误）")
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
        val sitesArray = root["sites"]?.jsonArray ?: JsonArray(emptyList())
        val livesArray = root["lives"]?.jsonArray ?: JsonArray(emptyList())

        val directSites = mutableListOf<VodSite>()
        var skippedSpiderCount = 0

        for (element in sitesArray) {
            val obj = element as? JsonObject ?: continue
            val type = obj["type"]?.jsonPrimitive?.intOrNull ?: continue
            val api = obj["api"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val name = obj["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val key = obj["key"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifEmpty { name }
            val searchable = (obj["searchable"]?.jsonPrimitive?.intOrNull ?: 1) != 0

            if ((type == 1 || type == 0) && api.startsWith("http", ignoreCase = true)) {
                directSites.add(
                    VodSite(
                        key = key,
                        name = name.ifEmpty { key },
                        api = api,
                        type = type,
                        searchable = searchable,
                    )
                )
            } else if (type == 3) {
                skippedSpiderCount++
            }
        }

        VodConfig(
            sourceUrl = trimmed,
            sites = directSites,
            skippedSpiderCount = skippedSpiderCount,
            liveUrlCount = livesArray.size,
        )
    }

    suspend fun fetchHome(site: VodSite): Result<VodHomeResult> = runCatching {
        val url = appendQuery(site.api, "ac=detail&pg=1")
        val root = fetchJsonObject(url)
        val categories = parseCategories(root)
        val items = parseVodItems(root)
        VodHomeResult(categories = categories, items = items)
    }

    suspend fun fetchCategory(
        site: VodSite,
        typeId: String,
        page: Int = 1,
    ): Result<VodPageResult> = runCatching {
        val query = if (typeId.isBlank()) {
            "ac=detail&pg=$page"
        } else {
            "ac=detail&t=${encode(typeId)}&pg=$page"
        }
        val root = fetchJsonObject(appendQuery(site.api, query))
        VodPageResult(
            items = parseVodItems(root),
            page = root["page"]?.jsonPrimitive?.intOrNull ?: page,
            pageCount = root["pagecount"]?.jsonPrimitive?.intOrNull ?: 1,
        )
    }

    suspend fun search(
        site: VodSite,
        keyword: String,
        page: Int = 1,
    ): Result<VodPageResult> = runCatching {
        val url = appendQuery(site.api, "ac=detail&wd=${encode(keyword.trim())}&pg=$page")
        val root = fetchJsonObject(url)
        VodPageResult(
            items = parseVodItems(root),
            page = root["page"]?.jsonPrimitive?.intOrNull ?: page,
            pageCount = root["pagecount"]?.jsonPrimitive?.intOrNull ?: 1,
        )
    }

    suspend fun fetchDetail(site: VodSite, vodId: String): Result<VodDetail> = runCatching {
        val url = appendQuery(site.api, "ac=detail&ids=${encode(vodId)}")
        val root = fetchJsonObject(url)
        val list = root["list"]?.jsonArray ?: throw IOException("详情数据为空")
        val obj = list.firstOrNull()?.jsonObject ?: throw IOException("未找到该影片详情")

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
            ),
        )
    }

    private fun parseCategories(root: JsonObject): List<VodCategory> {
        val arr = root["class"]?.jsonArray ?: return emptyList()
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
        val arr = root["list"]?.jsonArray ?: return emptyList()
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

    private fun parsePlayLines(playFromRaw: String, playUrlRaw: String): List<VodPlayLine> {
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
                        if (epUrl.startsWith("http", ignoreCase = true)) {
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

    private suspend fun fetchJsonObject(url: String): JsonObject {
        val raw = fetchText(url)
        return json.parseToJsonElement(raw).jsonObject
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

    private fun JsonObject.str(key: String): String =
        this[key]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()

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
