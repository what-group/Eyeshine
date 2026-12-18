package app.eyeshine.ui.tools

import android.hardware.SensorManager
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.eyeshine.AppContainer
import app.eyeshine.R
import app.eyeshine.explain.FindingText
import app.eyeshine.model.MagWindow
import app.eyeshine.model.MagneticLevel
import app.eyeshine.model.Places
import app.eyeshine.sensors.Beeper
import app.eyeshine.sensors.MagnetometerMonitor
import app.eyeshine.sensors.MotionMonitor
import app.eyeshine.sensors.OrientationMonitor
import app.eyeshine.ui.Page
import app.eyeshine.ui.components.Badge
import app.eyeshine.ui.components.Button
import app.eyeshine.ui.components.Card
import app.eyeshine.ui.components.CheckRow
import app.eyeshine.ui.components.Group
import app.eyeshine.ui.components.Heading
import app.eyeshine.ui.components.Icon
import app.eyeshine.ui.components.ListRow
import app.eyeshine.ui.components.Muted
import app.eyeshine.ui.components.Progress
import app.eyeshine.ui.components.SectionLabel
import app.eyeshine.ui.components.Separator
import app.eyeshine.ui.components.TextField
import app.eyeshine.ui.components.Tone
import app.eyeshine.ui.components.Variant
import app.eyeshine.ui.room.RoomViewModel
import app.eyeshine.ui.shared.rememberNow
import app.eyeshine.ui.shared.secondsLeft
import app.eyeshine.ui.theme.Tokens
import com.composeunstyled.Text
import kotlin.math.abs
import kotlin.math.max
import kotlinx.coroutines.delay

private const val MEASURE_MS = 3_000L
private const val SWITCH_MS = 8_000L

private enum class ScanState { CHOOSE, BASELINE, SCANNING }

