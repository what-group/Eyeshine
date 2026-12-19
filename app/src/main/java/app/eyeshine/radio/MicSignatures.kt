package app.eyeshine.radio

/**
 * Names and services of devices that can pick up sound.
 *
 * A phone can only notice a microphone that sends something out: a Bluetooth name, or a
 * service on the room's Wi-Fi. A recorder that only stores sound sends nothing, so the
 * checklist and the close look stay the way to find those.
 */
object MicSignatures {

    enum class Kind {
        /** Clip-on wireless microphones: small, and they send sound to a receiver nearby. */
        WIRELESS_MIC,
        RECORDER,
        /** Smart speakers and displays that listen for a wake word. Usually in plain sight. */
        VOICE_ASSISTANT,
    }

    data class Match(val family: String, val kind: Kind)

    private data class Pattern(val regex: Regex, val match: Match)

    private fun p(pattern: String, family: String, kind: Kind) =
        Pattern(Regex(pattern, RegexOption.IGNORE_CASE), Match(family, kind))

    private val patterns: List<Pattern> = listOf(
        p("dji[-_ ]?mic", "DJI wireless microphones", Kind.WIRELESS_MIC),
        p("wireless[-_ ]?(go|me|pro)\\b|r[oø]de[-_ ]?(link|wireless)", "RØDE wireless microphones", Kind.WIRELESS_MIC),
        p("^lark([-_ ]?(m1|m2|max|c1|a1))?\\b|hollyland", "Hollyland wireless microphones", Kind.WIRELESS_MIC),
        p("^boya|by[-_ ]?wm\\d", "BOYA wireless microphones", Kind.WIRELESS_MIC),
        p("saramonic", "Saramonic wireless microphones", Kind.WIRELESS_MIC),
        p("lavalier|lapel[-_ ]?mic|wireless[-_ ]?mic", "wireless microphones", Kind.WIRELESS_MIC),
        p("voice[-_ ]?rec|recorder|dictaphone|rec[-_ ]?pen", "voice recorders", Kind.RECORDER),
        p("(^|[^a-z])mic([^a-z]|$)|microphone", "microphone names", Kind.WIRELESS_MIC),
        p("^echo([-_ ]|$)|alexa|amazon[-_ ]?echo", "Amazon Echo speakers", Kind.VOICE_ASSISTANT),
        p("google[-_ ]?home|nest[-_ ]?(mini|audio|hub)", "Google Nest speakers", Kind.VOICE_ASSISTANT),
        p("homepod|audioaccessory", "Apple HomePod speakers", Kind.VOICE_ASSISTANT),
        p("sonos[-_ ]?(one|era|beam|arc|move|roam)", "Sonos speakers with microphones", Kind.VOICE_ASSISTANT),
    )

    fun matchName(name: String?): Match? {
        if (name.isNullOrBlank()) return null
        return patterns.firstOrNull { it.regex.containsMatchIn(name) }?.match
    }

    /** mDNS services only voice-controlled devices offer. */
    val voiceServiceTypes: Map<String, String> = mapOf(
        "_amzn-wplay._tcp" to "Amazon Echo / Fire TV",
    )
}
