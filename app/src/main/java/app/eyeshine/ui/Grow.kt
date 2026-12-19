package app.eyeshine.ui

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import kotlin.math.hypot
import kotlin.math.max

const val GROW_MS = 350

/** The tool's screen stays on top both ways: it grows over the home screen, and shrinks back off it. */
fun grow(forward: Boolean): ContentTransform =
    (EnterTransition.None togetherWith fadeOut(tween(1, delayMillis = GROW_MS))).apply { targetContentZIndex = if (forward) 1f else 0f }

fun Modifier.growFrom(origin: Offset?, shown: () -> Float): Modifier = if (origin == null) this else drawWithContent {
    val share = shown()
    if (share >= 1f) return@drawWithContent drawContent()
    val circle = Path().apply { addOval(Rect(origin, farthestCorner(origin, size) * share)) }
    clipPath(circle) { this@drawWithContent.drawContent() }
}

private fun farthestCorner(from: Offset, size: Size): Float =
    hypot(max(from.x, size.width - from.x), max(from.y, size.height - from.y))
