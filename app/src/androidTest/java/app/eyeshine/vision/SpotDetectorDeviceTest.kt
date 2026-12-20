package app.eyeshine.vision

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.eyeshine.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs
import kotlin.math.max

/** Runs the model on a known photo: a dog, a bicycle and a car. */
@RunWith(AndroidJUnit4::class)
class SpotDetectorDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    private fun detector(): SpotDetector {
        val d = SpotDetector.load(instrumentation.targetContext)
        assertNotNull("the model in assets/models must load", d)
        return d!!
    }

    private fun modelInput(photo: Bitmap, size: Int): Pair<ByteArray, Float> {
        val scale = size.toFloat() / max(photo.width, photo.height)
        val scaled = Bitmap.createScaledBitmap(photo, (photo.width * scale).toInt(), (photo.height * scale).toInt(), true)
        val out = ByteArray(size * size * 3) { 114 }
        for (y in 0 until scaled.height) for (x in 0 until scaled.width) {
            val pixel = scaled.getPixel(x, y)
            for (c in 0..2) out[(y * size + x) * 3 + c] = (pixel shr (c * 8)).toByte()
        }
        return out to scale
    }

    @Test
    fun theModelFindsTheSamplePhotosObjects() {
        val d = detector()
        val photo = instrumentation.context.assets.open("yolox_dog.jpg").use { BitmapFactory.decodeStream(it) }
        val (input, scale) = modelInput(photo, d.size)
        val started = SystemClock.elapsedRealtime()
        repeat(RUNS) { d.detect(input, scale) }
        Log.i("SpotDetectorDeviceTest", "ms per picture: ${(SystemClock.elapsedRealtime() - started) / RUNS}")
        val found = d.detect(input, scale)
        fun near(a: Float, b: Float) = abs(a - b) < 30f
        val dog = found.first { it.classId == DOG }
        assertTrue("dog box $dog", near(dog.x, 133f) && near(dog.y, 207f) && near(dog.w, 193f) && near(dog.h, 336f))
        assertTrue(found.any { it.classId == BICYCLE && it.score > 0.6f })
        assertEquals(1, found.count { it.classId == DOG })
    }

    @Test
    fun everyMappedClassIsAPlaceInTheCloseLook() {
        val config = detector().config
        val spots = instrumentation.targetContext.resources.getStringArray(R.array.spots)
        config.spots.forEach { (cls, spot) ->
            assertTrue("class $cls", cls in 0 until config.classes)
            assertTrue("spot $spot", spot in spots.indices)
        }
        assertEquals(12, config.spots.values.distinct().size)
        // The labels on the camera picture name the same places, in the same order.
        assertEquals(spots.size, instrumentation.targetContext.resources.getStringArray(R.array.spots_short).size)
    }

    @Test
    fun everyCameraClassHasAName() {
        val config = detector().config
        val names = instrumentation.targetContext.resources.getStringArray(R.array.cameras_short)
        assertEquals(names.indices.toSet(), config.cameras.values.toSet())
        assertTrue(config.cameras.keys.none { it in config.spots })
    }

    private companion object {
        const val RUNS = 5
        const val BICYCLE = 47
        const val DOG = 93
    }
}
