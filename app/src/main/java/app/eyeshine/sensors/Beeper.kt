package app.eyeshine.sensors

import android.media.AudioManager
import android.media.ToneGenerator

/**
 * Short beeps for checks done without looking at the screen. The magnetic checks use
 * sound, not vibration: the vibration motor holds a magnet that would disturb the
 * compass readings.
 */
class Beeper(volume: Int = 80) {
    private val tone: ToneGenerator? = runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, volume) }.getOrNull()

    val available: Boolean get() = tone != null

    @Volatile var enabled: Boolean = true

    private fun play(type: Int, ms: Int) {
        if (!enabled) return
        runCatching { tone?.startTone(type, ms) }
    }

    /** One tick of the magnetic scan's Geiger-counter beeping. */
    fun click() = play(ToneGenerator.TONE_PROP_BEEP, 40)

    fun beep() = play(ToneGenerator.TONE_PROP_BEEP, 90)

    /** "Do it now": two beeps. */
    fun twice() = play(ToneGenerator.TONE_PROP_BEEP2, 400)

    /** Finished. */
    fun done() = play(ToneGenerator.TONE_PROP_ACK, 400)

    fun release() {
        runCatching { tone?.release() }
    }

    companion object {
        /**
         * Time between clicks for a field change of [ut] µT: slow at [quietUt], fast at
         * [fastUt] and above, silent below [quietUt].
         */
        fun intervalMs(ut: Float, quietUt: Float = 4f, fastUt: Float = 40f): Long? {
            if (ut < quietUt) return null
            val f = ((ut - quietUt) / (fastUt - quietUt)).coerceIn(0f, 1f)
            return (900f - 830f * f).toLong()
        }
    }
}
