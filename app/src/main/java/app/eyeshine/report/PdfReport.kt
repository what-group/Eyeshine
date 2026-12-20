package app.eyeshine.report

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import app.eyeshine.R
import app.eyeshine.data.ExplanationSource
import app.eyeshine.data.StoredFinding
import app.eyeshine.data.SweepRecord
import app.eyeshine.explain.FindingText
import app.eyeshine.model.CheckStatus
import app.eyeshine.model.FindingLevel
import app.eyeshine.model.RadioSnapshot
import app.eyeshine.model.SweepChecks
import app.eyeshine.model.UnplugResult
import app.eyeshine.radio.CameraSignatures
import app.eyeshine.report.Paper.Companion.INNER
import app.eyeshine.report.Paper.Companion.MARGIN
import app.eyeshine.report.Paper.Companion.WIDTH
import app.eyeshine.report.Paper.Voice
import app.eyeshine.ui.components.drawEye
import app.eyeshine.ui.components.drawLogo
import app.eyeshine.ui.theme.LightPalette
import app.eyeshine.ui.tools.RoomGrid
import app.eyeshine.ui.tools.drawRoom
import app.eyeshine.ui.tools.roomThings
import java.io.File
import java.text.DateFormat
import java.util.Date
import kotlin.math.max
import kotlin.math.roundToInt

private const val GAP = 10f
private const val PAD = 14f
private const val PHOTO_WIDTH = 140f
private const val PHOTO_MAX_HEIGHT = 210f
private const val PHOTO_SIDE = 1280
private const val MAX_DEVICES = 15

private val tone = LightPalette
private val card = LightPalette.muted

/**
 * The report people share: what was checked, when and where, and what to look at. The first
 * pages are for anyone. Addresses and signal numbers go last, for whoever investigates.
 */
class PdfReport(private val context: Context) {

    private lateinit var paper: Paper
    private val moments = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
    private val clock = DateFormat.getTimeInstance(DateFormat.SHORT)

    fun write(record: SweepRecord, findings: List<StoredFinding>, unplug: List<UnplugResult>, out: File): File {
        paper = Paper(context) { string(R.string.pdf_footer, it) }
        val visible = findings.filter { !it.dismissed }.sortedBy { it.finding.level != FindingLevel.LOOK_CLOSER }
        cover(record)
        counts(record, visible)
        honesty()
        results(visible)
        checks(record.checks, unplug)
        help()
        room(record.manualChecked)
        details(record.radio, record.checks, visible)
        paper.save(out)
        return out
    }

    private fun string(id: Int, vararg args: Any) = context.getString(id, *args)

    private fun cover(record: SweepRecord) {
        val facts = listOfNotNull(
            record.place.ifBlank { null },
            moments.format(Date(record.startedAt)) + record.endedAt?.let { " – " + clock.format(Date(it)) }.orEmpty(),
            record.location?.let { string(R.string.summary_location, it.latitude, it.longitude, it.accuracyMeters.roundToInt()) } ?: string(R.string.summary_no_location),
        )
        val title = paper.text(string(R.string.pdf_title), 40f, INNER, Voice.LOUD)
        val lines = paper.text(facts.joinToString("\n"), 11f, INNER, Voice.STRONG)
        val height = 84f + title.height + 10f + lines.height + 24f
        paper.block(0f, -30f, WIDTH, height + 30f, tone.signal, 28f)
        paper.sketch(MARGIN, 30f, 34f, 34f) { scale(size.width / 128f, Offset.Zero) { drawLogo(0f) } }
        paper.draw(paper.text(string(R.string.app_name), 20f, INNER, Voice.LOUD), MARGIN + 44f, 36f)
        paper.draw(title, MARGIN, 84f)
        paper.draw(lines, MARGIN, 94f + title.height)
        paper.y = height + 16f
    }

