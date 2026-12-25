package top.yogiczy.mytv.core.data.repositories.iptv.parser

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yogiczy.mytv.core.data.entities.channel.Channel
import top.yogiczy.mytv.core.data.entities.channel.ChannelGroup
import top.yogiczy.mytv.core.data.entities.channel.ChannelGroupList
import top.yogiczy.mytv.core.data.entities.channel.ChannelList

/**
 * m3u直播源解析（单遍扫描、零 Regex、零中间集合复制）
 */
class M3uIptvParser : IptvParser {

    override fun isSupport(url: String, data: String): Boolean {
        return data.startsWith("#EXTM3U")
    }

    override suspend fun parse(data: String): ChannelGroupList = withContext(Dispatchers.Default) {
        val groups = LinkedHashMap<String, LinkedHashMap<String, ChannelBuilder>>()
        val len = data.length
        var pos = 0

        while (pos < len) {
            val lineEnd = findLineEnd(data, pos, len)
            if (isExtInfLine(data, pos, lineEnd)) {
                val urlStart = nextLineStart(data, lineEnd, len)
                if (urlStart < len) {
                    val urlEnd = findLineEnd(data, urlStart, len)
                    val url = data.substring(urlStart, urlEnd).trim()
                    if (url.isNotEmpty()) {
                        val line = data.substring(pos, lineEnd)
                        val commaIdx = line.lastIndexOf(',')
                        val name = if (commaIdx >= 0) line.substring(commaIdx + 1).trim() else ""
                        val channelName = extractAttr(line, "tvg-name=\"") ?: name
                        val groupName = extractAttr(line, "group-title=\"") ?: "其他"
                        val logo = extractAttr(line, "tvg-logo=\"")

                        val channelMap = groups.getOrPut(groupName) { LinkedHashMap() }
                        val builder = channelMap.getOrPut(name) {
                            ChannelBuilder(
                                name = name,
                                epgName = channelName,
                                logo = logo,
                            )
                        }
                        builder.urls.add(url)
                        pos = nextLineStart(data, urlEnd, len)
                        continue
                    }
                }
            }
            pos = nextLineStart(data, lineEnd, len)
        }

        val groupList = ArrayList<ChannelGroup>(groups.size)
        for ((groupName, channelMap) in groups) {
            val channels = ArrayList<Channel>(channelMap.size)
            for (builder in channelMap.values) {
                channels.add(
                    Channel(
                        name = builder.name,
                        epgName = builder.epgName,
                        urlList = ArrayList(builder.urls),
                        logo = builder.logo,
                    )
                )
            }
            groupList.add(ChannelGroup(name = groupName, channelList = ChannelList(channels)))
        }

        return@withContext ChannelGroupList(groupList)
    }

    private fun isExtInfLine(data: String, start: Int, end: Int): Boolean {
        val prefix = "#EXTINF"
        return end - start >= prefix.length && data.regionMatches(start, prefix, 0, prefix.length)
    }

    private fun findLineEnd(data: String, start: Int, len: Int): Int {
        var i = start
        while (i < len) {
            val c = data[i]
            if (c == '\n' || c == '\r') return i
            i++
        }
        return len
    }

    private fun nextLineStart(data: String, lineEnd: Int, len: Int): Int {
        var i = lineEnd
        if (i < len && data[i] == '\r') i++
        if (i < len && data[i] == '\n') i++
        return i
    }

    private fun extractAttr(line: String, key: String): String? {
        val keyIdx = line.indexOf(key)
        if (keyIdx < 0) return null
        val valueStart = keyIdx + key.length
        val valueEnd = line.indexOf('"', valueStart)
        if (valueEnd <= valueStart) return null
        return line.substring(valueStart, valueEnd).trim().ifEmpty { null }
    }

    private class ChannelBuilder(
        val name: String,
        val epgName: String,
        val logo: String?,
    ) {
        val urls = LinkedHashSet<String>()
    }
}
