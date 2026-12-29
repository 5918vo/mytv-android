package top.yogiczy.mytv.core.data.repositories.vod

import android.util.Base64
import android.util.Xml
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import top.yogiczy.mytv.core.data.entities.vod.VodCategory
import top.yogiczy.mytv.core.data.entities.vod.VodConfig
import top.yogiczy.mytv.core.data.entities.vod.VodDetail
import top.yogiczy.mytv.core.data.entities.vod.VodEpisode
import top.yogiczy.mytv.core.data.entities.vod.VodFilterGroup
import top.yogiczy.mytv.core.data.entities.vod.VodFilterOption
import top.yogiczy.mytv.core.data.entities.vod.VodHomeResult
import top.yogiczy.mytv.core.data.entities.vod.VodItem
import top.yogiczy.mytv.core.data.entities.vod.VodLiveSource
import top.yogiczy.mytv.core.data.entities.vod.VodPageResult
import top.yogiczy.mytv.core.data.entities.vod.VodParse
import top.yogiczy.mytv.core.data.entities.vod.VodPlayLine
import top.yogiczy.mytv.core.data.entities.vod.VodPlayResult
import top.yogiczy.mytv.core.data.entities.vod.VodRepoEntry
import top.yogiczy.mytv.core.data.entities.vod.VodRule
import top.yogiczy.mytv.core.data.entities.vod.VodSearchResult
import top.yogiczy.mytv.core.data.entities.vod.VodSite
import top.yogiczy.mytv.core.data.entities.vod.VodSubtitle
import top.yogiczy.mytv.core.data.network.DohDns
import java.io.IOException
import java.io.StringReader
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * TVBox / CatVod 与苹果 CMS 点播仓库。
 *
 * 完整支持：
 * - 单仓 JSON、多仓 `urls`、双层仓库 `storeHouse`、Base64 `**` 包装、整行 `//` 注释
 * - `type=0` XML 采集、`type=1` 苹果 CMS JSON、`type=3` JAR 爬虫、`type=4` 远程自定义 JSON API
 * - 顶层 `parses` / `flags` / `rules` / `ads` 解析
 * - `homeContent(filter=true)` 分类筛选/排序 `filters` 与 `extend` 透传
 * - `playerContent` 多清晰度数组 URL、`jx=1` 官解轮询、`@Referer=...` 头部内联 URL
 */
object VodRepository {
    private const val TVBOX_USER_AGENT = "okhttp/3.12.11"
    private const val CONFIG_CACHE_TTL_MS = 5 * 60_000L
    private const val HOME_CACHE_TTL_MS = 5 * 60_000L
    private const val CATEGORY_CACHE_TTL_MS = 3 * 60_000L
    private const val DETAIL_CACHE_TTL_MS = 10 * 60_000L
    private const val PLAY_URL_CACHE_TTL_MS = 90_000L
    private const val MAX_CACHE_ENTRIES = 64
    private const val MAX_PLAY_CACHE_ENTRIES = 16
    private const val SEARCH_SITE_TIMEOUT_MS = 4_500L
    private const val MAX_SEARCH_RESULTS_PER_SITE = 8

    private val searchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private class TtlCache<V>(
        private val ttlMs: Long,
        private val maxEntries: Int = MAX_CACHE_ENTRIES,
    ) {
        private data class Entry<V>(
            val value: V,
            val createdAtMs: Long,
            val expiresAtMs: Long,
        )

        private val map = ConcurrentHashMap<String, Entry<V>>()

        fun get(key: String): V? {
            val entry = map[key] ?: return null
            if (System.currentTimeMillis() >= entry.expiresAtMs) {
                map.remove(key, entry)
                return null
            }
            return entry.value
        }

        fun put(key: String, value: V) {
            val now = System.currentTimeMillis()
            map[key] = Entry(value = value, createdAtMs = now, expiresAtMs = now + ttlMs)
            if (map.size > maxEntries) {
                evict(now)
            }
        }

        fun clear() {
            map.clear()
        }

        private fun evict(now: Long) {
            val iter = map.entries.iterator()
            while (iter.hasNext()) {
                val e = iter.next()
                if (now >= e.value.expiresAtMs) {
                    iter.remove()
                }
            }
            while (map.size > maxEntries) {
                val oldest = map.entries.minByOrNull { it.value.createdAtMs } ?: break
                map.remove(oldest.key, oldest.value)
            }
        }
    }

    private val configCache = TtlCache<VodConfig>(CONFIG_CACHE_TTL_MS)
    private val homeCache = TtlCache<VodHomeResult>(HOME_CACHE_TTL_MS)
    private val categoryCache = TtlCache<VodPageResult>(CATEGORY_CACHE_TTL_MS)
    private val detailCache = TtlCache<VodDetail>(DETAIL_CACHE_TTL_MS)
    private val playUrlCache = TtlCache<VodPlayResult>(PLAY_URL_CACHE_TTL_MS, MAX_PLAY_CACHE_ENTRIES)

    fun clearCache() {
        configCache.clear()
        homeCache.clear()
        categoryCache.clear()
        detailCache.clear()
        playUrlCache.clear()
        SpiderLoader.clearInstances()
        DohDns.clearCache()
    }

