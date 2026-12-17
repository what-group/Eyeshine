package app.eyeshine.rules

import app.eyeshine.model.BleDevice
import app.eyeshine.model.CheckState
import app.eyeshine.model.CheckStatus
import app.eyeshine.model.FindingKind
import app.eyeshine.model.FindingLevel
import app.eyeshine.model.LanDevice
import app.eyeshine.model.LanSource
import app.eyeshine.model.RadioSnapshot
import app.eyeshine.model.Reason
import app.eyeshine.model.WifiAp
import app.eyeshine.radio.OuiDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesEngineTest {
    private val oui = OuiDatabase.parse(
        sequenceOf(
            "# test table",
            "28:57:BE\tHikvision\tcamera",
            "AC:CC:8E\tAxis\tcamera",
            "5C:E5:0C\tMilesight\tmaker",
        ),
    )
    private val rules = RulesEngine(oui)
    private val done = CheckStatus(CheckState.DONE)

    private fun ap(ssid: String, bssid: String = "12:34:56:78:9A:BC", rssi: Int = -40) = WifiAp(ssid, bssid, rssi, 2437, open = false)

    @Test
    fun `camera hotspot with a strong signal is flagged (deck example CAM-7F21)`() {
        val f = rules.wifiFindings(listOf(ap("CAM-7F21", rssi = -38))).single()
        assertEquals(FindingLevel.LOOK_CLOSER, f.level)
        assertTrue(Reason.CAMERA_NAME in f.reasons)
        assertTrue(Reason.STRONG_SIGNAL in f.reasons)
    }

    @Test
    fun `camera hotspot with a weak signal is only a note`() {
        val f = rules.wifiFindings(listOf(ap("MV12345678", rssi = -82))).single()
        assertEquals(FindingLevel.NOTE, f.level)
        assertTrue(Reason.WEAK_SIGNAL in f.reasons)
    }

    @Test
    fun `ordinary hotspots are not findings`() {
        val list = listOf(ap("Guest-5G", rssi = -61), ap("JioFiber-5G"), ap("Campus_WiFi"), ap("DIRECT-7A-HP LaserJet"))
        assertTrue(rules.wifiFindings(list).isEmpty())
    }

    @Test
    fun `camera vendor prefix flags a hotspot even with a plain name`() {
        val f = rules.wifiFindings(listOf(ap("Room204", bssid = "28:57:BE:11:22:33", rssi = -50))).single()
        assertEquals(FindingLevel.LOOK_CLOSER, f.level)
        assertTrue(Reason.CAMERA_VENDOR in f.reasons)
        assertEquals("Hikvision", f.params["vendor"])
    }

    @Test
    fun `derived locally administered hotspot address still matches the vendor`() {
        // 28 with the locally-administered bit set is 2A.
        val f = rules.wifiFindings(listOf(ap("x", bssid = "2A:57:BE:11:22:33", rssi = -50))).single()
        assertEquals("Hikvision", f.params["vendor"])
    }

    @Test
    fun `maker-only vendor is a note, not a flag`() {
        val f = rules.wifiFindings(listOf(ap("sensor", bssid = "5C:E5:0C:01:02:03", rssi = -45))).single()
        assertEquals(FindingLevel.NOTE, f.level)
    }

    @Test
    fun `bluetooth camera company id flags a close device`() {
        val d = BleDevice("AA:BB:CC:DD:EE:01", null, -60, -55, companyIds = listOf(0x0E25))
        val f = rules.bleFindings(listOf(d)).single()
        assertEquals(FindingLevel.LOOK_CLOSER, f.level)
        assertTrue(Reason.CAMERA_BT_COMPANY in f.reasons)
    }

    @Test
    fun `everyday bluetooth devices are not findings`() {
        val list = listOf(
            BleDevice("11:22:33:44:55:66", "Galaxy Buds2", -50, companyIds = listOf(0x0075)),
            BleDevice("11:22:33:44:55:67", null, -45, companyIds = listOf(0x004C)),
            BleDevice("11:22:33:44:55:68", "Cam's iPhone", -48),
        )
        assertTrue(rules.bleFindings(list).isEmpty())
    }

    @Test
    fun `onvif reply on the room wifi is always flagged`() {
        val d = LanDevice("192.168.1.64", "IPC", "192.168.1.64", setOf(LanSource.WSD), onvif = true)
        val f = rules.lanFindings(listOf(d)).single()
        assertEquals(FindingKind.LAN_DEVICE, f.kind)
        assertEquals(FindingLevel.LOOK_CLOSER, f.level)
        assertTrue(Reason.ONVIF_REPLY in f.reasons)
    }

    @Test
    fun `homekit camera and rtsp service are flagged, a printer is not`() {
        val cam = LanDevice("10.0.0.5", "Living room", "10.0.0.5", setOf(LanSource.MDNS), listOf("_hap._tcp"), mapOf("ci" to "17"))
        val rtsp = LanDevice("10.0.0.6", "Box", "10.0.0.6", setOf(LanSource.MDNS), listOf("_rtsp._tcp"))
        val printer = LanDevice("10.0.0.7", "HP LaserJet", "10.0.0.7", setOf(LanSource.MDNS), listOf("_ipp._tcp"))
        val found = rules.lanFindings(listOf(cam, rtsp, printer)).map { it.subject }
        assertEquals(listOf("Living room", "Box"), found)
    }

    @Test
    fun `unplug test reports the device that vanished`() {
        val before = RadioSnapshot(
            takenAt = 0,
            wifi = listOf(ap("CAM-7F21", "AA:AA:AA:00:00:01", -38), ap("Guest-5G", "AA:AA:AA:00:00:02", -61)),
            ble = listOf(BleDevice("BB:00:00:00:00:01", "TV-204", -66)),
            wifiStatus = done,
            bleStatus = done,
        )
        val after = before.copy(wifi = listOf(ap("Guest-5G", "AA:AA:AA:00:00:02", -60)))
        val r = rules.unplug("Charger", 1L, before, after)
        assertEquals(listOf("CAM-7F21"), r.vanished.map { it.label })
        val f = rules.unplugFinding(r)
        assertEquals(FindingKind.UNPLUG_VANISHED, f.kind)
        assertEquals(FindingLevel.LOOK_CLOSER, f.level)
    }

    @Test
    fun `rotated bluetooth address is not reported as gone`() {
        val phoneA = BleDevice("4A:00:00:00:00:01", null, -50, companyIds = listOf(0x004C))
        val phoneB = BleDevice("4A:00:00:00:00:99", null, -51, companyIds = listOf(0x004C))
        val before = RadioSnapshot(0, ble = listOf(phoneA), wifiStatus = done, bleStatus = done)
        val after = RadioSnapshot(1, ble = listOf(phoneB), wifiStatus = done, bleStatus = done)
        assertTrue(rules.unplug("Lamp", 1L, before, after).vanished.isEmpty())
    }

    @Test
    fun `cached second wifi scan is not compared`() {
        val before = RadioSnapshot(0, wifi = listOf(ap("CAM-1")), wifiStatus = done, bleStatus = done)
        val after = RadioSnapshot(1, wifi = emptyList(), wifiStatus = CheckStatus(CheckState.PARTIAL), wifiFresh = false, bleStatus = done)
        val r = rules.unplug("Clock", 1L, before, after)
        assertEquals(false, r.comparedWifi)
        assertTrue(r.vanished.isEmpty())
        assertEquals(FindingKind.UNPLUG_NOTHING, rules.unplugFinding(r).kind)
    }
}
