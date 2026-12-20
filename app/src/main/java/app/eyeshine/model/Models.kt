package app.eyeshine.model

import kotlinx.serialization.Serializable

/** Where a device is, from comparing its signal inside the room with its signal just outside the door. */
@Serializable
enum class Presence { IN_ROOM, OUTSIDE, UNSURE }

@Serializable
data class WifiAp(
    val ssid: String,
    val bssid: String,
    val rssi: Int,
    val frequencyMhz: Int,
    val open: Boolean,
)

/** Bluetooth location tags. FIND_MY: other makers' tags on Apple's Find My network; DULT: the shared Apple/Google format. */
@Serializable
enum class TrackerBrand { AIRTAG, FIND_MY, AIRPODS, SMARTTAG, GOOGLE_FIND_MY, DULT, TILE, CHIPOLO, PEBBLEBEE, ITAG }

/**
 * What a tag says about its owner. NEAR_OWNER: the owner's phone is close by. SEPARATED: it
 * has been away from its owner for a while, which is when phones warn people near it.
 * UNKNOWN: the tag doesn't say.
 */
@Serializable
enum class TrackerState { NEAR_OWNER, SEPARATED, UNKNOWN }

@Serializable
data class TrackerTag(val brand: TrackerBrand, val state: TrackerState)

@Serializable
data class BleDevice(
    val address: String,
    val name: String? = null,
    val rssi: Int,
    val maxRssi: Int = rssi,
    val companyIds: List<Int> = emptyList(),
    val serviceUuids: List<String> = emptyList(),
    val packets: Int = 1,
    /** Set when the advertisement is a location tag's. */
    val tracker: TrackerTag? = null,
) {
    /**
     * Identity that survives address rotation. Phones and earbuds change their Bluetooth
     * address every few minutes, so the unplug test also compares devices by what they
     * advertise. Null when the device advertises nothing to compare.
     */
    val fingerprint: String?
        get() = if (name.isNullOrBlank() && companyIds.isEmpty() && serviceUuids.isEmpty()) {
            null
        } else {
            "${name.orEmpty()}|${companyIds.sorted()}|${serviceUuids.sorted()}"
        }
}

@Serializable
enum class LanSource { MDNS, WSD, SSDP }

/** A device on the room's Wi-Fi that answered a discovery request. */
@Serializable
data class LanDevice(
    val key: String,
    val name: String,
    val address: String? = null,
    val sources: Set<LanSource> = emptySet(),
    val services: List<String> = emptyList(),
    val details: Map<String, String> = emptyMap(),
    val onvif: Boolean = false,
)

@Serializable
enum class CheckState { NOT_STARTED, DONE, PARTIAL, SKIPPED, NOT_RUN }

@Serializable
enum class SkipReason {
    PERMISSION_REFUSED,
    APPROXIMATE_LOCATION,
    LOCATION_OFF,
    BLUETOOTH_OFF,
    WIFI_OFF,
    NO_HARDWARE,
    NOT_ON_WIFI,
    ROOM_NOT_DARK,
    SCAN_LIMIT,
    USER_SKIPPED,
    ERROR,
}

@Serializable
data class CheckStatus(
    val state: CheckState = CheckState.NOT_STARTED,
    val reason: SkipReason? = null,
    val count: Int = 0,
    val flagged: Int = 0,
) {
    val ran: Boolean get() = state == CheckState.DONE || state == CheckState.PARTIAL
}

@Serializable
data class RadioSnapshot(
    val takenAt: Long,
    val wifi: List<WifiAp> = emptyList(),
    val ble: List<BleDevice> = emptyList(),
    val lan: List<LanDevice> = emptyList(),
    val wifiStatus: CheckStatus = CheckStatus(),
    val bleStatus: CheckStatus = CheckStatus(),
    val lanStatus: CheckStatus = CheckStatus(),
    /** False when Android refused a new scan and the list is the last cached one. */
    val wifiFresh: Boolean = true,
    val networkName: String? = null,
)

@Serializable
enum class FindingKind {
    WIFI_HOTSPOT,
    BLE_DEVICE,
    LAN_DEVICE,
    IR_POINT,
    LENS_GLINT,
    UNPLUG_VANISHED,
    UNPLUG_NOTHING,
    /** Nothing vanished from the radio scans, but the magnetic field changed when it was switched off. */
    UNPLUG_MAGNETIC,
    /** The magnetic scan read a strong field next to an object. */
    MAGNETIC_OBJECT,
    /** A Bluetooth location tag (AirTag, SmartTag, Tile…). */
    TRACKER,
    /** A Bluetooth or Wi-Fi device that can pick up sound: wireless microphones, recorders, smart speakers. */
    MICROPHONE,
    /** The listening check heard a steady tone too high for most people to hear. */
    ULTRASOUND,
}

/** There is deliberately no "safe" level: the app only ever says "look closer" or "note". */
@Serializable
enum class FindingLevel { LOOK_CLOSER, NOTE }

@Serializable
enum class Reason {
    CAMERA_NAME,
    SETUP_MODE_NAME,
    CAMERA_VENDOR,
    MAKER_VENDOR,
    CAMERA_BT_COMPANY,
    STRONG_SIGNAL,
    WEAK_SIGNAL,
    ONVIF_REPLY,
    VIDEO_SERVICE,
    HOMEKIT_CAMERA,
    CAMERA_SSDP,
    IR_STEADY_POINT,
    LENS_TORCH_ONLY,
    VANISHED_AFTER_UNPLUG,
    NOTHING_VANISHED,
    CLOSE_LOOK,
    MAGNETIC_STRONG,
    MAGNETIC_CHANGED,
    MAGNETIC_SAME,
    MAGNETIC_IDLE,
    MODULE_CHIP,
    HIDDEN_NAME,
    RTSP_STREAM,
    CAMERA_WEB_PAGE,
    TRACKER_TAG,
    TRACKER_SEPARATED,
    TRACKER_NEAR_OWNER,
    MIC_NAME,
    MIC_SERVICE,
    ULTRASONIC_TONE,
    CAME_BACK,
    STAYED_QUIET,
}

