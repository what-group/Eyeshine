package app.eyeshine.sensors

import android.content.Context
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** Sensors report along the phone's own edges. These turn their readings to match the screen. */
object ScreenRotation {
    fun of(context: Context): Int = runCatching { context.display.rotation }.getOrDefault(Surface.ROTATION_0)

    fun turnMatrix(r: FloatArray, rotation: Int): FloatArray {
        val (x, y) = when (rotation) {
            Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
            Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
            Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
            else -> return r
        }
        return FloatArray(9).also { SensorManager.remapCoordinateSystem(r, x, y, it) }
    }

    fun turnVector(x: Float, y: Float, rotation: Int): Pair<Float, Float> = when (rotation) {
        Surface.ROTATION_90 -> y to -x
        Surface.ROTATION_180 -> -x to -y
        Surface.ROTATION_270 -> -y to x
        else -> x to y
    }
}

@Composable
fun rememberScreenRotation(): Int {
    val context = LocalContext.current
    var rotation by remember { mutableIntStateOf(ScreenRotation.of(context)) }
    DisposableEffect(Unit) {
        val displays = context.getSystemService(DisplayManager::class.java)
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(id: Int) = Unit
            override fun onDisplayRemoved(id: Int) = Unit
            override fun onDisplayChanged(id: Int) {
                rotation = ScreenRotation.of(context)
            }
        }
        displays.registerDisplayListener(listener, null)
        onDispose { displays.unregisterDisplayListener(listener) }
    }
    return rotation
}