    private val client = OkHttpClient.Builder()
        .dns(DohDns)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /**
     * 解析 TVBox 常见的 `@Referer=...@User-Agent=...` 内联头部 URL（同时用于 `vod_pic` 海报和视频流）。
     */
    fun parseHeaderUrl(rawUrl: String): Pair<String, Map<String, String>> {
        val trimmed = rawUrl.trim()
        val atIdx = trimmed.indexOf('@')
        if (atIdx <= 0) return trimmed to emptyMap()

        // 仅当 `@` 之后存在 `Key=Value` 结构才按内联头拆解（避免误伤 URL 路径中的 `@`）
        val tail = trimmed.substring(atIdx + 1)
        if (!tail.contains('=')) return trimmed to emptyMap()

        val cleanUrl = trimmed.substring(0, atIdx).trim()
        val headers = LinkedHashMap<String, String>()
        for (segment in tail.split('@')) {
            val eqIdx = segment.indexOf('=')
            if (eqIdx > 0) {
                val key = segment.substring(0, eqIdx).trim()
                val value = segment.substring(eqIdx + 1).trim()
                if (key.isNotEmpty() && value.isNotEmpty()) {
                    headers[key] = value
                }
            }
        }
        return cleanUrl to headers
    }

    suspend fun fetchConfig(
        sourceUrl: String,
        forceRefresh: Boolean = false,
    ): Result<VodConfig> {
        val trimmed = sourceUrl.trim()
        if (trimmed.isEmpty()) return Result.failure(IOException("点播订阅地址为空"))
        if (!forceRefresh) {
            configCache.get(trimmed)?.let { return Result.success(it) }
        }
        return runCatching {
            val raw = fetchText(trimmed)
        val decoded = decodeTvboxPayload(raw)
        val cleaned = stripJsonComments(decoded)
        val root = try {
            json.parseToJsonElement(cleaned) as? JsonObject
                ?: throw IOException("配置不是 JSON 对象")
        } catch (ex: Exception) {
            throw IOException("配置不是有效 JSON（可能返回了网页、加密内容或网关错误）")
        }

        // 情况 0A：双层多仓配置（storeHouse）
        val storeHouse = root["storeHouse"].asArrayOrNull()
        if (storeHouse != null && storeHouse.isNotEmpty() && !root.containsKey("sites")) {
            val repos = buildList {
                for (el in storeHouse) {
                    val obj = el as? JsonObject ?: continue
                    val repoUrl = obj.str("sourceUrl").ifEmpty { obj.str("url") }
                    if (repoUrl.startsWith("http", ignoreCase = true)) {
                        add(VodRepoEntry(name = obj.str("sourceName").ifEmpty { obj.str("name").ifEmpty { repoUrl } }, url = repoUrl))
                    }
                }
            }
            return@runCatching VodConfig(sourceUrl = trimmed, repoEntries = repos)
        }

        // 情况 0B：单层多仓配置（urls）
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
            return@runCatching VodConfig(sourceUrl = trimmed, repoEntries = repos)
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

        // 情况 B：标准 TVBox 配置 JSON
        val spiderSpec = resolveRelativeJarSpec(trimmed, root.str("spider"))
        val sitesArray = root["sites"].asArrayOrNull() ?: JsonArray(emptyList())
        val livesArray = root["lives"].asArrayOrNull() ?: JsonArray(emptyList())
        val parses = parseParses(root["parses"])
        val flags = parseStringList(root["flags"])
        val rules = parseRules(root["rules"])
        val ads = parseStringList(root["ads"])
        val liveSources = parseLiveSources(trimmed, livesArray)

        val directSites = mutableListOf<VodSite>()
        var skippedSpiderCount = 0

        for (element in sitesArray) {
            val obj = element as? JsonObject ?: continue
            val type = obj.intOrNull("type") ?: continue
            val api = obj.str("api")
            val name = obj.str("name")
            val key = obj.str("key").ifEmpty { name }
            val searchable = (obj.intOrNull("searchable") ?: 1) != 0
            val changeable = (obj.intOrNull("changeable") ?: 1) != 0
            val ext = obj["ext"].asRawExtString()
            val siteJar = resolveRelativeJarSpec(trimmed, obj.str("jar")).ifEmpty { spiderSpec }
            val siteCategories = parseStringList(obj["categories"])
            val siteHeader = parseHeaders(obj["header"])

            when {
                (type == 0 || type == 1 || type == 4) && api.startsWith("http", ignoreCase = true) -> {
                    directSites.add(
                        VodSite(
                            key = key,
                            name = name.ifEmpty { key },
                            api = api,
                            type = type,
                            searchable = searchable,
                            changeable = changeable,
                            ext = ext,
                            jar = siteJar,
                            categories = siteCategories,
                            header = siteHeader,
                        )
                    )
                }
                type == 3 && api.startsWith("csp_", ignoreCase = true) && siteJar.isNotEmpty() -> {
                    directSites.add(
                        VodSite(
                            key = key,
                            name = name.ifEmpty { key },
                            api = api,
                            type = 3,
                            searchable = searchable,
                            changeable = changeable,
                            ext = ext,
                            jar = siteJar,
                            categories = siteCategories,
                            header = siteHeader,
                        )
                    )
                }
                else -> skippedSpiderCount++
            }
        }

        VodConfig(
            sourceUrl = trimmed,
            spider = spiderSpec,
            sites = directSites,
            parses = parses,
            flags = flags,
            rules = rules,
            ads = ads,
            liveSources = liveSources,
            skippedSpiderCount = skippedSpiderCount,
            liveUrlCount = livesArray.size,
        )
        }.onSuccess { config ->
            if (config.sites.isNotEmpty() || config.repoEntries.isNotEmpty()) {
                configCache.put(trimmed, config)
            }
        }
    }

