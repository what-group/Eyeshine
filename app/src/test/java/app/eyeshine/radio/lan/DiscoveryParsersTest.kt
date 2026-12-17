package app.eyeshine.radio.lan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class DiscoveryParsersTest {

    // --- mDNS -----------------------------------------------------------------------

    @Test
    fun `query encodes header and questions`() {
        val q = Dns.encodeQuery(0x1234, listOf(Dns.Question("_rtsp._tcp.local", Dns.TYPE_PTR)))
        assertEquals(0x12, q[0].toInt() and 0xFF)
        assertEquals(0x34, q[1].toInt() and 0xFF)
        assertEquals(1, q[5].toInt()) // QDCOUNT
        val decoded = Dns.decode(q)!!
        assertEquals("_rtsp._tcp.local", decoded.questions.single().name)
        assertEquals(Dns.TYPE_PTR, decoded.questions.single().type)
    }

    /** Builds a response with name compression, as real responders send. */
    private fun response(): ByteArray {
        val out = ByteArrayOutputStream()
        fun u16(v: Int) { out.write(v shr 8 and 0xFF); out.write(v and 0xFF) }
        fun u32(v: Long) { u16((v shr 16).toInt()); u16((v and 0xFFFF).toInt()) }
        fun name(vararg labels: String) { labels.forEach { out.write(it.length); out.write(it.toByteArray()) }; out.write(0) }
        u16(0); u16(0x8400); u16(0); u16(1); u16(0); u16(3)
        // PTR _rtsp._tcp.local -> Front Door._rtsp._tcp.local (offset 12 holds the type)
        val typeOffset = out.size()
        name("_rtsp", "_tcp", "local")
        u16(Dns.TYPE_PTR); u16(1); u32(10)
        val rdata = ByteArrayOutputStream().apply {
            write(10); write("Front Door".toByteArray()); write(0xC0); write(typeOffset)
        }.toByteArray()
        u16(rdata.size); out.write(rdata)
        // SRV Front Door... -> cam.local:554 (name compressed to the PTR target)
        val instanceOffset = out.size() - rdata.size
        out.write(0xC0); out.write(instanceOffset)
        u16(Dns.TYPE_SRV); u16(1); u32(10)
        val srv = ByteArrayOutputStream().apply {
            write(0); write(0); write(0); write(0); write(554 shr 8); write(554 and 0xFF)
            write(3); write("cam".toByteArray()); write(5); write("local".toByteArray()); write(0)
        }.toByteArray()
        u16(srv.size); out.write(srv)
        // TXT md=IPC-1
        out.write(0xC0); out.write(instanceOffset)
        u16(Dns.TYPE_TXT); u16(1); u32(10)
        val txt = "md=IPC-1".toByteArray()
        u16(txt.size + 1); out.write(txt.size); out.write(txt)
        // A cam.local -> 192.168.1.64
        name("cam", "local")
        u16(Dns.TYPE_A); u16(1); u32(10); u16(4)
        out.write(192); out.write(168); out.write(1); out.write(64)
        return out.toByteArray()
    }

    @Test
    fun `response with compressed names decodes into PTR SRV TXT and A`() {
        val m = Dns.decode(response())!!
        assertTrue(m.isResponse)
        val ptr = m.records.filterIsInstance<Dns.Ptr>().single()
        assertEquals("Front Door._rtsp._tcp.local", ptr.target)
        val srv = m.records.filterIsInstance<Dns.Srv>().single()
        assertEquals(554, srv.port)
        assertEquals("cam.local", srv.target)
        assertEquals("IPC-1", m.records.filterIsInstance<Dns.Txt>().single().entries["md"])
        assertEquals("192.168.1.64", m.records.filterIsInstance<Dns.A>().single().address)
    }

    @Test
    fun `collector turns mdns answers into a camera device`() {
        val c = LanCollector()
        c.addMdns(Dns.decode(response())!!, "192.168.1.64")
        val d = c.devices().single()
        assertEquals("Front Door", d.name)
        assertEquals("192.168.1.64", d.address)
        assertEquals(listOf("_rtsp._tcp"), d.services)
        assertEquals("IPC-1", d.details["model"])
    }

    @Test
    fun `malformed packets return null instead of throwing`() {
        assertNull(Dns.decode(byteArrayOf(0, 1, 2)))
        val bad = response().copyOf(40)
        Dns.decode(bad) // must not throw
    }

    // --- WS-Discovery -------------------------------------------------------------------

    private val probeMatches = """
        <?xml version="1.0" encoding="UTF-8"?>
        <env:Envelope xmlns:env="http://www.w3.org/2003/05/soap-envelope" xmlns:wsadis="http://schemas.xmlsoap.org/ws/2004/08/addressing" xmlns:d="http://schemas.xmlsoap.org/ws/2005/04/discovery" xmlns:dn="http://www.onvif.org/ver10/network/wsdl">
        <env:Body><d:ProbeMatches><d:ProbeMatch>
        <wsadis:EndpointReference><wsadis:Address>urn:uuid:3fa1fe68-b915-4053-a3e1-c4e2f0a1b2c3</wsadis:Address></wsadis:EndpointReference>
        <d:Types>dn:NetworkVideoTransmitter tds:Device</d:Types>
        <d:Scopes>onvif://www.onvif.org/type/video_encoder onvif://www.onvif.org/name/HIKVISION%20DS-2CD2043 onvif://www.onvif.org/hardware/DS-2CD2043G0-I onvif://www.onvif.org/location/city/hangzhou</d:Scopes>
        <d:XAddrs>http://192.168.1.64/onvif/device_service</d:XAddrs>
        <d:MetadataVersion>10</d:MetadataVersion>
        </d:ProbeMatch></d:ProbeMatches></env:Body></env:Envelope>
    """.trimIndent()

    @Test
    fun `probe match is parsed regardless of namespace prefixes`() {
        val m = WsDiscovery.parse(probeMatches).single()
        assertTrue(m.isVideoTransmitter)
        assertEquals("HIKVISION DS-2CD2043", m.name)
        assertEquals("DS-2CD2043G0-I", m.hardware)
        assertEquals(listOf("http://192.168.1.64/onvif/device_service"), m.xaddrs)
        assertEquals("C4:E2:F0:A1:B2:C3", m.macFromEndpoint)
    }

    @Test
    fun `collector marks onvif device with its xaddr ip`() {
        val c = LanCollector()
        c.addWsd(WsDiscovery.parse(probeMatches).single(), "192.168.1.99")
        val d = c.devices().single()
        assertTrue(d.onvif)
        assertEquals("192.168.1.64", d.address)
    }

    @Test
    fun `probe message asks for video transmitters`() {
        assertTrue(WsDiscovery.probe("abc").contains("dn:NetworkVideoTransmitter"))
    }

    // --- SSDP ---------------------------------------------------------------------------

    @Test
    fun `ssdp response headers are parsed case-insensitively`() {
        val r = Ssdp.parse(
            "HTTP/1.1 200 OK\r\nCACHE-CONTROL: max-age=1800\r\nST: upnp:rootdevice\r\n" +
                "USN: uuid:abcd-1234::upnp:rootdevice\r\nServer: Linux/3.10 UPnP/1.0 IPCamera/1.0\r\n\r\n",
        )!!
        assertEquals("Linux/3.10 UPnP/1.0 IPCamera/1.0", r.server)
        assertEquals("upnp:rootdevice", r.st)
        assertEquals("abcd-1234", r.uuid)
        assertNull(Ssdp.parse("M-SEARCH * HTTP/1.1\r\n\r\n"))
    }
}
