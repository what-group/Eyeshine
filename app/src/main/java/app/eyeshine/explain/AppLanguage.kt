package app.eyeshine.explain

import android.content.Context
import java.util.Locale

/** The app is written in English and Hindi, and the guardrail only reads those two. */
object AppLanguage {
    private const val HINDI = "hi"
    private val written = setOf("en", HINDI)

    fun locale(context: Context): Locale =
        context.resources.configuration.locales[0]?.takeIf { it.language in written } ?: Locale.ENGLISH

    fun isHindi(context: Context): Boolean = locale(context).language == HINDI

    fun name(context: Context): String = if (isHindi(context)) "Hindi" else "English"

    /** Small models sometimes answer in English when asked for Hindi. Names and codes may stay in Latin letters. */
    fun isWrittenIn(hindi: Boolean, text: String): Boolean {
        val letters = text.codePoints().filter(Character::isLetter).toArray()
        val devanagari = letters.count { Character.UnicodeScript.of(it) == Character.UnicodeScript.DEVANAGARI }
        return hindi == devanagari * 2 > letters.size
    }
}
