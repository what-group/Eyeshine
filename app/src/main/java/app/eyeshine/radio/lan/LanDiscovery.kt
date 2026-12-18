package app.eyeshine.radio.lan

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.SystemClock
import app.eyeshine.model.CheckState
import app.eyeshine.model.CheckStatus
import app.eyeshine.model.LanDevice
import app.eyeshine.model.LanSource
import app.eyeshine.model.SkipReason
import app.eyeshine.radio.CameraSignatures
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import java.util.UUID
import kotlin.coroutines.coroutineContext
import kotlin.random.Random

/**
 * Looks for cameras on the Wi-Fi network the phone has joined, using only discovery
 * protocols: mDNS, WS-Discovery (ONVIF) and SSDP. Eyeshine never port-scans and never
 * connects to the devices it finds.
 */
private const val MAX_PROBED = 24

class LanDiscovery(private val context: Context) {

    private val cm = context.getSystemService(ConnectivityManager::class.java)
    private val wifi = context.applicationContext.getSystemService(WifiManager::class.java)

    data class WifiLink(val network: Network, val address: Inet4Address?, val ssid: String?)

    @Suppress("DEPRECATION")
    fun wifiLink(): WifiLink? {
        val manager = cm ?: return null
        val net = manager.allNetworks.firstOrNull {
            manager.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        } ?: return null
        val v4 = manager.getLinkProperties(net)?.linkAddresses
            ?.map { it.address }?.filterIsInstance<Inet4Address>()?.firstOrNull()
        val ssid = try {
            wifi?.connectionInfo?.ssid?.removeSurrounding("\"")?.takeUnless { it == "<unknown ssid>" || it.isBlank() }
        } catch (_: SecurityException) {
            null
        }
        return WifiLink(net, v4, ssid)
    }

    suspend fun discover(
        durationMs: Long = 7_000,
        onUpdate: ((List<LanDevice>) -> Unit)? = null,
    ): Pair<List<LanDevice>, CheckStatus> = withContext(Dispatchers.IO) {
        val link = wifiLink()
            ?: return@withContext emptyList<LanDevice>() to CheckStatus(CheckState.SKIPPED, SkipReason.NOT_ON_WIFI)
        val lock = wifi?.createMulticastLock("eyeshine-discovery")?.apply { setReferenceCounted(false) }
        runCatching { lock?.acquire() }
        val collector = LanCollector()
        var permissionDenied = false
        var anyWorked = false
        try {
            coroutineScope {
                val progress = launch {
                    while (isActive) {
                        delay(700)
                        onUpdate?.invoke(collector.devices())
                    }
                }
                fun record(outcome: Outcome) {
                    when (outcome) {
                        Outcome.OK -> anyWorked = true
                        Outcome.DENIED -> permissionDenied = true
                        Outcome.FAILED -> Unit
                    }
                }
                val jobs = listOf(
                    launch { record(guard { mdns(link, durationMs, collector) }) },
                    launch { record(guard { wsDiscovery(link, durationMs, collector) }) },
                    launch { record(guard { ssdp(link, durationMs, collector) }) },
                )
                jobs.forEach { it.join() }
                progress.cancel()
            }
        } finally {
            runCatching { lock?.release() }
        }
        val found = collector.devices()
        val devices = PortProbe(link.network.socketFactory).enrich(found.take(MAX_PROBED)) + found.drop(MAX_PROBED)
        val status = when {
            !anyWorked && permissionDenied -> CheckStatus(CheckState.SKIPPED, SkipReason.PERMISSION_REFUSED)
            !anyWorked -> CheckStatus(CheckState.NOT_RUN, SkipReason.ERROR)
            else -> CheckStatus(CheckState.DONE, count = devices.size)
        }
        devices to status
    }

    private enum class Outcome { OK, DENIED, FAILED }

    /** Runs one protocol. DENIED is how Android 17 reports a refused local network permission (EPERM). */
    private suspend fun guard(block: suspend () -> Unit): Outcome = try {
        block()
        Outcome.OK
    } catch (e: IOException) {
        val msg = e.message.orEmpty()
        if (msg.contains("EPERM") || msg.contains("EACCES") || msg.contains("not permitted", ignoreCase = true)) {
            Outcome.DENIED
        } else {
            Outcome.FAILED
        }
    } catch (_: SecurityException) {
        Outcome.DENIED
    }

    private fun openSocket(link: WifiLink): DatagramSocket {
        val s = DatagramSocket()
        try {
            link.network.bindSocket(s)
        } catch (_: IOException) {
            // Fall back to the default route; multicast normally goes out on Wi-Fi anyway.
        }
        s.soTimeout = 250
        return s
    }

