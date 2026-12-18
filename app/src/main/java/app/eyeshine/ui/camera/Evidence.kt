package app.eyeshine.ui.camera

import app.eyeshine.model.VisionKind
import app.eyeshine.model.VisionMark
import app.eyeshine.vision.CameraRig
import app.eyeshine.vision.VisionSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.roundToInt

data class CameraCheckResult(
    val coverage: List<Boolean>,
    val marks: Int,
    val coverageAvailable: Boolean,
    val seconds: Int,
    val closeLookSpots: Int = 0,
    val closeLookChecked: Int = 0,
    val closeLookZoom: Float = 1f,
    val closeLookOptical: Boolean = false,
)

fun zoomText(z: Float): String =
    if (abs(z - z.roundToInt()) < 0.05f) "${z.roundToInt()}×" else String.format(Locale.US, "%.1f×", z)

class EvidencePhotos(private val rig: CameraRig, private val scope: CoroutineScope, private val dir: File) {
    var session: VisionSession? = null
    private val busy = AtomicBoolean(false)
    private val taken = AtomicInteger(0)

    fun take(mark: VisionMark, onSaved: (String) -> Unit) {
        if (!rig.photoAvailable || taken.get() >= MAX_PHOTOS || !busy.compareAndSet(false, true)) return
        scope.launch {
            try {
                capture(mark)?.let {
                    taken.incrementAndGet()
                    onSaved(it)
                }
            } finally {
                busy.set(false)
            }
        }
    }

    private suspend fun capture(mark: VisionMark): String? {
        val blinker = session?.blinker
        val blinking = blinker?.running == true
        val torch = mark.kind == VisionKind.LENS && rig.hasTorch
        if (torch) {
            blinker?.stop()
            rig.setTorch(true)
            delay(250)
        }
        val file = File(dir, "photo_${mark.kind.name.lowercase(Locale.ROOT)}_${mark.seenAt}_${mark.id}.jpg")
        val path = rig.takePhoto(file)
        if (torch) {
            rig.setTorch(false)
            if (blinking) blinker.start()
        }
        return path
    }

    companion object {
        const val MAX_PHOTOS = 40
    }
}
