package app.eyeshine.radio

import app.eyeshine.model.TrackerBrand
import app.eyeshine.model.TrackerState
import app.eyeshine.model.TrackerTag

/**
 * Recognises Bluetooth location tags from their advertisements.
 *
 * Formats follow the IETF DULT accessory protocol draft (draft-ietf-dult-accessory-protocol)
 * and the open-source AirGuard tracker detector (seemoo-lab/AirGuard, Apache 2.0):
 *  - Apple Find My: manufacturer data 0x004C, payload type 0x12. A payload length of 0x19
 *    is the full key a tag sends once it is away from its owner; bits 4–5 of the status
 *    byte say AirTag (1), another maker's Find My tag (2) or AirPods (3).
 *  - DULT: service data 0xFCB2, then a network ID byte, then a byte whose lowest bit is 1
 *    while the owner is near.
 *  - Google Find My Device network: service data 0xFEAA with frame 0x40, or 0x41 once the
 *    tag has been away from its owner for a while. Eddystone beacons share 0xFEAA with other
 *    frame types and are not tags. Advertising flags of 0x02 mark a phone, not a tag.
 *  - Samsung SmartTag: service data 0xFD5A whose first byte is 0b00010xxx; xxx is 2 or 3
 *    once it is offline from its owner.
 *  - Tile 0xFEED, Chipolo 0xFE33, Pebblebee 0xFA25: these don't say where their owner is.
 */
object TrackerSignatures {
    const val APPLE = 0x004C
    private const val OFFLINE_FINDING: Byte = 0x12
    private const val SEPARATED_KEY_LENGTH: Byte = 0x19
    private const val PHONE_FLAGS = 0x02

    private val itag = Regex("^i-?tag\\b", RegexOption.IGNORE_CASE)

    /**
     * [serviceData] and [serviceUuids] use 16-bit UUIDs as four upper-case hex digits
     * ("FEED"), the way [BleScanner] stores them. [advertiseFlags] is -1 when absent.
     */
    fun classify(
        companyData: Map<Int, ByteArray>,
        serviceData: Map<String, ByteArray>,
        serviceUuids: List<String>,
        name: String?,
        advertiseFlags: Int = -1,
    ): TrackerTag? {
        apple(companyData[APPLE])?.let { return it }
        serviceData["FCB2"]?.takeIf { it.size >= 2 }?.let { d ->
            return TrackerTag(TrackerBrand.DULT, if (d[1].toInt() and 1 == 1) TrackerState.NEAR_OWNER else TrackerState.SEPARATED)
        }
        serviceData["FEAA"]?.let { d -> google(d, advertiseFlags)?.let { return it } }
        serviceData["FD5A"]?.let { d -> samsung(d)?.let { return it } }
        val uuids = serviceUuids + serviceData.keys
        return when {
            "FEED" in uuids -> TrackerTag(TrackerBrand.TILE, TrackerState.UNKNOWN)
            "FE33" in uuids -> TrackerTag(TrackerBrand.CHIPOLO, TrackerState.UNKNOWN)
            "FA25" in uuids -> TrackerTag(TrackerBrand.PEBBLEBEE, TrackerState.UNKNOWN)
            name != null && itag.containsMatchIn(name.trim()) -> TrackerTag(TrackerBrand.ITAG, TrackerState.UNKNOWN)
            else -> null
        }
    }

    private fun apple(d: ByteArray?): TrackerTag? {
        if (d == null || d.size < 3 || d[0] != OFFLINE_FINDING) return null
        val brand = when ((d[2].toInt() shr 4) and 0x03) {
            1 -> TrackerBrand.AIRTAG
            2 -> TrackerBrand.FIND_MY
            3 -> TrackerBrand.AIRPODS
            // 0: an iPhone, iPad or Mac that is offline. Not a tag.
            else -> return null
        }
        return TrackerTag(brand, if (d[1] == SEPARATED_KEY_LENGTH) TrackerState.SEPARATED else TrackerState.NEAR_OWNER)
    }

    private fun google(d: ByteArray, flags: Int): TrackerTag? {
        if (d.isEmpty()) return null
        val state = when (d[0].toInt() and 0xFF) {
            0x40 -> TrackerState.NEAR_OWNER
            0x41 -> TrackerState.SEPARATED
            else -> return null
        }
        if (flags == PHONE_FLAGS) return null
        return TrackerTag(TrackerBrand.GOOGLE_FIND_MY, state)
    }

    private fun samsung(d: ByteArray): TrackerTag? {
        if (d.isEmpty() || (d[0].toInt() and 0xF8) != 0x10) return null
        val state = when (d[0].toInt() and 0x07) {
            0 -> TrackerState.NEAR_OWNER
            2, 3 -> TrackerState.SEPARATED
            else -> TrackerState.UNKNOWN
        }
        return TrackerTag(TrackerBrand.SMARTTAG, state)
    }

    /** Brand names stay in English, like the camera families. */
    fun label(brand: TrackerBrand): String = when (brand) {
        TrackerBrand.AIRTAG -> "AirTag"
        TrackerBrand.FIND_MY -> "Find My tag"
        TrackerBrand.AIRPODS -> "AirPods"
        TrackerBrand.SMARTTAG -> "Galaxy SmartTag"
        TrackerBrand.GOOGLE_FIND_MY -> "Find My Device tag"
        TrackerBrand.DULT -> "location tag"
        TrackerBrand.TILE -> "Tile"
        TrackerBrand.CHIPOLO -> "Chipolo"
        TrackerBrand.PEBBLEBEE -> "Pebblebee"
        TrackerBrand.ITAG -> "iTAG"
    }

    /** When a tag is seen more than once in a scan, keep the most telling state. */
    fun merge(old: TrackerTag?, new: TrackerTag?): TrackerTag? = when {
        old == null -> new
        new == null -> old
        old.state == TrackerState.SEPARATED -> old
        else -> new
    }
}
