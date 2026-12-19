package app.eyeshine.radio

import app.eyeshine.model.TrackerBrand
import app.eyeshine.model.TrackerState
import app.eyeshine.model.TrackerTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrackerSignaturesTest {
    private fun bytes(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }

    private fun apple(vararg v: Int) = TrackerSignatures.classify(mapOf(TrackerSignatures.APPLE to bytes(*v)), emptyMap(), emptyList(), null)

    private fun service(uuid: String, vararg v: Int, flags: Int = -1) =
        TrackerSignatures.classify(emptyMap(), mapOf(uuid to bytes(*v)), emptyList(), null, flags)

    @Test
    fun `airtag away from its owner sends the long key`() {
        assertEquals(TrackerTag(TrackerBrand.AIRTAG, TrackerState.SEPARATED), apple(0x12, 0x19, 0x10, 0x01, 0x02))
    }

    @Test
    fun `airtag near its owner sends the short form`() {
        assertEquals(TrackerTag(TrackerBrand.AIRTAG, TrackerState.NEAR_OWNER), apple(0x12, 0x02, 0x10, 0x00))
    }

    @Test
    fun `status bits tell find my tags and airpods apart`() {
        assertEquals(TrackerBrand.FIND_MY, apple(0x12, 0x19, 0x20)?.brand)
        assertEquals(TrackerBrand.AIRPODS, apple(0x12, 0x19, 0x30)?.brand)
        // Battery bits (6–7) don't change the type.
        assertEquals(TrackerBrand.AIRTAG, apple(0x12, 0x19, 0xD0)?.brand)
    }

    @Test
    fun `offline iphones and ordinary apple adverts are not tags`() {
        assertNull(apple(0x12, 0x19, 0x00))
        assertNull(apple(0x10, 0x05, 0x01, 0x18))
        assertNull(apple(0x12))
    }

    @Test
    fun `smarttag state comes from the low bits`() {
        assertEquals(TrackerTag(TrackerBrand.SMARTTAG, TrackerState.SEPARATED), service("FD5A", 0x13))
        assertEquals(TrackerTag(TrackerBrand.SMARTTAG, TrackerState.SEPARATED), service("FD5A", 0x12))
        assertEquals(TrackerTag(TrackerBrand.SMARTTAG, TrackerState.NEAR_OWNER), service("FD5A", 0x10))
        assertEquals(TrackerTag(TrackerBrand.SMARTTAG, TrackerState.UNKNOWN), service("FD5A", 0x11))
        assertNull(service("FD5A", 0x20))
    }

    @Test
    fun `google find my device frames, but not eddystone beacons or phones`() {
        assertEquals(TrackerTag(TrackerBrand.GOOGLE_FIND_MY, TrackerState.SEPARATED), service("FEAA", 0x41, 0x01, flags = 0x06))
        assertEquals(TrackerTag(TrackerBrand.GOOGLE_FIND_MY, TrackerState.NEAR_OWNER), service("FEAA", 0x40, 0x01))
        assertNull(service("FEAA", 0x41, 0x01, flags = 0x02))
        assertNull(service("FEAA", 0x10, 0x00, 0x03))
    }

    @Test
    fun `dult near-owner bit`() {
        assertEquals(TrackerTag(TrackerBrand.DULT, TrackerState.SEPARATED), service("FCB2", 0x01, 0x00))
        assertEquals(TrackerTag(TrackerBrand.DULT, TrackerState.NEAR_OWNER), service("FCB2", 0x01, 0x01))
    }

    @Test
    fun `tags that don't report their owner`() {
        assertEquals(TrackerTag(TrackerBrand.TILE, TrackerState.UNKNOWN), TrackerSignatures.classify(emptyMap(), emptyMap(), listOf("FEED"), null))
        assertEquals(TrackerBrand.TILE, service("FEED", 0x02, 0x00)?.brand)
        assertEquals(TrackerBrand.CHIPOLO, TrackerSignatures.classify(emptyMap(), emptyMap(), listOf("FE33"), null)?.brand)
        assertEquals(TrackerBrand.PEBBLEBEE, TrackerSignatures.classify(emptyMap(), emptyMap(), listOf("FA25"), null)?.brand)
        assertEquals(TrackerBrand.ITAG, TrackerSignatures.classify(emptyMap(), emptyMap(), emptyList(), "iTAG            ")?.brand)
        assertNull(TrackerSignatures.classify(emptyMap(), emptyMap(), listOf("180F"), "Italy speaker"))
    }

    @Test
    fun `a separated sighting wins over a near-owner one`() {
        val away = TrackerTag(TrackerBrand.AIRTAG, TrackerState.SEPARATED)
        val near = TrackerTag(TrackerBrand.AIRTAG, TrackerState.NEAR_OWNER)
        assertEquals(away, TrackerSignatures.merge(away, near))
        assertEquals(away, TrackerSignatures.merge(near, away))
        assertEquals(near, TrackerSignatures.merge(null, near))
    }

    @Test
    fun `microphone names`() {
        assertEquals(MicSignatures.Kind.WIRELESS_MIC, MicSignatures.matchName("DJI MIC-2A41")?.kind)
        assertEquals(MicSignatures.Kind.WIRELESS_MIC, MicSignatures.matchName("Wireless GO II TX")?.kind)
        assertEquals(MicSignatures.Kind.RECORDER, MicSignatures.matchName("Voice Recorder 8GB")?.kind)
        assertEquals(MicSignatures.Kind.VOICE_ASSISTANT, MicSignatures.matchName("Echo Dot-4FX")?.kind)
        assertEquals(MicSignatures.Kind.VOICE_ASSISTANT, MicSignatures.matchName("Living Room Nest Mini")?.kind)
        assertEquals(MicSignatures.Kind.VOICE_ASSISTANT, MicSignatures.matchName("AudioAccessory5,1")?.kind)
        assertNull(MicSignatures.matchName("Microsoft Surface"))
        assertNull(MicSignatures.matchName("Echoes of Rain"))
        assertNull(MicSignatures.matchName(null))
    }
}