    suspend fun fetchHome(
        site: VodSite,
        forceRefresh: Boolean = false,
    ): Result<VodHomeResult> {
        val cacheKey = "${site.type}|${site.key}|${site.api}|${site.ext}"
        if (!forceRefresh) {
            homeCache.get(cacheKey)?.let { return Result.success(it) }
        }
        return runCatching {
        when (site.type) {
            0 -> {
                val raw = fetchText(site.api, site.header)
                if (raw.trimStart().startsWith("<")) {
                    parseXmlHome(raw)
                } else {
                    val root = parseJsonObject(raw)
                    VodHomeResult(
                        categories = filterCategories(parseCategories(root), site.categories),
                        items = parseVodItems(root),
                        filters = parseFilters(root["filters"]),
                    )
                }
            }
            3 -> {
                val root = parseJsonObject(SpiderLoader.homeContent(site, filter = true))
                val categories = filterCategories(parseCategories(root), site.categories)
                val filters = parseFilters(root["filters"])
                var items = parseVodItems(root)
                if (items.isEmpty()) {
                    runCatching {
                        val hv = SpiderLoader.homeVideoContent(site)
                        if (hv.isNotBlank()) items = parseVodItems(parseJsonObject(hv))
                    }
                }
                VodHomeResult(categories = categories, items = items, filters = filters)
            }
            4 -> {
                val query = buildString {
                    append("filter=true")
                    if (site.ext.isNotBlank()) append("&ext=${encode(site.ext)}")
                }
                val root = fetchJsonObject(appendQuery(site.api, query), site.header)
                VodHomeResult(
                    categories = filterCategories(parseCategories(root), site.categories),
                    items = parseVodItems(root),
                    filters = parseFilters(root["filters"]),
                )
            }
            else -> {
                val root = fetchJsonObject(appendQuery(site.api, "ac=detail&pg=1"), site.header)
                VodHomeResult(
                    categories = filterCategories(parseCategories(root), site.categories),
                    items = parseVodItems(root),
                    filters = parseFilters(root["filters"]),
                )
            }
        }
        }.onSuccess { result ->
            if (result.items.isNotEmpty() || result.categories.isNotEmpty()) {
                homeCache.put(cacheKey, result)
            }
        }
    }

