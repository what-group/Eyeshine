package app.eyeshine.rules

import app.eyeshine.model.BleDevice
import app.eyeshine.model.ChangedDevice
import app.eyeshine.model.DeviceChannel
import app.eyeshine.model.Finding
import app.eyeshine.model.FindingKind
import app.eyeshine.model.FindingLevel
import app.eyeshine.model.LanDevice
import app.eyeshine.model.LanSource
import app.eyeshine.model.ParamKeys
import app.eyeshine.model.RadioSnapshot
import app.eyeshine.model.Reason
import app.eyeshine.model.UnplugResult
import app.eyeshine.model.VisionKind
import app.eyeshine.model.VisionMark
import app.eyeshine.model.WifiAp
import app.eyeshine.radio.CameraSignatures
import app.eyeshine.radio.OuiDatabase
import java.util.Locale

/**
 * Fixed rules decide what to flag. The language model only explains these results; it
 * never adds, removes or downgrades a finding.
 *
 * Flag rules (from the architecture slide):
 *  1. Camera vendor prefix or camera-like SSID, with a strong signal.
 *  2. ONVIF reply or camera-like mDNS / SSDP on the room Wi-Fi.
 *  3. Small IR point that stays in the dark (vision engine).
 *  4. Glint only with the torch on, fixed as you move (vision engine).
 *  5. A device vanishes after the unplug test.
 */
class RulesEngine(private val oui: OuiDatabase, val t: Thresholds = Thresholds()) {

    data class Thresholds(
        /** Wi-Fi hotspots at or above this are "probably in or next to this room". */
        val wifiStrongDbm: Int = -60,
        val bleStrongDbm: Int = -70,
        /** Unplug test only compares devices that were reasonably close before. */
        val unplugWifiMinDbm: Int = -80,
        val unplugBleMinDbm: Int = -85,
        val unplugAnonymousBleMinDbm: Int = -70,
        val unplugWeakerDb: Int = 20,
    )

    fun wifiFindings(aps: List<WifiAp>): List<Finding> = aps.mapNotNull { ap ->
        val reasons = mutableListOf<Reason>()
        val params = mutableMapOf(ParamKeys.RSSI to ap.rssi.toString(), ParamKeys.ADDRESS to ap.bssid)
        CameraSignatures.matchName(ap.ssid)?.let {
            reasons += if (it.setupMode) Reason.SETUP_MODE_NAME else Reason.CAMERA_NAME
            params[ParamKeys.FAMILY] = it.family
        }
        oui.lookup(ap.bssid, allowDerived = true)?.let {
            reasons += if (it.cameraOnly) Reason.CAMERA_VENDOR else Reason.MAKER_VENDOR
            params[ParamKeys.VENDOR] = it.label
        }
        if (reasons.isEmpty()) return@mapNotNull null
        val strong = ap.rssi >= t.wifiStrongDbm
        reasons += if (strong) Reason.STRONG_SIGNAL else Reason.WEAK_SIGNAL
        val cameraEvidence = Reason.CAMERA_NAME in reasons || Reason.CAMERA_VENDOR in reasons
        Finding(
            key = "wifi:${ap.bssid.lowercase(Locale.ROOT)}",
            kind = FindingKind.WIFI_HOTSPOT,
            level = if (strong && cameraEvidence) FindingLevel.LOOK_CLOSER else FindingLevel.NOTE,
            subject = ap.ssid.ifBlank { ap.bssid },
            reasons = reasons,
            params = params,
        )
    }

