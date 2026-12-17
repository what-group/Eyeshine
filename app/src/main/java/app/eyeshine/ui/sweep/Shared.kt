package app.eyeshine.ui.sweep

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import app.eyeshine.R
import app.eyeshine.capability.Perms
import app.eyeshine.data.ExplanationSource
import app.eyeshine.data.StoredFinding
import app.eyeshine.explain.FindingText
import app.eyeshine.model.CheckStatus
import app.eyeshine.model.FindingKind
import app.eyeshine.model.FindingLevel
import app.eyeshine.model.SkipReason
import app.eyeshine.ui.components.Gap
import app.eyeshine.ui.components.GhostButton
import app.eyeshine.ui.components.Panel
import app.eyeshine.ui.components.Tag
import app.eyeshine.ui.components.Tone
import app.eyeshine.ui.theme.Es
import app.eyeshine.ui.theme.EsType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import android.graphics.BitmapFactory
import android.os.SystemClock
import java.io.File

/** elapsedRealtime, ticking, for countdowns. */
@Composable
fun rememberNow(periodMs: Long = 250): Long {
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(periodMs) {
        while (true) {
            now = SystemClock.elapsedRealtime()
            delay(periodMs)
        }
    }
    return now
}

fun formatCountdown(ms: Long): String {
    val s = (ms.coerceAtLeast(0) + 999) / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

/** A status line with a one-tap fix for the usual reasons a check didn't run. */
@Composable
fun StatusLine(label: String, status: CheckStatus, detail: String? = null, onRetry: (() -> Unit)? = null) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { onRetry?.invoke() }
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = EsType.Title, modifier = Modifier.weight(1f))
            val tone = if (status.ran) Tone.PLAIN else Tone.NOTE
            Tag(FindingText.status(context, status.copy(reason = null)), tone)
        }
        val reason = status.reason?.let { FindingText.reason(context, it) }
        val line = listOfNotNull(reason, detail).joinToString(" · ")
        if (line.isNotBlank()) Text(line, style = EsType.Small)
        val fix: Pair<String, () -> Unit>? = when (status.reason) {
            SkipReason.PERMISSION_REFUSED, SkipReason.APPROXIMATE_LOCATION -> stringResource(R.string.fix_permission) to {
                launcher.launch((Perms.locationPermissions() + Perms.blePermissions() + Perms.localNetworkPermissions()).distinct().toTypedArray())
            }
            SkipReason.LOCATION_OFF -> stringResource(R.string.fix_turn_on) to {
                context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            }
            SkipReason.BLUETOOTH_OFF -> stringResource(R.string.fix_turn_on) to {
                context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            }
            SkipReason.WIFI_OFF, SkipReason.NOT_ON_WIFI -> stringResource(R.string.action_open_settings) to {
                context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
            }
            else -> null
        }
        if (fix != null && !status.ran) {
            Gap(6.dp)
            GhostButton(fix.first, fix.second)
        }
    }
}

fun openAppSettings(context: android.content.Context) {
    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
}

/** A finding as a card: title, the facts behind it, and the explanation. */
@Composable
fun FindingCard(
    sf: StoredFinding,
    onSpeak: ((String) -> Unit)? = null,
    onDismiss: ((Boolean) -> Unit)? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val f = sf.finding
    val flag = f.level == FindingLevel.LOOK_CLOSER && !sf.dismissed
    Panel(Modifier.fillMaxWidth().padding(vertical = 5.dp), highlight = flag) {
        Row(verticalAlignment = Alignment.Top) {
            Text(FindingText.title(context, f), style = EsType.Title, modifier = Modifier.weight(1f))
            when {
                sf.dismissed -> Tag(stringResource(R.string.summary_dismissed), Tone.PLAIN)
                flag -> Tag(stringResource(R.string.unplug_flag), Tone.FLAG)
            }
        }
        Gap(6.dp)
        FindingText.reasons(context, f).forEach { Text("• $it", style = EsType.Small) }
        if (f.imagePath != null && (f.kind == FindingKind.IR_POINT || f.kind == FindingKind.LENS_GLINT)) {
            val bitmap by produceState<android.graphics.Bitmap?>(null, f.imagePath) {
                value = withContext(Dispatchers.IO) { runCatching { BitmapFactory.decodeFile(f.imagePath) }.getOrNull() }
            }
            bitmap?.let {
                Gap(8.dp)
                Image(
                    it.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.width(200.dp).height(150.dp).clip(RoundedCornerShape(6.dp)),
                )
            }
        }
        val explanation = sf.explanation ?: FindingText.fixedExplanation(context, f)
        Gap(8.dp)
        Text(explanation, style = EsType.Body)
        if (sf.source == ExplanationSource.LANGUAGE_MODEL) {
            Text(stringResource(R.string.summary_by_model), style = EsType.Mono.copy(color = Es.TextFaint))
        }
        val photo = remember(f.photoPath) { f.photoPath?.let { File(it) }?.takeIf { it.exists() } }
        if (onSpeak != null || onDismiss != null || action != null || photo != null) {
            Gap(8.dp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                action?.invoke()
                if (photo != null) {
                    Text(
                        stringResource(R.string.summary_photo),
                        style = EsType.Small.copy(color = Es.Yellow),
                        modifier = Modifier.padding(end = 18.dp, top = 6.dp, bottom = 6.dp).clickableSimple { openPhoto(context, photo) },
                    )
                }
                if (onSpeak != null) {
                    Text(
                        stringResource(R.string.summary_read_aloud),
                        style = EsType.Small.copy(color = Es.Yellow),
                        modifier = Modifier.padding(end = 18.dp, top = 6.dp, bottom = 6.dp).clickableSimple {
                            onSpeak(FindingText.title(context, f) + ". " + explanation)
                        },
                    )
                }
                if (onDismiss != null && f.level == FindingLevel.LOOK_CLOSER) {
                    Text(
                        stringResource(if (sf.dismissed) R.string.summary_undo else R.string.summary_dismiss),
                        style = EsType.Small,
                        modifier = Modifier.padding(vertical = 6.dp).clickableSimple { onDismiss(!sf.dismissed) },
                    )
                }
            }
        }
    }
}

fun Modifier.clickableSimple(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)

/** Opens a full-resolution evidence photo in the phone's photo viewer. */
private fun openPhoto(context: android.content.Context, file: File) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val view = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "image/jpeg")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(view, null))
    }
}
