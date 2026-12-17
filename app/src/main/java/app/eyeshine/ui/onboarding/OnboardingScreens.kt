package app.eyeshine.ui.onboarding

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.eyeshine.R
import app.eyeshine.capability.Perms
import app.eyeshine.ui.components.Bullet
import app.eyeshine.ui.components.Divider
import app.eyeshine.ui.components.EyeMark
import app.eyeshine.ui.components.Gap
import app.eyeshine.ui.components.GhostButton
import app.eyeshine.ui.components.Headline
import app.eyeshine.ui.components.Label
import app.eyeshine.ui.components.Page
import app.eyeshine.ui.components.Panel
import app.eyeshine.ui.components.PrimaryButton
import app.eyeshine.ui.components.Tag
import app.eyeshine.ui.components.Tone
import app.eyeshine.ui.theme.Es
import app.eyeshine.ui.theme.EsType

/** First run: the user reads the limits first. */
@Composable
fun BeforeYouStartScreen(onUnderstand: () -> Unit) {
    Page {
        Gap(24.dp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            EyeMark(size = 36.dp)
            Spacer(Modifier.width(12.dp))
            Headline(stringResource(R.string.before_title))
        }
        Gap(20.dp)
        Text(stringResource(R.string.before_body), style = EsType.Title.copy(fontSize = EsType.Headline.fontSize * 0.85f, lineHeight = EsType.Headline.lineHeight))
        Gap(28.dp)
        Label(stringResource(R.string.before_does), color = Es.Yellow)
        Gap(8.dp)
        Bullet(stringResource(R.string.before_does_1))
        Bullet(stringResource(R.string.before_does_2))
        Bullet(stringResource(R.string.before_does_3))
        Gap(22.dp)
        Label(stringResource(R.string.before_never))
        Gap(8.dp)
        Bullet(stringResource(R.string.before_never_1), filled = false)
        Bullet(stringResource(R.string.before_never_2), filled = false)
        Gap(36.dp)
        PrimaryButton(stringResource(R.string.before_understand), onUnderstand, Modifier.fillMaxWidth())
        Gap(8.dp)
        Text(stringResource(R.string.before_next), style = EsType.Mono, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

private enum class PermState { GRANTED, REFUSED, NOT_ASKED, NOT_NEEDED }

@Composable
fun PermissionsScreen(onContinue: () -> Unit) {
    val context = LocalContext.current
    var refresh by rememberSaveable { mutableIntStateOf(0) }
    var asked by rememberSaveable { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        refresh++
        onPauseOrDispose { }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        asked++
        refresh++
    }

    @Suppress("UNUSED_EXPRESSION") refresh
    fun state(granted: Boolean) = when {
        granted -> PermState.GRANTED
        asked > 0 -> PermState.REFUSED
        else -> PermState.NOT_ASKED
    }
    val location = state(Perms.fineLocation(context))
    val nearby = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) state(Perms.bleScan(context)) else location
    val camera = state(Perms.camera(context))
    val local = if (Perms.localNetworkApplies) state(Perms.localNetwork(context)) else PermState.NOT_NEEDED
    val allGranted = listOf(location, nearby, camera, local).all { it == PermState.GRANTED || it == PermState.NOT_NEEDED }

    Page {
        Headline(stringResource(R.string.perm_title))
        Gap(6.dp)
        Text(stringResource(R.string.perm_intro), style = EsType.BodyDim)
        Gap(16.dp)
        Panel(Modifier.fillMaxWidth()) {
            PermRow(stringResource(R.string.perm_location), stringResource(R.string.perm_location_used), stringResource(R.string.perm_location_refused), location)
            Divider()
            PermRow(
                stringResource(R.string.perm_nearby),
                stringResource(R.string.perm_nearby_used) +
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) "\n" + stringResource(R.string.perm_nearby_legacy) else "",
                stringResource(R.string.perm_nearby_refused),
                nearby,
            )
            Divider()
            PermRow(stringResource(R.string.perm_camera), stringResource(R.string.perm_camera_used), stringResource(R.string.perm_camera_refused), camera)
            Divider()
            PermRow(
                stringResource(R.string.perm_local),
                stringResource(R.string.perm_local_used) +
                    if (!Perms.localNetworkApplies) "\n" + stringResource(R.string.perm_local_not_needed) else "",
                stringResource(R.string.perm_local_refused),
                local,
            )
            Divider()
            PermRow(stringResource(R.string.perm_install), stringResource(R.string.perm_install_used), stringResource(R.string.perm_install_refused), PermState.GRANTED)
        }
        Gap(12.dp)
        if (Perms.approximateOnly(context)) {
            Text(stringResource(R.string.perm_approximate), style = EsType.Small.copy(color = Es.Yellow))
            Gap(6.dp)
        }
        if (!Perms.locationServicesOn(context)) {
            Text(stringResource(R.string.perm_location_off), style = EsType.Small.copy(color = Es.Yellow))
            Gap(6.dp)
            GhostButton(stringResource(R.string.perm_location_settings), {
                context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            })
            Gap(6.dp)
        }
        Text(stringResource(R.string.perm_footer), style = EsType.Body)
        Gap(20.dp)
        if (!allGranted) {
            PrimaryButton(stringResource(R.string.perm_allow), { launcher.launch(Perms.allRuntime()) }, Modifier.fillMaxWidth())
            Gap(10.dp)
        }
        if (asked > 0 && !allGranted) {
            GhostButton(stringResource(R.string.perm_app_settings), {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                )
            }, Modifier.fillMaxWidth())
            Gap(10.dp)
        }
        if (allGranted) {
            PrimaryButton(stringResource(R.string.action_continue), onContinue, Modifier.fillMaxWidth())
        } else {
            GhostButton(stringResource(R.string.action_continue), onContinue, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun PermRow(name: String, usedFor: String, ifRefused: String, state: PermState) {
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label(name, color = Es.Text, modifier = Modifier.weight(1f))
            when (state) {
                PermState.GRANTED -> Tag(stringResource(R.string.perm_granted), Tone.PLAIN)
                PermState.REFUSED -> Tag(stringResource(R.string.perm_refused), Tone.NOTE)
                PermState.NOT_ASKED -> Tag(stringResource(R.string.perm_not_asked), Tone.PLAIN)
                PermState.NOT_NEEDED -> Unit
            }
        }
        Text(usedFor, style = EsType.Body)
        Text(stringResource(R.string.perm_if_refused) + ": " + ifRefused, style = EsType.Small)
    }
}