    fun bleFindings(devices: List<BleDevice>): List<Finding> = devices.mapNotNull { d ->
        val reasons = mutableListOf<Reason>()
        val params = mutableMapOf(ParamKeys.RSSI to d.maxRssi.toString(), ParamKeys.ADDRESS to d.address)
        CameraSignatures.matchName(d.name)?.let {
            reasons += if (it.setupMode) Reason.SETUP_MODE_NAME else Reason.CAMERA_NAME
            params[ParamKeys.FAMILY] = it.family
        }
        d.companyIds.firstNotNullOfOrNull { CameraSignatures.cameraBtCompanies[it] }?.let {
            reasons += Reason.CAMERA_BT_COMPANY
            params[ParamKeys.VENDOR] = it
        }
        if (Reason.CAMERA_BT_COMPANY !in reasons) {
            d.companyIds.firstNotNullOfOrNull { CameraSignatures.makerBtCompanies[it] }?.let {
                reasons += Reason.MAKER_VENDOR
                params[ParamKeys.VENDOR] = it
            }
        }
        if (ParamKeys.VENDOR !in params) {
            oui.lookup(d.address)?.let {
                reasons += if (it.cameraOnly) Reason.CAMERA_VENDOR else Reason.MAKER_VENDOR
                params[ParamKeys.VENDOR] = it.label
            }
        }
        if (reasons.isEmpty()) return@mapNotNull null
        val strong = d.maxRssi >= t.bleStrongDbm
        reasons += if (strong) Reason.STRONG_SIGNAL else Reason.WEAK_SIGNAL
        val cameraEvidence = reasons.any {
            it == Reason.CAMERA_NAME || it == Reason.CAMERA_BT_COMPANY || it == Reason.CAMERA_VENDOR
        }
        Finding(
            key = "ble:${d.address.uppercase(Locale.ROOT)}",
            kind = FindingKind.BLE_DEVICE,
            level = if (strong && cameraEvidence) FindingLevel.LOOK_CLOSER else FindingLevel.NOTE,
            subject = d.name?.takeIf { it.isNotBlank() } ?: d.address,
            reasons = reasons,
            params = params,
        )
    }

    /** Devices on the room's Wi-Fi. No signal threshold: being on the network is enough. */
    fun lanFindings(devices: List<LanDevice>): List<Finding> = devices.mapNotNull { d ->
        val reasons = mutableListOf<Reason>()
        val params = mutableMapOf<String, String>()
        d.address?.let { params[ParamKeys.IP] = it }
        d.details["model"]?.let { params[ParamKeys.MODEL] = it }
        if (d.onvif) reasons += Reason.ONVIF_REPLY
        d.services.firstOrNull { it in CameraSignatures.videoServiceTypes }?.let {
            reasons += Reason.VIDEO_SERVICE
            params[ParamKeys.SERVICE] = CameraSignatures.videoServiceTypes.getValue(it)
        }
        if (d.details["ci"] in CameraSignatures.homeKitCameraCategories) reasons += Reason.HOMEKIT_CAMERA
        if (LanSource.SSDP in d.sources && CameraSignatures.ssdpLooksLikeCamera(d.details["ssdp"].orEmpty())) {
            reasons += Reason.CAMERA_SSDP
        }
        val nameMatch = CameraSignatures.matchName(d.name) ?: CameraSignatures.matchName(d.details["model"])
        if (nameMatch != null && !nameMatch.setupMode) {
            reasons += Reason.CAMERA_NAME
            params[ParamKeys.FAMILY] = nameMatch.family
        }
        oui.lookup(d.details["mac"])?.let {
            reasons += if (it.cameraOnly) Reason.CAMERA_VENDOR else Reason.MAKER_VENDOR
            params[ParamKeys.VENDOR] = it.label
        }
        val flagged = reasons.any { it != Reason.MAKER_VENDOR }
        if (!flagged) return@mapNotNull null
        Finding(
            key = "lan:${d.key}",
            kind = FindingKind.LAN_DEVICE,
            level = FindingLevel.LOOK_CLOSER,
            subject = d.name,
            reasons = reasons,
            params = params,
        )
    }

    fun visionFinding(mark: VisionMark): Finding {
        val ir = mark.kind == VisionKind.IR
        return Finding(
            key = "${mark.kind.name.lowercase(Locale.ROOT)}:${mark.id}:${mark.seenAt}",
            kind = if (ir) FindingKind.IR_POINT else FindingKind.LENS_GLINT,
            level = FindingLevel.LOOK_CLOSER,
            subject = if (ir) "IR" else "Lens",
            reasons = listOf(if (ir) Reason.IR_STEADY_POINT else Reason.LENS_TORCH_ONLY),
            params = mapOf(ParamKeys.SECONDS to String.format(Locale.ROOT, "%.1f", mark.seconds)),
            azimuth = mark.azimuth,
            elevation = mark.elevation,
            imagePath = mark.imagePath,
        )
    }

