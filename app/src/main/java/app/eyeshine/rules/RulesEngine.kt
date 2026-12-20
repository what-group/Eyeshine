package app.eyeshine.rules

import app.eyeshine.model.BleDevice
import app.eyeshine.model.ChangedDevice
import app.eyeshine.model.DeviceChannel
import app.eyeshine.model.Finding
import app.eyeshine.model.FindingKind
import app.eyeshine.model.FindingLevel
import app.eyeshine.model.LanDevice
import app.eyeshine.model.LanSource
import app.eyeshine.model.MagWindow
import app.eyeshine.model.MagneticComparison
import app.eyeshine.model.MagneticLevel
import app.eyeshine.model.MagneticScan
import app.eyeshine.model.Presence
import app.eyeshine.model.MagneticVerdict
import app.eyeshine.model.ParamKeys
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
import app.eyeshine.radio.CameraSignatures
import app.eyeshine.radio.MicSignatures
import app.eyeshine.radio.OuiDatabase
import app.eyeshine.radio.OuiVendor
import app.eyeshine.radio.TrackerSignatures
import app.eyeshine.radio.VendorKind
import app.eyeshine.radio.lan.LanKeys
import java.util.Locale
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.max
import kotlin.math.sqrt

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
 *  6. The magnetic field next to an idle object changes when it is switched off.
 *  7. A location tag close by that is away from its owner, or doesn't say where its owner is.
 *  8. A wireless microphone or voice recorder close by. Smart speakers are only notes.
 *
 * The magnetic scan and the listening check only add notes: metal and magnets move the
 * reading too, and plenty of electronics hum above what people can hear.
 */
class RulesEngine(private val oui: OuiDatabase, val t: Thresholds = Thresholds()) {

    data class Thresholds(
        /** Wi-Fi hotspots at or above this are "probably in or next to this room". */
        val wifiStrongDbm: Int = -60,
        val bleStrongDbm: Int = -70,
        /** A cheap-camera chip this close is treated like camera evidence. */
        val moduleCloseDbm: Int = -55,
        /** Unplug test only compares devices that were reasonably close before. */
        val unplugWifiMinDbm: Int = -80,
        val unplugBleMinDbm: Int = -85,
        val unplugAnonymousBleMinDbm: Int = -70,
        val unplugWeakerDb: Int = 20,
        /** Step-out test: how much weaker a device must be just outside the door to count as in the room. */
        val stepOutInsideDb: Int = 8,
        val stepOutOutsideDb: Int = 3,
        /** Magnetic scan: change from the open-air reading, in µT. */
        val magSomeUt: Float = 8f,
        val magStrongUt: Float = 20f,
        /** Magnetic unplug test: change between the two readings, in µT. */
        val magChangeVectorUt: Float = 2f,
        val magChangeStrengthUt: Float = 3f,
        /** The readings only count if the phone stayed put. */
        val magMaxTurnDeg: Float = 2f,
        val magMaxTiltDeg: Float = 3f,
        val magMaxTurnDps: Float = 25f,
        val magMinSamples: Int = 20,
        /** A shift this big in Android's own-magnetism estimate means it re-calibrated the compass. */
        val magRecalibratedUt: Float = 0.5f,
    )