    private suspend fun receiveUntil(s: DatagramSocket, deadline: Long, onTick: () -> Unit = {}, handle: (ByteArray, Int, InetAddress) -> Unit) {
        val buf = ByteArray(9000)
        while (SystemClock.elapsedRealtime() < deadline) {
            coroutineContext.ensureActive()
            onTick()
            val packet = DatagramPacket(buf, buf.size)
            try {
                s.receive(packet)
            } catch (_: SocketTimeoutException) {
                continue
            }
            runCatching { handle(packet.data, packet.length, packet.address) }
        }
    }

    private suspend fun mdns(link: WifiLink, durationMs: Long, collector: LanCollector) {
        val s = openSocket(link)
        try {
            val dst = InetSocketAddress(InetAddress.getByName(Dns.MDNS_ADDRESS), Dns.MDNS_PORT)
            val asked = HashSet<String>()
            fun send(names: Collection<String>) {
                names.chunked(10).forEach { chunk ->
                    val q = Dns.encodeQuery(Random.nextInt(1, 0xFFFF), chunk.map { Dns.Question(it, Dns.TYPE_PTR) })
                    s.send(DatagramPacket(q, q.size, dst))
                }
            }
            val initial = listOf(Dns.SERVICES_META_QUERY) + CameraSignatures.mdnsQueryTypes.map { "$it.local" }
            asked += initial
            send(initial)
            val start = SystemClock.elapsedRealtime()
            var nextRound = start + 1_200
            var rounds = 0
            receiveUntil(s, start + durationMs, onTick = {
                if (SystemClock.elapsedRealtime() >= nextRound && rounds < 3) {
                    rounds++
                    nextRound += 1_500
                    val fresh = collector.serviceTypes().map { "$it.local" }.filter { asked.add(it) }
                    if (fresh.isNotEmpty()) send(fresh)
                    if (rounds == 2) send(initial)
                }
            }) { data, len, from ->
                Dns.decode(data, len)?.takeIf { it.isResponse }?.let { collector.addMdns(it, from.hostAddress) }
            }
        } finally {
            s.close()
        }
    }

    private suspend fun wsDiscovery(link: WifiLink, durationMs: Long, collector: LanCollector) {
        val s = openSocket(link)
        try {
            val dst = InetSocketAddress(InetAddress.getByName(WsDiscovery.ADDRESS), WsDiscovery.PORT)
            val probe = WsDiscovery.probe(UUID.randomUUID().toString()).toByteArray(Charsets.UTF_8)
            s.send(DatagramPacket(probe, probe.size, dst))
            val start = SystemClock.elapsedRealtime()
            var resent = false
            receiveUntil(s, start + durationMs, onTick = {
                if (!resent && SystemClock.elapsedRealtime() > start + 1_000) {
                    resent = true
                    s.send(DatagramPacket(probe, probe.size, dst))
                }
            }) { data, len, from ->
                WsDiscovery.parse(String(data, 0, len, Charsets.UTF_8)).forEach { collector.addWsd(it, from.hostAddress) }
            }
        } finally {
            s.close()
        }
    }

    private suspend fun ssdp(link: WifiLink, durationMs: Long, collector: LanCollector) {
        val s = openSocket(link)
        try {
            val dst = InetSocketAddress(InetAddress.getByName(Ssdp.ADDRESS), Ssdp.PORT)
            val msg = Ssdp.search().toByteArray(Charsets.US_ASCII)
            s.send(DatagramPacket(msg, msg.size, dst))
            val start = SystemClock.elapsedRealtime()
            var resent = false
            receiveUntil(s, start + durationMs, onTick = {
                if (!resent && SystemClock.elapsedRealtime() > start + 1_500) {
                    resent = true
                    s.send(DatagramPacket(msg, msg.size, dst))
                }
            }) { data, len, from ->
                Ssdp.parse(String(data, 0, len, Charsets.UTF_8))?.let { collector.addSsdp(it, from.hostAddress) }
            }
        } finally {
            s.close()
        }
    }
}

/** Merges answers from all three protocols into one device per IP address. */
class LanCollector {
    private class Instance(val fqdn: String) {
        var type: String? = null
        var host: String? = null
        var txt: Map<String, String> = emptyMap()
        var source: String? = null
    }

    private class Builder(val key: String) {
        var name: String? = null
        var address: String? = null
        val sources = LinkedHashSet<LanSource>()
        val services = LinkedHashSet<String>()
        val details = LinkedHashMap<String, String>()
        var onvif = false
        var namePriority = 0

