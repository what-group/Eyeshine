package app.eyeshine.radio

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraSignaturesTest {
    @Test
    fun `camera hotspot names match`() {
        listOf(
            "CAM-7F21", "MV12345678", "IPC-ABCD", "IPCAM_01", "HDWiFiCam-1A2B", "LookCam-9911",
            "ACCQ0000-ABCDE", "Smart_Cam", "MiniCam1080", "XMEye-123", "Tapo_C200_1234", "GP24500456",
            "X3 1ABCDE.OSC", "Hidden Camera", "NVR-04", "SmartLife-1A2B",
        ).forEach { assertNotNull("should match: $it", CameraSignatures.matchName(it)) }
    }

    @Test
    fun `everyday names do not match`() {
        listOf(
            "Campus_WiFi", "Cambridge Guest", "Cam's iPhone", "JioFiber-5G", "Airtel_xstream",
            "Guest-5G", "DIRECT-7A-HP LaserJet", "Camden Hotel", "AndroidAP_1234", "Redmi Note 12",
        ).forEach { assertNull("should not match: $it", CameraSignatures.matchName(it)) }
    }

    @Test
    fun `setup-mode hotspots are marked as such`() {
        assertTrue(CameraSignatures.matchName("SmartLife-1A2B")!!.setupMode)
    }

    @Test
    fun `ssdp camera words`() {
        assertTrue(CameraSignatures.ssdpLooksLikeCamera("Linux UPnP/1.0 IPCamera/1.0"))
        assertTrue(!CameraSignatures.ssdpLooksLikeCamera("Linux UPnP/1.0 MediaRenderer"))
    }
}
