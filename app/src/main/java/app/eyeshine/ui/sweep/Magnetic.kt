package app.eyeshine.ui.sweep

import android.hardware.SensorManager
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.eyeshine.AppContainer
import app.eyeshine.R
import app.eyeshine.explain.FindingText
import app.eyeshine.model.MagWindow
import app.eyeshine.model.MagneticLevel
import app.eyeshine.model.RoomCatalog
import app.eyeshine.sensors.Beeper
import app.eyeshine.sensors.MagnetometerMonitor
import app.eyeshine.sensors.MotionMonitor
import app.eyeshine.sensors.OrientationMonitor
import app.eyeshine.ui.components.ButtonRow
import app.eyeshine.ui.components.Gap
import app.eyeshine.ui.components.GhostButton
import app.eyeshine.ui.components.Label
import app.eyeshine.ui.components.Panel
import app.eyeshine.ui.components.PrimaryButton
import app.eyeshine.ui.components.Tag
import app.eyeshine.ui.components.Tone
import app.eyeshine.ui.theme.Es
import app.eyeshine.ui.theme.EsType
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

private const val MEASURE_MS = 3_000L
private const val SWITCH_MS = 8_000L

/** "+12.3 µT" */
private fun signedUt(v: Float) = String.format(Locale.getDefault(), "%+.1f µT", v)

private fun ut(v: Float) = String.format(Locale.getDefault(), "%.1f", v)

