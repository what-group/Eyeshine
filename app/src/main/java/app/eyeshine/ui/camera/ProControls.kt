package app.eyeshine.ui.camera

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.eyeshine.R
import app.eyeshine.ui.components.Glyph
import app.eyeshine.ui.components.Icon
import app.eyeshine.ui.theme.DarkPalette
import app.eyeshine.ui.theme.Tokens
import app.eyeshine.vision.CameraAbilities
import app.eyeshine.vision.Dials
import app.eyeshine.vision.Exposure
import app.eyeshine.vision.ManualSettings
import com.composeunstyled.Text
import com.composeunstyled.UnstyledButton
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val Glow = DarkPalette.glow
private val Ink = DarkPalette.onMedia
private val Shade = DarkPalette.media

enum class ProControl { EV, ISO, SHUTTER, FOCUS, ZOOM, APERTURE }

/** The controls this camera has, in the order they're shown. Each phone gets only what it can do. */
fun proControls(a: CameraAbilities): List<ProControl> = buildList {
    if (a.ev) add(ProControl.EV)
    if (a.manualSensor) {
        add(ProControl.ISO)
        add(ProControl.SHUTTER)
    }
    if (a.focus) add(ProControl.FOCUS)
    if (a.zoom) add(ProControl.ZOOM)
    if (a.aperture) add(ProControl.APERTURE)
}

/** Opens the camera controls. Its dot shows that something is set by hand. */
@Composable
fun ProButton(manual: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val label = stringResource(R.string.pro_open)
    UnstyledButton(
        onClick = onClick,
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Shade.copy(alpha = 0.7f))
            .border(1.5.dp, if (manual) Glow else Ink.copy(alpha = 0.6f), CircleShape)
            .semantics { contentDescription = label },
        indication = LocalIndication.current,
        contentAlignment = Alignment.Center,
    ) {
        Text(stringResource(R.string.pro_short), style = Tokens.type.caption.copy(fontWeight = FontWeight.Bold), color = if (manual) Glow else Ink)
    }
}

/**
 * The camera controls over the bottom of the picture: a chip per control showing its value, and
 * a dial for the one picked. Everything starts on Auto, which the app sets for each check; a
 * control turned by hand stays where it was put until its Auto is tapped.
 */
@Composable
fun ProPanel(
    abilities: CameraAbilities,
    manual: ManualSettings,
    live: Exposure?,
    zoomNow: Float,
    onChange: (ManualSettings) -> Unit,
    onTick: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val controls = remember(abilities) { proControls(abilities) }
    var selected by remember(abilities) { mutableStateOf(controls.firstOrNull()) }
    val auto = stringResource(R.string.pro_auto)
    Column(
        modifier.clip(RoundedCornerShape(24.dp)).background(Shade.copy(alpha = 0.8f)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Chip(stringResource(R.string.pro_all), if (manual.allAuto) auto else stringResource(R.string.pro_reset), selected = false, set = !manual.allAuto) {
                    onChange(ManualSettings())
                }
                for (c in controls) {
                    val value = valueOf(c, abilities, manual, live, zoomNow)
                    Chip(stringResource(labelOf(c)), value ?: auto, selected = c == selected, set = value != null && isSet(c, manual)) { selected = c }
                }
            }
            // Always in reach, however many controls the phone has.
            val close = stringResource(R.string.pro_close)
            UnstyledButton(
                onClick = onClose,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Shade.copy(alpha = 0.6f))
                    .border(1.dp, Ink.copy(alpha = 0.35f), CircleShape)
                    .semantics { contentDescription = close },
                indication = LocalIndication.current,
                contentAlignment = Alignment.Center,
            ) {
                Glyph(Icon.CLOSE, size = 20.dp, color = Ink)
            }
        }
        selected?.let { c -> DialFor(c, abilities, manual, live, zoomNow, onChange, onTick) }
    }
}

private fun labelOf(c: ProControl): Int = when (c) {
    ProControl.EV -> R.string.pro_ev
    ProControl.ISO -> R.string.pro_iso
    ProControl.SHUTTER -> R.string.pro_shutter
    ProControl.FOCUS -> R.string.pro_focus
    ProControl.ZOOM -> R.string.pro_zoom
    ProControl.APERTURE -> R.string.pro_aperture
}

private fun isSet(c: ProControl, m: ManualSettings): Boolean = when (c) {
    ProControl.EV -> m.evStep != null
    ProControl.ISO -> m.iso != null
    ProControl.SHUTTER -> m.exposureNs != null
    ProControl.FOCUS -> m.focusDiopters != null
    ProControl.ZOOM -> m.zoom != null
    ProControl.APERTURE -> m.aperture != null
}