    fun wifiFindings(aps: List<WifiAp>): List<Finding> = aps.mapNotNull { ap ->
        val reasons = mutableListOf<Reason>()
        val params = mutableMapOf(ParamKeys.RSSI to ap.rssi.toString(), ParamKeys.ADDRESS to ap.bssid)
        CameraSignatures.matchName(ap.ssid)?.let {
            reasons += if (it.setupMode) Reason.SETUP_MODE_NAME else Reason.CAMERA_NAME
            params[ParamKeys.FAMILY] = it.family
        }
        oui.lookup(ap.bssid, allowDerived = true)?.let {
            reasons += vendorReason(it)
            params[ParamKeys.VENDOR] = it.label
            if (it.kind == VendorKind.MODULE && ap.ssid.isBlank()) reasons += Reason.HIDDEN_NAME
        }
        if (reasons.isEmpty()) return@mapNotNull null
        val strong = ap.rssi >= t.wifiStrongDbm
        reasons += if (strong) Reason.STRONG_SIGNAL else Reason.WEAK_SIGNAL
        val cameraEvidence = Reason.CAMERA_NAME in reasons || Reason.CAMERA_VENDOR in reasons || moduleClose(reasons, ap.rssi)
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
        d.tracker?.let { return@mapNotNull trackerFinding(d, it) }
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
                reasons += vendorReason(it)
                params[ParamKeys.VENDOR] = it.label
            }
        }
        val cameraNamed = reasons.any { it == Reason.CAMERA_NAME || it == Reason.CAMERA_BT_COMPANY || it == Reason.CAMERA_VENDOR }
        // A maker of cameras also makes speakers (Amazon, Google): the microphone match is the better description.
        if (!cameraNamed) MicSignatures.matchName(d.name)?.let { return@mapNotNull bleMicFinding(d, it) }
        if (reasons.isEmpty()) return@mapNotNull null
        val strong = d.maxRssi >= t.bleStrongDbm
        reasons += if (strong) Reason.STRONG_SIGNAL else Reason.WEAK_SIGNAL
        val cameraEvidence = moduleClose(reasons, d.maxRssi) || reasons.any {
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
            reasons += vendorReason(it)
            params[ParamKeys.VENDOR] = it.label
        }
        if (d.details[LanKeys.RTSP] != null) reasons += Reason.RTSP_STREAM
        d.details[LanKeys.WEB_TITLE]?.takeIf(CameraSignatures::ssdpLooksLikeCamera)?.let {
            reasons += Reason.CAMERA_WEB_PAGE
            params[ParamKeys.TITLE] = it
        }
        val flagged = reasons.any { it != Reason.MAKER_VENDOR && it != Reason.MODULE_CHIP }
        if (!flagged) return@mapNotNull lanMicFinding(d, params)
        Finding(
            key = "lan:${d.key}",
            kind = FindingKind.LAN_DEVICE,
            level = FindingLevel.LOOK_CLOSER,
            subject = d.name,
            reasons = reasons,
            params = params,
        )
    }

    /**
     * A location tag. One that says it's near its owner is a note: the owner's phone is
     * close, so it's probably yours or a companion's. One that is away from its owner, or
     * doesn't say, is a flag when it's close. AirPods are only ever a note: paired with an
     * Android phone they always look away from their owner.
     */
    private fun trackerFinding(d: BleDevice, tag: TrackerTag): Finding {
        val strong = d.maxRssi >= t.bleStrongDbm
        val label = TrackerSignatures.label(tag.brand)
        val reasons = buildList {
            add(Reason.TRACKER_TAG)
            when (tag.state) {
                TrackerState.SEPARATED -> add(Reason.TRACKER_SEPARATED)
                TrackerState.NEAR_OWNER -> add(Reason.TRACKER_NEAR_OWNER)
                TrackerState.UNKNOWN -> Unit
            }
            add(if (strong) Reason.STRONG_SIGNAL else Reason.WEAK_SIGNAL)
        }
        val level = when {
            tag.brand == TrackerBrand.AIRPODS || tag.state == TrackerState.NEAR_OWNER -> FindingLevel.NOTE
            strong -> FindingLevel.LOOK_CLOSER
            else -> FindingLevel.NOTE
        }
        return Finding(
            key = "ble:${d.address.uppercase(Locale.ROOT)}",
            kind = FindingKind.TRACKER,
            level = level,
            subject = label,
            reasons = reasons,
            params = mapOf(ParamKeys.RSSI to d.maxRssi.toString(), ParamKeys.ADDRESS to d.address, ParamKeys.FAMILY to label),
        )
    }

    /** Wireless microphones and recorders close by are a flag; smart speakers are a note. */
    private fun bleMicFinding(d: BleDevice, m: MicSignatures.Match): Finding {
        val strong = d.maxRssi >= t.bleStrongDbm
        return Finding(
            key = "ble:${d.address.uppercase(Locale.ROOT)}",
            kind = FindingKind.MICROPHONE,
            level = if (strong && m.kind != MicSignatures.Kind.VOICE_ASSISTANT) FindingLevel.LOOK_CLOSER else FindingLevel.NOTE,
            subject = d.name?.takeIf { it.isNotBlank() } ?: d.address,
            reasons = listOf(Reason.MIC_NAME, if (strong) Reason.STRONG_SIGNAL else Reason.WEAK_SIGNAL),
            params = mapOf(ParamKeys.RSSI to d.maxRssi.toString(), ParamKeys.ADDRESS to d.address, ParamKeys.FAMILY to m.family),
        )
    }

    /** A smart speaker or display on the room's Wi-Fi. Usually in plain sight, so a note. */
    private fun lanMicFinding(d: LanDevice, base: Map<String, String>): Finding? {
        val match = MicSignatures.matchName(d.name) ?: MicSignatures.matchName(d.details["model"])
        val service = d.services.firstNotNullOfOrNull { MicSignatures.voiceServiceTypes[it] }
        if (match == null && service == null) return null
        val params = base.toMutableMap()
        val reasons = buildList {
            if (match != null) {
                add(Reason.MIC_NAME)
                params[ParamKeys.FAMILY] = match.family
            }
            if (service != null) {
                add(Reason.MIC_SERVICE)
                params[ParamKeys.SERVICE] = service
            }
        }
        return Finding(
            key = "lan:${d.key}",
            kind = FindingKind.MICROPHONE,
            level = FindingLevel.NOTE,
            subject = d.name,
            reasons = reasons,
            params = params,
        )
    }

    fun ultrasoundFinding(tone: UltrasoundTone): Finding {
        val khz = String.format(Locale.ROOT, "%.1f", tone.khz)
        return Finding(
            key = "ultrasound:${tone.at}:$khz",
            kind = FindingKind.ULTRASOUND,
            level = FindingLevel.NOTE,
            subject = "$khz kHz",
            reasons = listOf(Reason.ULTRASONIC_TONE),
            params = mapOf(ParamKeys.KHZ to khz, ParamKeys.SECONDS to String.format(Locale.ROOT, "%.0f", tone.seconds)),
        )
    }

    private fun vendorReason(v: OuiVendor): Reason = when (v.kind) {
        VendorKind.CAMERA -> Reason.CAMERA_VENDOR
        VendorKind.MAKER -> Reason.MAKER_VENDOR
        VendorKind.MODULE -> Reason.MODULE_CHIP
    }

    private fun moduleClose(reasons: List<Reason>, rssi: Int): Boolean = Reason.MODULE_CHIP in reasons && rssi >= t.moduleCloseDbm

    fun visionKey(mark: VisionMark): String = "${mark.kind.name.lowercase(Locale.ROOT)}:${mark.id}:${mark.seenAt}"

    fun visionFinding(mark: VisionMark): Finding {
        val ir = mark.kind == VisionKind.IR
        val reasons = mutableListOf(if (ir) Reason.IR_STEADY_POINT else Reason.LENS_TORCH_ONLY)
        val params = mutableMapOf(ParamKeys.SECONDS to String.format(Locale.ROOT, "%.1f", mark.seconds))
        mark.spot?.let {
            reasons += Reason.CLOSE_LOOK
            params[ParamKeys.OBJECT] = it
        }
        return Finding(
            key = visionKey(mark),
            kind = if (ir) FindingKind.IR_POINT else FindingKind.LENS_GLINT,
            level = FindingLevel.LOOK_CLOSER,
            subject = mark.spot ?: if (ir) "IR" else "Lens",
            reasons = reasons,
            params = params,
            azimuth = mark.azimuth,
            elevation = mark.elevation,
            imagePath = mark.imagePath,
        )
    }

    fun presence(insideDbm: Int, outsideDbm: Int?): Presence {
        if (outsideDbm == null) return Presence.IN_ROOM
        val drop = insideDbm - outsideDbm
        return when {
            drop >= t.stepOutInsideDb -> Presence.IN_ROOM
            drop <= t.stepOutOutsideDb -> Presence.OUTSIDE
            else -> Presence.UNSURE
        }
    }

    fun magneticLevel(peakUt: Float): MagneticLevel = when {
        peakUt >= t.magStrongUt -> MagneticLevel.STRONG
        peakUt >= t.magSomeUt -> MagneticLevel.SOME
        else -> MagneticLevel.LITTLE
    }

    /** Only a strong reading becomes a note: a battery, magnet, motor or metal is close. */
    fun magneticScanFinding(scan: MagneticScan): Finding? {
        if (scan.level != MagneticLevel.STRONG) return null
        return Finding(
            key = "magnetic:${scan.at}",
            kind = FindingKind.MAGNETIC_OBJECT,
            level = FindingLevel.NOTE,
            subject = scan.objectName,
            reasons = listOf(Reason.MAGNETIC_STRONG),
            params = mapOf(ParamKeys.OBJECT to scan.objectName, ParamKeys.MICROTESLA to ut(scan.peakUt)),
        )
    }

    /**
     * Compares the readings taken next to an object before and after it was switched off.
     * With a gyroscope, whole field vectors are compared and any turn of the phone voids
     * the result; without one, only field strength is compared, with a higher threshold.
     *
     * If Android re-calibrated the compass between the readings, the calibrated values
     * jumped by themselves, so the raw (uncalibrated) ones are compared instead.
     */
    fun magneticUnplug(before: MagWindow, after: MagWindow, expectIdle: Boolean): MagneticComparison {
        val turned = turnDegrees(before.rotation, after.rotation)
        val tilted = tiltDegrees(before.gravity, after.gravity)
        val moved = before.samples < t.magMinSamples || after.samples < t.magMinSamples ||
            max(before.maxTurnDps, after.maxTurnDps) > t.magMaxTurnDps ||
            (turned != null && turned > t.magMaxTurnDeg) ||
            (tilted != null && tilted > t.magMaxTiltDeg)
        val vector = turned != null
        val rawBefore = before.raw
        val rawAfter = after.raw
        val ownBefore = before.bias
        val ownAfter = after.bias
        val recalibrated = ownBefore != null && ownAfter != null && distance(ownBefore, ownAfter) > t.magRecalibratedUt
        val change = when {
            recalibrated && rawBefore != null && rawAfter != null ->
                if (vector) {
                    distance(rawBefore, rawAfter)
                } else {
                    // Take the phone's own magnetism out with one fixed estimate for both.
                    abs(distance(rawAfter, ownBefore) - distance(rawBefore, ownBefore))
                }
            vector -> distance(before.field, after.field)
            else -> abs(after.strength - before.strength)
        }
        val verdict = when {
            moved -> MagneticVerdict.MOVED
            change >= (if (vector) t.magChangeVectorUt else t.magChangeStrengthUt) -> MagneticVerdict.CHANGED
            else -> MagneticVerdict.SAME
        }
        return MagneticComparison(before.strength, after.strength, change, verdict, vector, expectIdle)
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

    /**
     * Signals drop by chance, so one that goes quiet only counts once it also returns with
     * the power. [off] was heard while the object was off, [on] after it was switched back on.
     */
    fun checkReturn(r: UnplugResult, off: RadioSnapshot, on: RadioSnapshot): UnplugResult {
        val back = unplug(r.objectName, r.startedAt, on, off).vanished.map { it.label }.toSet()
        return r.copy(cameBack = r.vanished.any { it.label in back })
    }

    private fun returnReason(cameBack: Boolean?): Reason? = when (cameBack) {
        true -> Reason.CAME_BACK
        false -> Reason.STAYED_QUIET
        null -> null
    }

    /**
     * A vanished device that came back is the strongest evidence. Without one, a magnetic change is a
     * flag when the user said the object should be idle (a charger with nothing
     * connected), and a note otherwise (clocks and lamps use power anyway).
     */
    fun unplugFinding(r: UnplugResult): Finding {
        val m = r.magnetic
        val magReasons = buildList {
            if (m != null) {
                when (m.verdict) {
                    MagneticVerdict.CHANGED -> {
                        add(Reason.MAGNETIC_CHANGED)
                        if (m.expectIdle) add(Reason.MAGNETIC_IDLE)
                    }
                    MagneticVerdict.SAME -> add(Reason.MAGNETIC_SAME)
                    MagneticVerdict.MOVED -> Unit
                }
            }
        }
        val params = buildMap {
            put(ParamKeys.OBJECT, r.objectName)
            if (m != null && m.verdict != MagneticVerdict.MOVED) put(ParamKeys.MICROTESLA, ut(m.changeUt))
        }
        val key = "unplug:${r.startedAt}"
        return when {
            r.vanished.isNotEmpty() -> Finding(
                key = key,
                kind = FindingKind.UNPLUG_VANISHED,
                level = if (r.cameBack == true) FindingLevel.LOOK_CLOSER else FindingLevel.NOTE,
                subject = r.objectName,
                reasons = listOfNotNull(Reason.VANISHED_AFTER_UNPLUG, returnReason(r.cameBack)) + magReasons,
                params = params + (ParamKeys.DEVICES to r.vanished.joinToString(", ") { it.label }),
            )
            m != null && m.verdict == MagneticVerdict.CHANGED -> Finding(
                key = key,
                kind = FindingKind.UNPLUG_MAGNETIC,
                level = if (m.expectIdle) FindingLevel.LOOK_CLOSER else FindingLevel.NOTE,
                subject = r.objectName,
                reasons = magReasons + Reason.NOTHING_VANISHED,
                params = params,
            )
            else -> Finding(
                key = key,
                kind = FindingKind.UNPLUG_NOTHING,
                level = FindingLevel.NOTE,
                subject = r.objectName,
                reasons = listOf(Reason.NOTHING_VANISHED) + magReasons,
                params = params,
            )
        }
    }

    companion object {
        fun ut(v: Float): String = String.format(Locale.ROOT, "%.1f", v)

        /** Distance between two 3-axis readings. */
        fun distance(a: FloatArray, b: FloatArray): Float {
            val dx = a[0] - b[0]
            val dy = a[1] - b[1]
            val dz = a[2] - b[2]
            return sqrt(dx * dx + dy * dy + dz * dz)
        }

        /** Angle of the rotation between two row-major rotation matrices, or null. */
        fun turnDegrees(a: FloatArray?, b: FloatArray?): Float? {
            if (a == null || b == null || a.size < 9 || b.size < 9) return null
            // trace(Aᵀ·B) is the sum of the element-wise products.
            var trace = 0f
            for (i in 0 until 9) trace += a[i] * b[i]
            val c = ((trace - 1f) / 2f).coerceIn(-1f, 1f)
            return Math.toDegrees(acos(c).toDouble()).toFloat()
        }

        /** Angle between two gravity vectors, or null. */
        fun tiltDegrees(a: FloatArray?, b: FloatArray?): Float? {
            if (a == null || b == null || a.size < 3 || b.size < 3) return null
            val na = sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2])
            val nb = sqrt(b[0] * b[0] + b[1] * b[1] + b[2] * b[2])
            if (na < 1e-3f || nb < 1e-3f) return null
            val c = ((a[0] * b[0] + a[1] * b[1] + a[2] * b[2]) / (na * nb)).coerceIn(-1f, 1f)
            return Math.toDegrees(acos(c).toDouble()).toFloat()
        }
    }
}
