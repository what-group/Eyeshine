package app.eyeshine.ui.capabilities

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.eyeshine.AppContainer
import app.eyeshine.R
import app.eyeshine.ui.components.Gap
import app.eyeshine.ui.components.Headline
import app.eyeshine.ui.components.Label
import app.eyeshine.ui.components.Page
import app.eyeshine.ui.components.Panel
import app.eyeshine.ui.components.PrimaryButton
import app.eyeshine.ui.components.Tag
import app.eyeshine.ui.components.Tone
import app.eyeshine.ui.theme.Es
import app.eyeshine.ui.theme.EsType

/** "Runs on most phones, does more on better ones." */
@Composable
fun CapabilitiesScreen(container: AppContainer, onContinue: () -> Unit) {
    val caps = remember { container.capabilities() }
    val hasModel = remember { container.explainer.modelFile() != null }
    Page {
        Headline(stringResource(R.string.caps_title))
        Gap(6.dp)
        Text(stringResource(R.string.caps_intro), style = EsType.BodyDim)
        Gap(4.dp)
        Text(stringResource(R.string.caps_phone, caps.model, caps.release, caps.ramGb), style = EsType.Mono)
        Gap(18.dp)

        Label(stringResource(R.string.caps_every))
        Gap(8.dp)
        CapRow(stringResource(R.string.caps_wifi_bt), stringResource(R.string.caps_wifi_bt_desc), caps.wifi && caps.ble, extra = false)
        CapRow(stringResource(R.string.caps_camera), stringResource(R.string.caps_camera_desc), caps.rearCamera && caps.torch, extra = false)
        CapRow(stringResource(R.string.caps_light), stringResource(R.string.caps_light_desc), caps.lightSensor, extra = false)
        CapRow(stringResource(R.string.caps_accel), stringResource(R.string.caps_accel_desc), caps.accelerometer, extra = false)

        Gap(18.dp)
        Label(stringResource(R.string.caps_extras), color = Es.Yellow)
        Gap(8.dp)
        CapRow(
            stringResource(R.string.caps_llm),
            stringResource(R.string.caps_llm_desc),
            caps.languageModelCapable && hasModel,
            extra = true,
            note = if (caps.languageModelCapable && !hasModel) stringResource(R.string.caps_needs_model) else null,
        )
        CapRow(stringResource(R.string.caps_manual), stringResource(R.string.caps_manual_desc) + " (${caps.hardwareLevel})", caps.manualCameraControl, extra = true)
        CapRow(stringResource(R.string.caps_gyro), stringResource(R.string.caps_gyro_desc), caps.directionMap, extra = true)
        CapRow(stringResource(R.string.caps_tele), stringResource(R.string.caps_tele_desc), caps.telephoto || caps.strongVibration, extra = true)
        Gap(24.dp)
        PrimaryButton(stringResource(R.string.action_continue), onContinue, Modifier.fillMaxWidth())
    }
}

@Composable
private fun CapRow(title: String, desc: String, on: Boolean, extra: Boolean, note: String? = null) {
    Panel(Modifier.fillMaxWidth().padding(vertical = 4.dp), highlight = extra && on, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Label(title, color = if (extra) Es.Yellow else Es.Text)
                Gap(4.dp)
                Text(desc, style = EsType.Small)
            }
            when {
                note != null -> Tag(note, Tone.NOTE)
                on -> Tag(stringResource(R.string.caps_on), Tone.FLAG)
                else -> Tag(stringResource(R.string.caps_off), Tone.PLAIN)
            }
        }
    }
}
