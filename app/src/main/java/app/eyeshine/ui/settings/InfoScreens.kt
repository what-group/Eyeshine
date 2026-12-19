package app.eyeshine.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.eyeshine.AppContainer
import app.eyeshine.R
import app.eyeshine.capability.Perms
import app.eyeshine.ui.Page
import app.eyeshine.ui.camera.zoomText
import app.eyeshine.ui.components.Badge
import app.eyeshine.ui.components.Button
import app.eyeshine.ui.components.Group
import app.eyeshine.ui.components.Icon
import app.eyeshine.ui.components.ListRow
import app.eyeshine.ui.components.Muted
import app.eyeshine.ui.components.SectionLabel
import app.eyeshine.ui.components.Separator
import app.eyeshine.ui.components.Tone
import app.eyeshine.ui.components.Variant
import app.eyeshine.ui.scan.scanPermissions
import app.eyeshine.ui.shared.openAppSettings
import app.eyeshine.ui.theme.Tokens

private data class Feature(val icon: Icon, val title: Int, val desc: String, val on: Boolean)

@Composable
fun CapabilitiesScreen(container: AppContainer, onBack: () -> Unit) {
    val caps = remember { container.capabilities() }
    val tele = caps.teleRatio
    val features = listOf(
        Feature(Icon.WIFI, R.string.caps_wifi_bt, stringResource(R.string.caps_wifi_bt_desc), caps.wifi && caps.ble),
        Feature(Icon.LENS, R.string.caps_camera, stringResource(R.string.caps_camera_desc), caps.rearCamera && caps.torch),
        Feature(Icon.MOON, R.string.caps_light, stringResource(R.string.caps_light_desc), caps.lightSensor),
        Feature(Icon.SCAN, R.string.caps_gyro, stringResource(R.string.caps_gyro_desc), caps.directionMap),
        Feature(Icon.MAGNET, R.string.caps_compass, stringResource(R.string.caps_compass_desc), caps.magnetometer),
        Feature(Icon.ZOOM, R.string.caps_tele, if (tele != null) stringResource(R.string.caps_tele_on, zoomText(tele)) else stringResource(R.string.caps_tele_off), caps.telephoto),
        Feature(Icon.CAMERA, R.string.caps_manual, stringResource(R.string.caps_manual_desc), caps.proCamera),
        Feature(Icon.PHONE, R.string.caps_vibration, stringResource(R.string.caps_vibration_desc), caps.strongVibration),
        Feature(Icon.SPARK, R.string.caps_llm, stringResource(R.string.caps_llm_desc), caps.languageModelCapable),
    )
    Page(stringResource(R.string.settings_phone), onBack = onBack) {
        Muted(stringResource(R.string.caps_intro), style = Tokens.type.body)
        Muted(stringResource(R.string.caps_phone, caps.model, caps.release, caps.ramGb), style = Tokens.type.caption)
        Group {
            features.forEachIndexed { i, f ->
                if (i > 0) Separator()
                ListRow(title = stringResource(f.title), subtitle = f.desc, icon = f.icon, trailing = {
                    Badge(stringResource(if (f.on) R.string.caps_on else R.string.caps_off), if (f.on) Tone.DONE else Tone.NEUTRAL)
                })
            }
        }
    }
}

private data class Permission(val icon: Icon, val title: Int, val desc: Int, val granted: Boolean)

@Composable
fun PermissionsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        refresh++
        onPauseOrDispose { }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh++ }
    val perms = remember(refresh) {
        listOfNotNull(
            Permission(Icon.WIFI, R.string.perm_location, R.string.perm_location_used, Perms.fineLocation(context)),
            Permission(Icon.BLUETOOTH, R.string.perm_nearby, R.string.perm_nearby_used, Perms.bleScan(context)),
            Permission(Icon.CAMERA, R.string.perm_camera, R.string.perm_camera_used, Perms.camera(context)),
            Permission(Icon.MIC, R.string.perm_mic, R.string.perm_mic_used, Perms.mic(context)),
            Permission(Icon.NETWORK, R.string.perm_local, R.string.perm_local_used, Perms.localNetwork(context)).takeIf { Perms.localNetworkApplies },
        )
    }
    Page(stringResource(R.string.settings_permissions), onBack = onBack) {
        Muted(stringResource(R.string.perm_intro), style = Tokens.type.body)
        Group {
            perms.forEachIndexed { i, p ->
                if (i > 0) Separator()
                ListRow(title = stringResource(p.title), subtitle = stringResource(p.desc), icon = p.icon, trailing = {
                    Badge(stringResource(if (p.granted) R.string.perm_granted else R.string.perm_not_allowed), if (p.granted) Tone.DONE else Tone.WARN)
                })
            }
        }
        if (!Perms.locationServicesOn(context)) {
            Muted(stringResource(R.string.perm_location_off), style = Tokens.type.body)
            Button(stringResource(R.string.perm_location_settings), { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }, Modifier.fillMaxWidth(), variant = Variant.SECONDARY)
        }
        if (perms.any { !it.granted }) {
            Button(stringResource(R.string.perm_allow), {
                launcher.launch((scanPermissions() + android.Manifest.permission.CAMERA + android.Manifest.permission.RECORD_AUDIO).distinct().toTypedArray())
            }, Modifier.fillMaxWidth())
            Button(stringResource(R.string.perm_app_settings), { openAppSettings(context) }, Modifier.fillMaxWidth(), variant = Variant.SECONDARY)
        }
        Muted(stringResource(R.string.perm_footer))
    }
}

@Composable
fun LimitsScreen(onBack: () -> Unit) {
    Page(stringResource(R.string.settings_limits), onBack = onBack) {
        Muted(stringResource(R.string.limits_intro), style = Tokens.type.body)
        SectionLabel(stringResource(R.string.limits_can_find))
        Group {
            listOf(
                R.string.limits_can_find_1, R.string.limits_can_find_2, R.string.limits_can_find_3, R.string.limits_can_find_4,
                R.string.limits_can_find_5, R.string.limits_can_find_6, R.string.limits_can_find_7, R.string.limits_can_find_8,
            ).forEachIndexed { i, res ->
                if (i > 0) Separator()
                ListRow(title = stringResource(res), icon = Icon.CHECK, iconTint = Tokens.colors.leaf)
            }
        }
        SectionLabel(stringResource(R.string.limits_cant_find))
        Group {
            listOf(
                R.string.limits_cant_find_1, R.string.limits_cant_find_2, R.string.limits_cant_find_3,
                R.string.limits_cant_find_4, R.string.limits_cant_find_5,
            ).forEachIndexed { i, res ->
                if (i > 0) Separator()
                ListRow(title = stringResource(res), icon = Icon.CLOSE, iconTint = Tokens.colors.mutedForeground)
            }
        }
    }
}