    private fun counts(record: SweepRecord, findings: List<StoredFinding>) {
        val look = findings.count { it.finding.level == FindingLevel.LOOK_CLOSER }
        val cells = listOf(
            Triple("$look", R.string.level_look_here, tone.alarm),
            Triple("${findings.size - look}", R.string.level_worth_a_look, tone.light),
            Triple("${record.manualChecked.size}/${roomThings.size}", R.string.pdf_places_looked, tone.leaf),
        )
        val width = (INNER - 2 * GAP) / cells.size
        cells.forEachIndexed { i, (number, label, color) ->
            val x = MARGIN + i * (width + GAP)
            paper.block(x, paper.y, width, 78f, color)
            paper.draw(paper.text(number, 32f, width, Voice.LOUD), x + PAD, paper.y + 8f)
            paper.draw(paper.text(string(label), 10.5f, width - 2 * PAD, Voice.STRONG), x + PAD, paper.y + 54f)
        }
        paper.y += 78f + GAP
    }

    private fun honesty() {
        val words = paper.text(string(R.string.pdf_disclaimer), 11f, INNER - 2 * PAD, Voice.STRONG, tone.eyeWhite)
        paper.block(MARGIN, paper.y, INNER, words.height + 2 * PAD, tone.ink)
        paper.draw(words, MARGIN + PAD, paper.y + PAD)
        paper.y += words.height + 2 * PAD
    }

    /** [next] is the height of what follows, so a title never ends up alone at the bottom of a page. */
    private fun heading(id: Int, next: Float) {
        val words = paper.text(string(id), 20f, INNER, Voice.LOUD)
        paper.ensure(words.height + 34f + next)
        paper.y += 22f
        paper.draw(words, MARGIN, paper.y)
        paper.y += words.height + GAP
    }

    private fun results(findings: List<StoredFinding>) {
        heading(R.string.pdf_findings, 90f)
        if (findings.isEmpty()) note(R.string.pdf_none) else findings.forEach(::result)
    }

    private fun note(id: Int) {
        val words = paper.text(string(id), 11f, INNER - 2 * PAD)
        paper.ensure(words.height + 2 * PAD)
        paper.block(MARGIN, paper.y, INNER, words.height + 2 * PAD, card)
        paper.draw(words, MARGIN + PAD, paper.y + PAD)
        paper.y += words.height + 2 * PAD + GAP
    }

    private fun result(stored: StoredFinding) {
        val f = stored.finding
        val photo = (f.photoPath ?: f.imagePath)?.let(::decodeScaled)
        val photoHeight = photo?.let { (PHOTO_WIDTH * it.height / it.width).coerceAtMost(PHOTO_MAX_HEIGHT) } ?: 0f
        val width = INNER - 2 * PAD - if (photo == null) 0f else PHOTO_WIDTH + PAD
        val why = FindingText.reasons(context, f).joinToString("\n") { "• $it" }
        val lines = listOfNotNull(
            paper.text(FindingText.title(context, f), 14f, width, Voice.LOUD),
            paper.text(stored.explanation ?: FindingText.fixedExplanation(context, f), 10.5f, width),
            why.ifBlank { null }?.let { paper.text(it, 9f, width, color = tone.mutedForeground) },
            paper.text(string(R.string.finding_by_ai), 8f, width, color = tone.mutedForeground).takeIf { stored.source == ExplanationSource.LANGUAGE_MODEL },
        )
        val height = max(26f + lines.sumOf { it.height + 6 }, photoHeight) + 2 * PAD
        paper.ensure(height)
        paper.block(MARGIN, paper.y, INNER, height, card)
        val look = f.level == FindingLevel.LOOK_CLOSER
        val badge = paper.pill(string(if (look) R.string.level_look_here else R.string.level_worth_a_look), MARGIN + PAD, paper.y + PAD, if (look) tone.alarm else tone.light)
        paper.draw(paper.text(clock.format(Date(stored.createdAt)), 9f, width, Voice.STRONG, tone.mutedForeground), MARGIN + PAD + badge + 8f, paper.y + PAD + 4f)
        var top = paper.y + PAD + 26f
        lines.forEach {
            paper.draw(it, MARGIN + PAD, top)
            top += it.height + 6f
        }
        if (photo != null) paper.picture(photo, MARGIN + INNER - PAD - PHOTO_WIDTH, paper.y + PAD, PHOTO_WIDTH, photoHeight)
        paper.y += height + GAP
    }

    private class Tile(val name: Int, val status: CheckStatus, val detail: String, val color: Color)

