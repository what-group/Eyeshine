package app.eyeshine.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.sqrt

/**
 * The compass sensor, for the magnetic checks.
 *
 * [strength] is the field strength in µT from the calibrated sensor. It barely changes
 * as the phone turns, so the magnetic scan works while the phone moves around an object.
 *
 * Measuring windows average the calibrated field vector, and also the raw (uncalibrated)
 * vector with Android's estimate of the phone's own magnetism. If that estimate moves
 * between two readings, Android re-calibrated the compass in between, and the rules
 * compare the raw vectors instead.
 */
class MagnetometerMonitor(context: Context) {
    private val sm = context.getSystemService(SensorManager::class.java)
    private val calibrated: Sensor? = sm?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
    private val uncalibrated: Sensor? = sm?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD_UNCALIBRATED)

    val available: Boolean get() = calibrated != null || uncalibrated != null

    private val _strength = MutableStateFlow<Float?>(null)
    val strength: StateFlow<Float?> = _strength.asStateFlow()

    /** SensorManager.SENSOR_STATUS_*: low means the compass needs a figure-8 wave. */
    private val _accuracy = MutableStateFlow(SensorManager.SENSOR_STATUS_ACCURACY_HIGH)
    val accuracy: StateFlow<Int> = _accuracy.asStateFlow()

    /**
     * Averages over one window. [field] is the calibrated vector (µT, phone frame) and
     * [samples] counts its readings; [raw] and [bias] are null if the phone has no
     * uncalibrated compass.
     */
    class Stats(
        val field: FloatArray,
        val strength: Float,
        val samples: Int,
        val raw: FloatArray?,
        val bias: FloatArray?,
    )

    /** A running sum of 3-axis readings. */
    private class Sum {
        val v = DoubleArray(3)
        var n = 0

        fun add(x: Float, y: Float, z: Float) {
            v[0] += x
            v[1] += y
            v[2] += z
            n++
        }

        fun mean(): FloatArray? = if (n == 0) null else FloatArray(3) { (v[it] / n).toFloat() }
    }

    private val lock = Any()
    private var recording = false
    private var field = Sum()
    private var raw = Sum()
    private var bias = Sum()
    private var strengthSum = 0.0

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(e: SensorEvent) {
            val v = e.values
            if (v.size < 3) return
            when (e.sensor.type) {
                Sensor.TYPE_MAGNETIC_FIELD -> {
                    val s = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
                    _strength.value = s
                    record { addField(v[0], v[1], v[2], s) }
                }
                Sensor.TYPE_MAGNETIC_FIELD_UNCALIBRATED -> {
                    // values[3..5] are Android's estimate of the phone's own magnetism.
                    val bx = v.getOrElse(3) { 0f }
                    val by = v.getOrElse(4) { 0f }
                    val bz = v.getOrElse(5) { 0f }
                    record {
                        raw.add(v[0], v[1], v[2])
                        bias.add(bx, by, bz)
                    }
                    if (calibrated == null) {
                        val x = v[0] - bx
                        val y = v[1] - by
                        val z = v[2] - bz
                        val s = sqrt(x * x + y * y + z * z)
                        _strength.value = s
                        record { addField(x, y, z, s) }
                    }
                }
            }
        }

        override fun onAccuracyChanged(s: Sensor?, accuracy: Int) {
            if (s?.type == Sensor.TYPE_MAGNETIC_FIELD) _accuracy.value = accuracy
        }
    }

    private inline fun record(block: () -> Unit) {
        synchronized(lock) { if (recording) block() }
    }

    private fun addField(x: Float, y: Float, z: Float, s: Float) {
        field.add(x, y, z)
        strengthSum += s
    }

    fun beginWindow() {
        synchronized(lock) {
            recording = true
            field = Sum()
            raw = Sum()
            bias = Sum()
            strengthSum = 0.0
        }
    }

    fun endWindow(): Stats = synchronized(lock) {
        recording = false
        val n = field.n
        Stats(
            field = field.mean() ?: FloatArray(3),
            strength = if (n == 0) _strength.value ?: 0f else (strengthSum / n).toFloat(),
            samples = n,
            raw = raw.mean(),
            bias = bias.mean(),
        )
    }

    fun start() {
        calibrated?.let { sm?.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME) }
        uncalibrated?.let { sm?.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    fun stop() {
        sm?.unregisterListener(listener)
        synchronized(lock) { recording = false }
    }
}
