package app.eyeshine.sensors

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Vibration output: a pulse for each flag, and a buzz that grows as you point at a mark. */
class Haptics(context: Context) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Vibrator::class.java)
    }

    val available: Boolean get() = vibrator?.hasVibrator() == true
    val amplitudeControl: Boolean get() = available && vibrator?.hasAmplitudeControl() == true

    var enabled: Boolean = true

    private fun play(effect: VibrationEffect) {
        if (!enabled || !available) return
        runCatching { vibrator?.vibrate(effect) }
    }

    fun tick() = play(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))

    fun flag() = if (amplitudeControl) {
        play(VibrationEffect.createWaveform(longArrayOf(0, 70, 90, 140), intArrayOf(0, 255, 0, 255), -1))
    } else {
        play(VibrationEffect.createWaveform(longArrayOf(0, 70, 90, 140), -1))
    }

    /** [strength] 0..1: how close the camera is to pointing at a marked spot. */
    fun proximity(strength: Float) {
        val s = strength.coerceIn(0f, 1f)
        if (amplitudeControl) {
            play(VibrationEffect.createOneShot(45, (40 + 215 * s).toInt().coerceIn(1, 255)))
        } else if (s > 0.6f) {
            play(VibrationEffect.createOneShot(35, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }
}
