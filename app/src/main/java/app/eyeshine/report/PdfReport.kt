package app.eyeshine.report

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import app.eyeshine.R
import app.eyeshine.data.ExplanationSource
import app.eyeshine.data.StoredFinding
import app.eyeshine.data.SweepRecord
import app.eyeshine.explain.FindingText
import app.eyeshine.model.CheckStatus
import app.eyeshine.model.FindingKind
import app.eyeshine.model.FindingLevel
import app.eyeshine.model.Places
import app.eyeshine.model.UnplugResult
import app.eyeshine.radio.CameraSignatures
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/** Builds the PDF record of a sweep: what was checked, when and where, and what to look at. */
class PdfReport(private val context: Context) {

    private val pageW = 595
    private val pageH = 842
    private val margin = 40f
    private val contentW get() = pageW - 2 * margin

    private val ink = Color.rgb(20, 20, 20)
    private val dim = Color.rgb(100, 100, 100)
    private val accent = Color.rgb(196, 140, 0)

    private lateinit var doc: PdfDocument
    private var page: PdfDocument.Page? = null
    private var canvas: Canvas? = null
    private var y = 0f
    private var pageNo = 0

    fun write(
        record: SweepRecord,
        findings: List<StoredFinding>,
        unplug: List<UnplugResult>,
        out: File,
    ): File {
        doc = PdfDocument()
        pageNo = 0
        newPage()
        val df = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        val c = context

        text(c.getString(R.string.pdf_title).uppercase(), 18f, bold = true)
        text(c.getString(R.string.pdf_generated, df.format(Date())), 9f, color = dim)
        gap(8f)
        box(c.getString(R.string.pdf_disclaimer))
        gap(10f)

        if (record.place.isNotBlank()) row(c.getString(R.string.pdf_place), record.place)
        row(
            c.getString(R.string.pdf_location),
            record.location?.let {
                c.getString(R.string.summary_location, it.latitude, it.longitude, it.accuracyMeters.roundToInt())
            } ?: c.getString(R.string.summary_no_location),
        )
        val end = record.endedAt?.let { " – " + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(it)) }.orEmpty()
        row(c.getString(R.string.pdf_time), df.format(Date(record.startedAt)) + end)

        heading(c.getString(R.string.pdf_checks))
        val ch = record.checks
        fun status(s: CheckStatus) = FindingText.status(c, s)
        row(c.getString(R.string.check_wifi), status(ch.wifi) + detailCount(ch.wifi))
        row(c.getString(R.string.check_ble), status(ch.ble) + detailCount(ch.ble))
        row(c.getString(R.string.check_lan), status(ch.lan) + (ch.networkName?.let { " ($it)" } ?: "") + detailCount(ch.lan))
        row(c.getString(R.string.check_ir), status(ch.ir) + coverageDetail(ch.ir, ch.irCoverage, ch.coverageAvailable))
        val closeLook = if (ch.lens.ran && ch.closeLookSpots > 0) {
            " · " + c.getString(R.string.check_close_look, ch.closeLookChecked, ch.closeLookSpots)
        } else {
            ""
        }
        row(c.getString(R.string.check_lens), status(ch.lens) + coverageDetail(ch.lens, ch.lensCoverage, ch.coverageAvailable) + closeLook)
        row(
            c.getString(R.string.check_unplug),
            status(ch.unplug) + if (unplug.isNotEmpty()) " · " + c.resources.getQuantityString(R.plurals.check_objects, unplug.size, unplug.size) else "",
        )
        row(
            c.getString(R.string.check_magnetic),
            status(ch.magnetic) + if (ch.magnetic.ran) " · " + c.getString(R.string.check_magnetic_detail, ch.magnetic.count, ch.magnetic.flagged) else "",
        )
        row(
            c.getString(R.string.check_listen),
            status(ch.ultrasound) + if (ch.ultrasound.ran) " · " + c.resources.getQuantityString(R.plurals.listen_tones, ch.ultrasound.count, ch.ultrasound.count) else "",
        )

        if (ch.coverageAvailable && (ch.irCoverage.isNotEmpty() || ch.lensCoverage.isNotEmpty())) {
            heading(c.getString(R.string.pdf_coverage))
            ensure(110f)
            val cv = canvas!!
            var x = margin + 50f
            if (ch.irCoverage.isNotEmpty()) {
                coverage(cv, x, y + 50f, ch.irCoverage, c.getString(R.string.check_ir))
                x += 180f
            }
            if (ch.lensCoverage.isNotEmpty()) coverage(cv, x, y + 50f, ch.lensCoverage, c.getString(R.string.check_lens))
            y += 115f
        }

