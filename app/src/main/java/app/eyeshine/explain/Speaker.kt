package app.eyeshine.explain

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.provider.Settings
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.Locale

/** Why a phone can't read aloud. */
sealed interface VoiceProblem {
    /** No voice is installed, as on some phones without Google's apps. */
    data object Missing : VoiceProblem

    /** A voice is installed, but it hasn't unpacked or downloaded a language this app speaks. */
    data class NotSetUp(val voice: String) : VoiceProblem
}

/** Voice output through the phone's own text-to-speech engine, which may go online. */
class Speaker(private val context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false
    private var failed = false
    private var asked = false
    private val pending = ArrayDeque<String>()
    private var counter = 0

    /** Set when someone asked to hear something and this phone can't say it. */
    val problem = MutableStateFlow<VoiceProblem?>(null)

    var enabled: Boolean = true
        set(value) {
            field = value
            if (!value) stop()
        }

    /** Says something by itself, unless reading aloud is off. */
    fun speak(text: String, interrupt: Boolean = false) {
        if (enabled) say(text, interrupt, asked = false)
    }

    /** Someone tapped Read aloud, so it speaks even when reading aloud by itself is off. */
    fun readAloud(text: String) = say(text, interrupt = true, asked = true)

    /** Reading aloud was just turned on: says now if this phone can't. */
    @Synchronized
    fun check() {
        if (ready) return
        asked = true
        if (tts == null) connect()
    }

    @Synchronized
    private fun say(text: String, interrupt: Boolean, asked: Boolean) {
        if (text.isBlank()) return
        if (ready) {
            utter(text, interrupt)
            return
        }
        if (interrupt) pending.clear()
        pending.addLast(text)
        this.asked = this.asked || asked
        if (tts == null) connect()
    }

    /** Without any engine, Android reports the failure before the constructor returns. */
    private fun connect() {
        failed = false
        val engine = TextToSpeech(context.applicationContext, ::onInit, installedVoice())
        if (failed) engine.shutdown() else tts = engine
    }

    /**
     * Android only falls back to a voice that came with the phone. One the person installed stays
     * unused until they pick it in the phone's settings, so it's asked for by name. Null leaves the
     * choice to Android.
     */
    private fun installedVoice(): String? {
        val picked = Settings.Secure.getString(context.contentResolver, Settings.Secure.TTS_DEFAULT_SYNTH)
        if (!picked.isNullOrBlank()) return null
        val voices = context.packageManager.queryIntentServices(Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE), 0).map { it.serviceInfo }
        if (voices.any { it.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0 }) return null
        return voices.firstOrNull()?.packageName
    }

    @Synchronized
    private fun onInit(status: Int) {
        val engine = tts
        if (status != TextToSpeech.SUCCESS || engine == null) {
            failed = true
            giveUp(VoiceProblem.Missing)
            return
        }
        val locale = listOf(AppLanguage.locale(context), Locale.ENGLISH).firstOrNull { engine.isLanguageAvailable(it) >= TextToSpeech.LANG_AVAILABLE }
        if (locale == null) {
            giveUp(VoiceProblem.NotSetUp(installedVoice() ?: engine.defaultEngine.orEmpty()))
            return
        }
        ready = true
        asked = false
        engine.language = locale
        while (pending.isNotEmpty()) utter(pending.removeFirst(), interrupt = false)
    }

    private fun giveUp(why: VoiceProblem) {
        if (asked) problem.value = why
        shutdown()
    }

    private fun utter(text: String, interrupt: Boolean) {
        tts?.speak(text, if (interrupt) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "es-${counter++}")
    }

    @Synchronized
    fun stop() {
        pending.clear()
        tts?.stop()
    }

    /** The next request connects again, so a voice added meanwhile works without restarting the app. */
    @Synchronized
    fun shutdown() {
        tts?.shutdown()
        tts = null
        ready = false
        asked = false
        pending.clear()
    }
}