/**
 * What the rules engine decided to show. Text is not stored here: titles, reasons and
 * explanations are rendered from [kind], [reasons] and [params] in the user's language.
 */
@Serializable
data class Finding(
    val key: String,
    val kind: FindingKind,
    val level: FindingLevel,
    val subject: String,
    val reasons: List<Reason>,
    val params: Map<String, String> = emptyMap(),
    val azimuth: Float? = null,
    val elevation: Float? = null,
    val imagePath: String? = null,
    /** Full-resolution photo taken when the mark was made, if the camera could take one. */
    val photoPath: String? = null,
)

object ParamKeys {
    const val RSSI = "rssi"
    const val FAMILY = "family"
    const val VENDOR = "vendor"
    const val SERVICE = "service"
    const val SECONDS = "seconds"
    const val OBJECT = "object"
    const val DEVICES = "devices"
    const val ADDRESS = "address"
    const val IP = "ip"
    const val MODEL = "model"
    const val MICROTESLA = "microtesla"
    const val TITLE = "title"
    const val KHZ = "khz"
}

/** One steady tone the listening check heard, in kHz, and how long it lasted. */
@Serializable
data class UltrasoundTone(val khz: Float, val seconds: Float, val aboveNoiseDb: Float, val at: Long)

@Serializable
enum class DeviceChannel { WIFI, BLE, LAN }

@Serializable
data class ChangedDevice(val label: String, val channel: DeviceChannel, val rssiBefore: Int? = null, val rssiAfter: Int? = null)

@Serializable
data class UnplugResult(
    val objectName: String,
    val startedAt: Long,
    val vanished: List<ChangedDevice>,
    val weaker: List<ChangedDevice>,
    val comparedWifi: Boolean,
    val comparedBle: Boolean,
    val comparedLan: Boolean,
    val beforeCount: Int,
    val afterCount: Int,
    /** The magnetic part of the test, when the user ran it. */
    val magnetic: MagneticComparison? = null,
    /** Whether a signal that went quiet came back with the power. Null until the person checks. */
    val cameBack: Boolean? = null,
)

/** MOVED: the phone moved between the two readings, so they can't be compared. */
@Serializable
enum class MagneticVerdict { CHANGED, SAME, MOVED }

/** How the magnetic field next to an object changed when it was switched off. */
@Serializable
data class MagneticComparison(
    val beforeUt: Float,
    val afterUt: Float,
    val changeUt: Float,
    val verdict: MagneticVerdict,
    /** True when whole field vectors were compared (the phone's turn was measured). */
    val vector: Boolean,
    /** The user said nothing was connected to it or switched on. */
    val expectIdle: Boolean = false,
)

@Serializable
enum class MagneticLevel { LITTLE, SOME, STRONG }

/** One object from the magnetic scan: the biggest change from the open-air reading. */
@Serializable
data class MagneticScan(val objectName: String, val peakUt: Float, val level: MagneticLevel, val at: Long)

/**
 * Averages over one measuring window of the magnetic unplug test, in µT and the phone's
 * own frame. [field] is the calibrated vector. [raw] and [bias] are the uncalibrated
 * vector and Android's estimate of the phone's own magnetism, when the phone reports
 * them. [rotation] comes from the gyroscope (not the compass), so a changing field can't
 * fake a turn.
 */
class MagWindow(
    val field: FloatArray,
    val strength: Float,
    val samples: Int,
    val raw: FloatArray? = null,
    val bias: FloatArray? = null,
    val rotation: FloatArray? = null,
    val gravity: FloatArray? = null,
    val maxTurnDps: Float = 0f,
)

@Serializable
enum class VisionKind { IR, LENS }

/** A point the camera checks marked, with the world direction it was seen in. */
@Serializable
data class VisionMark(
    val id: Int,
    val kind: VisionKind,
    val azimuth: Float?,
    val elevation: Float?,
    val seconds: Float,
    val peak: Int,
    val area: Int,
    val imagePath: String? = null,
    val seenAt: Long,
    /** The hiding spot the user was looking at in the close look, if any. */
    val spot: String? = null,
)

/** Status of every check in one sweep; drives the summary and the PDF. */
@Serializable
data class SweepChecks(
    val wifi: CheckStatus = CheckStatus(),
    val ble: CheckStatus = CheckStatus(),
    val lan: CheckStatus = CheckStatus(),
    val ir: CheckStatus = CheckStatus(),
    val lens: CheckStatus = CheckStatus(),
    val unplug: CheckStatus = CheckStatus(),
    val irCoverage: List<Boolean> = emptyList(),
    val lensCoverage: List<Boolean> = emptyList(),
    val coverageAvailable: Boolean = false,
    val networkName: String? = null,
    /** Lens check close look: places ticked for this room, places checked from every angle, and the zoom used. */
    val closeLookSpots: Int = 0,
    val closeLookChecked: Int = 0,
    val closeLookZoom: Float = 1f,
    val closeLookOptical: Boolean = false,
    val magnetic: CheckStatus = CheckStatus(),
    val magneticScans: List<MagneticScan> = emptyList(),
    /** The listening check for high-pitched tones. */
    val ultrasound: CheckStatus = CheckStatus(),
)

@Serializable
data class LocationStamp(val latitude: Double, val longitude: Double, val accuracyMeters: Float, val fixTime: Long)