        fun offerName(n: String?, priority: Int) {
            if (!n.isNullOrBlank() && priority > namePriority) {
                name = n
                namePriority = priority
            }
        }
    }

    private val instances = LinkedHashMap<String, Instance>()
    private val hosts = HashMap<String, String>()
    private val types = LinkedHashSet<String>()
    private val wsd = LinkedHashMap<String, Builder>()
    private val ssdp = LinkedHashMap<String, Builder>()

    @Synchronized
    fun serviceTypes(): List<String> = types.toList()

    @Synchronized
    fun addMdns(msg: Dns.Message, from: String?) {
        for (r in msg.records) {
            when (r) {
                is Dns.Ptr -> if (r.name.equals(Dns.SERVICES_META_QUERY, ignoreCase = true)) {
                    types += r.target.removeSuffix(".local")
                } else if (r.name.contains("._tcp") || r.name.contains("._udp")) {
                    val inst = instances.getOrPut(r.target.lowercase()) { Instance(r.target) }
                    inst.type = r.name.removeSuffix(".local")
                    inst.source = inst.source ?: from
                }
                is Dns.Srv -> instances.getOrPut(r.name.lowercase()) { Instance(r.name) }.host = r.target.lowercase()
                is Dns.Txt -> instances.getOrPut(r.name.lowercase()) { Instance(r.name) }.txt = r.entries
                is Dns.A -> hosts[r.name.lowercase()] = r.address
            }
        }
        // Unicast replies come straight from the device, so the sender is its address.
        instances.values.filter { it.source == null }.forEach { it.source = from }
    }

    @Synchronized
    fun addWsd(m: WsDiscovery.ProbeMatch, from: String?) {
        val ip = m.xaddrs.firstNotNullOfOrNull { Regex("//([0-9.]+)").find(it)?.groupValues?.get(1) } ?: from ?: return
        val b = wsd.getOrPut(ip) { Builder(ip) }
        b.address = ip
        b.sources += LanSource.WSD
        b.onvif = b.onvif || m.isVideoTransmitter || m.types.isEmpty()
        b.offerName(m.name ?: m.hardware ?: "ONVIF device", 3)
        m.hardware?.let { b.details["model"] = it }
        m.location?.let { b.details["location"] = it }
        m.macFromEndpoint?.let { b.details["mac"] = it }
    }

    @Synchronized
    fun addSsdp(r: Ssdp.Response, from: String?) {
        val ip = from ?: return
        val b = ssdp.getOrPut(ip) { Builder(ip) }
        b.address = ip
        b.sources += LanSource.SSDP
        r.st?.let { b.services += it }
        val prev = b.details["ssdp"].orEmpty()
        if (prev.length < 600) b.details["ssdp"] = (prev + " " + r.summary()).trim()
        b.offerName(r.server?.let { "UPnP: ${it.take(48)}" } ?: "UPnP device", 1)
    }

    @Synchronized
    fun devices(): List<LanDevice> {
        val byKey = LinkedHashMap<String, Builder>()
        for (inst in instances.values) {
            val type = inst.type ?: continue
            val ip = inst.host?.let { hosts[it] } ?: inst.source
            val key = ip ?: inst.host ?: inst.fqdn.lowercase()
            val b = byKey.getOrPut(key) { Builder(key) }
            b.address = b.address ?: ip
            b.sources += LanSource.MDNS
            b.services += type
            b.offerName(inst.fqdn.substringBefore("._").replace("\\032", " "), 2)
            inst.txt["md"]?.let { b.details["model"] = it }
            inst.txt["ci"]?.let { b.details["ci"] = it }
            inst.txt["model"]?.let { b.details.putIfAbsent("model", it) }
        }
        for (src in wsd.values + ssdp.values) {
            val b = byKey.getOrPut(src.key) { Builder(src.key) }
            b.address = b.address ?: src.address
            b.sources += src.sources
            b.services += src.services
            src.details.forEach { (k, v) -> b.details.putIfAbsent(k, v) }
            b.onvif = b.onvif || src.onvif
            b.offerName(src.name, src.namePriority)
        }
        return byKey.values.map {
            LanDevice(
                key = it.key,
                name = it.name ?: it.address ?: it.key,
                address = it.address,
                sources = it.sources.toSet(),
                services = it.services.toList(),
                details = it.details.toMap(),
                onvif = it.onvif,
            )
        }.sortedWith(compareByDescending<LanDevice> { it.onvif }.thenBy { it.name.lowercase() })
    }
}
