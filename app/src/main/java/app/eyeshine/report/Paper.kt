package app.eyeshine.report

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.res.ResourcesCompat
import app.eyeshine.R
import app.eyeshine.explain.AppLanguage
import app.eyeshine.ui.theme.LightPalette
import java.io.File

/** A4 pages in the app's fonts and colors. [y] is where the next thing goes. */
class Paper(context: Context, private val footer: (Int) -> String) {

    enum class Voice { LOUD, STRONG, BODY, CODE }

    private val hindi = AppLanguage.isHindi(context)
    private val loud = font(context, if (hindi) R.font.baloo2 else R.font.bagel_fat_one)
    private val body = font(context, if (hindi) R.font.mukta_medium else R.font.figtree)
    private val strong = if (hindi) font(context, R.font.mukta_bold) else body

    private val doc = PdfDocument()
    private var page: PdfDocument.Page? = null
    private var number = 0
    var y = 0f

    private val canvas: Canvas get() = page!!.canvas

    init {
        newPage()
    }

    fun newPage() {
        finishPage()
        number++
        page = doc.startPage(PdfDocument.PageInfo.Builder(WIDTH.toInt(), HEIGHT.toInt(), number).create())
        y = MARGIN
    }

    private fun finishPage() {
        val done = page ?: return
        draw(text(footer(number), 8f, INNER, color = LightPalette.mutedForeground), MARGIN, HEIGHT - 28f)
        doc.finishPage(done)
        page = null
    }

    fun ensure(height: Float) {
        if (y + height > BOTTOM) newPage()
    }

    fun save(out: File) {
        finishPage()
        out.parentFile?.mkdirs()
        out.outputStream().use(doc::writeTo)
        doc.close()
    }

    fun text(words: String, size: Float, width: Float, voice: Voice = Voice.BODY, color: Color = LightPalette.ink): StaticLayout {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color.toArgb()
            typeface = when (voice) {
                Voice.LOUD -> loud
                Voice.STRONG -> strong
                Voice.BODY -> body
                Voice.CODE -> Typeface.MONOSPACE
            }
            weightOf(voice)?.let { fontVariationSettings = "'wght' $it" }
            if (voice == Voice.LOUD) letterSpacing = -0.02f
        }
        return StaticLayout.Builder.obtain(words, 0, words.length, paint, width.toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(if (voice == Voice.LOUD) 0f else 1.5f, 1f)
            .setIncludePad(false)
            .build()
    }

    private fun weightOf(voice: Voice): Int? = when (voice) {
        Voice.LOUD -> if (hindi) 800 else null
        Voice.STRONG -> if (hindi) null else 700
        Voice.BODY -> if (hindi) null else 500
        Voice.CODE -> null
    }

    fun draw(words: StaticLayout, x: Float, top: Float) {
        canvas.save()
        canvas.translate(x, top)
        words.draw(canvas)
        canvas.restore()
    }

    fun block(x: Float, top: Float, width: Float, height: Float, fill: Color, corner: Float = CORNER) =
        canvas.drawRoundRect(RectF(x, top, x + width, top + height), corner, corner, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fill.toArgb() })

    fun pill(words: String, x: Float, top: Float, fill: Color, color: Color = LightPalette.ink): Float {
        val label = text(words, 8.5f, INNER, Voice.STRONG, color)
        val width = label.getLineWidth(0) + 16f
        block(x, top, width, label.height + 8f, fill, 50f)
        draw(label, x + 8f, top + 4f)
        return width
    }

    fun picture(bitmap: Bitmap, x: Float, top: Float, width: Float, height: Float) = clipped(x, top, width, height) {
        canvas.drawBitmap(bitmap, null, RectF(x, top, x + width, top + height), Paint(Paint.FILTER_BITMAP_FLAG))
    }

    /** Draws with the app's own drawing code, so the logo, the eyes and the room look the same on paper. */
    fun sketch(x: Float, top: Float, width: Float, height: Float, corner: Float = 0f, drawing: DrawScope.() -> Unit) =
        clipped(x, top, width, height, corner) {
            canvas.translate(x, top)
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(canvas), Size(width, height), drawing)
        }

    private fun clipped(x: Float, top: Float, width: Float, height: Float, corner: Float = CORNER, content: () -> Unit) {
        canvas.save()
        canvas.clipPath(Path().apply { addRoundRect(RectF(x, top, x + width, top + height), corner, corner, Path.Direction.CW) })
        content()
        canvas.restore()
    }

    companion object {
        const val WIDTH = 595f
        const val HEIGHT = 842f
        const val MARGIN = 36f
        const val INNER = WIDTH - 2 * MARGIN
        const val CORNER = 14f
        private const val BOTTOM = HEIGHT - 44f

        private fun font(context: Context, id: Int): Typeface = ResourcesCompat.getFont(context, id) ?: Typeface.DEFAULT
    }
}
