package app.eyeshine.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.clearAndSetSemantics
import app.eyeshine.ui.theme.LightPalette

private const val LID_TRAVEL = 62f
private const val OPENS_IN_MS = 600

private val ball = Path().apply { addOval(Rect(Offset(64f, 66f), 43f)) }
private val lid = svgPath("M14-60h100v106q-50 16-100 0z")
private val lidEdge = svgPath("M14 46q50 16 100 0")
private val glint = svgPath("M76 52q2.2 10.8 13 13q-10.8 2.2-13 13q-2.2-10.8-13-13q10.8-2.2 13-13z")

/** The logo. [shut] lowers its lid from the heavy-lidded look, 1 being closed. */
@Composable
fun Logo(modifier: Modifier = Modifier, shut: Float = 0f) {
    Canvas(modifier.aspectRatio(1f).clearAndSetSemantics { }) {
        scale(size.minDimension / 128f, Offset.Zero) { drawLogo(shut) }
    }
}

@Composable
fun OpeningLogo(modifier: Modifier = Modifier, onOpened: () -> Unit) {
    val shut = remember { Animatable(1f) }
    val opened by rememberUpdatedState(onOpened)
    LaunchedEffect(Unit) {
        shut.animateTo(0f, tween(OPENS_IN_MS, easing = EaseOut))
        opened()
    }
    Logo(modifier, shut.value)
}

private fun DrawScope.drawLogo(shut: Float) {
    val c = LightPalette
    drawRoundRect(c.alarm, size = Size(128f, 128f), cornerRadius = CornerRadius(38f))
    drawCircle(c.ink, 50f, Offset(64f, 66f))
    clipPath(ball) {
        drawCircle(c.eyeWhite, 43f, Offset(64f, 66f))
        drawCircle(c.light, 28f, Offset(68f, 72f))
        drawCircle(c.ink, 18f, Offset(68f, 72f))
    }
    drawPath(glint, c.eyeWhite)
    clipPath(ball) {
        translate(top = LID_TRAVEL * shut) {
            drawPath(lid, c.alarm)
            drawPath(lidEdge, c.ink, style = Stroke(8f))
        }
    }
}
