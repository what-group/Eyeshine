package app.eyeshine.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import app.eyeshine.sensors.MotionMonitor
import app.eyeshine.sensors.ScreenRotation
import app.eyeshine.ui.theme.LightPalette
import app.eyeshine.ui.theme.Tokens
import kotlin.random.Random
import kotlinx.coroutines.delay

enum class EyeState { IDLE, SCANNING, ALERT, DONE }

const val BLINK_MS = 160
private const val BLINK_EVERY_MS = 5_000L
private const val GLANCE_EVERY_MS = 2_000L
private const val RING_LIFE_S = 3f
private const val SMALL_PUPIL = 0.6f
private val ToTheSide = Offset(0.9f, 0.15f)

private val ball = Path().apply { addOval(Rect(Offset(50f, 50f), 42f)) }
private val crease = Path().apply {
    moveTo(14f, 56f)
    relativeQuadraticTo(36f, 22f, 72f, 0f)
}

fun DrawScope.drawEye(
    center: Offset,
    radius: Float,
    iris: Color,
    ring: Color,
    open: Float = 1f,
    gaze: Offset = Offset.Zero,
    pupil: Float = 1f,
) {
    val white = LightPalette.eyeWhite
    val ink = LightPalette.ink
    val middle = Offset(50f, 50f)
    val look = middle + gaze * 12f
    withTransform({
        translate(center.x - radius, center.y - radius)
        scale(radius / 50f, radius / 50f, Offset.Zero)
    }) {
        drawCircle(ring, 50f, middle)
        clipPath(ball) {
            if (open > 0f) {
                drawCircle(white, 43f, middle)
                drawCircle(iris, 27f, look)
                drawCircle(ink, 17f * pupil, look)
                drawCircle(white, 7f * pupil, look + Offset(-8f, -9f) * pupil)
            }
            translate(top = -92f * open) {
                drawRect(ring, Offset(0f, -10f), Size(100f, 104f))
                drawPath(crease, if (ring.luminance() > 0.5f) ink else white, style = Stroke(7f, cap = StrokeCap.Round))
            }
        }
    }
}

@Composable
fun Eye(
    iris: Color,
    modifier: Modifier = Modifier,
    open: Float = 1f,
    gaze: Offset = Offset.Zero,
    ring: Color = Tokens.colors.foreground,
) {
    Canvas(modifier.aspectRatio(1f).clearAndSetSemantics { }) {
        drawEye(center, size.minDimension / 2, iris, ring, open, gaze)
    }
}

/** The eye that leads a screen. What it does says what the app is doing. */
@Composable
fun LiveEye(state: EyeState, iris: Color, modifier: Modifier = Modifier) {
    val c = Tokens.colors
    val still = rememberReducedMotion()
    val open = rememberBlink(enabled = !still && state != EyeState.ALERT)
    val gaze = rememberGaze(state, still)
    val pupil by animateFloatAsState(if (state == EyeState.ALERT) SMALL_PUPIL else 1f, label = "pupil")
    val seconds = rememberSeconds(running = !still && state == EyeState.SCANNING)
    Canvas(modifier.aspectRatio(1f).clearAndSetSemantics { }) {
        val radius = size.minDimension / 2
        when (state) {
            EyeState.SCANNING -> ringsAt(if (still) null else seconds(), radius, c.foreground)
            EyeState.ALERT -> drawCircle(c.alarm, radius * 1.2f, style = Stroke(radius * 0.14f))
            else -> Unit
        }
        drawEye(center, radius, iris, c.foreground, open.value, gaze.value, pupil)
    }
}

private fun DrawScope.ringsAt(seconds: Float?, radius: Float, color: Color) = repeat(3) { i ->
    val life = if (seconds == null) (i + 1) * 0.25f else ((seconds + i) % RING_LIFE_S) / RING_LIFE_S
    drawCircle(color.copy(alpha = 0.45f * (1f - life)), radius * (1f + 0.9f * life), style = Stroke(radius * 0.09f))
}

@Composable
fun rememberBlink(enabled: Boolean, delayMs: Long = BLINK_EVERY_MS): Animatable<Float, AnimationVector1D> {
    val open = remember { Animatable(1f) }
    LaunchedEffect(enabled) {
        open.snapTo(1f)
        while (enabled) {
            delay(delayMs)
            open.blink()
        }
    }
    return open
}

suspend fun Animatable<Float, AnimationVector1D>.blink() {
    animateTo(0f, tween(BLINK_MS / 2, easing = EaseOut))
    animateTo(1f, tween(BLINK_MS / 2, easing = EaseOut))
}

@Composable
private fun rememberGaze(state: EyeState, still: Boolean): Animatable<Offset, AnimationVector2D> {
    val context = LocalContext.current
    val gaze = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    LaunchedEffect(state, still) {
        when {
            state == EyeState.DONE -> gaze.glanceAt(ToTheSide)
            still || state == EyeState.ALERT -> gaze.glanceAt(Offset.Zero)
            state == EyeState.SCANNING -> gaze.followTilt(MotionMonitor(context)) { ScreenRotation.of(context) }
            else -> gaze.wander()
        }
    }
    return gaze
}

private suspend fun Animatable<Offset, AnimationVector2D>.glanceAt(target: Offset) {
    animateTo(target, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 300f))
}

private suspend fun Animatable<Offset, AnimationVector2D>.wander() {
    while (true) {
        delay(GLANCE_EVERY_MS)
        glanceAt(Offset(Random.nextFloat() * 2f - 1f, Random.nextFloat() - 0.4f))
    }
}

private suspend fun Animatable<Offset, AnimationVector2D>.followTilt(motion: MotionMonitor, rotation: () -> Int) {
    motion.start()
    try {
        while (true) {
            delay(150)
            motion.gravity?.let { (x, y) -> glanceAt(lookDownhill(ScreenRotation.turnVector(x, y, rotation()))) }
        }
    } finally {
        motion.stop()
    }
}

/** Held up to read, a phone leans back by about 45°, so that counts as level. */
private fun lookDownhill(gravity: Pair<Float, Float>): Offset =
    Offset((-gravity.first / 5f).coerceIn(-1f, 1f), ((gravity.second - 7f) / 5f).coerceIn(-1f, 1f))

/** Seconds since it started running, at about 30 frames a second to spare the battery. */
@Composable
private fun rememberSeconds(running: Boolean): () -> Float {
    var seconds by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) {
            delay(24)
            seconds = (withFrameNanos { it } - start) / 1_000_000_000f
        }
    }
    return { seconds }
}
