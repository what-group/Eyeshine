package app.eyeshine.report

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.eyeshine.data.ExplanationSource
import app.eyeshine.data.StoredFinding
import app.eyeshine.data.SweepRecord
import app.eyeshine.model.BleDevice
import app.eyeshine.model.CheckState
import app.eyeshine.model.CheckStatus
import app.eyeshine.model.Finding
import app.eyeshine.model.FindingKind
import app.eyeshine.model.FindingLevel
import app.eyeshine.model.LanDevice
import app.eyeshine.model.LocationStamp
import app.eyeshine.model.ParamKeys
import app.eyeshine.model.RadioSnapshot
import app.eyeshine.model.Reason
import app.eyeshine.model.SweepChecks
import app.eyeshine.model.UnplugResult
import app.eyeshine.model.WifiAp
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Draws a report with every section filled, in the app's external files, where adb can pull it. */
@RunWith(AndroidJUnit4::class)
class PdfReportDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext
    private val start = 1_797_750_000_000L
    private val done = CheckStatus(CheckState.DONE, count = 6, flagged = 1)

    private fun photo(): String {
        val file = File(app.cacheDir, "sample.jpg")
        val bitmap = instrumentation.context.assets.open("yolox_dog.jpg").use(BitmapFactory::decodeStream)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        return file.path
    }

    private fun stored(id: Long, finding: Finding, explanation: String? = null) = StoredFinding(
        id = id,
        finding = finding,
        createdAt = start + id * 60_000,
        explanation = explanation,
        source = ExplanationSource.LANGUAGE_MODEL.takeIf { explanation != null },
        dismissed = false,
    )

    private fun findings() = listOf(
        stored(
            1,
            Finding(
                key = "wifi",
                kind = FindingKind.WIFI_HOTSPOT,
                level = FindingLevel.LOOK_CLOSER,
                subject = "CAM-7F21",
                reasons = listOf(Reason.CAMERA_NAME, Reason.STRONG_SIGNAL),
                params = mapOf(ParamKeys.FAMILY to "camera names", ParamKeys.RSSI to "-38", ParamKeys.ADDRESS to "AA:BB:CC:00:11:22"),
            ),
            "This Wi-Fi has a name that cheap hidden cameras often use, and it is close to you. Look at chargers, clocks and smoke detectors by hand.",
        ),
        stored(2, Finding("ir", FindingKind.IR_POINT, FindingLevel.LOOK_CLOSER, "", listOf(Reason.IR_STEADY_POINT), mapOf(ParamKeys.SECONDS to "2.1"), photoPath = photo())),
        stored(3, Finding("unplug", FindingKind.UNPLUG_VANISHED, FindingLevel.NOTE, "Clock", listOf(Reason.VANISHED_AFTER_UNPLUG), mapOf(ParamKeys.DEVICES to "f2:32:b1:70:1e:f2"))),
    )

    private fun radio() = RadioSnapshot(
        takenAt = start,
        wifi = listOf(WifiAp("CAM-7F21", "AA:BB:CC:00:11:22", -38, 2412, false), WifiAp("", "F2:32:B1:70:1E:F2", -70, 5180, false)),
        ble = listOf(BleDevice("BB:00:00:00:00:01", "TV", -66)),
        lan = listOf(LanDevice(key = "tv", name = "Living room TV", address = "192.168.0.20")),
    )

    private fun record() = SweepRecord(
        id = 1,
        startedAt = start,
        endedAt = start + 900_000,
        place = "",
        location = LocationStamp(12.91410, 74.85600, 12f, start),
        checks = SweepChecks(
            wifi = done,
            ble = CheckStatus(CheckState.NOT_RUN),
            lan = done,
            ir = done,
            unplug = done,
            irCoverage = List(36) { it < 20 },
            coverageAvailable = true,
        ),
        radio = radio(),
        manualChecked = setOf(0, 1, 2, 4, 5, 7, 8, 12, 13),
        pdfPath = null,
    )

    @Test
    fun aFullReportFitsOnAFewPages() {
        val unplug = UnplugResult("Clock", start, emptyList(), emptyList(), comparedWifi = true, comparedBle = true, comparedLan = true, beforeCount = 4, afterCount = 3)
        val out = File(app.getExternalFilesDir(null), "sample-report.pdf")
        PdfReport(app).write(record(), findings(), listOf(unplug), out)
        val pages = ParcelFileDescriptor.open(out, ParcelFileDescriptor.MODE_READ_ONLY).use { PdfRenderer(it).use(PdfRenderer::getPageCount) }
        assertTrue("$pages pages", pages in 3..5)
    }
}
