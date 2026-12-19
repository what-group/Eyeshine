package app.eyeshine.ui.tools

import android.Manifest
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.eyeshine.AppContainer
import app.eyeshine.R
import app.eyeshine.capability.Perms
import app.eyeshine.model.UltrasoundTone
import app.eyeshine.sensors.ToneDetector
import app.eyeshine.sensors.UltrasoundListener
import app.eyeshine.ui.Page
import app.eyeshine.ui.components.Button
import app.eyeshine.ui.components.Card
import app.eyeshine.ui.components.Group
import app.eyeshine.ui.components.Heading
import app.eyeshine.ui.components.Icon
import app.eyeshine.ui.components.ListRow
import app.eyeshine.ui.components.Muted
import app.eyeshine.ui.components.SectionLabel
import app.eyeshine.ui.components.Separator
import app.eyeshine.ui.components.Variant
import app.eyeshine.ui.room.RoomViewModel
import app.eyeshine.ui.theme.Tokens
import com.composeunstyled.Text
import java.util.Locale

private enum class ListenState { IDLE, LISTENING, DONE }

private const val SHOW_ABOVE_DB = 12f

@Composable
fun ListenTool(room: RoomViewModel, container: AppContainer, onBack: () -> Unit) {
    val context = LocalContext.current
    val listener = remember { UltrasoundListener(context) }
    var state by remember { mutableStateOf(ListenState.IDLE) }
    var problem by remember { mutableStateOf<Int?>(null) }
    var levels by remember { mutableStateOf(FloatArray(0)) }
    var now by remember { mutableStateOf<String?>(null) }
    val tones = remember { mutableStateListOf<UltrasoundTone>() }
    var detector by remember { mutableStateOf<ToneDetector?>(null) }
    var startedAt by remember { mutableStateOf(0L) }

    fun finish() {
        if (state != ListenState.LISTENING) return
        state = ListenState.DONE
        room.addUltrasound(tones.toList(), ((SystemClock.elapsedRealtime() - startedAt) / 1000).toInt())
        container.beeper.done()
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            problem = null
            state = ListenState.LISTENING
        } else {
            problem = R.string.listen_denied
        }
    }

    KeepAwake(state == ListenState.LISTENING)
    // Leaving the screen saves what was heard, like pressing stop.
    DisposableEffect(Unit) { onDispose { finish() } }

    LaunchedEffect(state) {
        if (state != ListenState.LISTENING) return@LaunchedEffect
        tones.clear()
        startedAt = SystemClock.elapsedRealtime()
        listener.listen().collect { e ->
            when (e) {
                is UltrasoundListener.Event.Started -> detector = e.detector
                is UltrasoundListener.Event.Block -> {
                    levels = e.frame.levels
                    now = e.frame.peakKhz?.takeIf { e.frame.peakAboveDb >= SHOW_ABOVE_DB }?.let { String.format(Locale.ROOT, "%.1f", it) }
                    val d = detector
                    if (d != null && d.confirmed.size != tones.size) {
                        tones.clear()
                        d.confirmed.forEach { t -> tones += UltrasoundTone(t.khz, d.secondsOf(t), t.peakAboveDb, System.currentTimeMillis()) }
                        container.haptics.tick()
                    } else if (d != null) {
                        // Keep the durations growing on screen.
                        d.confirmed.forEachIndexed { i, t -> if (i < tones.size) tones[i] = tones[i].copy(seconds = d.secondsOf(t)) }
                    }
                }
                UltrasoundListener.Event.NoPermission -> {
                    problem = R.string.listen_denied
                    state = ListenState.IDLE
                }
                UltrasoundListener.Event.Failed -> {
                    problem = R.string.listen_failed
                    state = ListenState.IDLE
                }
            }
        }
    }

    Page(null, onBack = onBack, tone = Tokens.colors.signal) {
        Heading(stringResource(R.string.listen_title), style = Tokens.type.display)
        Text(stringResource(R.string.listen_intro), style = Tokens.type.body)
        Text(stringResource(R.string.listen_privacy), style = Tokens.type.small)
        problem?.let { Text(stringResource(it), style = Tokens.type.bodyStrong, color = Tokens.colors.destructive) }
        when (state) {
            ListenState.LISTENING -> {
                Card(Modifier.fillMaxWidth()) {
                    Text(
                        now?.let { stringResource(R.string.listen_now, it) } ?: stringResource(R.string.listen_quiet),
                        style = Tokens.type.heading,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    Bars(levels)
                    Muted(stringResource(R.string.listen_walk), style = Tokens.type.body)
                }
                Button(stringResource(R.string.listen_stop), ::finish, Modifier.fillMaxWidth(), icon = Icon.CHECK)
            }
            ListenState.IDLE, ListenState.DONE -> {
                if (state == ListenState.DONE && tones.isEmpty()) Muted(stringResource(R.string.listen_none), style = Tokens.type.body)
                Button(
                    stringResource(R.string.listen_start),
                    {
                        if (Perms.mic(context)) {
                            problem = null
                            state = ListenState.LISTENING
                        } else {
                            launcher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    Modifier.fillMaxWidth(),
                    icon = Icon.WAVE,
                    variant = if (state == ListenState.DONE) Variant.SECONDARY else Variant.PRIMARY,
                )
            }
        }
        if (tones.isNotEmpty()) {
            SectionLabel(stringResource(R.string.listen_heard))
            Group {
                tones.forEachIndexed { i, t ->
                    if (i > 0) Separator()
                    ListRow(
                        title = stringResource(R.string.listen_tone_row, String.format(Locale.ROOT, "%.1f", t.khz), String.format(Locale.ROOT, "%.0f", t.seconds)),
                        icon = Icon.WAVE,
                        iconTint = Tokens.colors.signal,
                    )
                }
            }
        }
    }
}

/** One bar per slice of 17–21.5 kHz; taller is louder above the background. */
@Composable
private fun Bars(levels: FloatArray) {
    val bar = Tokens.colors.foreground
    val track = Tokens.colors.border
    Canvas(Modifier.fillMaxWidth().height(96.dp)) {
        val n = levels.size.takeIf { it > 0 } ?: return@Canvas
        val gap = 3.dp.toPx()
        val w = (size.width - gap * (n - 1)) / n
        levels.forEachIndexed { i, v ->
            val x = i * (w + gap)
            val h = (v / 48f).coerceIn(0.03f, 1f) * size.height
            drawRoundRect(track, Offset(x, 0f), Size(w, size.height), CornerRadius(w / 2))
            drawRoundRect(bar, Offset(x, size.height - h), Size(w, h), CornerRadius(w / 2))
        }
    }
}

@Composable
private fun KeepAwake(on: Boolean) {
    val activity = LocalActivity.current
    DisposableEffect(on) {
        val window = activity?.window
        if (on) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { if (on) window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
}
