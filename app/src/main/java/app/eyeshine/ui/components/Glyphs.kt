package app.eyeshine.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.eyeshine.ui.theme.Es

enum class Glyph { EYE, WIFI, BLUETOOTH, NETWORK, BULB, LENS, PLUG, DOC, CHECK, PHONE, CAMERA, SPEAKER, ROOM }

/** Line icons drawn in code, in the deck's thin isometric-sketch spirit. */
@Composable
fun GlyphIcon(glyph: Glyph, modifier: Modifier = Modifier, size: Dp = 22.dp, color: Color = Es.Text) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val s = Stroke(width = w * 0.075f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (glyph) {
            Glyph.EYE -> eye(color, s)
            Glyph.WIFI -> {
                for (i in 1..3) {
                    val r = w * 0.16f * i
                    drawArc(color, 225f, 90f, false, Offset(w / 2 - r, w * 0.8f - r), Size(2 * r, 2 * r), style = s)
                }
                drawCircle(color, w * 0.06f, Offset(w / 2, w * 0.8f))
            }
            Glyph.BLUETOOTH -> {
                val p = Path().apply {
                    moveTo(w * 0.3f, w * 0.3f); lineTo(w * 0.7f, w * 0.68f); lineTo(w * 0.5f, w * 0.88f)
                    lineTo(w * 0.5f, w * 0.12f); lineTo(w * 0.7f, w * 0.32f); lineTo(w * 0.3f, w * 0.7f)
                }
                drawPath(p, color, style = s)
            }
            Glyph.NETWORK -> {
                val nodes = listOf(Offset(w * 0.5f, w * 0.18f), Offset(w * 0.2f, w * 0.8f), Offset(w * 0.8f, w * 0.8f))
                nodes.forEach { drawCircle(color, w * 0.1f, it, style = s) }
                drawLine(color, nodes[0], nodes[1], s.width)
                drawLine(color, nodes[0], nodes[2], s.width)
                drawLine(color, nodes[1], nodes[2], s.width)
            }
            Glyph.BULB -> {
                drawCircle(color, w * 0.26f, Offset(w / 2, w * 0.4f), style = s)
                drawLine(color, Offset(w * 0.38f, w * 0.78f), Offset(w * 0.62f, w * 0.78f), s.width)
                drawLine(color, Offset(w * 0.42f, w * 0.9f), Offset(w * 0.58f, w * 0.9f), s.width)
            }
            Glyph.LENS -> {
                drawCircle(color, w * 0.4f, center, style = s)
                drawCircle(color, w * 0.2f, center, style = s)
                drawCircle(color, w * 0.06f, Offset(w * 0.44f, w * 0.44f))
            }
            Glyph.PLUG -> {
                drawRoundRect(color, Offset(w * 0.25f, w * 0.3f), Size(w * 0.5f, w * 0.38f), androidx.compose.ui.geometry.CornerRadius(w * 0.08f), style = s)
                drawLine(color, Offset(w * 0.4f, w * 0.1f), Offset(w * 0.4f, w * 0.3f), s.width)
                drawLine(color, Offset(w * 0.6f, w * 0.1f), Offset(w * 0.6f, w * 0.3f), s.width)
                drawLine(color, Offset(w * 0.5f, w * 0.68f), Offset(w * 0.5f, w * 0.92f), s.width)
            }
            Glyph.DOC -> {
                drawRoundRect(color, Offset(w * 0.22f, w * 0.1f), Size(w * 0.56f, w * 0.8f), androidx.compose.ui.geometry.CornerRadius(w * 0.06f), style = s)
                for (i in 0..2) drawLine(color, Offset(w * 0.34f, w * (0.34f + i * 0.17f)), Offset(w * 0.66f, w * (0.34f + i * 0.17f)), s.width)
            }
            Glyph.CHECK -> {
                val p = Path().apply { moveTo(w * 0.2f, w * 0.52f); lineTo(w * 0.42f, w * 0.74f); lineTo(w * 0.8f, w * 0.3f) }
                drawPath(p, color, style = s)
            }
            Glyph.PHONE -> {
                drawRoundRect(color, Offset(w * 0.28f, w * 0.08f), Size(w * 0.44f, w * 0.84f), androidx.compose.ui.geometry.CornerRadius(w * 0.08f), style = s)
                drawLine(color, Offset(w * 0.44f, w * 0.8f), Offset(w * 0.56f, w * 0.8f), s.width)
            }
            Glyph.CAMERA -> {
                drawRoundRect(color, Offset(w * 0.1f, w * 0.28f), Size(w * 0.8f, w * 0.56f), androidx.compose.ui.geometry.CornerRadius(w * 0.08f), style = s)
                drawCircle(color, w * 0.15f, Offset(w / 2, w * 0.56f), style = s)
                drawLine(color, Offset(w * 0.36f, w * 0.28f), Offset(w * 0.42f, w * 0.16f), s.width)
                drawLine(color, Offset(w * 0.42f, w * 0.16f), Offset(w * 0.58f, w * 0.16f), s.width)
                drawLine(color, Offset(w * 0.58f, w * 0.16f), Offset(w * 0.64f, w * 0.28f), s.width)
            }
            Glyph.SPEAKER -> {
                val p = Path().apply {
                    moveTo(w * 0.15f, w * 0.38f); lineTo(w * 0.32f, w * 0.38f); lineTo(w * 0.52f, w * 0.2f)
                    lineTo(w * 0.52f, w * 0.8f); lineTo(w * 0.32f, w * 0.62f); lineTo(w * 0.15f, w * 0.62f); close()
                }
                drawPath(p, color, style = s)
                drawArc(color, -45f, 90f, false, Offset(w * 0.45f, w * 0.3f), Size(w * 0.4f, w * 0.4f), style = s)
            }
            Glyph.ROOM -> {
                val p = Path().apply {
                    moveTo(w * 0.5f, w * 0.12f); lineTo(w * 0.88f, w * 0.32f); lineTo(w * 0.5f, w * 0.52f)
                    lineTo(w * 0.12f, w * 0.32f); close()
                    moveTo(w * 0.12f, w * 0.32f); lineTo(w * 0.12f, w * 0.68f); lineTo(w * 0.5f, w * 0.88f)
                    lineTo(w * 0.88f, w * 0.68f); lineTo(w * 0.88f, w * 0.32f)
                    moveTo(w * 0.5f, w * 0.52f); lineTo(w * 0.5f, w * 0.88f)
                }
                drawPath(p, color, style = s)
            }
        }
    }
}

private fun DrawScope.eye(color: Color, s: Stroke) {
    val w = size.width
    val p = Path().apply {
        moveTo(w * 0.06f, w * 0.5f)
        cubicTo(w * 0.25f, w * 0.18f, w * 0.75f, w * 0.18f, w * 0.94f, w * 0.5f)
        cubicTo(w * 0.75f, w * 0.82f, w * 0.25f, w * 0.82f, w * 0.06f, w * 0.5f)
        close()
    }
    drawPath(p, color, style = s)
    drawCircle(Es.Yellow, w * 0.17f, center)
    drawCircle(Es.Bg, w * 0.065f, center)
}

/** The Eyeshine wordmark's eye, in yellow. */
@Composable
fun EyeMark(modifier: Modifier = Modifier, size: Dp = 32.dp) {
    GlyphIcon(Glyph.EYE, modifier, size, Es.Yellow)
}