        val visible = findings.filter { !it.dismissed }
        val flags = visible.filter { it.finding.level == FindingLevel.LOOK_CLOSER }
        val notes = visible.filter { it.finding.level == FindingLevel.NOTE }
        heading(c.getString(R.string.pdf_findings))
        if (flags.isEmpty()) text(c.getString(R.string.pdf_none), 10f)
        flags.forEach { finding(it) }
        if (notes.isNotEmpty()) {
            heading(c.getString(R.string.pdf_notes))
            notes.forEach { finding(it) }
        }

        if (unplug.isNotEmpty()) {
            heading(c.getString(R.string.pdf_unplug))
            unplug.forEach { u ->
                val gone = if (u.vanished.isEmpty()) c.getString(R.string.r_nothing_vanished) else c.getString(R.string.r_vanished, u.vanished.joinToString { it.label })
                val magnetic = u.magnetic?.let { " " + FindingText.magnetic(c, it) }.orEmpty()
                text("• ${u.objectName}: $gone$magnetic", 10f)
            }
        }

        if (ch.magneticScans.isNotEmpty()) {
            heading(c.getString(R.string.check_magnetic))
            ch.magneticScans.forEach { s ->
                val peak = c.getString(R.string.mag_peak, String.format(Locale.getDefault(), "%.1f", s.peakUt))
                text("• ${s.objectName}: $peak, ${FindingText.magneticLevel(c, s.level)}", 10f)
            }
        }

        heading(c.getString(R.string.pdf_manual))
        Places.spots(c).forEachIndexed { i, spot ->
            text((if (i in record.manualChecked) "[x] " else "[  ] ") + spot, 10f)
        }

        record.radio?.let { radio ->
            if (radio.wifi.isNotEmpty() || radio.ble.isNotEmpty() || radio.lan.isNotEmpty()) {
                heading(c.getString(R.string.pdf_devices))
                radio.wifi.take(15).forEach { text("Wi-Fi  ${it.ssid.ifBlank { "(hidden)" }}  ${it.bssid}  ${it.rssi} dBm", 8.5f, mono = true) }
                radio.ble.take(15).forEach {
                    val brand = CameraSignatures.brandOf(it.companyIds)?.let { b -> " [$b]" }.orEmpty()
                    text("BLE    ${it.name ?: "-"}$brand  ${it.address}  ${it.maxRssi} dBm", 8.5f, mono = true)
                }
                radio.lan.take(15).forEach { text("LAN    ${it.name}  ${it.address ?: ""}  ${it.services.take(3).joinToString()}", 8.5f, mono = true) }
            }
        }