    private fun tiles(ch: SweepChecks, unplug: List<UnplugResult>) = listOf(
        Tile(R.string.check_wifi, ch.wifi, seen(ch.wifi), tone.signal),
        Tile(R.string.check_ble, ch.ble, seen(ch.ble), tone.signal),
        Tile(R.string.check_lan, ch.lan, seen(ch.lan), tone.signal),
        Tile(R.string.check_row_lens, ch.lens, marked(ch.lens, ch.lensCoverage, ch.coverageAvailable), tone.light),
        Tile(R.string.check_row_night, ch.ir, marked(ch.ir, ch.irCoverage, ch.coverageAvailable), tone.ink),
        Tile(R.string.check_row_unplug, ch.unplug, context.resources.getQuantityString(R.plurals.check_objects, unplug.size, unplug.size), tone.calm),
        Tile(R.string.check_row_magnet, ch.magnetic, context.resources.getQuantityString(R.plurals.check_objects, ch.magnetic.count, ch.magnetic.count), tone.leaf),
        Tile(R.string.check_row_listen, ch.ultrasound, context.resources.getQuantityString(R.plurals.listen_tones, ch.ultrasound.count, ch.ultrasound.count), tone.signal),
    )

    private fun seen(s: CheckStatus) = string(R.string.check_seen, s.count, s.flagged)

    private fun marked(s: CheckStatus, covered: List<Boolean>, available: Boolean): String =
        if (available && covered.isNotEmpty()) {
            string(R.string.check_marked_coverage, s.count, covered.count { it } * 100 / covered.size)
        } else {
            string(R.string.check_marked, s.count)
        }

    private fun checks(ch: SweepChecks, unplug: List<UnplugResult>) {
        val rows = tiles(ch, unplug).chunked(2)
        heading(R.string.pdf_checks, rows.size * (TILE + GAP))
        rows.forEach { row ->
            row.forEachIndexed { i, tile -> tile(tile, MARGIN + i * ((INNER + GAP) / 2)) }
            paper.y += TILE + GAP
        }
    }

    /** As in the app: a check in color with a shut eye is done, a pale one with an open eye isn't. */
    private fun tile(t: Tile, x: Float) {
        val done = t.status.ran
        val width = (INNER - GAP) / 2
        val ink = if (done && t.color == tone.ink) tone.eyeWhite else tone.ink
        paper.block(x, paper.y, width, TILE, if (done) t.color else card)
        paper.sketch(x + PAD, paper.y + 14f, 28f, 28f) { drawEye(center, size.width / 2, tone.light, ink, if (done) 0f else 1f) }
        paper.draw(paper.text(string(t.name), 13f, width - 70f, Voice.LOUD, ink), x + 52f, paper.y + 12f)
        paper.draw(paper.text(if (done) t.detail else FindingText.status(context, t.status), 9.5f, width - 62f, Voice.STRONG, ink), x + 52f, paper.y + 31f)
    }

    private fun room(looked: Set<Int>) {
        val height = 270f
        val width = height * RoomGrid.width / RoomGrid.height
        heading(R.string.pdf_manual, height)
        paper.sketch(MARGIN, paper.y, width, height, 20f) {
            scale(width / RoomGrid.width, Offset.Zero) {
                drawRoom()
                roomThings.forEach { translate(it.box.left, it.box.top) { it.draw(this, if (it.spot in looked) 0f else 1f) } }
            }
        }
        val names = context.resources.getStringArray(R.array.place_names)
        val step = height / roomThings.size
        roomThings.forEachIndexed { i, thing ->
            val done = thing.spot in looked
            val x = MARGIN + width + 22f
            val top = paper.y + i * step
            paper.sketch(x, top + 1f, 14f, 14f) { drawEye(center, size.width / 2, thing.iris, tone.ink, if (done) 0f else 1f) }
            paper.draw(paper.text(names[thing.spot], 10.5f, 170f, Voice.STRONG), x + 22f, top + 1.5f)
            val state = paper.text(string(if (done) R.string.pdf_looked else R.string.pdf_not_looked), 9f, 90f, color = tone.mutedForeground)
            paper.draw(state, MARGIN + INNER - state.getLineWidth(0), top + 2.5f)
        }
        paper.y += height
    }

