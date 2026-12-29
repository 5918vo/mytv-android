package top.yogiczy.mytv.tv.dlna

import android.content.Context
import android.net.wifi.WifiManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import top.yogiczy.mytv.core.data.utils.Loggable
import top.yogiczy.mytv.tv.utlis.HttpServer
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.NetworkInterface
import java.text.SimpleDateFormat
import java.util.Collections
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * 纯 Kotlin UPnP/SSDP 多播发现服务（239.255.255.250:1900）。
 *
 * - 响应局域网内 B站/爱奇艺/腾讯视频/优酷/芒果TV/相册/Windows 的 `M-SEARCH` 探测
 * - 每 60s 广播 `NOTIFY ssdp:alive`，停止时广播 `ssdp:byebye`
 */
internal class DlnaSsdpServer : Loggable() {
    companion object {
        private const val SSDP_ADDR = "239.255.255.250"
        private const val SSDP_PORT = 1900
        private const val NOTIFY_INTERVAL_MS = 60_000L
        private const val SERVER_HEADER = "Linux/3.14 UPnP/1.0 MyTV/2.4"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var running = false
    private var multicastSocket: MulticastSocket? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    private var receiveJob: Job? = null
    private var notifyJob: Job? = null
    private var currentUdn: String = ""
    private var currentHttpPort: Int = 0

    fun start(context: Context, udn: String, httpPort: Int) {
        stop()
        currentUdn = udn
        currentHttpPort = httpPort
        running = true

        runCatching {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            multicastLock = wifiManager?.createMulticastLock("mytv-dlna-ssdp")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }

        val group = runCatching { InetAddress.getByName(SSDP_ADDR) }.getOrNull() ?: return
        val socket = try {
            MulticastSocket(null).apply {
                reuseAddress = true
                timeToLive = 4
                bind(InetSocketAddress(SSDP_PORT))
            }
        } catch (ex: Exception) {
            log.e("DLNA SSDP 绑定 1900 端口失败: ${ex.message}", ex)
            releaseLock()
            running = false
            return
        }

        var joinedCount = 0
        val interfaces = getActiveIpv4Interfaces()
        for (nif in interfaces) {
            runCatching {
                socket.joinGroup(InetSocketAddress(group, SSDP_PORT), nif)
                joinedCount++
            }
        }
        if (joinedCount == 0) {
            runCatching {
                @Suppress("DEPRECATION")
                socket.joinGroup(group)
            }.onFailure { ex ->
                log.e("DLNA SSDP 加入多播组失败: ${ex.message}", ex)
            }
        }

        multicastSocket = socket

        receiveJob = scope.launch {
            val buf = ByteArray(2048)
            while (isActive && running) {
                try {
                    val packet = DatagramPacket(buf, buf.size)
                    socket.receive(packet)
                    val message = String(packet.data, packet.offset, packet.length, Charsets.UTF_8)
                    handleIncomingPacket(message, packet.address, packet.port)
                } catch (_: Exception) {
                    if (!running) break
                    delay(200L)
                }
            }
        }

        notifyJob = scope.launch {
            sendNotifyAll(alive = true)
            delay(250L)
            if (isActive && running) {
                sendNotifyAll(alive = true)
            }
            while (isActive && running) {
                delay(NOTIFY_INTERVAL_MS)
                if (isActive && running) {
                    sendNotifyAll(alive = true)
                }
            }
        }

        log.i("DLNA SSDP 已启动 (port=$httpPort, interfaces=$joinedCount)")
    }

    fun stop() {
        val wasRunning = running
        running = false
        receiveJob?.cancel()
        notifyJob?.cancel()
        receiveJob = null
        notifyJob = null

        if (wasRunning && currentUdn.isNotEmpty()) {
            runCatching { sendNotifyAll(alive = false) }
        }

        runCatching { multicastSocket?.close() }
        multicastSocket = null
        releaseLock()
    }

    private fun releaseLock() {
        runCatching {
            multicastLock?.let { lock ->
                if (lock.isHeld) lock.release()
            }
        }
        multicastLock = null
    }

    private fun handleIncomingPacket(message: String, senderAddr: InetAddress, senderPort: Int) {
        val lines = message.lines()
        val firstLine = lines.firstOrNull()?.trim().orEmpty()
        if (!firstLine.startsWith("M-SEARCH", ignoreCase = true)) return

        var st = ""
        for (line in lines.drop(1)) {
            val colonIdx = line.indexOf(':')
            if (colonIdx <= 0) continue
            val key = line.substring(0, colonIdx).trim()
            if (key.equals("ST", ignoreCase = true)) {
                st = line.substring(colonIdx + 1).trim()
                break
            }
        }
        if (st.isEmpty()) return

        val targets = buildServiceTargets(currentUdn)
        val matched = when {
            st.equals("ssdp:all", ignoreCase = true) -> targets
            else -> targets.filter { it.first.equals(st, ignoreCase = true) }
        }
        if (matched.isEmpty()) return

        val location = buildLocationUrl() ?: return
        val dateStr = rfc1123Date()
        runCatching {
            DatagramSocket().use { replySocket ->
                for ((targetSt, usn) in matched) {
                    val response = buildString {
                        append("HTTP/1.1 200 OK\r\n")
                        append("CACHE-CONTROL: max-age=1800\r\n")
                        append("DATE: ").append(dateStr).append("\r\n")
                        append("EXT:\r\n")
                        append("LOCATION: ").append(location).append("\r\n")
                        append("SERVER: ").append(SERVER_HEADER).append("\r\n")
                        append("ST: ").append(targetSt).append("\r\n")
                        append("USN: ").append(usn).append("\r\n")
                        append("\r\n")
                    }.toByteArray(Charsets.UTF_8)
                    replySocket.send(DatagramPacket(response, response.size, senderAddr, senderPort))
                }
            }
        }
    }

    private fun sendNotifyAll(alive: Boolean) {
        val group = runCatching { InetAddress.getByName(SSDP_ADDR) }.getOrNull() ?: return
        val location = if (alive) buildLocationUrl() ?: return else null
        val targets = buildServiceTargets(currentUdn)
        val nts = if (alive) "ssdp:alive" else "ssdp:byebye"
        val interfaces = getActiveIpv4Interfaces()

        runCatching {
            MulticastSocket().use { sendSocket ->
                sendSocket.timeToLive = 4
                val sendOver: () -> Unit = {
                    for ((nt, usn) in targets) {
                        val payload = buildString {
                            append("NOTIFY * HTTP/1.1\r\n")
                            append("HOST: ").append(SSDP_ADDR).append(':').append(SSDP_PORT).append("\r\n")
                            if (alive) {
                                append("CACHE-CONTROL: max-age=1800\r\n")
                                append("LOCATION: ").append(location).append("\r\n")
                                append("SERVER: ").append(SERVER_HEADER).append("\r\n")
                            }
                            append("NT: ").append(nt).append("\r\n")
                            append("NTS: ").append(nts).append("\r\n")
                            append("USN: ").append(usn).append("\r\n")
                            append("\r\n")
                        }.toByteArray(Charsets.UTF_8)
                        runCatching {
                            sendSocket.send(DatagramPacket(payload, payload.size, group, SSDP_PORT))
                        }
                    }
                }
                if (interfaces.isNotEmpty()) {
                    for (nif in interfaces) {
                        runCatching {
                            sendSocket.networkInterface = nif
                            sendOver()
                        }
                    }
                } else {
                    sendOver()
                }
            }
        }
    }

    private fun buildServiceTargets(udn: String): List<Pair<String, String>> = listOf(
        "upnp:rootdevice" to "uuid:$udn::upnp:rootdevice",
        "uuid:$udn" to "uuid:$udn",
        DlnaXmlTemplates.DEVICE_TYPE_MEDIA_RENDERER to "uuid:$udn::${DlnaXmlTemplates.DEVICE_TYPE_MEDIA_RENDERER}",
        DlnaXmlTemplates.SERVICE_AV_TRANSPORT to "uuid:$udn::${DlnaXmlTemplates.SERVICE_AV_TRANSPORT}",
        DlnaXmlTemplates.SERVICE_RENDERING_CONTROL to "uuid:$udn::${DlnaXmlTemplates.SERVICE_RENDERING_CONTROL}",
        DlnaXmlTemplates.SERVICE_CONNECTION_MANAGER to "uuid:$udn::${DlnaXmlTemplates.SERVICE_CONNECTION_MANAGER}",
    )

    private fun buildLocationUrl(): String? {
        val ip = resolveBestLocalIp() ?: return null
        return "http://$ip:$currentHttpPort/dlna/description.xml"
    }

    private fun resolveBestLocalIp(): String? {
        val ips = HttpServer.getAllLocalIpAddresses()
        val preferred = ips.firstOrNull {
            (it.startsWith("192.168.") || it.startsWith("10.") || it.startsWith("172.")) &&
                !it.endsWith(".1") && !it.endsWith(".0")
        }
        return preferred ?: ips.firstOrNull()
    }

    private fun getActiveIpv4Interfaces(): List<NetworkInterface> {
        val result = mutableListOf<NetworkInterface>()
        runCatching {
            val en = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
            while (en.hasMoreElements()) {
                val nif = en.nextElement()
                if (!nif.isUp || nif.isLoopback || !nif.supportsMulticast()) continue
                val hasIpv4 = Collections.list(nif.inetAddresses).any { !it.isLoopbackAddress && it is Inet4Address }
                if (hasIpv4) result.add(nif)
            }
        }
        return result
    }

    private fun rfc1123Date(): String {
        val fmt = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("GMT")
        return fmt.format(Date())
    }
}
