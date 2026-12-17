package app.eyeshine.explain

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/** Voice output through Android's on-device text-to-speech. */
class Speaker(private val context: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var ready = false
    private val pending = ArrayDeque<String>()
    private var counter = 0

    var enabled: Boolean = true
        set(value) {
            field = value
            if (!value) stop()
        }

    private fun ensure() {
        if (tts == null) tts = TextToSpeech(context.applicationContext, this)
    }

    @Synchronized
    fun speak(text: String, interrupt: Boolean = false) {
        if (!enabled || text.isBlank()) return
        ensure()
        if (!ready) {
            pending.addLast(text)
            return
        }
        tts?.speak(text, if (interrupt) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "es-${counter++}")
    }

    @Synchronized
    override fun onInit(status: Int) {
        ready = status == TextToSpeech.SUCCESS
        val engine = tts ?: return
        if (!ready) {
            pending.clear()
            return
        }
        val locale = context.resources.configuration.locales[0] ?: Locale.ENGLISH
        val ok = engine.isLanguageAvailable(locale) >= TextToSpeech.LANG_AVAILABLE
        engine.language = if (ok) locale else Locale.ENGLISH
        while (pending.isNotEmpty()) engine.speak(pending.removeFirst(), TextToSpeech.QUEUE_ADD, null, "es-${counter++}")
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.shutdown()
        tts = null
        ready = false
    }
}
