package app.eyeshine.ui.tools

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.eyeshine.AppContainer
import app.eyeshine.R
import app.eyeshine.model.RadioSnapshot
import app.eyeshine.radio.CameraSignatures
import app.eyeshine.ui.components.Heading
import app.eyeshine.ui.components.Muted
import app.eyeshine.ui.components.Sheet
import app.eyeshine.ui.theme.Tokens
import com.composeunstyled.Text
import kotlin.math.roundToInt

@Composable
fun FinderSheet(container: AppContainer, address: String?, snapshot: RadioSnapshot?, onDismiss: () -> Unit) {
    var last by remember { mutableStateOf(address) }
    LaunchedEffect(address) { if (address != null) last = address }
    val shown = address ?: last
    val device = snapshot?.ble?.firstOrNull { it.address == shown }
    val name = device?.name ?: device?.let { CameraSignatures.brandOf(it.companyIds) } ?: shown.orEmpty()
    Sheet(visible = address != null, onDismiss = onDismiss, title = stringResource(R.string.find_title, name)) {
        Muted(stringResource(R.string.find_intro), style = Tokens.type.body)
        if (address != null) Dial(container, address)
    }
}

@Composable
private fun Dial(container: AppContainer, address: String) {
    var smoothed by remember { mutableStateOf<Float?>(null) }
    var trend by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(address) {
        var previous: Float? = null
        container.bleScanner.track(address).collect { rssi ->
            val s = smoothed?.let { it * 0.7f + rssi * 0.3f } ?: rssi.toFloat()
            smoothed = s
            previous?.let { trend = trend * 0.8f + (s - it) * 0.2f }
            previous = s
            val strength = strengthOf(s)
            if (strength > 0.55f) container.haptics.proximity(strength)
        }
    }
    val s = smoothed
    val strength by animateFloatAsState(s?.let(::strengthOf) ?: 0f, tween(300), label = "strength")
    val c = Tokens.colors
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(220.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(220.dp)) {
                val stroke = 16.dp.toPx()
                val inset = stroke / 2
                val arc = Size(size.width - stroke, size.height - stroke)
                drawArc(c.muted, 135f, 270f, false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round))
                drawArc(if (strength > 0.75f) c.destructive else c.glow, 135f, 270f * strength, false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text((strength * 10).roundToInt().toString(), style = Tokens.type.display)
                Muted(stringResource(R.string.find_out_of_ten))
            }
        }
        Heading(
            stringResource(
                when {
                    s == null -> R.string.find_waiting
                    s >= -50f -> R.string.find_very_close
                    trend > 0.4f -> R.string.find_warmer
                    trend < -0.4f -> R.string.find_colder
                    else -> R.string.find_steady
                },
            ),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = Tokens.type.heading,
        )
    }
}

private fun strengthOf(rssi: Float) = ((rssi + 95f) / 55f).coerceIn(0f, 1f)
