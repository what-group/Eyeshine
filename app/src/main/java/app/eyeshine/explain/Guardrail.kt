package app.eyeshine.explain

/**
 * The language model explains results but is never allowed to say "safe", "clear" or
 * "no cameras" (or microphones, or trackers). Anything that reads as reassurance is
 * rejected and the app falls back to its fixed sentence for that result.
 */
object Guardrail {

    private val ic = setOf(RegexOption.IGNORE_CASE)

    private const val DEVICE = "(cameras?|microphones?|mics?|trackers?|bugs?)"

    private val banned: List<Regex> = listOf(
        Regex("\\bsafe(ly)?\\b", ic),
        Regex("\\b(all[- ])?clear\\b", ic),
        Regex("\\bno\\s+(hidden\\s+|spy\\s+)?$DEVICE\\b", ic),
        Regex("\\b(is\\s+not|isn['’]?t|not)\\s+an?\\s+(hidden\\s+|spy\\s+)?$DEVICE\\b", ic),
        Regex("\\bnothing\\s+(was\\s+)?(found|suspicious|to\\s+worry)\\b", ic),
        Regex("\\bno\\s+(need\\s+to\\s+worry|threat|risk|danger)\\b", ic),
        Regex("\\bnot\\s+to\\s+worry\\b", ic),
        Regex("\\b(secure|harmless|guarantee[ds]?|certainly|definitely)\\b", ic),
        Regex("\\bfree\\s+(of|from)\\s+(hidden\\s+)?cameras\\b", ic),
        Regex("\\byou('re|\\s+are)\\s+(fine|ok|okay)\\b", ic),
        Regex("\\b(good|great|positive)\\s+(sign|news|thing)\\b", ic),
        Regex("\\b(relax|don['’]?t\\s+worry|do\\s+not\\s+worry|no\\s+problem|perfectly\\s+normal)\\b", ic),
        Regex("अच्छा\\s+संकेत|अच्छी\\s+(खबर|ख़बर|बात)|चिंता\\s+न\\s+करें|घबराने\\s+की\\s+(कोई\\s+)?(बात|ज़रूरत|जरूरत)\\s+नहीं"),
        // Hindi: "safe", "no camera", "nothing to worry about".
        Regex("सुरक्षित"),
        Regex("कोई\\s+(भी\\s+)?(छिपा\\s+हुआ\\s+|छिपा\\s+)?(कैमरा|कैमरे|माइक|माइक्रोफ़ोन|माइक्रोफोन|ट्रैकर|ख़तरा|खतरा|जोखिम)\\s+नहीं"),
        Regex("\\b(surakshit|surakshith)\\b", ic),
        Regex("चिंता\\s+की\\s+(कोई\\s+)?(बात|ज़रूरत|जरूरत)\\s+नहीं"),
    )

    private val readable = setOf(Character.UnicodeScript.LATIN, Character.UnicodeScript.DEVANAGARI)

    fun allows(text: String): Boolean = text.isNotBlank() && canRead(text) && banned.none { it.containsMatchIn(text) }

    /** The rules above are in English and Hindi, so an answer in any other script is rejected. */
    private fun canRead(text: String): Boolean =
        text.codePoints().filter(Character::isLetter).allMatch { Character.UnicodeScript.of(it) in readable }

    /** Strips markdown and chatter, keeps at most [maxSentences] sentences. */
    fun clean(raw: String, maxSentences: Int = 3, maxChars: Int = 420): String {
        var s = raw
            .replace(Regex("<think>.*?(</think>|$)", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), " ")
            .replace(Regex("<[^>]+>"), " ")
            .replace(Regex("[*_#`>]+"), "")
            .replace(Regex("^\\s*[-•]\\s*", RegexOption.MULTILINE), "")
            .replace(Regex("\\s+"), " ")
            .trim()
        val sentences = Regex("[^.!?।]+[.!?।]+").findAll(s).map { it.value.trim() }.toList()
        if (sentences.isNotEmpty()) s = sentences.take(maxSentences).joinToString(" ")
        if (s.length > maxChars) {
            val cut = s.lastIndexOfAny(charArrayOf('.', '!', '?', '।'), startIndex = maxChars)
            s = if (cut > 40) s.substring(0, cut + 1) else s.substring(0, maxChars).trimEnd() + "…"
        }
        return s
    }
}
