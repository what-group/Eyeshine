package app.eyeshine.model

import kotlinx.serialization.Serializable

/** The four room types from step 01. Each comes with its own hiding spots (see RoomCatalog). */
@Serializable
enum class RoomType { HOTEL, HOSTEL_PG, TRIAL_ROOM, WASHROOM }

@Serializable
data class WifiAp(
    val ssid: String,
    val bssid: String,
    val rssi: Int,
    val frequencyMhz: Int,
    val open: Boolean,
)

@Serializable
data class BleDevice(
    val address: String,
    val name: String? = null,
    val rssi: Int,
    val maxRssi: Int = rssi,
    val companyIds: List<Int> = emptyList(),
    val serviceUuids: List<String> = emptyList(),
    val packets: Int = 1,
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
enum class FindingKind { WIFI_HOTSPOT, BLE_DEVICE, LAN_DEVICE, IR_POINT, LENS_GLINT, UNPLUG_VANISHED, UNPLUG_NOTHING }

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
}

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
)

@Serializable
data class LocationStamp(val latitude: Double, val longitude: Double, val accuracyMeters: Float, val fixTime: Long)
