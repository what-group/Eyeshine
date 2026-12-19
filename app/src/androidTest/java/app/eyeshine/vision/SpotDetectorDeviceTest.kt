package app.eyeshine.vision

import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.eyeshine.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.core.Mat
import org.opencv.imgproc.Imgproc
import kotlin.math.abs

/**
 * Runs the hiding-spot model through OpenCV on a known photo (YOLOX's own sample, a dog,
 * a bicycle and a car). The expected boxes come from running the same ONNX file with
 * OpenCV in Python. OpenCV's DNN module only exists on Android here, so this is a device test.
 */
@RunWith(AndroidJUnit4::class)
class SpotDetectorDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Before
    fun loadOpenCv() {
        assertTrue(OpenCVLoader.initLocal())
    }

    private fun detector(): SpotDetector {
        val d = SpotDetector.load(instrumentation.targetContext)
        assertNotNull("the model in assets/models must load", d)
        return d!!
    }

    @Test
    fun theModelFindsTheSamplePhotosObjects() {
        val d = detector()
        val bitmap = instrumentation.context.assets.open("yolox_dog.jpg").use { BitmapFactory.decodeStream(it) }
        val rgba = Mat()
        Utils.bitmapToMat(bitmap, rgba)
        val bgr = Mat()
        Imgproc.cvtColor(rgba, bgr, Imgproc.COLOR_RGBA2BGR)
        val (input, scale) = SpotDetector.letterbox(bgr, d.size)
        val found = d.detect(input, scale)
        fun near(a: Float, b: Float) = abs(a - b) < 25f
        val dog = found.first { it.classId == DOG }
        assertTrue("dog score ${dog.score}", dog.score > 0.7f)
        assertTrue("dog box $dog", near(dog.x, 133f) && near(dog.y, 207f) && near(dog.w, 193f) && near(dog.h, 336f))
        assertTrue(found.any { it.classId == BICYCLE && it.score > 0.6f })
        assertTrue(found.any { it.classId == CAR && it.score > 0.6f })
        // Overlapping boxes of one class are merged.
        assertEquals(1, found.count { it.classId == DOG })
    }

    @Test
    fun everyMappedClassIsAPlaceInTheCloseLook() {
        val d = detector()
        val spots = instrumentation.targetContext.resources.getStringArray(R.array.spots)
        assertTrue(d.config.spots.isNotEmpty())
        d.config.spots.forEach { (cls, spot) ->
            assertTrue("class $cls", cls in 0 until d.config.classes)
            assertTrue("spot $spot", spot in spots.indices)
        }
    }

    private companion object {
        const val BICYCLE = 1
        const val CAR = 2
        const val DOG = 16
    }
}
