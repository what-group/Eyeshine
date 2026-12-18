package app.eyeshine.radio.lan

import app.eyeshine.model.LanDevice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket
import javax.net.SocketFactory

object LanKeys {
    const val RTSP = "rtsp"
    const val WEB_TITLE = "web_title"
}

class PortProbe(private val factory: SocketFactory, private val connectMs: Int = 300, private val readMs: Int = 700) {

    suspend fun enrich(devices: List<LanDevice>): List<LanDevice> = coroutineScope {
        devices.map { d -> async { d.address?.let { enrich(d, it) } ?: d } }.awaitAll()
    }

    private suspend fun enrich(d: LanDevice, host: String): LanDevice = coroutineScope {
        val rtsp = RTSP_PORTS.map { async { rtsp(host, it) } }
        val titles = WEB_PORTS.map { async { title(host, it) } }
        val extra = buildMap {
            rtsp.awaitAll().firstNotNullOfOrNull { it }?.let { put(LanKeys.RTSP, it.toString()) }
            titles.awaitAll().firstNotNullOfOrNull { it }?.let { put(LanKeys.WEB_TITLE, it) }
        }
        if (extra.isEmpty()) d else d.copy(details = d.details + extra)
    }

    private suspend fun rtsp(host: String, port: Int): Int? = exchange(host, port, rtspRequest(host, port), 512)
        ?.takeIf { it.startsWith("RTSP/") }
        ?.let { port }

    private suspend fun title(host: String, port: Int): String? = exchange(host, port, httpRequest(host), 16_384)?.let(::titleOf)

    private suspend fun exchange(host: String, port: Int, request: String, limit: Int): String? = withContext(Dispatchers.IO) {
        runCatching {
            factory.createSocket().use { s ->
                s.soTimeout = readMs
                s.connect(InetSocketAddress(host, port), connectMs)
                s.getOutputStream().apply {
                    write(request.toByteArray(Charsets.US_ASCII))
                    flush()
                }
                read(s, limit)
            }
        }.getOrNull()
    }

    private fun read(s: Socket, limit: Int): String {
        val input: InputStream = s.getInputStream()
        val buf = ByteArray(limit)
        var n = 0
        while (n < limit) {
            val r = runCatching { input.read(buf, n, limit - n) }.getOrDefault(-1)
            if (r <= 0) break
            n += r
        }
        return String(buf, 0, n, Charsets.UTF_8)
    }

    companion object {
        val RTSP_PORTS = listOf(554, 8554)
        val WEB_PORTS = listOf(80, 8080, 8000)
        private val titleRx = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

        fun rtspRequest(host: String, port: Int) = "OPTIONS rtsp://$host:$port/ RTSP/1.0\r\nCSeq: 1\r\nUser-Agent: Eyeshine\r\n\r\n"

        fun httpRequest(host: String) = "GET / HTTP/1.0\r\nHost: $host\r\nUser-Agent: Eyeshine\r\nConnection: close\r\n\r\n"

        fun titleOf(html: String): String? = titleRx.find(html)?.groupValues?.get(1)?.replace(Regex("\\s+"), " ")?.trim()?.take(80)?.ifBlank { null }
    }
}