    /**
     * Compares the scan before and after the user unplugged [objectName]. A channel is
     * only compared when both scans actually ran (and, for Wi-Fi, the second scan was
     * fresh rather than Android's cached list).
     */
    fun unplug(objectName: String, startedAt: Long, before: RadioSnapshot, after: RadioSnapshot): UnplugResult {
        val vanished = mutableListOf<ChangedDevice>()
        val weaker = mutableListOf<ChangedDevice>()

        val comparedWifi = before.wifiStatus.ran && after.wifiStatus.ran && before.wifiFresh && after.wifiFresh
        if (comparedWifi) {
            val afterByBssid = after.wifi.associateBy { it.bssid.lowercase(Locale.ROOT) }
            before.wifi.filter { it.rssi >= t.unplugWifiMinDbm }.forEach { ap ->
                val label = ap.ssid.ifBlank { ap.bssid }
                val now = afterByBssid[ap.bssid.lowercase(Locale.ROOT)]
                when {
                    now == null -> vanished += ChangedDevice(label, DeviceChannel.WIFI, ap.rssi, null)
                    ap.rssi - now.rssi >= t.unplugWeakerDb -> weaker += ChangedDevice(label, DeviceChannel.WIFI, ap.rssi, now.rssi)
                }
            }
        }

        val comparedBle = before.bleStatus.ran && after.bleStatus.ran
        if (comparedBle) {
            val afterByAddress = after.ble.associateBy { it.address.uppercase(Locale.ROOT) }
            val afterFingerprints = after.ble.mapNotNull { it.fingerprint }.toSet()
            before.ble.filter { it.maxRssi >= t.unplugBleMinDbm }.forEach { d ->
                val label = d.name?.takeIf { it.isNotBlank() }
                    ?: CameraSignatures.brandOf(d.companyIds)?.let { "$it (${d.address})" }
                    ?: d.address
                val now = afterByAddress[d.address.uppercase(Locale.ROOT)]
                when {
                    now != null -> if (d.maxRssi - now.maxRssi >= t.unplugWeakerDb) {
                        weaker += ChangedDevice(label, DeviceChannel.BLE, d.maxRssi, now.maxRssi)
                    }
                    // Same kind of device still advertising: its address probably rotated.
                    d.fingerprint != null && d.fingerprint in afterFingerprints -> Unit
                    // Anonymous devices rotate addresses too; only report close ones.
                    d.fingerprint == null && d.maxRssi < t.unplugAnonymousBleMinDbm -> Unit
                    else -> vanished += ChangedDevice(label, DeviceChannel.BLE, d.maxRssi, null)
                }
            }
        }

        val comparedLan = before.lanStatus.ran && after.lanStatus.ran
        if (comparedLan) {
            val afterKeys = after.lan.map { it.key }.toSet()
            before.lan.filter { it.key !in afterKeys }.forEach {
                vanished += ChangedDevice(it.name, DeviceChannel.LAN)
            }
        }

        return UnplugResult(
            objectName = objectName,
            startedAt = startedAt,
            vanished = vanished,
            weaker = weaker,
            comparedWifi = comparedWifi,
            comparedBle = comparedBle,
            comparedLan = comparedLan,
            beforeCount = before.wifi.size + before.ble.size + before.lan.size,
            afterCount = after.wifi.size + after.ble.size + after.lan.size,
        )
    }

    fun unplugFinding(r: UnplugResult): Finding = if (r.vanished.isNotEmpty()) {
        Finding(
            key = "unplug:${r.startedAt}",
            kind = FindingKind.UNPLUG_VANISHED,
            level = FindingLevel.LOOK_CLOSER,
            subject = r.objectName,
            reasons = listOf(Reason.VANISHED_AFTER_UNPLUG),
            params = mapOf(
                ParamKeys.OBJECT to r.objectName,
                ParamKeys.DEVICES to r.vanished.joinToString(", ") { it.label },
            ),
        )
    } else {
        Finding(
            key = "unplug:${r.startedAt}",
            kind = FindingKind.UNPLUG_NOTHING,
            level = FindingLevel.NOTE,
            subject = r.objectName,
            reasons = listOf(Reason.NOTHING_VANISHED),
            params = mapOf(ParamKeys.OBJECT to r.objectName),
        )
    }
}