/** The value a chip shows: what was set by hand, or what auto is using where the camera says; null reads "Auto". */
private fun valueOf(c: ProControl, a: CameraAbilities, m: ManualSettings, live: Exposure?, zoomNow: Float): String? = when (c) {
    ProControl.EV -> m.evStep?.let { Dials.formatEv(it, a) }
    ProControl.ISO -> (m.iso ?: live?.iso)?.toString()
    ProControl.SHUTTER -> (m.exposureNs ?: live?.timeNs)?.let { Dials.formatShutter(it) }
    ProControl.FOCUS -> m.focusDiopters?.let { Dials.formatFocus(it) }
    ProControl.ZOOM -> Dials.formatZoom(m.zoom ?: zoomNow)
    ProControl.APERTURE -> Dials.formatAperture(m.aperture ?: a.apertures.firstOrNull() ?: 0f)
}

@Composable
private fun DialFor(
    c: ProControl,
    a: CameraAbilities,
    m: ManualSettings,
    live: Exposure?,
    zoomNow: Float,
    onChange: (ManualSettings) -> Unit,
    onTick: () -> Unit,
) {
    when (c) {
        ProControl.EV -> {
            val choices = remember(a) { Dials.ev(a) }
            Dial(choices.map { Dials.formatEv(it, a) }, choices.indexOf(m.evStep ?: 0).coerceAtLeast(0), m.evStep == null, onTick,
                onAuto = { onChange(m.copy(evStep = null)) }) { onChange(m.copy(evStep = choices[it])) }
        }
        ProControl.ISO -> {
            val choices = remember(a) { Dials.iso(a) }
            val now = m.iso ?: live?.iso ?: choices[choices.size / 2]
            Dial(choices.map { it.toString() }, choices.indices.minBy { abs(choices[it] - now) }, m.iso == null, onTick,
                onAuto = { onChange(m.copy(iso = null)) }) { onChange(m.copy(iso = choices[it])) }
        }
        ProControl.SHUTTER -> {
            val choices = remember(a) { Dials.shutter(a) }
            val now = m.exposureNs ?: live?.timeNs ?: choices[choices.size / 2]
            Dial(choices.map { Dials.formatShutter(it) }, choices.indices.minBy { abs(choices[it] - now) }, m.exposureNs == null, onTick,
                onAuto = { onChange(m.copy(exposureNs = null)) }) { onChange(m.copy(exposureNs = choices[it])) }
        }
        ProControl.FOCUS -> {
            val choices = remember(a) { Dials.focus(a) }
            Dial(choices.map { Dials.formatFocus(it) }, Dials.nearest(choices, m.focusDiopters ?: 0f), m.focusDiopters == null, onTick,
                onAuto = { onChange(m.copy(focusDiopters = null)) }) { onChange(m.copy(focusDiopters = choices[it])) }
        }
        ProControl.ZOOM -> {
            val choices = remember(a) { Dials.zoom(a) }
            Dial(choices.map { Dials.formatZoom(it) }, Dials.nearest(choices, m.zoom ?: zoomNow), m.zoom == null, onTick,
                onAuto = { onChange(m.copy(zoom = null)) }) { onChange(m.copy(zoom = choices[it])) }
        }
        ProControl.APERTURE -> {
            val choices = a.apertures
            Dial(choices.map { Dials.formatAperture(it) }, Dials.nearest(choices, m.aperture ?: choices.first()), m.aperture == null, onTick,
                onAuto = { onChange(m.copy(aperture = null)) }) { onChange(m.copy(aperture = choices[it])) }
        }
    }
}