@Composable
private fun KeepScreenOn(on: Boolean) {
    val activity = LocalActivity.current
    DisposableEffect(on) {
        val window = activity?.window
        if (on) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { if (on) window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
}

@Composable
fun MagnetTool(room: RoomViewModel, container: AppContainer, onBack: () -> Unit) {
    val caps = remember { container.capabilities() }
    Page(stringResource(R.string.tool_magnet), onBack = onBack) {
        if (!caps.magnetometer) {
            Card(Modifier.fillMaxWidth()) { Text(stringResource(R.string.mag_no_sensor), style = Tokens.type.body) }
            return@Page
        }
        MagnetScan(room, container)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MagnetScan(room: RoomViewModel, container: AppContainer) {
    val context = LocalContext.current
    val ui by room.ui.collectAsState()
    val spots = remember { Places.spots(context) }
    var objectName by rememberSaveable { mutableStateOf("") }
    val custom = rememberTextFieldState()
    var state by remember { mutableStateOf(ScanState.CHOOSE) }
    var baseline by remember { mutableStateOf<Float?>(null) }
    var delta by remember { mutableFloatStateOf(0f) }
    var peak by remember { mutableFloatStateOf(0f) }
    val trace = remember { mutableStateListOf<Float>() }
    val mag = remember { MagnetometerMonitor(context) }
    val accuracy by mag.accuracy.collectAsState()

    DisposableEffect(Unit) {
        mag.start()
        onDispose { mag.stop() }
    }
    KeepScreenOn(state != ScanState.CHOOSE)
    LaunchedEffect(custom) { snapshotFlow { custom.text.toString().trim() }.collect { if (it.isNotEmpty()) objectName = it.take(40) } }

    LaunchedEffect(state) {
        when (state) {
            ScanState.BASELINE -> {
                delay(400)
                mag.beginWindow()
                delay(2_000)
                val w = mag.endWindow()
                baseline = if (w.samples > 0) w.strength else mag.strength.value
                peak = 0f
                delta = 0f
                trace.clear()
                container.beeper.beep()
                state = ScanState.SCANNING
            }
            ScanState.SCANNING -> while (true) {
                val s = mag.strength.value
                val b = baseline
                if (s != null && b != null) {
                    delta = s - b
                    peak = max(peak, abs(delta))
                    trace.add(delta)
                    if (trace.size > 120) trace.removeAt(0)
                }
                delay(80)
            }
            ScanState.CHOOSE -> Unit
        }
    }

    LaunchedEffect(state) {
        if (state != ScanState.SCANNING) return@LaunchedEffect
        while (true) {
            val interval = Beeper.intervalMs(abs(delta))
            if (interval == null) {
                delay(120)
            } else {
                container.beeper.click()
                delay(interval)
            }
        }
    }

    when (state) {
        ScanState.CHOOSE -> {
            Heading(stringResource(R.string.mag_title))
            Muted(stringResource(R.string.mag_intro), style = Tokens.type.body)
            SectionLabel(stringResource(R.string.mag_choose))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                spots.forEach { s -> Button(s, { objectName = s }, variant = if (objectName == s) Variant.PRIMARY else Variant.SECONDARY) }
            }
            TextField(custom, stringResource(R.string.unplug_other), stringResource(R.string.mag_other_hint))
            Button(stringResource(R.string.mag_start), { state = ScanState.BASELINE }, Modifier.fillMaxWidth(), enabled = objectName.isNotBlank(), big = true)
        }
        ScanState.BASELINE -> Card(Modifier.fillMaxWidth(), accent = Tokens.colors.glow) {
            Heading(stringResource(R.string.mag_baseline), style = Tokens.type.heading)
            Progress(null)
        }
        ScanState.SCANNING -> {
            val level = container.rules.magneticLevel(abs(delta))
            Meter(objectName, delta, level, trace)
            if (accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW) Muted(stringResource(R.string.mag_calibrate))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(stringResource(R.string.action_cancel), { state = ScanState.CHOOSE }, Modifier.weight(1f), variant = Variant.OUTLINE)
                Button(stringResource(R.string.mag_done_object), {
                    room.addMagneticScan(objectName, peak)
                    container.beeper.done()
                    state = ScanState.CHOOSE
                    objectName = ""
                    custom.edit { replace(0, length, "") }
                }, Modifier.weight(1f))
            }
        }
    }

    val scans = ui.checks.magneticScans
    if (scans.isNotEmpty() && state == ScanState.CHOOSE) {
        SectionLabel(stringResource(R.string.mag_scanned))
        Group {
            scans.asReversed().forEachIndexed { i, s ->
                if (i > 0) Separator()
                ListRow(
                    title = s.objectName,
                    icon = Icon.MAGNET,
                    trailing = { Badge(FindingText.magneticLevel(context, s.level), if (s.level == MagneticLevel.STRONG) Tone.DANGER else Tone.NEUTRAL) },
                )
            }
        }
    }
}

@Composable
private fun Meter(objectName: String, delta: Float, level: MagneticLevel, trace: List<Float>) {
    val context = LocalContext.current
    val c = Tokens.colors
    val color = when (level) {
        MagneticLevel.STRONG -> c.destructive
        MagneticLevel.SOME -> c.warning
        MagneticLevel.LITTLE -> c.foreground
    }
    Card(Modifier.fillMaxWidth(), accent = if (level == MagneticLevel.STRONG) color else null) {
        Muted(objectName)
        Text(FindingText.magneticLevel(context, level), style = Tokens.type.title, color = color, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        LevelBar(abs(delta), color)
        Sparkline(trace, color)
        Muted(stringResource(R.string.mag_move))
    }
}

@Composable
private fun LevelBar(change: Float, color: Color) {
    Progress((change / 40f).coerceIn(0f, 1f), color = color)
}

@Composable
private fun Sparkline(values: List<Float>, color: Color) {
    val line = Tokens.colors.border
    Canvas(Modifier.fillMaxWidth().height(64.dp)) {
        val mid = size.height / 2
        drawLine(line, Offset(0f, mid), Offset(size.width, mid), 1.dp.toPx())
        if (values.size < 2) return@Canvas
        val range = max(20f, values.maxOf { abs(it) })
        val step = size.width / 119f
        var prev: Offset? = null
        values.forEachIndexed { i, v ->
            val p = Offset(i * step, mid - (v / range) * (mid - 2.dp.toPx()))
            prev?.let { drawLine(color, it, p, 2.dp.toPx()) }
            prev = p
        }
    }
}

private enum class MagRun { IDLE, SETTLE, BEFORE, SWITCH, SETTLE_AFTER, AFTER }

@Composable
fun MagneticUnplugPanel(room: RoomViewModel, container: AppContainer) {
    val context = LocalContext.current
    val caps = remember { container.capabilities() }
    if (!caps.magnetometer) {
        Button(stringResource(R.string.unplug_unplugged), room::unplugUnplugged, Modifier.fillMaxWidth(), big = true)
        return
    }
    var idle by rememberSaveable { mutableStateOf(false) }
    var run by remember { mutableStateOf(MagRun.IDLE) }
    var runId by remember { mutableIntStateOf(0) }
    var switched by remember { mutableStateOf(false) }
    var phaseEnds by remember { mutableLongStateOf(0L) }
    var phaseMs by remember { mutableLongStateOf(1L) }
    val now = rememberNow(100)
    val mag = remember { MagnetometerMonitor(context) }
    val orientation = remember { OrientationMonitor(context, useCompass = false) }
    val motion = remember { MotionMonitor(context) }
    val switchPrompt = stringResource(R.string.umag_speak_switch)

    DisposableEffect(Unit) {
        mag.start()
        orientation.start()
        motion.start()
        onDispose {
            mag.stop()
            orientation.stop()
            motion.stop()
        }
    }
    KeepScreenOn(true)

    suspend fun measure(ms: Long): MagWindow {
        mag.beginWindow()
        var maxTurn = 0f
        val g = FloatArray(3)
        var gn = 0
        val end = SystemClock.elapsedRealtime() + ms
        while (SystemClock.elapsedRealtime() < end) {
            maxTurn = max(maxTurn, motion.angularSpeedDps)
            motion.gravity?.let {
                g[0] += it[0]
                g[1] += it[1]
                g[2] += it[2]
                gn++
            }
            delay(50)
        }
        val s = mag.endWindow()
        return MagWindow(
            field = s.field,
            strength = s.strength,
            samples = s.samples,
            raw = s.raw,
            bias = s.bias,
            rotation = orientation.rotation()?.copyOf(),
            gravity = if (gn > 0) floatArrayOf(g[0] / gn, g[1] / gn, g[2] / gn) else null,
            maxTurnDps = maxTurn,
        )
    }

    LaunchedEffect(runId) {
        if (runId == 0) return@LaunchedEffect
        val beeper = container.beeper
        fun phase(p: MagRun, ms: Long) {
            run = p
            phaseMs = ms
            phaseEnds = SystemClock.elapsedRealtime() + ms
        }
        phase(MagRun.SETTLE, 2_000)
        delay(2_000)
        beeper.beep()
        delay(300)
        phase(MagRun.BEFORE, MEASURE_MS)
        val before = measure(MEASURE_MS)
        switched = false
        phase(MagRun.SWITCH, SWITCH_MS)
        beeper.twice()
        container.speaker.speak(switchPrompt, interrupt = true)
        while (!switched && SystemClock.elapsedRealtime() < phaseEnds) delay(100)
        val offAt = SystemClock.elapsedRealtime()
        phase(MagRun.SETTLE_AFTER, 1_500)
        delay(1_500)
        beeper.beep()
        delay(300)
        phase(MagRun.AFTER, MEASURE_MS)
        val after = measure(MEASURE_MS)
        beeper.done()
        run = MagRun.IDLE
        room.unplugMagneticDone(container.rules.magneticUnplug(before, after, idle), offAt)
    }

    if (run == MagRun.IDLE) {
        Card(Modifier.fillMaxWidth()) {
            SectionLabel(stringResource(R.string.umag_title))
            Muted(stringResource(R.string.umag_intro), style = Tokens.type.body)
            CheckRow(stringResource(R.string.umag_idle), idle, { idle = !idle })
        }
        Button(stringResource(R.string.umag_start), { runId++ }, Modifier.fillMaxWidth(), big = true, icon = Icon.MAGNET)
        Button(stringResource(R.string.unplug_unplugged), room::unplugUnplugged, Modifier.fillMaxWidth(), variant = Variant.OUTLINE)
        return
    }

    val status = when (run) {
        MagRun.SETTLE, MagRun.SETTLE_AFTER, MagRun.IDLE -> R.string.umag_settle
        MagRun.BEFORE -> R.string.umag_measuring
        MagRun.SWITCH -> R.string.umag_switch
        MagRun.AFTER -> R.string.umag_measuring_again
    }
    val left = (phaseEnds - now).coerceAtLeast(0)
    Card(Modifier.fillMaxWidth(), accent = Tokens.colors.glow) {
        Heading(stringResource(status), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = Tokens.type.heading)
        Text(secondsLeft(left).toString(), style = Tokens.type.display)
        Progress(1f - left.toFloat() / phaseMs)
    }
    if (run == MagRun.SWITCH) Button(stringResource(R.string.umag_switched), { switched = true }, Modifier.fillMaxWidth(), big = true)
}
