package app.eyeshine.radio.lan

import java.net.URLDecoder

/**
 * ONVIF cameras answer a WS-Discovery Probe for "NetworkVideoTransmitter" sent to
 * 239.255.255.250:3702. Eyeshine only sends this one multicast probe and reads the
 * replies; it never connects to the addresses a camera reports.
 */
object WsDiscovery {
    const val ADDRESS = "239.255.255.250"
    const val PORT = 3702

    fun probe(messageId: String): String = """<?xml version="1.0" encoding="UTF-8"?>
<e:Envelope xmlns:e="http://www.w3.org/2003/05/soap-envelope" xmlns:w="http://schemas.xmlsoap.org/ws/2004/08/addressing" xmlns:d="http://schemas.xmlsoap.org/ws/2005/04/discovery" xmlns:dn="http://www.onvif.org/ver10/network/wsdl">
<e:Header>
<w:MessageID>uuid:$messageId</w:MessageID>
<w:To e:mustUnderstand="true">urn:schemas-xmlsoap-org:ws:2005:04:discovery</w:To>
<w:Action e:mustUnderstand="true">http://schemas.xmlsoap.org/ws/2005/04/discovery/Probe</w:Action>
</e:Header>
<e:Body>
<d:Probe><d:Types>dn:NetworkVideoTransmitter</d:Types></d:Probe>
</e:Body>
</e:Envelope>"""

    data class ProbeMatch(
        val endpoint: String?,
        val types: List<String>,
        val scopes: List<String>,
        val xaddrs: List<String>,
    ) {
        val isVideoTransmitter: Boolean get() = types.any { it.endsWith("NetworkVideoTransmitter") }

        val name: String? get() = scope("name")
        val hardware: String? get() = scope("hardware")
        val location: String? get() = scope("location")

        private fun scope(kind: String): String? {
            val prefix = "onvif://www.onvif.org/$kind/"
            return scopes.firstOrNull { it.startsWith(prefix, ignoreCase = true) }
                ?.substring(prefix.length)
                ?.let { decode(it) }
                ?.takeIf { it.isNotBlank() }
        }

        /** Many cameras put their MAC address in the last group of their endpoint UUID. */
        val macFromEndpoint: String?
            get() {
                val hex = endpoint?.substringAfterLast('-')?.takeIf { it.length == 12 } ?: return null
                if (!hex.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) return null
                return hex.uppercase().chunked(2).joinToString(":")
            }
    }

    private fun decode(s: String): String = try {
        URLDecoder.decode(s, "UTF-8")
    } catch (_: IllegalArgumentException) {
        s
    }

    private fun tag(name: String) =
        Regex("<(?:[A-Za-z0-9_]+:)?$name\\b[^>]*>(.*?)</(?:[A-Za-z0-9_]+:)?$name>", RegexOption.DOT_MATCHES_ALL)

    private val matchRx = tag("ProbeMatch")
    private val typesRx = tag("Types")
    private val scopesRx = tag("Scopes")
    private val xaddrsRx = tag("XAddrs")
    private val addressRx = tag("Address")

    fun parse(xml: String): List<ProbeMatch> = matchRx.findAll(xml).map { m ->
        val body = m.groupValues[1]
        fun list(rx: Regex) = rx.find(body)?.groupValues?.get(1)?.trim()?.split(Regex("\\s+"))
            ?.filter { it.isNotBlank() }.orEmpty()
        ProbeMatch(
            endpoint = addressRx.find(body)?.groupValues?.get(1)?.trim(),
            types = list(typesRx),
            scopes = list(scopesRx),
            xaddrs = list(xaddrsRx),
        )
    }.toList()
}
