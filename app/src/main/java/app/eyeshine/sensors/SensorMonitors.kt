package app.eyeshine.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.sqrt

/** Ambient light in lux. The IR check only starts once this says the room is dark. */
class LightMonitor(context: Context) {
    private val sm = context.getSystemService(SensorManager::class.java)
    private val sensor = sm?.getDefaultSensor(Sensor.TYPE_LIGHT)
    val available: Boolean get() = sensor != null

    private val _lux = MutableStateFlow<Float?>(null)
    val lux: StateFlow<Float?> = _lux.asStateFlow()

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(e: SensorEvent) {
            _lux.value = e.values.firstOrNull()
        }

        override fun onAccuracyChanged(s: Sensor?, accuracy: Int) = Unit
    }

    fun start() {
        sensor?.let { sm?.registerListener(listener, it, SensorManager.SENSOR_DELAY_NORMAL) }
    }

    fun stop() {
        sm?.unregisterListener(listener)
    }

    companion object {
        /** A room with the lights off and curtains drawn reads well under this. */
        const val DARK_LUX = 10f
        const val DARK_HOLD_MS = 2_000L
    }
}

/**
 * Accelerometer (and gyroscope if present): notices when the phone is held still, so
 * camera checks only count steady frames toward coverage.
 */
class MotionMonitor(context: Context) {
    private val sm = context.getSystemService(SensorManager::class.java)
    private val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val gyro = sm?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    val available: Boolean get() = accel != null

    private val _still = MutableStateFlow(false)
    val still: StateFlow<Boolean> = _still.asStateFlow()

    @Volatile
    var angularSpeedDps: Float = 0f
        private set

    /** Smoothed accelerometer vector: which way is down, for spotting a tilted phone. */
    @Volatile
    var gravity: FloatArray? = null
        private set

    private val window = ArrayDeque<Pair<Long, Float>>()

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(e: SensorEvent) {
            when (e.sensor.type) {
                Sensor.TYPE_ACCELEROMETER -> onAccel(e.values)
                Sensor.TYPE_GYROSCOPE -> {
                    val (x, y, z) = Triple(e.values[0], e.values[1], e.values[2])
                    angularSpeedDps = sqrt(x * x + y * y + z * z) * 57.29578f
                }
            }
        }

        override fun onAccuracyChanged(s: Sensor?, accuracy: Int) = Unit
    }

    private fun onAccel(v: FloatArray) {
        val g = gravity
        gravity = if (g == null) {
            floatArrayOf(v[0], v[1], v[2])
        } else {
            floatArrayOf(g[0] * 0.9f + v[0] * 0.1f, g[1] * 0.9f + v[1] * 0.1f, g[2] * 0.9f + v[2] * 0.1f)
        }
        val now = SystemClock.elapsedRealtime()
        val mag = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
        synchronized(window) {
            window.addLast(now to mag)
            while (window.isNotEmpty() && now - window.first().first > 500) window.removeFirst()
            if (window.size < 5) return
            val mean = window.sumOf { it.second.toDouble() } / window.size
            val variance = window.sumOf { (it.second - mean) * (it.second - mean) } / window.size
            val steadyAccel = sqrt(variance) < 0.18
            val steadyGyro = gyro == null || angularSpeedDps < 15f
            _still.value = steadyAccel && steadyGyro
        }
    }

    fun start() {
        accel?.let { sm?.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME) }
        gyro?.let { sm?.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    fun stop() {
        sm?.unregisterListener(listener)
    }
}

/**
 * Device orientation from the rotation-vector sensor (gyroscope fused). Used to mark
 * each finding with a direction and to build the 10° coverage map.
 *
 * With [useCompass] false it uses the game rotation vector (gyroscope and accelerometer
 * only): the magnetic checks need that, because a changing magnetic field would
 * otherwise look like the phone turning.
 */
class OrientationMonitor(private val context: Context, useCompass: Boolean = true) {
    private val sm = context.getSystemService(SensorManager::class.java)
    private val sensor: Sensor? = if (useCompass) {
        sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) ?: sm?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
    } else {
        sm?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
    }

    val available: Boolean get() = sensor != null

    /** True when bearings are relative to north rather than to where the check started. */
    val absolute: Boolean get() = sensor?.type == Sensor.TYPE_ROTATION_VECTOR

    private val latest = AtomicReference<FloatArray?>(null)

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(e: SensorEvent) {
            val r = FloatArray(9)
            // Some devices report 5 values, which older APIs reject; 4 is enough.
            val v = if (e.values.size > 4) e.values.copyOf(4) else e.values
            SensorManager.getRotationMatrixFromVector(r, v)
            latest.set(r)
        }

        override fun onAccuracyChanged(s: Sensor?, accuracy: Int) = Unit
    }

    /** Turned to match the screen, so "right" and "down" mean the same as in the camera picture. */
    fun rotation(): FloatArray? = latest.get()?.let { ScreenRotation.turnMatrix(it, ScreenRotation.of(context)) }

    fun start() {
        sensor?.let { sm?.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    fun stop() {
        sm?.unregisterListener(listener)
        latest.set(null)
    }
}
