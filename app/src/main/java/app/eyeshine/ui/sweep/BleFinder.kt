package app.eyeshine.ui.sweep

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.eyeshine.AppContainer
import app.eyeshine.R
import app.eyeshine.ui.components.Gap
import app.eyeshine.ui.components.SignalBars
import app.eyeshine.ui.theme.Es
import app.eyeshine.ui.theme.EsType
import kotlin.math.roundToInt

/**
 * "Find it": live Bluetooth signal strength while the user walks around. Tracker apps did
 * best in the UCL study because people could go and find the devices on the list.
 */
@Composable
fun BleFinderDialog(container: AppContainer, address: String, name: String, onClose: () -> Unit) {
    var smoothed by remember { mutableStateOf<Float?>(null) }
    var trend by remember { mutableStateOf(0f) }
    LaunchedEffect(address) {
        var previous: Float? = null
        container.bleScanner.track(address).collect { rssi ->
            val s = smoothed?.let { it * 0.7f + rssi * 0.3f } ?: rssi.toFloat()
            smoothed = s
            previous?.let { trend = trend * 0.8f + (s - it) * 0.2f }
            previous = s
            val strength = ((s + 95f) / 55f).coerceIn(0f, 1f)
            if (strength > 0.55f) container.haptics.proximity(strength)
        }
    }
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Es.Panel2,
        title = { Text(stringResource(R.string.finder_title) + ": " + name, style = EsType.Title) },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.finder_intro), style = EsType.Small)
                Gap(16.dp)
                val s = smoothed
                if (s == null) {
                    Text(stringResource(R.string.finder_waiting), style = EsType.Body)
                } else {
                    Text("${s.roundToInt()} dBm", style = EsType.Display.copy(fontSize = 40.sp, color = Es.Yellow))
                    Gap(6.dp)
                    SignalBars(s.roundToInt(), highlight = true)
                    Gap(10.dp)
                    Text(
                        stringResource(
                            when {
                                s >= -50f -> R.string.finder_very_close
                                trend > 0.4f -> R.string.finder_warmer
                                trend < -0.4f -> R.string.finder_colder
                                else -> R.string.finder_steady
                            },
                        ),
                        style = EsType.Title,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClose) { Text(stringResource(R.string.action_close), color = Es.Yellow) } },
    )
}
