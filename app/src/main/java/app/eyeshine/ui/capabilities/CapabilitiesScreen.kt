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
import app.eyeshine.ui.sweep.zoomText
import app.eyeshine.ui.theme.Es
import app.eyeshine.ui.theme.EsType
import java.util.Locale
import kotlin.math.roundToInt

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
        val pro = listOfNotNull(
            stringResource(R.string.caps_pro_exposure).takeIf { caps.manualCameraControl },
            stringResource(R.string.caps_pro_noise).takeIf { caps.noiseReductionOff },
        )
        CapRow(
            stringResource(R.string.caps_manual),
            stringResource(R.string.caps_manual_desc) + " (${caps.hardwareLevel})",
            caps.proCamera,
            extra = true,
            detail = pro.joinToString(" · ").ifBlank { null },
        )
        CapRow(stringResource(R.string.caps_gyro), stringResource(R.string.caps_gyro_desc), caps.directionMap, extra = true)
        CapRow(stringResource(R.string.caps_compass), stringResource(R.string.caps_compass_desc), caps.magnetometer, extra = true)
        val tele = caps.teleRatio
        CapRow(
            stringResource(R.string.caps_tele),
            if (tele != null) stringResource(R.string.caps_tele_on, zoomText(tele)) else stringResource(R.string.caps_tele_off),
            caps.telephoto,
            extra = true,
        )
        CapRow(stringResource(R.string.caps_vibration), stringResource(R.string.caps_vibration_desc), caps.strongVibration, extra = true)
        CapRow(
            stringResource(R.string.caps_photo),
            if (caps.photoMegapixels > 0f) {
                stringResource(R.string.caps_photo_desc, megapixels(caps.photoMegapixels))
            } else {
                stringResource(R.string.caps_photo_unknown)
            },
            caps.rearCamera,
            extra = true,
        )
        Gap(24.dp)
        PrimaryButton(stringResource(R.string.action_continue), onContinue, Modifier.fillMaxWidth())
    }
}

/** "12.5", "50". */
private fun megapixels(mp: Float): String =
    if (mp >= 10f) mp.roundToInt().toString() else String.format(Locale.US, "%.1f", mp)

@Composable
private fun CapRow(title: String, desc: String, on: Boolean, extra: Boolean, note: String? = null, detail: String? = null) {
    Panel(Modifier.fillMaxWidth().padding(vertical = 4.dp), highlight = extra && on, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Label(title, color = if (extra) Es.Yellow else Es.Text)
                Gap(4.dp)
                Text(desc, style = EsType.Small)
                if (detail != null) Text(detail, style = EsType.Mono)
            }
            when {
                note != null -> Tag(note, Tone.NOTE)
                on -> Tag(stringResource(R.string.caps_on), Tone.FLAG)
                else -> Tag(stringResource(R.string.caps_off), Tone.PLAIN)
            }
        }
    }
}