@Composable
private fun KeepScreenOn(on: Boolean) {
    val activity = LocalActivity.current
    DisposableEffect(on) {
        val window = activity?.window
        if (on) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { if (on) window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
}

private enum class ScanState { CHOOSE, BASELINE, SCANNING }

/**
 * The magnetic scan: a reading in open air first, then the phone moves over an object.
 * A battery, magnet, motor or metal inside makes the reading jump, and the beeping gets
 * faster. Sound, not vibration: the vibration motor's magnet would disturb the compass.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MagneticScanTab(vm: SweepViewModel, ui: SweepUi, container: AppContainer) {
    val context = LocalContext.current
    val caps = remember { container.capabilities() }
    Label(stringResource(R.string.mag_title), color = Es.Yellow)
    Gap(6.dp)
    Text(stringResource(R.string.mag_intro), style = EsType.BodyDim)
    Gap(12.dp)
    if (!caps.magnetometer) {
        Panel(Modifier.fillMaxWidth()) { Text(stringResource(R.string.mag_no_sensor), style = EsType.Body) }
        Gap(16.dp)
        PrimaryButton(stringResource(R.string.unplug_next), { vm.unplugFinish() }, Modifier.fillMaxWidth())
        return
    }

    val spots = remember(ui.room) { ui.room?.let { RoomCatalog.spots(context, it) }.orEmpty() }
    var objectName by rememberSaveable { mutableStateOf("") }
    var custom by rememberSaveable { mutableStateOf("") }
    var state by remember { mutableStateOf(ScanState.CHOOSE) }
    var baseline by remember { mutableStateOf<Float?>(null) }
    var delta by remember { mutableFloatStateOf(0f) }
    var peak by remember { mutableFloatStateOf(0f) }
    val trace = remember { mutableStateListOf<Float>() }
    var sound by remember { mutableStateOf(container.beeper.enabled) }
    val mag = remember { MagnetometerMonitor(context) }
    val field by mag.strength.collectAsState()
    val accuracy by mag.accuracy.collectAsState()

    DisposableEffect(Unit) {
        mag.start()
        onDispose { mag.stop() }
    }
    KeepScreenOn(state != ScanState.CHOOSE)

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
                    val d = s - b
                    delta = d
                    peak = max(peak, abs(d))
                    trace.add(d)
                    if (trace.size > 120) trace.removeAt(0)
                }
                delay(80)
            }
            ScanState.CHOOSE -> Unit
        }
    }

    // Geiger-counter beeping: faster as the reading moves further from open air.
    LaunchedEffect(state, sound) {
        if (state != ScanState.SCANNING || !sound) return@LaunchedEffect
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
            Label(stringResource(R.string.mag_choose))
            Gap(8.dp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                spots.forEach { s ->
                    val selected = objectName == s
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) Es.Yellow else Es.Panel2)
                            .clickableSimple {
                                objectName = s
                                custom = ""
                            }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                    ) { Text(s, style = EsType.Small.copy(color = if (selected) Es.OnYellow else Es.Text)) }
                }
            }
            Gap(10.dp)
            OutlinedTextField(
                value = custom,
                onValueChange = {
                    custom = it.take(40)
                    objectName = custom.trim()
                },
                label = { Text(stringResource(R.string.unplug_other)) },
                placeholder = { Text(stringResource(R.string.unplug_other_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Es.Yellow, unfocusedBorderColor = Es.Line, cursorColor = Es.Yellow, focusedLabelColor = Es.Yellow),
            )
            Gap(10.dp)
            Text(stringResource(R.string.mag_baseline_hint), style = EsType.Small)
            Gap(12.dp)
            PrimaryButton(stringResource(R.string.mag_start), { state = ScanState.BASELINE }, Modifier.fillMaxWidth(), enabled = objectName.isNotBlank())
        }

        ScanState.BASELINE -> {
            Panel(Modifier.fillMaxWidth(), highlight = true) {
                Text(stringResource(R.string.mag_baseline), style = EsType.Title)
                Gap(10.dp)
                LinearProgressIndicator(Modifier.fillMaxWidth().height(4.dp), color = Es.Yellow, trackColor = Es.Panel2)
            }
        }

        ScanState.SCANNING -> {
            val level = container.rules.magneticLevel(abs(delta))
            Panel(Modifier.fillMaxWidth(), highlight = level == MagneticLevel.STRONG) {
                Label(objectName)
                Gap(6.dp)
                Text(signedUt(delta), style = EsType.Display.copy(color = if (level == MagneticLevel.LITTLE) Es.Text else Es.Yellow))
                Text(FindingText.magneticLevel(context, level), style = EsType.Title)
                Gap(4.dp)
                Text(
                    stringResource(R.string.mag_field, ut(field ?: 0f), ut(baseline ?: 0f), ut(peak)),
                    style = EsType.Mono,
                )
                Gap(8.dp)
                Sparkline(trace)
                Gap(8.dp)
                Text(stringResource(R.string.mag_move), style = EsType.Small)
                if (accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW) {
                    Gap(6.dp)
                    Text(stringResource(R.string.mag_calibrate), style = EsType.Small.copy(color = Es.Yellow))
                }
            }
            Gap(12.dp)
            ButtonRow {
                GhostButton(stringResource(if (sound) R.string.mag_sound_off else R.string.mag_sound_on), {
                    sound = !sound
                    container.beeper.enabled = sound
                    container.prefs.soundOn = sound
                })
                GhostButton(stringResource(R.string.action_cancel), { state = ScanState.CHOOSE })
            }
            Gap(10.dp)
            PrimaryButton(stringResource(R.string.mag_done_object, objectName), {
                vm.addMagneticScan(objectName, peak)
                container.beeper.done()
                state = ScanState.CHOOSE
                objectName = ""
                custom = ""
            }, Modifier.fillMaxWidth())
        }
    }

    val scans = ui.checks.magneticScans
    if (scans.isNotEmpty()) {
        Gap(16.dp)
        Label(stringResource(R.string.mag_scanned))
        Gap(6.dp)
        Panel(Modifier.fillMaxWidth(), padding = 12.dp) {
            scans.asReversed().forEach { s ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(s.objectName, style = EsType.Body, modifier = Modifier.weight(1f), maxLines = 1)
                    Text(stringResource(R.string.mag_peak, ut(s.peakUt)), style = EsType.Mono, modifier = Modifier.padding(horizontal = 8.dp))
                    Tag(FindingText.magneticLevel(context, s.level), if (s.level == MagneticLevel.STRONG) Tone.FLAG else Tone.PLAIN)
                }
            }
        }
    }
    if (state == ScanState.CHOOSE) {
        Gap(16.dp)
        GhostButton(stringResource(R.string.unplug_next), { vm.unplugFinish() }, Modifier.fillMaxWidth())
    }
}

/** The last few seconds of the reading, centred on the open-air value. */
@Composable
private fun Sparkline(values: List<Float>) {
    Canvas(Modifier.fillMaxWidth().height(56.dp)) {
        val mid = size.height / 2
        drawLine(Es.Line, Offset(0f, mid), Offset(size.width, mid), 1.dp.toPx())
        if (values.size < 2) return@Canvas
        val range = max(20f, values.maxOf { abs(it) })
        val step = size.width / 119f
        var prev: Offset? = null
        values.forEachIndexed { i, v ->
            val p = Offset(i * step, mid - (v / range) * (mid - 2.dp.toPx()))
            prev?.let { drawLine(Es.Yellow, it, p, 2.dp.toPx()) }
            prev = p
        }
    }
}

private enum class MagRun { IDLE, SETTLE, BEFORE, SWITCH, SETTLE_AFTER, AFTER }

/**
 * The magnetic part of the unplug test, for wired cameras that radio scans can't see. The
 * phone stays still against the object; it reads the field, beeps twice for the user to
 * switch the object off at the wall, and reads again. Current flowing inside the object
 * makes a magnetic field, so a change means it was using power.
 */
@Composable
fun MagneticUnplugPanel(vm: SweepViewModel, container: AppContainer) {
    val context = LocalContext.current
    val caps = remember { container.capabilities() }
    if (!caps.magnetometer) {
        Text(stringResource(R.string.mag_no_sensor), style = EsType.Small)
        Gap(12.dp)
        PrimaryButton(stringResource(R.string.unplug_unplugged), vm::unplugUnplugged, Modifier.fillMaxWidth())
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
    val field by mag.strength.collectAsState()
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
        // Beep, then let the speaker go quiet before measuring: its coil is magnetic too.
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
        vm.unplugMagneticDone(container.rules.magneticUnplug(before, after, idle), offAt)
    }

    if (run == MagRun.IDLE) {
        Panel(Modifier.fillMaxWidth()) {
            Label(stringResource(R.string.umag_title), color = Es.Yellow)
            Gap(4.dp)
            Text(stringResource(R.string.umag_intro), style = EsType.Small)
            Gap(8.dp)
            Row(Modifier.fillMaxWidth().clickableSimple { idle = !idle }, verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = idle,
                    onCheckedChange = { idle = it },
                    colors = CheckboxDefaults.colors(checkedColor = Es.Yellow, checkmarkColor = Es.OnYellow, uncheckedColor = Es.LineStrong),
                )
                Text(stringResource(R.string.umag_idle), style = EsType.Body)
            }
            Gap(4.dp)
            Text(stringResource(R.string.umag_steps), style = EsType.Small)
        }
        Gap(14.dp)
        PrimaryButton(stringResource(R.string.umag_start), { runId++ }, Modifier.fillMaxWidth())
        Gap(10.dp)
        GhostButton(stringResource(R.string.umag_skip), vm::unplugUnplugged, Modifier.fillMaxWidth())
        return
    }

    val status = when (run) {
        MagRun.SETTLE, MagRun.SETTLE_AFTER -> R.string.umag_settle
        MagRun.BEFORE -> R.string.umag_measuring
        MagRun.SWITCH -> R.string.umag_switch
        MagRun.AFTER -> R.string.umag_measuring_again
        MagRun.IDLE -> R.string.umag_settle
    }
    val left = (phaseEnds - now).coerceAtLeast(0)
    Panel(Modifier.fillMaxWidth(), highlight = true) {
        Text(stringResource(status), style = EsType.Title)
        Gap(8.dp)
        Text(((left + 999) / 1000).toString(), style = EsType.Display.copy(color = Es.Yellow))
        Gap(8.dp)
        LinearProgressIndicator(
            progress = { (1f - left.toFloat() / phaseMs).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
            color = Es.Yellow,
            trackColor = Es.Panel2,
            drawStopIndicator = {},
        )
        Gap(8.dp)
        Text(stringResource(R.string.mag_field_now, ut(field ?: 0f)), style = EsType.Mono)
    }
    if (run == MagRun.SWITCH) {
        Gap(14.dp)
        PrimaryButton(stringResource(R.string.umag_switched), { switched = true }, Modifier.fillMaxWidth())
    }
}