        gap(12f)
        box(c.getString(R.string.pdf_help))
        finishPage()
        out.parentFile?.mkdirs()
        out.outputStream().use { doc.writeTo(it) }
        doc.close()
        return out
    }

    private fun detailCount(s: CheckStatus) =
        if (s.ran) " · " + context.getString(R.string.check_seen, s.count, s.flagged) else ""

    private fun coverageDetail(s: CheckStatus, cov: List<Boolean>, available: Boolean): String {
        if (!s.ran) return ""
        return " · " + if (available && cov.isNotEmpty()) {
            context.getString(R.string.check_marked_coverage, s.count, cov.count { it } * 100 / cov.size)
        } else {
            context.getString(R.string.check_marked, s.count)
        }
    }

    private fun finding(sf: StoredFinding) {
        val f = sf.finding
        ensure(60f)
        text(FindingText.title(context, f), 11f, bold = true, color = if (f.level == FindingLevel.LOOK_CLOSER) accent else ink)
        FindingText.reasons(context, f).forEach { text("• $it", 9f, color = dim) }
        val explanation = sf.explanation ?: FindingText.fixedExplanation(context, f)
        text(explanation, 10f)
        if (sf.source == ExplanationSource.LANGUAGE_MODEL) text(context.getString(R.string.pdf_explained_model), 8f, color = dim)
        if (f.kind == FindingKind.IR_POINT || f.kind == FindingKind.LENS_GLINT) {
            f.imagePath?.let { path ->
                val bmp = runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
                if (bmp != null) image(bmp, 160f)
            }
            f.photoPath?.let { path ->
                decodeScaled(path, 1280)?.let { image(it, 300f) }
            }
        }
        gap(8f)
    }

    /** Decodes a large photo at a fraction of its size, so a 50 MP photo doesn't run out of memory. */
    private fun decodeScaled(path: String, maxSide: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val longSide = maxOf(bounds.outWidth, bounds.outHeight)
        if (longSide <= 0) return@runCatching null
        var sample = 1
        while (longSide / sample > maxSide) sample *= 2
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
    }.getOrNull()

    // --- tiny layout engine ---------------------------------------------------------

    private fun newPage() {
        pageNo++
        val info = PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create()
        page = doc.startPage(info)
        canvas = page!!.canvas
        y = margin
    }

    private fun finishPage() {
        val cv = canvas ?: return
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 8f
            color = dim
        }
        cv.drawText("Eyeshine · " + context.getString(R.string.pdf_page, pageNo), margin, pageH - 20f, p)
        doc.finishPage(page)
        page = null
        canvas = null
    }

    private fun ensure(height: Float) {
        if (y + height > pageH - margin) {
            finishPage()
            newPage()
        }
    }

    private fun gap(h: Float) {
        y += h
    }

    private fun layout(s: String, size: Float, bold: Boolean, color: Int, width: Float, mono: Boolean = false): StaticLayout {
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = when {
                mono -> Typeface.MONOSPACE
                bold -> Typeface.DEFAULT_BOLD
                else -> Typeface.DEFAULT
            }
        }
        return StaticLayout.Builder.obtain(s, 0, s.length, p, width.toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(1.5f, 1f)
            .build()
    }

    private fun text(s: String, size: Float, bold: Boolean = false, color: Int = ink, mono: Boolean = false) {
        val l = layout(s, size, bold, color, contentW, mono)
        ensure(l.height.toFloat())
        val cv = canvas!!
        cv.save()
        cv.translate(margin, y)
        l.draw(cv)
        cv.restore()
        y += l.height + 2f
    }

    private fun heading(s: String) {
        gap(10f)
        ensure(30f)
        text(s.uppercase(), 10f, bold = true, color = accent)
        val cv = canvas!!
        cv.drawLine(margin, y, pageW - margin, y, Paint().apply { color = Color.rgb(220, 220, 220) })
        y += 6f
    }

    private fun row(label: String, value: String) {
        val l1 = layout(label, 9.5f, true, dim, 130f)
        val l2 = layout(value, 10f, false, ink, contentW - 140f)
        val h = maxOf(l1.height, l2.height).toFloat()
        ensure(h)
        val cv = canvas!!
        cv.save()
        cv.translate(margin, y)
        l1.draw(cv)
        cv.translate(140f, 0f)
        l2.draw(cv)
        cv.restore()
        y += h + 4f
    }

    private fun box(s: String) {
        val l = layout(s, 10.5f, true, ink, contentW - 20f)
        ensure(l.height + 20f)
        val cv = canvas!!
        val r = RectF(margin, y, pageW - margin, y + l.height + 20f)
        cv.drawRoundRect(r, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(253, 245, 222) })
        cv.drawRoundRect(r, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
            color = accent
        })
        cv.save()
        cv.translate(margin + 10f, y + 10f)
        l.draw(cv)
        cv.restore()
        y += l.height + 26f
    }

    private fun image(bmp: Bitmap, width: Float) {
        val h = width * bmp.height / bmp.width
        ensure(h + 6f)
        canvas!!.drawBitmap(bmp, null, RectF(margin, y, margin + width, y + h), null)
        y += h + 6f
    }

    private fun coverage(cv: Canvas, cx: Float, cy: Float, covered: List<Boolean>, label: String) {
        val outer = 42f
        val inner = 26f
        val n = covered.size.takeIf { it > 0 } ?: 36
        val sweep = 360f / n
        val on = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        val off = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(230, 230, 230) }
        val rect = RectF(cx - outer, cy - outer, cx + outer, cy + outer)
        for (i in 0 until n) {
            val p = if (covered.getOrElse(i) { false }) on else off
            // North at the top: slice 0 starts at -90° in canvas angles.
            cv.drawArc(rect, -90f + i * sweep, sweep - 1.2f, true, p)
        }
        cv.drawCircle(cx, cy, inner, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 9f
            color = ink
            textAlign = Paint.Align.CENTER
        }
        val pct = if (covered.isEmpty()) 0 else covered.count { it } * 100 / covered.size
        cv.drawText("$pct%", cx, cy + 3f, tp)
        cv.drawText("N", cx, cy - outer - 3f, tp)
        tp.textAlign = Paint.Align.LEFT
        cv.drawText(label, cx + outer + 10f, cy + 3f, tp)
    }
}
