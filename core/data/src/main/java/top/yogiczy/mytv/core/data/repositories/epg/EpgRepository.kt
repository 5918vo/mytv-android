package top.yogiczy.mytv.core.data.repositories.epg

import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import top.yogiczy.mytv.core.data.entities.epg.Epg
import top.yogiczy.mytv.core.data.entities.epg.EpgList
import top.yogiczy.mytv.core.data.entities.epg.EpgProgramme
import top.yogiczy.mytv.core.data.entities.epg.EpgProgrammeList
import top.yogiczy.mytv.core.data.entities.epgsource.EpgSource
import top.yogiczy.mytv.core.data.network.await
import top.yogiczy.mytv.core.data.repositories.FileCacheRepository
import top.yogiczy.mytv.core.data.repositories.epg.fetcher.EpgFetcher
import top.yogiczy.mytv.core.data.utils.Logger
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * 节目单获取
 */
class EpgRepository(
    source: EpgSource,
) : FileCacheRepository("epg-${source.url.hashCode().toUInt().toString(16)}.json") {
    private val log = Logger.create(javaClass.simpleName)
    private val epgXmlRepository = EpgXmlRepository(source.url)

    /**
     * 解析节目单xml
     *
     * 优化点：
     * 1. MutableList 原地 add，消除原 O(C * P^2) 列表复制
     * 2. 零分配 ASCII 时间解析，替代每条节目新建 2 个 SimpleDateFormat
     * 3. HashSet 做频道过滤，O(C * F) -> O(C)
     * 4. 若出现乱序节目自动按 startAt 排序，保证二分查找正确性
     */
    private suspend fun parseFromXml(
        xmlString: String,
        filteredChannels: Set<String> = emptySet(),
    ): EpgList = withContext(Dispatchers.Default) {
        val startNs = System.nanoTime()

        val parser: XmlPullParser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xmlString))

        val epgBuilders = LinkedHashMap<String, EpgBuilder>()
        val hasFilter = filteredChannels.isNotEmpty()
        var totalProgrammes = 0

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG) {
                val tagName = parser.name
                if (tagName == "channel") {
                    val channelId = parser.getAttributeValue(null, "id")
                    parser.nextTag()
                    val channelName = parser.nextText()

                    if (channelId != null &&
                        (!hasFilter || filteredChannels.contains(channelName.lowercase(Locale.ROOT)))
                    ) {
                        epgBuilders[channelId] = EpgBuilder(channelName)
                    }
                } else if (tagName == "programme") {
                    val channelId = parser.getAttributeValue(null, "channel")
                    val builder = if (channelId != null) epgBuilders[channelId] else null
                    if (builder != null) {
                        val startTime = parser.getAttributeValue(null, "start")
                        val stopTime = parser.getAttributeValue(null, "stop")
                        parser.nextTag()
                        val title = parser.nextText()

                        val startAt = parseEpgTime(startTime)
                        val endAt = parseEpgTime(stopTime)
                        if (startAt < builder.lastStartAt) {
                            builder.needsSort = true
                        }
                        builder.lastStartAt = startAt
                        builder.programmes.add(
                            EpgProgramme(
                                startAt = startAt,
                                endAt = endAt,
                                title = title,
                            )
                        )
                        totalProgrammes++
                    }
                }
            }
            eventType = parser.next()
        }

        val resultList = ArrayList<Epg>(epgBuilders.size)
        for (builder in epgBuilders.values) {
            if (builder.needsSort) {
                builder.programmes.sortBy { it.startAt }
            }
            resultList.add(Epg(builder.channelName, EpgProgrammeList(builder.programmes)))
        }

        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
        log.i("解析节目单完成，共${resultList.size}个频道，${totalProgrammes}个节目，耗时${elapsedMs}ms")
        return@withContext EpgList(resultList)
    }

    /**
     * 获取节目单列表
     */
    suspend fun getEpgList(
        filteredChannels: List<String> = emptyList(),
        refreshTimeThreshold: Int,
    ): EpgList = withContext(Dispatchers.Default) {
        try {
            if (Calendar.getInstance().get(Calendar.HOUR_OF_DAY) < refreshTimeThreshold) {
                log.i("未到时间点，不刷新节目单")
                return@withContext EpgList()
            }

            val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            var freshlyParsed: EpgList? = null

            val xmlJson = getOrRefresh({ lastModified, _ ->
                dateFormat.format(System.currentTimeMillis()) != dateFormat.format(lastModified)
            }) {
                val xmlString = epgXmlRepository.getEpgXml()
                val filterSet = HashSet<String>(filteredChannels.size)
                for (name in filteredChannels) {
                    filterSet.add(name.lowercase(Locale.ROOT))
                }
                val parsed = parseFromXml(xmlString, filterSet)
                freshlyParsed = parsed
                Json.encodeToString(parsed)
            }

            // 刚解析完直接返回内存对象，避免立刻 Json.decodeFromString 二次反序列化
            freshlyParsed ?: Json.decodeFromString(xmlJson)
        } catch (ex: Exception) {
            log.e("获取节目单失败", ex)
            throw Exception(ex)
        }
    }

    private class EpgBuilder(val channelName: String) {
        val programmes = ArrayList<EpgProgramme>()
        var lastStartAt = Long.MIN_VALUE
        var needsSort = false
    }

    companion object {
        private val sharedHttpClient: OkHttpClient by lazy { OkHttpClient() }

        // 各年各月累计天数（平年），配合闰年判断实现无 Calendar 分配的 UTC 时间戳计算
        private val DAYS_BEFORE_MONTH = intArrayOf(
            0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334
        )

        /**
         * 零分配解析 XMLTV 时间格式：`yyyyMMddHHmmss` 或 `yyyyMMddHHmmss +0800` / `Z`。
         */
        internal fun parseEpgTime(raw: String?): Long {
            if (raw == null || raw.length < 14) return 0L

            val year = parseDigits(raw, 0, 4)
            val month = parseDigits(raw, 4, 2)
            val day = parseDigits(raw, 6, 2)
            val hour = parseDigits(raw, 8, 2)
            val minute = parseDigits(raw, 10, 2)
            val second = parseDigits(raw, 12, 2)
            if (year < 1970 || month !in 1..12 || day !in 1..31 ||
                hour !in 0..23 || minute !in 0..59 || second !in 0..59
            ) {
                return 0L
            }

            val days = daysSinceEpoch(year, month, day)
            val localSeconds = days * 86_400L + hour * 3_600L + minute * 60L + second

            // 解析可选时区偏移，例如 " +0800"、"-0500"、"Z"
            var pos = 14
            while (pos < raw.length && raw[pos] == ' ') pos++

            val offsetSeconds = if (pos >= raw.length) {
                TimeZone.getDefault().getOffset(localSeconds * 1000L) / 1000L
            } else when (val ch = raw[pos]) {
                'Z', 'z' -> 0L
                '+', '-' -> {
                    if (pos + 4 < raw.length) {
                        val sign = if (ch == '+') 1L else -1L
                        val tzHour = parseDigits(raw, pos + 1, 2)
                        val tzMin = parseDigits(raw, pos + 3, 2)
                        if (tzHour in 0..23 && tzMin in 0..59) {
                            sign * (tzHour * 3_600L + tzMin * 60L)
                        } else {
                            0L
                        }
                    } else {
                        0L
                    }
                }
                else -> 0L
            }

            return (localSeconds - offsetSeconds) * 1000L
        }

        private fun parseDigits(s: String, start: Int, count: Int): Int {
            var value = 0
            val end = start + count
            for (i in start until end) {
                val digit = s[i] - '0'
                if (digit !in 0..9) return -1
                value = value * 10 + digit
            }
            return value
        }

        private fun isLeapYear(year: Int): Boolean =
            (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)

        private fun daysSinceEpoch(year: Int, month: Int, day: Int): Long {
            val y = (year - 1).toLong()
            val leapDaysBeforeYear = y / 4 - y / 100 + y / 400
            val epochLeapDays = 1969L / 4 - 1969L / 100 + 1969L / 400
            val daysInYear = DAYS_BEFORE_MONTH[month - 1] +
                (if (month > 2 && isLeapYear(year)) 1 else 0) +
                (day - 1)
            return (year - 1970).toLong() * 365L + (leapDaysBeforeYear - epochLeapDays) + daysInYear
        }

        internal fun httpClient(): OkHttpClient = sharedHttpClient
    }
}

/**
 * 节目单xml获取
 */
private class EpgXmlRepository(
    private val url: String
) : FileCacheRepository("epg-${url.hashCode().toUInt().toString(16)}.xml") {
    private val log = Logger.create(javaClass.simpleName)

    /**
     * 获取远程xml
     */
    private suspend fun fetchXml(): String {
        log.i("获取节目单xml: $url")

        val request = Request.Builder().url(url).build()

        try {
            val response = EpgRepository.httpClient().newCall(request).await()

            if (!response.isSuccessful) throw Exception("${response.code}: ${response.message}")

            val fetcher = EpgFetcher.instances.first { it.isSupport(url) }
            return withContext(Dispatchers.IO) {
                fetcher.fetch(response)
            }
        } catch (ex: Exception) {
            log.e("获取节目单xml失败", ex)
            throw Exception("获取节目单xml失败，请检查网络连接", ex)
        }
    }

    /**
     * 获取xml
     */
    suspend fun getEpgXml(): String {
        return getOrRefresh(0) {
            fetchXml()
        }
    }
}
