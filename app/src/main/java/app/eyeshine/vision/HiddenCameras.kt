package app.eyeshine.vision

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import androidx.camera.camera2.Camera2Config
import androidx.camera.core.CameraIdentifier
import androidx.camera.core.CameraXConfig
import androidx.camera.core.impl.CameraFactory
import androidx.camera.core.impl.ConstantObservable
import androidx.camera.core.impl.Observable

/**
 * Some Android builds give the back camera a high number, such as 21, and leave high numbers
 * off the list they show to apps. The camera still opens when asked for by number. This looks
 * for it, only on phones that list no back camera, and adds it to what CameraX knows.
 */
object HiddenCameras {
    private const val HIGHEST_ID = 63

    fun allIds(cameras: CameraManager): List<String> = cameras.cameraIdList.toList() + listOfNotNull(hiddenBack(cameras))

    private fun hiddenBack(cameras: CameraManager): String? {
        val listed = cameras.cameraIdList
        if (listed.any { isBack(cameras, it) }) return null
        return (0..HIGHEST_ID).map(Int::toString).filter { it !in listed && isBack(cameras, it) }.maxByOrNull { worth(cameras, it) }
    }

    private fun read(cameras: CameraManager, id: String): CameraCharacteristics? = runCatching { cameras.getCameraCharacteristics(id) }.getOrNull()

    private fun isBack(cameras: CameraManager, id: String) =
        read(cameras, id)?.get(CameraCharacteristics.LENS_FACING) == CameraMetadata.LENS_FACING_BACK

    /** The main camera has a light and can do the most. Depth and macro cameras do less. */
    private fun worth(cameras: CameraManager, id: String): Int {
        val camera = read(cameras, id) ?: return 0
        val light = if (camera.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true) 100 else 0
        return light + (camera.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)?.size ?: 0)
    }

    @SuppressLint("RestrictedApi")
    fun cameraConfig(context: Context): CameraXConfig {
        val usual = Camera2Config.defaultConfig()
        val hidden = context.getSystemService(CameraManager::class.java)?.let(::hiddenBack) ?: return usual
        val factories = usual.getCameraFactoryProvider(null) ?: return usual
        return CameraXConfig.Builder.fromConfig(usual)
            .setCameraFactoryProvider { app, threads, limiter, timeout, config, specs ->
                WithHidden(factories.newInstance(app, threads, limiter, timeout, config, specs), hidden)
            }
            .build()
    }
}

@SuppressLint("RestrictedApi")
private class WithHidden(private val usual: CameraFactory, private val hidden: String) : CameraFactory by usual {
    override fun getAvailableCameraIds(): Set<String> = usual.availableCameraIds + hidden

    override fun getCameraPresenceSource(): Observable<List<CameraIdentifier>> =
        ConstantObservable.withValue(availableCameraIds.map { CameraIdentifier.Factory.create(it) })
}
