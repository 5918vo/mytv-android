package top.yogiczy.mytv.tv.utlis

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request
import top.yogiczy.mytv.core.data.entities.channel.Channel
import top.yogiczy.mytv.core.data.entities.channel.ChannelGroupList
import top.yogiczy.mytv.core.data.repositories.iptv.parser.IptvParser
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

@Serializable
data class SourceCheckChannelResult(
    val name: String,
    val urlCount: Int,
    val ok: Boolean,
    val bestLatencyMs: Long? = null,
    val statusText: String = "",
)

@Serializable
data class SourceCheckGroupResult(
    val name: String,
    val total: Int,
    val alive: Int,
    val channels: List<SourceCheckChannelResult>,
)

@Serializable
data class SourceCheckReport(
    val groupCount: Int,
    val channelCount: Int,
    val aliveChannelCount: Int,
    val totalUrlCount: Int,
    val aliveUrlCount: Int,
    val deadUrlCount: Int,
    val filteredM3u: String,
    val groups: List<SourceCheckGroupResult>,
)

private data class UrlProbeResult(
    val ok: Boolean,
    val latencyMs: Long? = null,
    val statusText: String = "",
)

/**
 * TV 端直播源解析、并发连通性测速与死链过滤工具。
 * 在 TV 本机网络环境（含 IPv6）下探测，避免浏览器 CORS 限制并反映真实可用性。
 */
object IptvSourceChecker {
    private val fetchClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val probeClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .callTimeout(6, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun check(
        type: String,
        url: String,
        filePath: String,
        content: String,
        userAgent: String,
    ): SourceCheckReport {
        val raw = when (type) {
            "url" -> fetchFromUrl(url.trim(), userAgent)
            "file" -> withContext(Dispatchers.IO) {
                val file = File(filePath.trim())
                if (!file.exists()) throw IOException("文件不存在：$filePath")
                file.readText()
            }
            "content" -> content
            else -> throw IOException("不支持的订阅源类型：$type")
        }

        val parser = IptvParser.instances.first { it.isSupport(url, raw) }
        val groups = parser.parse(raw)
        val probeResults = probeAllUrls(groups, userAgent, concurrency = 10)

        val groupResults = mutableListOf<SourceCheckGroupResult>()
        val m3uBuilder = StringBuilder("#EXTM3U\n")
        var totalChannels = 0
        var aliveChannels = 0

        for (group in groups) {
            val channelResults = mutableListOf<SourceCheckChannelResult>()
            var groupAlive = 0

            for (channel in group.channelList) {
                totalChannels++
                val validUrls = channel.urlList
                    .filter { probeResults[it]?.ok == true }
                    .sortedBy { probeResults[it]?.latencyMs ?: Long.MAX_VALUE }

                val isAlive = validUrls.isNotEmpty()
                if (isAlive) {
                    aliveChannels++
                    groupAlive++
                    for (u in validUrls) {
                        appendExtInf(m3uBuilder, group.name, channel)
                        m3uBuilder.append(u).append('\n')
                    }
                }

                val best = channel.urlList
                    .mapNotNull { probeResults[it] }
                    .sortedWith(
                        compareByDescending<UrlProbeResult> { it.ok }
                            .thenBy { it.latencyMs ?: Long.MAX_VALUE }
                    )
                    .firstOrNull()

                channelResults.add(
                    SourceCheckChannelResult(
                        name = channel.name,
                        urlCount = channel.urlList.size,
                        ok = isAlive,
                        bestLatencyMs = best?.latencyMs,
                        statusText = best?.statusText ?: "未知",
                    )
                )
            }

            groupResults.add(
                SourceCheckGroupResult(
                    name = group.name.ifBlank { "未分组" },
                    total = group.channelList.size,
                    alive = groupAlive,
                    channels = channelResults.take(80),
                )
            )
        }

        val aliveUrls = probeResults.values.count { it.ok }
        val deadUrls = probeResults.values.count { !it.ok }

        return SourceCheckReport(
            groupCount = groups.size,
            channelCount = totalChannels,
            aliveChannelCount = aliveChannels,
            totalUrlCount = probeResults.size,
            aliveUrlCount = aliveUrls,
            deadUrlCount = deadUrls,
            filteredM3u = m3uBuilder.toString(),
            groups = groupResults,
        )
    }

    private suspend fun fetchFromUrl(url: String, userAgent: String): String =
        withContext(Dispatchers.IO) {
            if (url.isEmpty()) throw IOException("订阅源链接为空")
            val builder = Request.Builder().url(url).get()
            if (userAgent.isNotBlank()) {
                builder.header("User-Agent", userAgent)
            }
            fetchClient.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("拉取订阅源失败：HTTP ${response.code}")
                }
                response.body?.string() ?: throw IOException("订阅源响应为空")
            }
        }

    private suspend fun probeAllUrls(
        groups: ChannelGroupList,
        userAgent: String,
        concurrency: Int,
    ): Map<String, UrlProbeResult> = coroutineScope {
        val urls = groups.flatMap { g -> g.channelList.flatMap { it.urlList } }.distinct()
        if (urls.isEmpty()) return@coroutineScope emptyMap()

        val semaphore = Semaphore(concurrency)
        val results = ConcurrentHashMap<String, UrlProbeResult>()

        urls.map { url ->
            async(Dispatchers.IO) {
                results[url] = semaphore.withPermit {
                    probeSingle(url, userAgent)
                }
            }
        }.awaitAll()

        results
    }

    private fun probeSingle(url: String, userAgent: String): UrlProbeResult {
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return UrlProbeResult(ok = true, statusText = "跳过(非HTTP)")
        }

        val startNs = System.nanoTime()
        return try {
            val builder = Request.Builder()
                .url(trimmed)
                .get()
                .header("Range", "bytes=0-0")
            if (userAgent.isNotBlank()) {
                builder.header("User-Agent", userAgent)
            }
            probeClient.newCall(builder.build()).execute().use { response ->
                val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
                val code = response.code
                val ok = code in 200..399
                UrlProbeResult(
                    ok = ok,
                    latencyMs = latencyMs,
                    statusText = if (ok) "${latencyMs}ms" else "HTTP $code",
                )
            }
        } catch (ex: Exception) {
            val msg = ex.message?.take(24) ?: ex.javaClass.simpleName
            UrlProbeResult(ok = false, statusText = msg.ifBlank { "连接失败" })
        }
    }

    private fun appendExtInf(sb: StringBuilder, groupName: String, channel: Channel) {
        sb.append("#EXTINF:-1")
        if (channel.epgName.isNotBlank()) {
            sb.append(" tvg-name=\"").append(escapeAttr(channel.epgName)).append('"')
        }
        if (!channel.logo.isNullOrBlank()) {
            sb.append(" tvg-logo=\"").append(escapeAttr(channel.logo!!)).append('"')
        }
        if (groupName.isNotBlank()) {
            sb.append(" group-title=\"").append(escapeAttr(groupName)).append('"')
        }
        sb.append(',').append(escapeAttr(channel.name)).append('\n')
    }

    private fun escapeAttr(value: String): String =
        value.replace("\"", "'").replace("\n", " ").replace("\r", " ")
}