    private fun help() {
        val width = INNER - 2 * PAD
        val title = paper.text(string(R.string.pdf_help_title), 20f, width, Voice.LOUD)
        val steps = paper.text(listOf(R.string.found_dont_touch, R.string.found_photo, R.string.found_leave).joinToString("\n") { "• " + string(it) }, 11f, width, Voice.STRONG)
        val online = paper.text(string(R.string.found_online), 9.5f, width, Voice.STRONG)
        val height = title.height + steps.height + online.height + 62f + 5 * PAD
        paper.ensure(height + 22f)
        paper.y += 22f
        paper.block(MARGIN, paper.y, INNER, height, tone.alarm, 20f)
        var top = paper.y + PAD
        paper.draw(title, MARGIN + PAD, top)
        top += title.height + 8f
        paper.draw(steps, MARGIN + PAD, top)
        top += steps.height + PAD
        helplines(top, width)
        paper.draw(online, MARGIN + PAD, top + 62f + PAD)
        paper.y += height
    }

    private fun helplines(top: Float, width: Float) {
        val lines = listOf("112" to R.string.found_112, "181" to R.string.found_181, "1930" to R.string.found_1930)
        val each = (width - 2 * GAP) / lines.size
        lines.forEachIndexed { i, (number, name) ->
            val x = MARGIN + PAD + i * (each + GAP)
            paper.block(x, top, each, 62f, tone.ink)
            paper.draw(paper.text(number, 28f, each, Voice.LOUD, tone.eyeWhite), x + PAD, top + 8f)
            paper.draw(paper.text(string(name), 9.5f, each - PAD, Voice.STRONG, tone.eyeWhite), x + PAD, top + 42f)
        }
    }

    private fun details(radio: RadioSnapshot?, ch: SweepChecks, findings: List<StoredFinding>) {
        heading(R.string.pdf_details, 200f)
        note(R.string.pdf_details_note)
        codes(R.string.pdf_result_codes, findings.mapNotNull { sf -> FindingText.details(sf.finding).ifEmpty { null }?.let { "${clock.format(Date(sf.createdAt))}  ${it.joinToString("  ")}" } })
        codes(R.string.pdf_magnet_codes, ch.magneticScans.map { "${it.objectName}  ${string(R.string.mag_peak, "%.1f".format(it.peakUt))}" })
        if (radio == null) return
        codes(R.string.check_wifi, radio.wifi.take(MAX_DEVICES).map { "${it.ssid.ifBlank { string(R.string.scan_hidden) }}  ${it.bssid}  ${it.rssi} dBm" })
        codes(R.string.check_ble, radio.ble.take(MAX_DEVICES).map { d ->
            "${d.name ?: string(R.string.scan_unnamed)}${CameraSignatures.brandOf(d.companyIds)?.let { " [$it]" }.orEmpty()}  ${d.address}  ${d.maxRssi} dBm"
        })
        codes(R.string.pdf_lan_codes, radio.lan.take(MAX_DEVICES).map { "${it.name}  ${it.address.orEmpty()}  ${it.services.take(3).joinToString()}" })
    }

    private fun codes(title: Int, rows: List<String>) {
        if (rows.isEmpty()) return
        paper.ensure(50f)
        val name = paper.text(string(title), 11f, INNER, Voice.STRONG)
        paper.draw(name, MARGIN, paper.y + 8f)
        paper.y += name.height + 14f
        rows.forEach {
            val row = paper.text(it, 8f, INNER, Voice.CODE, tone.mutedForeground)
            paper.ensure(row.height + 4f)
            paper.draw(row, MARGIN, paper.y)
            paper.y += row.height + 4f
        }
    }

    /** Decodes a large photo at a fraction of its size, so a 50 MP photo doesn't run out of memory. */
    private fun decodeScaled(path: String): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val longSide = max(bounds.outWidth, bounds.outHeight)
        val sample = generateSequence(1) { it * 2 }.first { longSide / it <= PHOTO_SIDE }
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
    }.getOrNull()

    private companion object {
        const val TILE = 56f
    }
}
