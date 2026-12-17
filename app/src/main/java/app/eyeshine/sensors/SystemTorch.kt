package app.eyeshine.sensors

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata

/** The rear torch without opening the camera, for the tube trick outside the camera checks. */
class SystemTorch(context: Context) {
    private val cm: CameraManager? = context.getSystemService(CameraManager::class.java)

    private val cameraId: String? = runCatching {
        cm?.cameraIdList?.firstOrNull { id ->
            val ch = cm.getCameraCharacteristics(id)
            ch.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                ch.get(CameraCharacteristics.LENS_FACING) == CameraMetadata.LENS_FACING_BACK
        }
    }.getOrNull()

    val available: Boolean get() = cameraId != null

    /** True while this app has the torch on. */
    var isOn: Boolean = false
        private set

    fun set(on: Boolean): Boolean {
        val id = cameraId ?: return false
        val ok = runCatching { cm?.setTorchMode(id, on) }.isSuccess
        if (ok) isOn = on
        return ok
    }

    /** Turns the torch off only if this app turned it on, so a user's own flashlight stays on. */
    fun release() {
        if (isOn) set(false)
    }
}
