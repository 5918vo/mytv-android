package top.yogiczy.mytv.core.data.network

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetAddress
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * 零额外依赖的轻量级 DNS-over-HTTPS (DoH) 解析器：
 * - 优先使用 AliDNS (`223.5.5.5`) 与 DNSPod (`1.12.12.12`) 的直连 IP JSON DoH（避免递归 DNS 死锁）
 * - 内置 5 分钟内存缓存（上限 256 条）与 2 秒单次超时
 * - 失败或关闭时自动回退至 `Dns.SYSTEM`
 */
object DohDns : Dns {
    private const val CACHE_TTL_MS = 5 * 60_000L
    private const val MAX_CACHE_ENTRIES = 256

    private val dohEndpoints = listOf(
        "https://223.5.5.5/resolve",
        "https://1.12.12.12/resolve",
    )

    private val ipv4Regex = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")

    @Volatile
    var enabled: Boolean = true

    private data class CacheEntry(
        val addresses: List<InetAddress>,
        val createdAtMs: Long,
        val expiresAtMs: Long,
    )

    private val cache = ConcurrentHashMap<String, CacheEntry>()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    // 独立 OkHttpClient，显式使用 Dns.SYSTEM，避免 DoH 自身递归解析
    private val dohClient = OkHttpClient.Builder()
        .dns(Dns.SYSTEM)
        .connectTimeout(2, TimeUnit.SECONDS)
        .readTimeout(2, TimeUnit.SECONDS)
        .callTimeout(2, TimeUnit.SECONDS)
        .build()

    fun clearCache() {
        cache.clear()
    }

    override fun lookup(hostname: String): List<InetAddress> {
        val host = hostname.trim().lowercase()
        if (!enabled || host.isEmpty() || shouldBypassDoh(host)) {
            return Dns.SYSTEM.lookup(hostname)
        }

        val now = System.currentTimeMillis()
        cache[host]?.let { entry ->
            if (now < entry.expiresAtMs) {
                return entry.addresses
            }
            cache.remove(host, entry)
        }

        val resolved = queryDoh(host)
        if (resolved.isNotEmpty()) {
            putCache(host, resolved, now)
            return resolved
        }

        return Dns.SYSTEM.lookup(hostname)
    }

    private fun shouldBypassDoh(host: String): Boolean {
        if (host == "localhost" || host.endsWith(".local") || host.endsWith(".lan")) return true
        if (host.contains(':')) return true // IPv6 literal
        if (ipv4Regex.matches(host)) return true // IPv4 literal
        return false
    }

    private fun queryDoh(host: String): List<InetAddress> {
        val encodedHost = runCatching { URLEncoder.encode(host, "UTF-8") }.getOrDefault(host)
        for (endpoint in dohEndpoints) {
            val addresses = runCatching {
                val request = Request.Builder()
                    .url("$endpoint?name=$encodedHost&type=A")
                    .header("Accept", "application/dns-json")
                    .get()
                    .build()
                dohClient.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList()
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank()) return@use emptyList()
                    parseDohJson(body)
                }
            }.getOrDefault(emptyList())
            if (addresses.isNotEmpty()) return addresses
        }
        return emptyList()
    }

    private fun parseDohJson(body: String): List<InetAddress> {
        val root = json.parseToJsonElement(body) as? JsonObject ?: return emptyList()
        val status = (root["Status"] as? JsonPrimitive)?.intOrNull ?: 0
        if (status != 0) return emptyList()

        val answers = root["Answer"] as? JsonArray ?: return emptyList()
        val result = ArrayList<InetAddress>(answers.size)
        for (el in answers) {
            val obj = el as? JsonObject ?: continue
            val type = (obj["type"] as? JsonPrimitive)?.intOrNull ?: continue
            if (type != 1 && type != 28) continue // A / AAAA
            val ip = (obj["data"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            if (ip.isEmpty() || !(ipv4Regex.matches(ip) || ip.contains(':'))) continue
            runCatching { InetAddress.getByName(ip) }.getOrNull()?.let { result.add(it) }
        }
        return result
    }

    private fun putCache(host: String, addresses: List<InetAddress>, now: Long) {
        cache[host] = CacheEntry(
            addresses = addresses,
            createdAtMs = now,
            expiresAtMs = now + CACHE_TTL_MS,
        )
        if (cache.size > MAX_CACHE_ENTRIES) {
            val iter = cache.entries.iterator()
            while (iter.hasNext()) {
                if (now >= iter.next().value.expiresAtMs) iter.remove()
            }
            while (cache.size > MAX_CACHE_ENTRIES) {
                val oldest = cache.entries.minByOrNull { it.value.createdAtMs } ?: break
                cache.remove(oldest.key, oldest.value)
            }
        }
    }
}
