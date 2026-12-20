package app.eyeshine.rules

import app.eyeshine.model.BleDevice
import app.eyeshine.model.CheckState
import app.eyeshine.model.CheckStatus
import app.eyeshine.model.FindingKind
import app.eyeshine.model.FindingLevel
import app.eyeshine.model.LanDevice
import app.eyeshine.model.LanSource
import app.eyeshine.model.MagWindow
import app.eyeshine.model.MagneticComparison
import app.eyeshine.model.MagneticLevel
import app.eyeshine.model.MagneticScan
import app.eyeshine.model.MagneticVerdict
import app.eyeshine.model.ParamKeys
import app.eyeshine.model.Presence
import app.eyeshine.model.RadioSnapshot
import app.eyeshine.model.Reason
import app.eyeshine.model.TrackerBrand
import app.eyeshine.model.TrackerState
import app.eyeshine.model.TrackerTag
import app.eyeshine.model.UltrasoundTone
import app.eyeshine.model.UnplugResult
import app.eyeshine.model.VisionKind
import app.eyeshine.model.VisionMark
import app.eyeshine.model.WifiAp
import app.eyeshine.radio.OuiDatabase
import app.eyeshine.radio.lan.LanKeys
import app.eyeshine.radio.lan.PortProbe
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesEngineTest {
    private val oui = OuiDatabase.parse(
        sequenceOf(
            "# test table",
            "28:57:BE\tHikvision\tcamera",
            "AC:CC:8E\tAxis\tcamera",
            "5C:E5:0C\tMilesight\tmaker",
            "24:0A:C4\tEspressif\tmodule",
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
        assertEquals(FindingLevel.NOTE, f.level)
    }

    @Test
    fun `a signal only counts once it comes back with the power`() {
        val on = RadioSnapshot(0, wifi = listOf(ap("CAM-7F21", "AA:AA:AA:00:00:01", -38)), wifiStatus = done, bleStatus = done)
        val off = on.copy(wifi = emptyList())
        val r = rules.unplug("Charger", 1L, on, off)
        assertEquals(FindingLevel.LOOK_CLOSER, rules.unplugFinding(rules.checkReturn(r, off, on)).level)
        val chance = rules.unplugFinding(rules.checkReturn(r, off, off))
        assertEquals(FindingLevel.NOTE, chance.level)
        assertTrue(Reason.STAYED_QUIET in chance.reasons)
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
    fun `lens mark from the close look names the spot`() {
        val mark = VisionMark(id = 3, kind = VisionKind.LENS, azimuth = 10f, elevation = 0f, seconds = 1.4f, peak = 250, area = 4, seenAt = 99L, spot = "Smoke detector")
        val f = rules.visionFinding(mark)
        assertEquals(FindingKind.LENS_GLINT, f.kind)
        assertEquals("Smoke detector", f.params[ParamKeys.OBJECT])
        assertTrue(Reason.CLOSE_LOOK in f.reasons)
        assertEquals(rules.visionKey(mark), f.key)
    }

    @Test
    fun `magnetic scan levels, and only a strong reading becomes a note`() {
        assertEquals(MagneticLevel.LITTLE, rules.magneticLevel(3f))
        assertEquals(MagneticLevel.SOME, rules.magneticLevel(12f))
        assertEquals(MagneticLevel.STRONG, rules.magneticLevel(35f))
        assertNull(rules.magneticScanFinding(MagneticScan("Tissue box", 12f, MagneticLevel.SOME, 1L)))
        val f = rules.magneticScanFinding(MagneticScan("Photo frame", 35f, MagneticLevel.STRONG, 2L))
        assertNotNull(f)
        assertEquals(FindingKind.MAGNETIC_OBJECT, f!!.kind)
        assertEquals(FindingLevel.NOTE, f.level)
    }

    private val still = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)

    private fun yaw(deg: Double): FloatArray {
        val a = Math.toRadians(deg)
        val c = cos(a).toFloat()
        val s = sin(a).toFloat()
        return floatArrayOf(c, -s, 0f, s, c, 0f, 0f, 0f, 1f)
    }

    private fun window(
        x: Float,
        y: Float,
        z: Float,
        rotation: FloatArray? = still,
        raw: FloatArray? = null,
        bias: FloatArray? = null,
    ) = MagWindow(
        field = floatArrayOf(x, y, z),
        strength = sqrt(x * x + y * y + z * z),
        samples = 150,
        raw = raw,
        bias = bias,
        rotation = rotation,
        gravity = floatArrayOf(0f, 0f, 9.8f),
        maxTurnDps = 2f,
    )

    @Test
    fun `a compass re-calibration between readings is not a change`() {
        // The calibrated values jumped because Android's own-magnetism estimate moved; the raw ones didn't.
        val raw = floatArrayOf(60f, -10f, 30f)
        val before = window(20f, -30f, 10f, raw = raw, bias = floatArrayOf(40f, 20f, 20f))
        val after = window(25f, -30f, 10f, raw = raw, bias = floatArrayOf(35f, 20f, 20f))
        assertEquals(MagneticVerdict.SAME, rules.magneticUnplug(before, after, expectIdle = true).verdict)
    }

    @Test
    fun `a real change shows in both readings when the calibration holds`() {
        val bias = floatArrayOf(40f, 20f, 20f)
        val before = window(20f, -30f, 10f, raw = floatArrayOf(60f, -10f, 30f), bias = bias)
        val after = window(24f, -31f, 10f, raw = floatArrayOf(64f, -11f, 30f), bias = bias)
        assertEquals(MagneticVerdict.CHANGED, rules.magneticUnplug(before, after, expectIdle = true).verdict)
    }

    @Test
    fun `field change next to a still phone is reported`() {
        val m = rules.magneticUnplug(window(20f, -30f, 10f), window(24f, -31f, 10f), expectIdle = true)
        assertEquals(MagneticVerdict.CHANGED, m.verdict)
        assertTrue(m.vector)
    }

    @Test
    fun `a small wobble in the reading is not a change`() {
        val m = rules.magneticUnplug(window(20f, -30f, 10f), window(20.5f, -30.4f, 10.2f), expectIdle = false)
        assertEquals(MagneticVerdict.SAME, m.verdict)
    }

    @Test
    fun `a phone that turned between readings voids the magnetic test`() {
        val m = rules.magneticUnplug(window(20f, -30f, 10f), window(25f, -30f, 10f, rotation = yaw(5.0)), expectIdle = true)
        assertEquals(MagneticVerdict.MOVED, m.verdict)
    }

    @Test
    fun `without a gyroscope only field strength is compared`() {
        // Same strength, new direction: a turned phone can't fake a change.
        val m = rules.magneticUnplug(window(30f, 40f, 0f, rotation = null), window(40f, 30f, 0f, rotation = null), expectIdle = false)
        assertFalse(m.vector)
        assertEquals(MagneticVerdict.SAME, m.verdict)
    }

    @Test
    fun `magnetic change is a flag on an idle charger and a note on a lamp`() {
        val base = UnplugResult("Charger", 5L, emptyList(), emptyList(), true, true, false, 3, 3)
        val changed = MagneticComparison(50f, 45f, 5f, MagneticVerdict.CHANGED, vector = true, expectIdle = true)
        val idle = rules.unplugFinding(base.copy(magnetic = changed))
        assertEquals(FindingKind.UNPLUG_MAGNETIC, idle.kind)
        assertEquals(FindingLevel.LOOK_CLOSER, idle.level)
        assertTrue(Reason.MAGNETIC_IDLE in idle.reasons)
        val lamp = rules.unplugFinding(base.copy(objectName = "Lamp", magnetic = changed.copy(expectIdle = false)))
        assertEquals(FindingLevel.NOTE, lamp.level)
        val same = rules.unplugFinding(base.copy(magnetic = changed.copy(verdict = MagneticVerdict.SAME, changeUt = 0.4f)))
        assertEquals(FindingKind.UNPLUG_NOTHING, same.kind)
        assertTrue(Reason.MAGNETIC_SAME in same.reasons)
    }

    @Test
    fun `turn angle between two rotations`() {
        assertEquals(0f, RulesEngine.turnDegrees(still, still)!!, 0.01f)
        assertEquals(5f, RulesEngine.turnDegrees(still, yaw(5.0))!!, 0.05f)
        assertNull(RulesEngine.turnDegrees(null, still))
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

    @Test
    fun `a device much weaker outside the door is in this room`() {
        assertEquals(Presence.IN_ROOM, rules.presence(-55, -70))
        assertEquals(Presence.IN_ROOM, rules.presence(-60, null))
    }

    @Test
    fun `a device as strong outside the door is probably outside`() {
        assertEquals(Presence.OUTSIDE, rules.presence(-72, -71))
        assertEquals(Presence.OUTSIDE, rules.presence(-72, -75))
    }

    @Test
    fun `a small drop outside the door is not sure`() {
        assertEquals(Presence.UNSURE, rules.presence(-60, -65))
    }

    @Test
    fun `a cheap camera chip right next to you is flagged`() {
        val f = rules.wifiFindings(listOf(ap("", bssid = "24:0A:C4:11:22:33", rssi = -48))).single()
        assertEquals(FindingLevel.LOOK_CLOSER, f.level)
        assertTrue(Reason.MODULE_CHIP in f.reasons)
        assertTrue(Reason.HIDDEN_NAME in f.reasons)
    }

    @Test
    fun `a cheap camera chip further away is only worth a look`() {
        val f = rules.wifiFindings(listOf(ap("SmartPlug", bssid = "24:0A:C4:11:22:33", rssi = -66))).single()
        assertEquals(FindingLevel.NOTE, f.level)
    }

    @Test
    fun `a chip maker alone does not flag a device on the Wi-Fi`() {
        val d = LanDevice("10.0.0.9", "plug", "10.0.0.9", setOf(LanSource.MDNS), details = mapOf("mac" to "24:0A:C4:11:22:33"))
        assertTrue(rules.lanFindings(listOf(d)).isEmpty())
    }

    @Test
    fun `a device that answers RTSP or has a camera web page is flagged`() {
        val stream = LanDevice("10.0.0.10", "Box", "10.0.0.10", setOf(LanSource.SSDP), details = mapOf(LanKeys.RTSP to "554"))
        val web = LanDevice("10.0.0.11", "Box2", "10.0.0.11", setOf(LanSource.SSDP), details = mapOf(LanKeys.WEB_TITLE to "NETSurveillance WEB IPCam"))
        val router = LanDevice("10.0.0.1", "Router", "10.0.0.1", setOf(LanSource.SSDP), details = mapOf(LanKeys.WEB_TITLE to "Router login"))
        val found = rules.lanFindings(listOf(stream, web, router))
        assertEquals(listOf("lan:10.0.0.10", "lan:10.0.0.11"), found.map { it.key })
        assertTrue(Reason.RTSP_STREAM in found[0].reasons)
        assertTrue(Reason.CAMERA_WEB_PAGE in found[1].reasons)
    }

    @Test
    fun `web page titles are read from the html`() {
        assertEquals("DVR Login", PortProbe.titleOf("<html><head><TITLE>\n DVR   Login </TITLE></head>"))
        assertNull(PortProbe.titleOf("HTTP/1.0 404 Not Found"))
    }

    private fun tag(brand: TrackerBrand, state: TrackerState, rssi: Int, address: String = "AA:BB:CC:DD:EE:01") =
        BleDevice(address, rssi = rssi, maxRssi = rssi, tracker = TrackerTag(brand, state))

    @Test
    fun `a close tracker away from its owner is flagged`() {
        val f = rules.bleFindings(listOf(tag(TrackerBrand.AIRTAG, TrackerState.SEPARATED, -55))).single()
        assertEquals(FindingKind.TRACKER, f.kind)
        assertEquals(FindingLevel.LOOK_CLOSER, f.level)
        assertEquals(listOf(Reason.TRACKER_TAG, Reason.TRACKER_SEPARATED, Reason.STRONG_SIGNAL), f.reasons)
        assertEquals("AirTag", f.params[ParamKeys.FAMILY])
        assertEquals("AA:BB:CC:DD:EE:01", f.params[ParamKeys.ADDRESS])
    }

    @Test
    fun `a tracker near its owner, a far one and airpods are notes`() {
        val found = rules.bleFindings(
            listOf(
                tag(TrackerBrand.SMARTTAG, TrackerState.NEAR_OWNER, -45, "AA:BB:CC:DD:EE:02"),
                tag(TrackerBrand.AIRTAG, TrackerState.SEPARATED, -85, "AA:BB:CC:DD:EE:03"),
                tag(TrackerBrand.AIRPODS, TrackerState.SEPARATED, -40, "AA:BB:CC:DD:EE:04"),
            ),
        )
        assertEquals(3, found.size)
        assertTrue(found.all { it.kind == FindingKind.TRACKER && it.level == FindingLevel.NOTE })
    }

    @Test
    fun `a close tag that doesn't report its owner is flagged`() {
        assertEquals(FindingLevel.LOOK_CLOSER, rules.bleFindings(listOf(tag(TrackerBrand.TILE, TrackerState.UNKNOWN, -50))).single().level)
        assertEquals(FindingLevel.NOTE, rules.bleFindings(listOf(tag(TrackerBrand.TILE, TrackerState.UNKNOWN, -80))).single().level)
    }

    @Test
    fun `wireless microphones close by are flagged, smart speakers are notes`() {
        val mic = BleDevice("AA:BB:CC:00:00:01", "DJI MIC-2A41", -50)
        val echo = BleDevice("AA:BB:CC:00:00:02", "Echo Dot-4FX", -40)
        val far = BleDevice("AA:BB:CC:00:00:03", "Voice Recorder", -88)
        val found = rules.bleFindings(listOf(mic, echo, far)).associateBy { it.subject }
        assertEquals(FindingKind.MICROPHONE, found.getValue("DJI MIC-2A41").kind)
        assertEquals(FindingLevel.LOOK_CLOSER, found.getValue("DJI MIC-2A41").level)
        assertEquals(FindingLevel.NOTE, found.getValue("Echo Dot-4FX").level)
        assertEquals(FindingLevel.NOTE, found.getValue("Voice Recorder").level)
        assertEquals("DJI wireless microphones", found.getValue("DJI MIC-2A41").params[ParamKeys.FAMILY])
    }

    @Test
    fun `a camera name wins over a microphone name`() {
        val f = rules.bleFindings(listOf(BleDevice("AA:BB:CC:00:00:09", "SpyCam mic", -50))).single()
        assertEquals(FindingKind.BLE_DEVICE, f.kind)
    }

    @Test
    fun `smart speakers on the wifi are microphone notes`() {
        val nest = LanDevice("10.0.0.20", "Kitchen speaker", "10.0.0.20", setOf(LanSource.MDNS), listOf("_googlecast._tcp"), mapOf("model" to "Google Nest Mini"))
        val echo = LanDevice("10.0.0.21", "Amazon-1A2B", "10.0.0.21", setOf(LanSource.MDNS), listOf("_amzn-wplay._tcp"))
        val tv = LanDevice("10.0.0.22", "Living room TV", "10.0.0.22", setOf(LanSource.MDNS), listOf("_googlecast._tcp"), mapOf("model" to "Chromecast"))
        val found = rules.lanFindings(listOf(nest, echo, tv))
        assertEquals(listOf("lan:10.0.0.20", "lan:10.0.0.21"), found.map { it.key })
        assertTrue(found.all { it.kind == FindingKind.MICROPHONE && it.level == FindingLevel.NOTE })
        assertTrue(Reason.MIC_NAME in found[0].reasons)
        assertTrue(Reason.MIC_SERVICE in found[1].reasons)
    }

    @Test
    fun `a steady high tone is a note`() {
        val f = rules.ultrasoundFinding(UltrasoundTone(18.62f, 6.4f, 25f, 1_000L))
        assertEquals(FindingKind.ULTRASOUND, f.kind)
        assertEquals(FindingLevel.NOTE, f.level)
        assertEquals("18.6", f.params[ParamKeys.KHZ])
        assertEquals("6", f.params[ParamKeys.SECONDS])
        assertEquals("18.6 kHz", f.subject)
    }
}
