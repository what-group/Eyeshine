package app.eyeshine.radio

/**
 * Names, services and Bluetooth company IDs that point at cameras.
 *
 * Company IDs come from the Bluetooth SIG assigned-numbers registry. Name patterns cover
 * hotspot names used by cheap Wi-Fi cameras in setup or direct mode, and brand names
 * that people recognise. A name match alone is never enough to flag a Wi-Fi or Bluetooth
 * device: the rules engine also requires a strong signal.
 */
object CameraSignatures {

    data class NamePattern(val regex: Regex, val family: String, val setupMode: Boolean = false)

    private fun p(pattern: String, family: String, setupMode: Boolean = false) =
        NamePattern(Regex(pattern, RegexOption.IGNORE_CASE), family, setupMode)

    val namePatterns: List<NamePattern> = listOf(
        p("^MV\\d{6,}$", "V380 cameras"),
        p("v380", "V380 cameras"),
        p("^IPC(AM)?(?![a-z])", "IP cameras"),
        p("ip[-_ ]?cam", "IP cameras"),
        p("hd[-_ ]?wifi[-_ ]?cam", "HDWiFiCam mini cameras"),
        p("lookcam", "LookCam mini cameras"),
        p("^ACCQ", "mini camera hotspots"),
        p("xmeye|icsee", "XMEye / iCSee cameras"),
        p("camhi|^hicam", "CamHi cameras"),
        p("yoosee", "Yoosee cameras"),
        p("p2p[-_ ]?cam", "P2P cameras"),
        p("ezviz", "EZVIZ cameras"),
        p("hikvision", "Hikvision cameras"),
        p("dahua|^imou", "Dahua / Imou cameras"),
        p("tapo[-_ ]?c\\d", "Tapo cameras"),
        p("wyze", "Wyze cameras"),
        p("^arlo", "Arlo cameras"),
        p("^blink", "Blink cameras"),
        p("reolink", "Reolink cameras"),
        p("eufy[-_ ]?cam", "eufy cameras"),
        p("^mi[-_ ]?(home[-_ ]?)?cam|chuangmi|imilab|isa-camera", "Xiaomi cameras"),
        p("^yi[-_ ]?(home|cam)", "YI cameras"),
        p("qubo", "Qubo cameras"),
        p("cp[-_ ]?plus", "CP Plus cameras"),
        p("trueview", "TrueView cameras"),
        p("^ring[-_ ](setup|cam|doorbell)", "Ring cameras"),
        p("doorbell", "video doorbells"),
        p("gopro|^GP\\d{8}$", "GoPro cameras"),
        p("insta360|\\.OSC$", "360° cameras"),
        p("osmo[-_ ]?action|osmo[-_ ]?pocket", "DJI Osmo cameras"),
        p("dash[-_ ]?cam", "dash cameras"),
        p("(^|[^a-z])[dn]vr([^a-z]|$)", "video recorders"),
        p("spy", "spy cameras"),
        p("baby[-_ ]?(cam|monitor)|nanny", "baby monitors"),
        // Generic camera words. "Cam" followed by a letter or apostrophe is skipped so
        // names like "Campus", "Cambridge" or "Cam's iPhone" do not match.
        p("camera", "camera names"),
        p("cam(?![a-z'’])", "camera names"),
        // Tuya / Smart Life devices waiting to be set up. Could be a plug or a camera.
        p("^smart[-_ ]?life", "smart-home device in setup mode", setupMode = true),
        p("^tuya", "smart-home device in setup mode", setupMode = true),
    )

    fun matchName(name: String?): NamePattern? {
        if (name.isNullOrBlank()) return null
        return namePatterns.firstOrNull { it.regex.containsMatchIn(name) }
    }

    /** Bluetooth SIG company IDs of camera makers. */
    val cameraBtCompanies: Map<Int, String> = mapOf(
        0x0E25 to "Hikvision",
        0x0C19 to "Arlo",
        0x0870 to "Wyze",
        0x05A1 to "YI (Xiaoyi)",
        0x02F2 to "GoPro",
        0x10D7 to "Insta360",
    )

    /** Companies whose platform many cheap cameras use, among other devices. */
    val makerBtCompanies: Map<Int, String> = mapOf(
        0x07D0 to "Tuya",
    )

    /** Common brands, so people can recognise their own devices in the list. */
    val knownBtCompanies: Map<Int, String> = mapOf(
        0x004C to "Apple",
        0x0006 to "Microsoft",
        0x0075 to "Samsung",
        0x00E0 to "Google",
        0x018E to "Google",
        0x038F to "Xiaomi",
        0x027D to "Huawei",
        0x012D to "Sony",
        0x00C4 to "LG",
        0x009E to "Bose",
        0x0087 to "Garmin",
        0x0057 to "Harman / JBL",
        0x075A to "Harman / JBL",
        0x072F to "OnePlus",
        0x0837 to "vivo / iQOO",
        0x079A to "OPPO",
        0x08A4 to "realme",
        0x0CCB to "Nothing",
        0x0CD1 to "boAt",
        0x0171 to "Amazon",
        0x067C to "Tile",
        0x0CC2 to "Anker",
        0x02E5 to "Espressif (IoT chip)",
    )

    fun brandOf(companyIds: List<Int>): String? = companyIds.firstNotNullOfOrNull {
        cameraBtCompanies[it] ?: makerBtCompanies[it] ?: knownBtCompanies[it]
    }

    /** mDNS service types that carry video. */
    val videoServiceTypes: Map<String, String> = mapOf(
        "_rtsp._tcp" to "RTSP video stream",
        "_axis-video._tcp" to "Axis video",
        "_psia._tcp" to "PSIA video",
        "_onvif._tcp" to "ONVIF",
    )

    /** Service types the mDNS browser asks for directly, besides enumerating all types. */
    val mdnsQueryTypes: List<String> = listOf(
        "_rtsp._tcp", "_axis-video._tcp", "_psia._tcp", "_onvif._tcp", "_hap._tcp",
        "_http._tcp", "_googlecast._tcp", "_airplay._tcp", "_raop._tcp", "_ipp._tcp",
        "_printer._tcp", "_spotify-connect._tcp", "_androidtvremote2._tcp",
        "_amzn-wplay._tcp", "_matter._tcp", "_hue._tcp", "_device-info._tcp",
    )

    /** HomeKit accessory categories ("ci" TXT key): 17 is IP camera, 18 video doorbell. */
    val homeKitCameraCategories: Set<String> = setOf("17", "18")

    private val ssdpCameraWords = Regex(
        "camera|ipcam|ip cam|netcam|webcam|[^a-z]nvr|[^a-z]dvr|hikvision|dahua|ezviz|imou|reolink|" +
            "amcrest|foscam|wyze|uniview|networkvideo|videotransmitter|tapo c",
        RegexOption.IGNORE_CASE,
    )

    fun ssdpLooksLikeCamera(text: String): Boolean = ssdpCameraWords.containsMatchIn(" $text")
}