@Composable
private fun Chip(label: String, value: String, selected: Boolean, set: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    UnstyledButton(
        onClick = onClick,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 56.dp)
            .clip(shape)
            .background(if (selected) Glow else Shade.copy(alpha = 0.6f))
            .border(1.dp, if (selected) Glow else Ink.copy(alpha = 0.35f), shape),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        indication = LocalIndication.current,
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = Tokens.type.caption, color = if (selected) Shade else Ink.copy(alpha = 0.8f), textAlign = TextAlign.Center)
            Text(
                value,
                style = Tokens.type.bodyStrong,
                color = when {
                    selected -> Shade
                    set -> Glow
                    else -> Ink
                },
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * A curved dial: ticks along an arc, the chosen value at the top. Drag sideways to turn it, one
 * tick (and one buzz) per step. The A beside it hands the control back to auto.
 */
@Composable
private fun Dial(labels: List<String>, index: Int, auto: Boolean, onTick: () -> Unit, onAuto: () -> Unit, onIndex: (Int) -> Unit) {
    val last = labels.lastIndex.coerceAtLeast(0)
    val current by rememberUpdatedState(index.coerceIn(0, last))
    val pick by rememberUpdatedState(onIndex)
    val tick by rememberUpdatedState(onTick)
    var drag by remember { mutableFloatStateOf(0f) }
    val measurer = rememberTextMeasurer()
    val small = Tokens.type.caption.copy(color = Ink.copy(alpha = 0.75f))
    val autoLabel = stringResource(R.string.pro_auto)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        UnstyledButton(
            onClick = onAuto,
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(if (auto) Glow else Shade.copy(alpha = 0.6f))
                .border(1.dp, Glow, CircleShape)
                .semantics { contentDescription = autoLabel },
            indication = LocalIndication.current,
            contentAlignment = Alignment.Center,
        ) {
            Text("A", style = Tokens.type.bodyStrong, color = if (auto) Shade else Glow)
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (auto) "$autoLabel · ${labels.getOrElse(current) { "" }}" else labels.getOrElse(current) { "" }, style = Tokens.type.bodyStrong, color = if (auto) Ink else Glow)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .semantics {
                        stateDescription = labels.getOrElse(current) { "" }
                        progressBarRangeInfo = ProgressBarRangeInfo(current.toFloat(), 0f..last.toFloat(), (last - 1).coerceAtLeast(0))
                        setProgress { v ->
                            val i = v.roundToInt().coerceIn(0, last)
                            if (i != current) pick(i)
                            true
                        }
                    }
                    .pointerInput(last) {
                        val stepPx = 28.dp.toPx()
                        // Counted here for the whole drag: the screen may not have caught up with the last step yet.
                        var shown = current
                        detectHorizontalDragGestures(
                            onDragStart = {
                                shown = current
                                drag = 0f
                            },
                            onDragEnd = { drag = 0f },
                            onDragCancel = { drag = 0f },
                        ) { change, dx ->
                            change.consume()
                            drag -= dx / stepPx
                            while (drag >= 1f && shown < last) {
                                shown++
                                drag -= 1f
                                pick(shown)
                                tick()
                            }
                            while (drag <= -1f && shown > 0) {
                                shown--
                                drag += 1f
                                pick(shown)
                                tick()
                            }
                            if ((shown == last && drag > 0f) || (shown == 0 && drag < 0f)) drag = 0f
                        }
                    },
            ) {
                Canvas(Modifier.matchParentSize()) {
                    val r = size.width * 1.1f
                    val center = Offset(size.width / 2f, size.height * 0.2f + r)
                    val step = Math.toRadians(5.0).toFloat()
                    val pos = current + drag
                    val labelEvery = (labels.size / 6).coerceAtLeast(1)
                    for (i in labels.indices) {
                        val angle = (i - pos) * step
                        if (abs(angle) > 0.9f) continue
                        val fade = (1f - abs(angle) / 0.9f).coerceIn(0f, 1f)
                        val major = i % labelEvery == 0 || i == last
                        val outer = Offset(center.x + r * sin(angle), center.y - r * cos(angle))
                        val len = if (major) 14.dp.toPx() else 8.dp.toPx()
                        val inner = Offset(center.x + (r - len) * sin(angle), center.y - (r - len) * cos(angle))
                        drawLine(Ink.copy(alpha = 0.25f + 0.65f * fade), outer, inner, strokeWidth = if (major) 2.dp.toPx() else 1.dp.toPx(), cap = StrokeCap.Round)
                        if (major && abs(angle) > step * 0.6f) {
                            val text = measurer.measure(labels[i], small)
                            val at = Offset(center.x + (r - len - 4.dp.toPx()) * sin(angle), center.y - (r - len - 4.dp.toPx()) * cos(angle))
                            drawText(text, topLeft = Offset(at.x - text.size.width / 2f, at.y), alpha = fade)
                        }
                    }
                    // The pointer at the top: the value now chosen.
                    val tip = Offset(size.width / 2f, size.height * 0.2f)
                    val marker = Path().apply {
                        moveTo(tip.x - 7.dp.toPx(), tip.y - 9.dp.toPx())
                        lineTo(tip.x + 7.dp.toPx(), tip.y - 9.dp.toPx())
                        lineTo(tip.x, tip.y + 2.dp.toPx())
                        close()
                    }
                    drawPath(marker, Glow)
                    drawLine(Glow, tip, Offset(tip.x, tip.y + 18.dp.toPx()), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                }
            }
        }
    }
}
