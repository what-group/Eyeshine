package app.eyeshine.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.eyeshine.ui.theme.Tokens

enum class Icon(val directional: Boolean = false) {
    SCAN, CAMERA, SETTINGS, WIFI, BLUETOOTH, NETWORK, LENS, MOON, PLUG, MAGNET,
    FIND, LIST, TUBE, ALERT, CHECK, CHEVRON(true), BACK(true), CLOSE, INFO, SPEAKER, SPEAKER_OFF, SHARE,
    DOWNLOAD, TRASH, DOOR(true), SPARK, PHONE, TORCH, ZOOM, FLIP, BELL, EYE, GITHUB,
    TRACKER, MIC, WAVE, HAND, CALL,
}

@Composable
fun Glyph(icon: Icon, modifier: Modifier = Modifier, size: Dp = 20.dp, color: Color = Tokens.colors.foreground) {
    val flip = icon.directional && LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(modifier.size(size).scale(if (flip) -1f else 1f, 1f)) {
        val u = this.size.width / 24f
        val pen = Pen(this, u, color, Stroke(width = 2.75f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
        pen.draw(icon)
    }
}

fun svgPath(data: String): Path = PathParser().parsePathString(data).toPath()

private val hand = svgPath("M18 11V6a2 2 0 0 0-4 0M14 10V4a2 2 0 0 0-4 0v2M10 10.500V6a2 2 0 0 0-4 0v8M18 8a2 2 0 1 1 4 0v6a8 8 0 0 1-8 8h-2c-2.800 0-4.500-.860-5.990-2.340l-3.600-3.600a2 2 0 0 1 2.830-2.820L7 15")
private val handset = svgPath("M13.832 16.568a1 1 0 0 0 1.213-.303l.355-.465A2 2 0 0 1 17 15h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2A18 18 0 0 1 2 4a2 2 0 0 1 2-2h3a2 2 0 0 1 2 2v3a2 2 0 0 1-.8 1.600l-.468.351a1 1 0 0 0-.292 1.233 14 14 0 0 0 6.392 6.384")

private class Pen(val scope: DrawScope, val u: Float, val color: Color, val stroke: Stroke) {
    fun o(x: Float, y: Float) = Offset(x * u, y * u)

    fun line(vararg pts: Float, close: Boolean = false) {
        val p = Path()
        p.moveTo(pts[0] * u, pts[1] * u)
        var i = 2
        while (i < pts.size) {
            p.lineTo(pts[i] * u, pts[i + 1] * u)
            i += 2
        }
        if (close) p.close()
        scope.drawPath(p, color, style = stroke)
    }

    fun circle(x: Float, y: Float, r: Float, fill: Boolean = false) =
        if (fill) scope.drawCircle(color, r * u, o(x, y)) else scope.drawCircle(color, r * u, o(x, y), style = stroke)

    fun arc(x: Float, y: Float, r: Float, start: Float, sweep: Float) =
        scope.drawArc(color, start, sweep, false, o(x - r, y - r), Size(2 * r * u, 2 * r * u), style = stroke)

    fun rect(x: Float, y: Float, w: Float, h: Float, r: Float) =
        scope.drawRoundRect(color, o(x, y), Size(w * u, h * u), CornerRadius(r * u), style = stroke)

    fun svg(path: Path, fill: Boolean = false) = scope.scale(u, Offset.Zero) {
        drawPath(path, color, style = if (fill) Fill else Stroke(2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }

    fun draw(icon: Icon) = when (icon) {
        Icon.SCAN -> scan()
        Icon.CAMERA -> camera()
        Icon.SETTINGS -> settings()
        Icon.WIFI -> wifi()
        Icon.BLUETOOTH -> line(7f, 7f, 17f, 17f, 12f, 22f, 12f, 2f, 17f, 7f, 7f, 17f)
        Icon.NETWORK -> network()
        Icon.LENS -> lens()
        Icon.MOON -> moon()
        Icon.PLUG -> plug()
        Icon.MAGNET -> magnet()
        Icon.FIND -> find()
        Icon.LIST -> list()
        Icon.TUBE -> tube()
        Icon.ALERT -> alert()
        Icon.CHECK -> line(5f, 12.5f, 10f, 17.5f, 19f, 7f)
        Icon.CHEVRON -> line(9f, 6f, 15f, 12f, 9f, 18f)
        Icon.BACK -> line(15f, 6f, 9f, 12f, 15f, 18f)
        Icon.CLOSE -> {
            line(6f, 6f, 18f, 18f)
            line(18f, 6f, 6f, 18f)
        }
        Icon.INFO -> info()
        Icon.SPEAKER -> speaker()
        Icon.SPEAKER_OFF -> {
            line(4f, 9f, 8f, 9f, 13f, 4.5f, 13f, 19.5f, 8f, 15f, 4f, 15f, close = true)
            line(16.5f, 9.5f, 21.5f, 14.5f)
            line(21.5f, 9.5f, 16.5f, 14.5f)
        }
        Icon.SHARE -> share()
        Icon.DOWNLOAD -> download()
        Icon.TRASH -> trash()
        Icon.DOOR -> door()
        Icon.SPARK -> spark()
        Icon.PHONE -> {
            rect(7f, 2.5f, 10f, 19f, 2f)
            line(11f, 18f, 13f, 18f)
        }
        Icon.TORCH -> torch()
        Icon.ZOOM -> zoom()
        Icon.FLIP -> flip()
        Icon.BELL -> bell()
        Icon.EYE -> eye()
        Icon.GITHUB -> github()
        Icon.TRACKER -> tracker()
        Icon.MIC -> mic()
        Icon.WAVE -> wave()
        Icon.HAND -> svg(hand)
        Icon.CALL -> svg(handset, fill = true)
    }

    /** A round tag on a key ring. */
    private fun tracker() {
        circle(12f, 14f, 7.5f)
        circle(12f, 14f, 2f, fill = true)
        circle(12f, 4f, 2f)
        line(12f, 6f, 12f, 6.5f)
    }

    private fun mic() {
        rect(9f, 2.5f, 6f, 11.5f, 3f)
        arc(12f, 10.5f, 6.5f, 0f, 180f)
        line(12f, 17f, 12f, 21.5f)
        line(8.5f, 21.5f, 15.5f, 21.5f)
    }

    /** Sound going out both ways from a point. */
    private fun wave() {
        circle(12f, 12f, 1.3f, fill = true)
        arc(12f, 12f, 4.5f, -45f, 90f)
        arc(12f, 12f, 4.5f, 135f, 90f)
        arc(12f, 12f, 8.5f, -45f, 90f)
        arc(12f, 12f, 8.5f, 135f, 90f)
    }

    private fun scan() {
        circle(12f, 12f, 9f)
        circle(12f, 12f, 4.5f)
        line(12f, 12f, 18.4f, 5.6f)
        circle(12f, 12f, 1.2f, fill = true)
    }

    private fun camera() {
        rect(2.5f, 6.5f, 19f, 13.5f, 2.5f)
        line(8f, 6.5f, 9.5f, 4f, 14.5f, 4f, 16f, 6.5f)
        circle(12f, 13f, 3.5f)
    }

    private fun settings() {
        val p = Path()
        val teeth = 8
        for (k in 0 until teeth * 2) {
            val a = Math.toRadians(k * 180.0 / teeth - 90.0 + 180.0 / teeth / 2)
            val r = if (k % 2 == 0) 9.5f else 7.2f
            val x = 12f + kotlin.math.cos(a).toFloat() * r
            val y = 12f + kotlin.math.sin(a).toFloat() * r
            if (k == 0) p.moveTo(x * u, y * u) else p.lineTo(x * u, y * u)
        }
        p.close()
        scope.drawPath(p, color, style = stroke)
        circle(12f, 12f, 3f)
    }

    private fun wifi() {
        arc(12f, 19f, 14f, 225f, 90f)
        arc(12f, 19f, 9.5f, 225f, 90f)
        arc(12f, 19f, 5f, 225f, 90f)
        circle(12f, 19f, 1.1f, fill = true)
    }

    private fun network() {
        rect(9f, 2.5f, 6f, 5f, 1f)
        rect(2.5f, 16.5f, 6f, 5f, 1f)
        rect(15.5f, 16.5f, 6f, 5f, 1f)
        line(12f, 7.5f, 12f, 12f)
        line(5.5f, 16.5f, 5.5f, 12f, 18.5f, 12f, 18.5f, 16.5f)
    }

    private fun lens() {
        circle(12f, 12f, 9f)
        circle(12f, 12f, 4f)
        circle(10.5f, 10.5f, 1f, fill = true)
    }

    private fun moon() = line(20f, 14.5f, 16.5f, 15.5f, 12.5f, 14.6f, 9.4f, 11.5f, 8.5f, 7.5f, 9.5f, 4f, 6f, 5.8f, 3.8f, 9f, 3.5f, 13f, 5f, 16.8f, 8f, 19.6f, 12f, 20.8f, 16f, 20.2f, 19f, 17.8f, close = true)

    private fun plug() {
        line(9f, 2.5f, 9f, 7f)
        line(15f, 2.5f, 15f, 7f)
        line(6f, 7f, 18f, 7f, 18f, 11f, 15f, 15f, 9f, 15f, 6f, 11f, close = true)
        line(12f, 15f, 12f, 21.5f)
    }

    private fun magnet() {
        arc(12f, 11f, 7f, 0f, 180f)
        arc(12f, 11f, 2.5f, 0f, 180f)
        line(5f, 11f, 5f, 4f, 9.5f, 4f, 9.5f, 11f)
        line(14.5f, 11f, 14.5f, 4f, 19f, 4f, 19f, 11f)
        line(5f, 7.5f, 9.5f, 7.5f)
        line(14.5f, 7.5f, 19f, 7.5f)
    }

    private fun find() {
        circle(12f, 12f, 8f)
        circle(12f, 12f, 3f)
        line(12f, 1.5f, 12f, 4f)
        line(12f, 20f, 12f, 22.5f)
        line(1.5f, 12f, 4f, 12f)
        line(20f, 12f, 22.5f, 12f)
    }

    private fun list() {
        line(9f, 6f, 20f, 6f)
        line(9f, 12f, 20f, 12f)
        line(9f, 18f, 20f, 18f)
        circle(4.5f, 6f, 1.1f, fill = true)
        circle(4.5f, 12f, 1.1f, fill = true)
        circle(4.5f, 18f, 1.1f, fill = true)
    }

    private fun tube() {
        scope.drawOval(color, o(3f, 3f), Size(6f * u, 10f * u), style = stroke)
        line(6f, 3f, 18f, 9f)
        line(6f, 13f, 18f, 19f)
        scope.drawOval(color, o(15f, 9f), Size(6f * u, 10f * u), style = stroke)
    }

    private fun alert() {
        line(12f, 3f, 22f, 20f, 2f, 20f, close = true)
        line(12f, 9.5f, 12f, 14f)
        circle(12f, 17f, 1f, fill = true)
    }

    private fun info() {
        circle(12f, 12f, 9f)
        line(12f, 11f, 12f, 16.5f)
        circle(12f, 7.8f, 1f, fill = true)
    }

    private fun speaker() {
        line(4f, 9f, 8f, 9f, 13f, 4.5f, 13f, 19.5f, 8f, 15f, 4f, 15f, close = true)
        arc(13f, 12f, 4f, -50f, 100f)
        arc(13f, 12f, 7.5f, -50f, 100f)
    }

    private fun share() {
        line(12f, 3f, 12f, 15f)
        line(7.5f, 7f, 12f, 3f, 16.5f, 7f)
        line(5f, 12f, 5f, 20f, 19f, 20f, 19f, 12f)
    }

    private fun download() {
        line(12f, 3f, 12f, 15f)
        line(7.5f, 11f, 12f, 15f, 16.5f, 11f)
        line(5f, 20f, 19f, 20f)
    }

    private fun trash() {
        line(3.5f, 6.5f, 20.5f, 6.5f)
        line(9f, 6.5f, 9.5f, 3.5f, 14.5f, 3.5f, 15f, 6.5f)
        line(5.5f, 6.5f, 6.5f, 20.5f, 17.5f, 20.5f, 18.5f, 6.5f)
    }

    private fun door() {
        line(4f, 21f, 20f, 21f)
        line(6f, 21f, 6f, 3f, 15f, 3f, 15f, 21f)
        circle(12.5f, 12f, 0.9f, fill = true)
        line(18f, 9f, 21f, 12f, 18f, 15f)
    }

    private fun spark() {
        line(12f, 3f, 13.8f, 10.2f, 21f, 12f, 13.8f, 13.8f, 12f, 21f, 10.2f, 13.8f, 3f, 12f, 10.2f, 10.2f, close = true)
    }

    private fun torch() {
        line(7f, 2.5f, 17f, 2.5f, 17f, 6f, 14.5f, 10f, 14.5f, 21.5f, 9.5f, 21.5f, 9.5f, 10f, 7f, 6f, close = true)
        line(12f, 13.5f, 12f, 16f)
    }

    private fun zoom() {
        circle(10.5f, 10.5f, 7f)
        line(15.5f, 15.5f, 21f, 21f)
        line(10.5f, 7.5f, 10.5f, 13.5f)
        line(7.5f, 10.5f, 13.5f, 10.5f)
    }

    private fun flip() {
        arc(12f, 12f, 8f, 200f, 140f)
        line(18.5f, 4f, 19.6f, 8.2f, 15.5f, 9f)
        arc(12f, 12f, 8f, 20f, 140f)
        line(5.5f, 20f, 4.4f, 15.8f, 8.5f, 15f)
    }

    private fun eye() {
        val p = Path().apply {
            moveTo(2f * u, 12f * u)
            cubicTo(5f * u, 6f * u, 19f * u, 6f * u, 22f * u, 12f * u)
            cubicTo(19f * u, 18f * u, 5f * u, 18f * u, 2f * u, 12f * u)
            close()
        }
        scope.drawPath(p, color, style = stroke)
        circle(12f, 12f, 3f)
    }

    private fun github() {
        line(8f, 20f, 8f, 16.5f, 6f, 15.5f, 4.5f, 13f, 4.5f, 10f, 6f, 7.5f, 5.5f, 4.5f, 8.5f, 5.5f, 12f, 5f, 15.5f, 5.5f, 18.5f, 4.5f, 18f, 7.5f, 19.5f, 10f, 19.5f, 13f, 18f, 15.5f, 16f, 16.5f, 16f, 20f)
        line(8f, 18f, 5f, 17f, 3.5f, 15f)
    }

    private fun bell() {
        line(6f, 16.5f, 6f, 10.5f)
        arc(12f, 10.5f, 6f, 180f, 180f)
        line(18f, 10.5f, 18f, 16.5f)
        line(4f, 16.5f, 20f, 16.5f)
        line(10f, 20f, 14f, 20f)
    }
}