    suspend fun fetchCategory(
        site: VodSite,
        typeId: String,
        page: Int = 1,
        extend: Map<String, String> = emptyMap(),
        forceRefresh: Boolean = false,
    ): Result<VodPageResult> {
        val cacheKey =
            "${site.type}|${site.key}|${site.api}|$typeId|$page|${extend.entries.sortedBy { it.key }.joinToString("&") { "${it.key}=${it.value}" }}"
        if (!forceRefresh) {
            categoryCache.get(cacheKey)?.let { return Result.success(it) }
        }
        return runCatching {
        when (site.type) {
            0 -> {
                val query = if (typeId.isBlank()) "ac=videolist&pg=$page" else "ac=videolist&t=${encode(typeId)}&pg=$page"
                val raw = fetchText(appendQuery(site.api, query), site.header)
                if (raw.trimStart().startsWith("<")) {
                    parseXmlPage(raw, page)
                } else {
                    val root = parseJsonObject(raw)
                    VodPageResult(
                        items = parseVodItems(root),
                        page = root.intOrNull("page") ?: page,
                        pageCount = root.intOrNull("pagecount") ?: 1,
                    )
                }
            }
            3 -> {
                val raw = if (typeId.isBlank()) {
                    SpiderLoader.homeContent(site, filter = true)
                } else {
                    SpiderLoader.categoryContent(
                        site = site,
                        tid = typeId,
                        pg = page.toString(),
                        filter = extend.isNotEmpty(),
                        extend = HashMap(extend),
                    )
                }
                val root = parseJsonObject(raw)
                VodPageResult(
                    items = parseVodItems(root),
                    page = root.intOrNull("page") ?: page,
                    pageCount = root.intOrNull("pagecount") ?: 1,
                )
            }
            4 -> {
                val query = buildString {
                    append("ac=detail&t=${encode(typeId)}&pg=$page")
                    if (extend.isNotEmpty()) {
                        val extJson = extend.entries.joinToString(",", "{", "}") { (k, v) ->
                            "\"${k.replace("\"", "\\\"")}\":\"${v.replace("\"", "\\\"")}\""
                        }
                        val extB64 = Base64.encodeToString(extJson.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                        append("&ext=${encode(extB64)}")
                    } else if (site.ext.isNotBlank()) {
                        append("&ext=${encode(site.ext)}")
                    }
                }
                val root = fetchJsonObject(appendQuery(site.api, query), site.header)
                VodPageResult(
                    items = parseVodItems(root),
                    page = root.intOrNull("page") ?: page,
                    pageCount = root.intOrNull("pagecount") ?: 1,
                )
            }
            else -> {
                val query = if (typeId.isBlank()) "ac=detail&pg=$page" else "ac=detail&t=${encode(typeId)}&pg=$page"
                val root = fetchJsonObject(appendQuery(site.api, query), site.header)
                VodPageResult(
                    items = parseVodItems(root),
                    page = root.intOrNull("page") ?: page,
                    pageCount = root.intOrNull("pagecount") ?: 1,
                )
            }
        }
        }.onSuccess { result ->
            if (result.items.isNotEmpty()) {
                categoryCache.put(cacheKey, result)
            }
        }
    }

    suspend fun search(
        site: VodSite,
        keyword: String,
        page: Int = 1,
    ): Result<VodPageResult> = runCatching {
        when (site.type) {
            0 -> {
                val raw = fetchText(appendQuery(site.api, "wd=${encode(keyword.trim())}&pg=$page"), site.header)
                if (raw.trimStart().startsWith("<")) {
                    parseXmlPage(raw, page)
                } else {
                    val root = parseJsonObject(raw)
                    VodPageResult(
                        items = parseVodItems(root),
                        page = root.intOrNull("page") ?: page,
                        pageCount = root.intOrNull("pagecount") ?: 1,
                    )
                }
            }
            3 -> {
                val root = parseJsonObject(SpiderLoader.searchContent(site, keyword.trim(), quick = false))
                VodPageResult(
                    items = parseVodItems(root),
                    page = root.intOrNull("page") ?: page,
                    pageCount = root.intOrNull("pagecount") ?: 1,
                )
            }
            4 -> {
                val query = buildString {
                    append("wd=${encode(keyword.trim())}&pg=$page")
                    if (site.ext.isNotBlank()) append("&ext=${encode(site.ext)}")
                }
                val root = fetchJsonObject(appendQuery(site.api, query), site.header)
                VodPageResult(
                    items = parseVodItems(root),
                    page = root.intOrNull("page") ?: page,
                    pageCount = root.intOrNull("pagecount") ?: 1,
                )
            }
            else -> {
                val url = appendQuery(site.api, "ac=detail&wd=${encode(keyword.trim())}&pg=$page")
                val root = fetchJsonObject(url, site.header)
                VodPageResult(
                    items = parseVodItems(root),
                    page = root.intOrNull("page") ?: page,
                    pageCount = root.intOrNull("pagecount") ?: 1,
                )
            }
        }
    }

    /**
     * 跨多个可搜索站点并发聚合搜索：
     * - 默认最多并发查询 12 个站点（信号量上限 6），单站 4.5s 硬超时隔离（防止阻塞式 JAR 反射拖慢整体返回）
     * - 每站最多取 8 条并按站点轮询交错合并，避免单个网盘站刷屏淹没直连可播站点
     */
    suspend fun searchAll(
        sites: List<VodSite>,
        keyword: String,
        maxSites: Int = 12,
        excludeSiteKey: String? = null,
    ): List<VodSearchResult> {
        val targets = sites
            .filter { it.searchable && (excludeSiteKey == null || it.key != excludeSiteKey) }
            .take(maxSites)
        if (targets.isEmpty() || keyword.isBlank()) return emptyList()

        val semaphore = Semaphore(6)
        val perSiteLists = coroutineScope {
            targets.map { site ->
                async {
                    val job = searchScope.async {
                        semaphore.withPermit {
                            runCatching {
                                search(site, keyword, page = 1).getOrNull()?.items.orEmpty()
                                    .take(MAX_SEARCH_RESULTS_PER_SITE)
                                    .map { VodSearchResult(site = site, item = it) }
                            }.getOrDefault(emptyList())
                        }
                    }
                    try {
                        withTimeoutOrNull(SEARCH_SITE_TIMEOUT_MS) { job.await() }.orEmpty()
                    } finally {
                        if (job.isActive) job.cancel()
                    }
                }
            }.awaitAll()
        }

        val nonEmpty = perSiteLists.filter { it.isNotEmpty() }
        if (nonEmpty.isEmpty()) return emptyList()

        val maxLen = nonEmpty.maxOf { it.size }
        return buildList(nonEmpty.sumOf { it.size }) {
            for (i in 0 until maxLen) {
                for (siteList in nonEmpty) {
                    if (i < siteList.size) {
                        add(siteList[i])
                    }
                }
            }
        }
    }

    suspend fun fetchDetail(site: VodSite, vodId: String): Result<VodDetail> {
        if (vodId.startsWith("msearch:", ignoreCase = true)) {
            return Result.failure(IOException("msearch_redirect"))
        }
        val cacheKey = "${site.type}|${site.key}|${site.api}|$vodId"
        detailCache.get(cacheKey)?.let { return Result.success(it) }

        return runCatching {
            if (site.type == 0) {
                val raw = fetchText(appendQuery(site.api, "ac=videolist&ids=${encode(vodId)}"), site.header)
                if (raw.trimStart().startsWith("<")) {
                    return@runCatching parseXmlDetail(raw, vodId)
                }
                val root = parseJsonObject(raw)
                return@runCatching parseJsonDetail(root, vodId, allowNonHttpId = false)
            }

            val root = when (site.type) {
                3 -> parseJsonObject(SpiderLoader.detailContent(site, vodId))
                4 -> {
                    val query = buildString {
                        append("ac=detail&ids=${encode(vodId)}")
                        if (site.ext.isNotBlank()) append("&ext=${encode(site.ext)}")
                    }
                    fetchJsonObject(appendQuery(site.api, query), site.header)
                }
                else -> fetchJsonObject(appendQuery(site.api, "ac=detail&ids=${encode(vodId)}"), site.header)
            }
            parseJsonDetail(root, vodId, allowNonHttpId = site.type == 3 || site.type == 4)
        }.onSuccess { detail ->
            if (detail.playLines.isNotEmpty()) {
                detailCache.put(cacheKey, detail)
            }
        }
    }

    suspend fun resolvePlayUrl(
        site: VodSite,
        flag: String,
        episodeUrl: String,
        allFlags: List<String>,
        config: VodConfig? = null,
    ): Result<VodPlayResult> {
        val cacheKey = "${site.type}|${site.key}|${site.api}|$flag|$episodeUrl"
        playUrlCache.get(cacheKey)?.let { return Result.success(it) }

        return runCatching {
            val baseResult = when (site.type) {
                3 -> {
                    val raw = SpiderLoader.playerContent(site, flag, episodeUrl, allFlags)
                    parsePlayerContentResult(parseJsonObject(raw))
                }
                4 -> {
                    val query = buildString {
                        append("play=${encode(episodeUrl)}&flag=${encode(flag)}")
                        if (site.ext.isNotBlank()) append("&ext=${encode(site.ext)}")
                    }
                    val root = fetchJsonObject(appendQuery(site.api, query), site.header)
                    parsePlayerContentResult(root)
                }
                else -> {
                    val (cleanUrl, inlineHeaders) = parseHeaderUrl(episodeUrl)
                    val needParse = config != null && config.flags.any { flag.contains(it, ignoreCase = true) }
                    VodPlayResult(
                        url = cleanUrl,
                        headers = site.header + inlineHeaders,
                        parse = if (needParse) 1 else 0,
                        jx = if (needParse) 1 else 0,
                    )
                }
            }

            // 若返回 jx=1 或命中顶层 flags，优先尝试顶层 parses (type=1 JSON 官解)
            if ((baseResult.jx == 1 || baseResult.parse == 1) && config != null && config.parses.isNotEmpty() &&
                baseResult.url.startsWith("http", ignoreCase = true) && !isDirectPlayableUrl(baseResult.url)
            ) {
                val parsedViaApi = tryJsonParses(baseResult.url, flag, config.parses)
                if (parsedViaApi != null) {
                    return@runCatching parsedViaApi.copy(
                        subs = parsedViaApi.subs.ifEmpty { baseResult.subs },
                    )
                }
            }

            baseResult
        }.onSuccess { resolved ->
            if (resolved.url.isNotBlank() && resolved.parse == 0) {
                playUrlCache.put(cacheKey, resolved)
            }
        }
    }

    /**
     * 静默预取下一集播放地址并写入短 TTL 缓存，确保切集/连播零等待。
     */
    suspend fun prefetchPlayUrl(
        site: VodSite,
        flag: String,
        episodeUrl: String,
        allFlags: List<String> = emptyList(),
        config: VodConfig? = null,
    ) {
        if (episodeUrl.isBlank()) return
        val cacheKey = "${site.type}|${site.key}|${site.api}|$flag|$episodeUrl"
        if (playUrlCache.get(cacheKey) != null) return
        runCatching {
            withTimeoutOrNull(6_000L) {
                resolvePlayUrl(site, flag, episodeUrl, allFlags, config)
            }
        }
    }

    private suspend fun tryJsonParses(
        targetUrl: String,
        flag: String,
        parses: List<VodParse>,
    ): VodPlayResult? {
        val jsonParses = parses.filter { p ->
            p.type == 1 && p.url.startsWith("http", ignoreCase = true) &&
                (p.flags.isEmpty() || p.flags.any { flag.contains(it, ignoreCase = true) })
        }.take(4)

        for (p in jsonParses) {
            val resolved = withTimeoutOrNull(5_000L) {
                runCatching {
                    val reqUrl = p.url + encode(targetUrl)
                    val root = fetchJsonObject(reqUrl, p.headers)
                    val parsedUrl = root.str("url")
                    if (parsedUrl.startsWith("http", ignoreCase = true)) {
                        val (clean, inlineH) = parseHeaderUrl(parsedUrl)
                        VodPlayResult(
                            url = clean,
                            headers = p.headers + parseHeaders(root["header"]) + inlineH,
                            parse = 0,
                        )
                    } else null
                }.getOrNull()
            }
            if (resolved != null) return resolved
        }
        return null
    }

    private fun parsePlayerContentResult(root: JsonObject): VodPlayResult {
        val headers = LinkedHashMap<String, String>()
        headers.putAll(parseHeaders(root["header"]))
        val parse = root.intOrNull("parse") ?: 0
        val jx = root.intOrNull("jx") ?: 0
        val click = root.str("click")

        val extraUrls = mutableListOf<Pair<String, String>>()
        val primaryRaw = when (val urlEl = root["url"]) {
            is JsonPrimitive -> urlEl.contentOrNull?.trim().orEmpty()
            is JsonArray -> {
                // TVBox 多画质数组格式：["4K", "http://...", "1080P", "http://..."] 或 ["http://..."]
                val strings = urlEl.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim() }
                    .filter { it.isNotEmpty() }
                var i = 0
                while (i < strings.size) {
                    val cur = strings[i]
                    if (cur.startsWith("http", ignoreCase = true)) {
                        extraUrls.add("线路${extraUrls.size + 1}" to cur)
                        i++
                    } else if (i + 1 < strings.size && strings[i + 1].startsWith("http", ignoreCase = true)) {
                        extraUrls.add(cur to strings[i + 1])
                        i += 2
                    } else {
                        i++
                    }
                }
                extraUrls.firstOrNull()?.second.orEmpty()
            }
            else -> ""
        }

        val (cleanUrl, inlineHeaders) = parseHeaderUrl(primaryRaw)
        headers.putAll(inlineHeaders)

        val cleanedExtraUrls = ArrayList<Pair<String, String>>(extraUrls.size)
        val extraUrlHeaders = LinkedHashMap<String, Map<String, String>>()
        for ((label, raw) in extraUrls) {
            val (qUrl, qHeaders) = parseHeaderUrl(raw)
            if (qUrl.isNotEmpty()) {
                cleanedExtraUrls.add(label to qUrl)
                if (qHeaders.isNotEmpty()) {
                    extraUrlHeaders[qUrl] = headers + qHeaders
                }
            }
        }

        val subs = parseSubtitles(root["subs"])

        return VodPlayResult(
            url = cleanUrl,
            headers = headers,
            parse = parse,
            jx = jx,
            click = click,
            extraUrls = cleanedExtraUrls,
            subs = subs,
            extraUrlHeaders = extraUrlHeaders,
        )
    }

    private fun parseSubtitles(el: JsonElement?): List<VodSubtitle> {
        val arr = el.asArrayOrNull() ?: return emptyList()
        return buildList {
            for ((idx, item) in arr.withIndex()) {
                when (item) {
                    is JsonObject -> {
                        val rawUrl = item.str("url")
                        val (cleanUrl, _) = parseHeaderUrl(rawUrl)
                        if (!cleanUrl.startsWith("http", ignoreCase = true)) continue
                        val name = item.str("name").ifEmpty { "字幕 ${idx + 1}" }
                        val lang = item.str("lang")
                        val format = normalizeSubtitleFormat(item.str("format"), cleanUrl)
                        add(VodSubtitle(url = cleanUrl, name = name, lang = lang, format = format))
                    }
                    is JsonPrimitive -> {
                        val rawUrl = item.contentOrNull?.trim().orEmpty()
                        val (cleanUrl, _) = parseHeaderUrl(rawUrl)
                        if (!cleanUrl.startsWith("http", ignoreCase = true)) continue
                        add(
                            VodSubtitle(
                                url = cleanUrl,
                                name = "外挂字幕 ${idx + 1}",
                                format = normalizeSubtitleFormat("", cleanUrl),
                            )
                        )
                    }
                    else -> Unit
                }
            }
        }
    }

    private fun normalizeSubtitleFormat(rawFormat: String, url: String): String {
        val fmt = rawFormat.trim().lowercase()
        if (fmt.contains('/')) return fmt
        return when {
            fmt == "vtt" || fmt == "webvtt" -> "text/vtt"
            fmt == "srt" || fmt == "subrip" -> "application/x-subrip"
            fmt == "ass" || fmt == "ssa" -> "text/x-ssa"
            else -> {
                val clean = url.substringBefore('?').substringBefore('#').lowercase()
                when {
                    clean.endsWith(".vtt") -> "text/vtt"
                    clean.endsWith(".ass") || clean.endsWith(".ssa") -> "text/x-ssa"
                    clean.endsWith(".srt") -> "application/x-subrip"
                    else -> "application/x-subrip"
                }
            }
        }
    }

    private fun parseLiveSources(configUrl: String, arr: JsonArray): List<VodLiveSource> {
        return buildList {
            for (item in arr) {
                val obj = item as? JsonObject ?: continue
                val rawUrl = obj.str("url")
                if (rawUrl.isNotEmpty()) {
                    val resolved = resolveRelativeUrl(configUrl, rawUrl)
                    if (resolved.startsWith("http", ignoreCase = true)) {
                        val name = obj.str("name").ifEmpty { "TVBox 直播 ${size + 1}" }
                        add(
                            VodLiveSource(
                                name = name,
                                url = resolved,
                                epg = obj.str("epg"),
                                ua = obj.str("ua"),
                            )
                        )
                    }
                } else {
                    // 兼容旧版 lives 嵌套 channels 结构
                    val channels = obj["channels"].asArrayOrNull() ?: continue
                    val groupName = obj.str("group").ifEmpty { "TVBox 直播" }
                    for (ch in channels) {
                        val chObj = ch as? JsonObject ?: continue
                        val urls = parseStringList(chObj["urls"])
                        for (u in urls) {
                            val clean = u.substringAfter("ext=", u)
                            val resolved = resolveRelativeUrl(configUrl, clean)
                            if (resolved.startsWith("http", ignoreCase = true)) {
                                add(
                                    VodLiveSource(
                                        name = chObj.str("name").ifEmpty { groupName },
                                        url = resolved,
                                        epg = chObj.str("epg"),
                                        ua = chObj.str("ua"),
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }.distinctBy { it.url }
    }

    private fun resolveRelativeUrl(configUrl: String, target: String): String {
        val trimmed = target.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("http", ignoreCase = true)) return trimmed
        return runCatching { URI(configUrl).resolve(trimmed).toString() }.getOrDefault(trimmed)
    }

    private fun parseJsonDetail(root: JsonObject, vodId: String, allowNonHttpId: Boolean): VodDetail {
        val list = root["list"].asArrayOrNull() ?: throw IOException("详情数据为空")
        val obj = list.firstOrNull().asObjectOrNull() ?: throw IOException("未找到该影片详情")

        return VodDetail(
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
                allowNonHttpId = allowNonHttpId,
            ),
        )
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

    private fun filterCategories(
        all: List<VodCategory>,
        whitelist: List<String>,
    ): List<VodCategory> {
        if (whitelist.isEmpty()) return all
        val allowed = whitelist.toSet()
        val filtered = all.filter { it.name in allowed || it.id in allowed }
        return filtered.ifEmpty { all }
    }

    private fun parseFilters(el: JsonElement?): Map<String, List<VodFilterGroup>> {
        val obj = when (el) {
            is JsonObject -> el
            is JsonPrimitive -> el.contentOrNull?.trim()?.takeIf { it.startsWith("{") }?.let {
                runCatching { json.parseToJsonElement(it) as? JsonObject }.getOrNull()
            }
            else -> null
        } ?: return emptyMap()

        return buildMap {
            for ((catId, groupArrayEl) in obj) {
                val arr = groupArrayEl.asArrayOrNull() ?: continue
                val groups = buildList {
                    for (gEl in arr) {
                        val gObj = gEl as? JsonObject ?: continue
                        val key = gObj.str("key")
                        val name = gObj.str("name").ifEmpty { key }
                        val valArr = gObj["value"].asArrayOrNull() ?: continue
                        val options = buildList {
                            for (oEl in valArr) {
                                val oObj = oEl as? JsonObject ?: continue
                                val optName = oObj.str("n")
                                val optVal = oObj.str("v")
                                if (optName.isNotEmpty()) {
                                    add(VodFilterOption(name = optName, value = optVal))
                                }
                            }
                        }
                        if (key.isNotEmpty() && options.isNotEmpty()) {
                            add(VodFilterGroup(key = key, name = name, options = options))
                        }
                    }
                }
                if (groups.isNotEmpty()) put(catId, groups)
            }
        }
    }

    private fun parseParses(el: JsonElement?): List<VodParse> {
        val arr = el.asArrayOrNull() ?: return emptyList()
        return buildList {
            for (item in arr) {
                val obj = item as? JsonObject ?: continue
                val url = obj.str("url")
                if (!url.startsWith("http", ignoreCase = true)) continue
                val name = obj.str("name").ifEmpty { "解析${size + 1}" }
                val type = obj.intOrNull("type") ?: 0
                val extObj = obj["ext"].asObjectOrNull()
                val headers = parseHeaders(extObj?.get("header"))
                val flags = parseStringList(extObj?.get("flag"))
                add(VodParse(name = name, type = type, url = url, headers = headers, flags = flags))
            }
        }
    }

    private fun parseRules(el: JsonElement?): List<VodRule> {
        val arr = el.asArrayOrNull() ?: return emptyList()
        return buildList {
            for (item in arr) {
                val obj = item as? JsonObject ?: continue
                val hosts = parseStringList(obj["hosts"])
                val regex = parseStringList(obj["regex"])
                if (hosts.isNotEmpty() && regex.isNotEmpty()) {
                    add(VodRule(name = obj.str("name"), hosts = hosts, regex = regex))
                }
            }
        }
    }

    private fun parseStringList(el: JsonElement?): List<String> {
        val arr = el.asArrayOrNull() ?: return emptyList()
        return arr.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim() }.filter { it.isNotEmpty() }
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

    // ==================== type=0 苹果 CMS XML 解析 ====================

    private fun parseXmlHome(xml: String): VodHomeResult {
        val categories = mutableListOf<VodCategory>()
        val items = mutableListOf<VodItem>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))

        var inVideo = false
        var vId = ""; var vName = ""; var vPic = ""; var vNote = ""; var vType = ""
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name.lowercase()) {
                    "ty" -> {
                        val id = parser.getAttributeValue(null, "id").orEmpty().trim()
                        val name = runCatching { parser.nextText().trim() }.getOrDefault("")
                        if (id.isNotEmpty() && name.isNotEmpty()) {
                            categories.add(VodCategory(id = id, name = name))
                        }
                    }
                    "video" -> {
                        inVideo = true
                        vId = ""; vName = ""; vPic = ""; vNote = ""; vType = ""
                    }
                    "id" -> if (inVideo) vId = runCatching { parser.nextText().trim() }.getOrDefault("")
                    "name" -> if (inVideo) vName = runCatching { parser.nextText().trim() }.getOrDefault("")
                    "pic" -> if (inVideo) vPic = runCatching { parser.nextText().trim() }.getOrDefault("")
                    "note" -> if (inVideo) vNote = runCatching { parser.nextText().trim() }.getOrDefault("")
                    "type" -> if (inVideo) vType = runCatching { parser.nextText().trim() }.getOrDefault("")
                }
                XmlPullParser.END_TAG -> if (parser.name.equals("video", ignoreCase = true)) {
                    inVideo = false
                    if (vId.isNotEmpty() && vName.isNotEmpty()) {
                        items.add(VodItem(id = vId, name = vName, pic = vPic, remarks = vNote, typeName = vType))
                    }
                }
            }
            event = parser.next()
        }
        return VodHomeResult(categories = categories, items = items)
    }

    private fun parseXmlPage(xml: String, fallbackPage: Int): VodPageResult {
        var page = fallbackPage
        var pageCount = 1
        val items = mutableListOf<VodItem>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))

        var inVideo = false
        var vId = ""; var vName = ""; var vPic = ""; var vNote = ""; var vType = ""
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name.lowercase()) {
                    "list" -> {
                        page = parser.getAttributeValue(null, "page")?.toIntOrNull() ?: fallbackPage
                        pageCount = parser.getAttributeValue(null, "pagecount")?.toIntOrNull() ?: 1
                    }
                    "video" -> {
                        inVideo = true
                        vId = ""; vName = ""; vPic = ""; vNote = ""; vType = ""
                    }
                    "id" -> if (inVideo) vId = runCatching { parser.nextText().trim() }.getOrDefault("")
                    "name" -> if (inVideo) vName = runCatching { parser.nextText().trim() }.getOrDefault("")
                    "pic" -> if (inVideo) vPic = runCatching { parser.nextText().trim() }.getOrDefault("")
                    "note" -> if (inVideo) vNote = runCatching { parser.nextText().trim() }.getOrDefault("")
                    "type" -> if (inVideo) vType = runCatching { parser.nextText().trim() }.getOrDefault("")
                }
                XmlPullParser.END_TAG -> if (parser.name.equals("video", ignoreCase = true)) {
                    inVideo = false
                    if (vId.isNotEmpty() && vName.isNotEmpty()) {
                        items.add(VodItem(id = vId, name = vName, pic = vPic, remarks = vNote, typeName = vType))
                    }
                }
            }
            event = parser.next()
        }
        return VodPageResult(items = items, page = page, pageCount = pageCount)
    }

    private fun parseXmlDetail(xml: String, vodId: String): VodDetail {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))

        var vId = vodId; var vName = ""; var vPic = ""; var vNote = ""; var vType = ""
        var vYear = ""; var vArea = ""; var vActor = ""; var vDirector = ""; var vDes = ""
        val playLines = mutableListOf<VodPlayLine>()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (parser.name.lowercase()) {
                    "id" -> vId = runCatching { parser.nextText().trim() }.getOrDefault(vodId)
                    "name" -> vName = runCatching { parser.nextText().trim() }.getOrDefault("")
                    "pic" -> vPic = runCatching { parser.nextText().trim() }.getOrDefault("")
                    "note" -> vNote = runCatching { parser.nextText().trim() }.getOrDefault("")
                    "type" -> vType = runCatching { parser.nextText().trim() }.getOrDefault("")
                    "year" -> vYear = runCatching { parser.nextText().trim() }.getOrDefault("")
                    "area" -> vArea = runCatching { parser.nextText().trim() }.getOrDefault("")
                    "actor" -> vActor = runCatching { parser.nextText().trim() }.getOrDefault("")
                    "director" -> vDirector = runCatching { parser.nextText().trim() }.getOrDefault("")
                    "des" -> vDes = stripHtmlTags(runCatching { parser.nextText() }.getOrDefault(""))
                    "dd" -> {
                        val flag = parser.getAttributeValue(null, "flag").orEmpty().trim()
                        val body = runCatching { parser.nextText() }.getOrDefault("")
                        playLines.addAll(parsePlayLines(flag, body, allowNonHttpId = false))
                    }
                }
            }
            event = parser.next()
        }

        return VodDetail(
            id = vId,
            name = vName,
            pic = vPic,
            remarks = vNote,
            typeName = vType,
            year = vYear,
            area = vArea,
            actor = vActor,
            director = vDirector,
            content = vDes,
            playLines = playLines,
        )
    }

    // ==================== 通用解析辅助 ====================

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

    private fun isDirectPlayableUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains(".m3u8") || lower.contains(".mp4") ||
            lower.contains(".flv") || lower.contains(".mkv") ||
            lower.contains("127.0.0.1:9978")
    }

    private suspend fun fetchJsonObject(
        url: String,
        headers: Map<String, String> = emptyMap(),
    ): JsonObject = parseJsonObject(fetchText(url, headers))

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

    private suspend fun fetchText(
        url: String,
        headers: Map<String, String> = emptyMap(),
    ): String = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", TVBOX_USER_AGENT)
            .get()
        headers.forEach { (k, v) -> builder.header(k, v) }
        client.newCall(builder.build()).execute().use { response ->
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
