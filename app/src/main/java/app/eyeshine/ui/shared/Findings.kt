package app.eyeshine.ui.shared

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import app.eyeshine.R
import app.eyeshine.data.ExplanationSource
import app.eyeshine.data.StoredFinding
import app.eyeshine.explain.FindingText
import app.eyeshine.model.Finding
import app.eyeshine.model.FindingKind
import app.eyeshine.model.FindingLevel
import app.eyeshine.model.ParamKeys
import app.eyeshine.model.Presence
import app.eyeshine.ui.components.Badge
import app.eyeshine.ui.components.Button
import app.eyeshine.ui.components.Card
import app.eyeshine.ui.components.Glyph
import app.eyeshine.ui.components.Heading
import app.eyeshine.ui.components.Icon
import app.eyeshine.ui.components.IconTile
import app.eyeshine.ui.components.Muted
import app.eyeshine.ui.components.SectionLabel
import app.eyeshine.ui.components.Sheet
import app.eyeshine.ui.components.Tone
import app.eyeshine.ui.components.Variant
import app.eyeshine.ui.components.toneColor
import app.eyeshine.ui.theme.Tokens
import com.composeunstyled.Text
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun iconOf(kind: FindingKind): Icon = when (kind) {
    FindingKind.WIFI_HOTSPOT -> Icon.WIFI
    FindingKind.BLE_DEVICE -> Icon.BLUETOOTH
    FindingKind.LAN_DEVICE -> Icon.NETWORK
    FindingKind.IR_POINT -> Icon.MOON
    FindingKind.LENS_GLINT -> Icon.LENS
    FindingKind.UNPLUG_VANISHED, FindingKind.UNPLUG_NOTHING, FindingKind.UNPLUG_MAGNETIC -> Icon.PLUG
    FindingKind.MAGNETIC_OBJECT -> Icon.MAGNET
    FindingKind.TRACKER -> Icon.TRACKER
    FindingKind.MICROPHONE -> Icon.MIC
    FindingKind.ULTRASOUND -> Icon.WAVE
}

/** Findings about things that aren't cameras: their dismiss button says "it's mine", not "not a camera". */
private val notCameraKinds = setOf(FindingKind.TRACKER, FindingKind.MICROPHONE, FindingKind.ULTRASOUND)

/** A finding about one Bluetooth device, which "Find it" can follow. */
fun bluetoothAddress(f: Finding): String? =
    f.params[ParamKeys.ADDRESS]?.takeIf { f.kind == FindingKind.BLE_DEVICE || f.kind == FindingKind.TRACKER || f.kind == FindingKind.MICROPHONE }

fun toneOf(sf: StoredFinding): Tone = when {
    sf.dismissed -> Tone.NEUTRAL
    sf.finding.level == FindingLevel.LOOK_CLOSER -> Tone.DANGER
    else -> Tone.WARN
}

@Composable
private fun iconColor(tone: Tone): Color = if (tone == Tone.NEUTRAL) Tokens.colors.mutedForeground else toneColor(tone)

@Composable
fun levelLabel(sf: StoredFinding): String = stringResource(
    when {
        sf.dismissed -> if (sf.finding.kind in notCameraKinds) R.string.finding_dismissed_known else R.string.finding_dismissed
        sf.finding.level == FindingLevel.LOOK_CLOSER -> R.string.level_look_here
        else -> R.string.level_worth_a_look
    },
)

data class Where(val label: Int, val hint: Int, val tone: Tone)

fun whereOf(f: Finding, presence: Presence?): Where? = when {
    presence == Presence.IN_ROOM -> Where(R.string.presence_in, R.string.hint_in, Tone.DANGER)
    presence == Presence.OUTSIDE -> Where(R.string.presence_out, R.string.hint_out, Tone.NEUTRAL)
    presence == Presence.UNSURE -> Where(R.string.presence_unsure, R.string.hint_unsure, Tone.WARN)
    f.kind == FindingKind.LAN_DEVICE -> Where(R.string.presence_wifi, R.string.hint_wifi, Tone.NEUTRAL)
    f.kind == FindingKind.MICROPHONE && f.params[ParamKeys.IP] != null -> Where(R.string.presence_wifi, R.string.hint_wifi, Tone.NEUTRAL)
    f.kind != FindingKind.WIFI_HOTSPOT && bluetoothAddress(f) == null -> null
    strong(f) -> Where(R.string.presence_close, R.string.hint_close, Tone.WARN)
    else -> Where(R.string.presence_far, R.string.hint_far, Tone.NEUTRAL)
}

private fun strong(f: Finding): Boolean {
    val rssi = f.params[ParamKeys.RSSI]?.toIntOrNull() ?: return false
    val limit = if (f.kind == FindingKind.WIFI_HOTSPOT) -60 else -70
    return rssi >= limit
}

@Composable
fun FindingRow(sf: StoredFinding, presence: Presence?, onClick: () -> Unit) {
    val where = whereOf(sf.finding, presence)
    FindingCard(sf, FindingText.title(LocalContext.current, sf.finding), where?.let { stringResource(it.label) to it.tone }, onClick = onClick)
}

/** Several findings of one sort, which all share a level. It says how many are in the room, so a closed group never hides that. */
@Composable
fun FindingGroupRow(sort: FindingSort, findings: List<StoredFinding>, inRoom: Int, open: Boolean, turn: Float, onToggle: () -> Unit) {
    FindingCard(
        sf = findings.first(),
        title = pluralStringResource(sort.label, findings.size, findings.size),
        place = if (inRoom > 0) pluralStringResource(R.plurals.stepout_in_room, inRoom, inRoom) to Tone.DANGER else null,
        modifier = Modifier.semantics {
            val toggle = { onToggle(); true }
            if (open) collapse(action = toggle) else expand(action = toggle)
        },
        turn = turn,
        onClick = onToggle,
    )
}

@Composable
private fun FindingCard(
    sf: StoredFinding,
    title: String,
    place: Pair<String, Tone>?,
    modifier: Modifier = Modifier,
    turn: Float = 0f,
    onClick: () -> Unit,
) {
    val tone = toneOf(sf)
    Card(modifier.fillMaxWidth(), onClick = onClick, padding = 14.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
            IconTile(iconOf(sf.finding.kind), iconColor(tone))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = Tokens.type.bodyStrong, maxLines = 2)
                BadgeRow(levelLabel(sf), tone, place)
            }
            Glyph(Icon.CHEVRON, size = 18.dp, color = Tokens.colors.mutedForeground, modifier = Modifier.align(Alignment.CenterVertically).rotate(turn))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BadgeRow(level: String, tone: Tone, place: Pair<String, Tone>?) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Badge(level, tone)
        if (place != null) Badge(place.first, place.second)
    }
}

@Composable
fun FindingSheet(
    sf: StoredFinding?,
    presence: Presence?,
    onDismiss: () -> Unit,
    onSpeak: (String) -> Unit,
    onNotCamera: ((Boolean) -> Unit)?,
    onFind: ((String) -> Unit)?,
) {
    var last by remember { mutableStateOf(sf) }
    LaunchedEffect(sf) { if (sf != null) last = sf }
    val shown = sf ?: last
    Sheet(visible = sf != null, onDismiss = onDismiss) {
        if (shown != null) FindingDetail(shown, presence, onSpeak, onNotCamera, onFind)
    }
}

@Composable
private fun FindingDetail(
    sf: StoredFinding,
    presence: Presence?,
    onSpeak: (String) -> Unit,
    onNotCamera: ((Boolean) -> Unit)?,
    onFind: ((String) -> Unit)?,
) {
    val context = LocalContext.current
    val f = sf.finding
    val tone = toneOf(sf)
    val where = whereOf(f, presence)
    val explanation = sf.explanation ?: FindingText.fixedExplanation(context, f)
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        IconTile(iconOf(f.kind), iconColor(tone), size = 48.dp)
        Heading(FindingText.title(context, f), Modifier.weight(1f), style = Tokens.type.label)
    }
    BadgeRow(levelLabel(sf), tone, where?.let { stringResource(it.label) to it.tone })
    if (where != null) Muted(stringResource(where.hint))
    Photo(f)
    SectionLabel(stringResource(R.string.finding_next))
    Text(explanation, style = Tokens.type.body)
    if (sf.source == ExplanationSource.LANGUAGE_MODEL) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Glyph(Icon.SPARK, size = 14.dp, color = Tokens.colors.mutedForeground)
            Muted(stringResource(R.string.finding_by_ai), style = Tokens.type.caption)
        }
    }
    SectionLabel(stringResource(R.string.finding_why))
    FindingText.reasons(context, f).forEach { Muted("• $it", style = Tokens.type.body) }
    FindingActions(sf, explanation, onSpeak, onNotCamera, onFind)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FindingActions(
    sf: StoredFinding,
    explanation: String,
    onSpeak: (String) -> Unit,
    onNotCamera: ((Boolean) -> Unit)?,
    onFind: ((String) -> Unit)?,
) {
    val context = LocalContext.current
    val f = sf.finding
    val address = bluetoothAddress(f)
    val photo = remember(f.photoPath) { f.photoPath?.let(::File)?.takeIf { it.exists() } }
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (address != null && onFind != null) Button(stringResource(R.string.finding_find), { onFind(address) }, icon = Icon.FIND, compact = true)
        Button(stringResource(R.string.finding_read), { onSpeak(FindingText.title(context, f) + ". " + explanation) }, variant = Variant.SECONDARY, icon = Icon.SPEAKER, compact = true)
        if (photo != null) Button(stringResource(R.string.finding_photo), { openPhoto(context, photo) }, variant = Variant.SECONDARY, icon = Icon.CAMERA, compact = true)
        if (onNotCamera != null && f.level == FindingLevel.LOOK_CLOSER) {
            Button(
                stringResource(
                    when {
                        sf.dismissed -> R.string.finding_undo
                        f.kind in notCameraKinds -> R.string.finding_mine
                        else -> R.string.finding_not_camera
                    },
                ),
                { onNotCamera(!sf.dismissed) },
                variant = Variant.SECONDARY,
                compact = true,
            )
        }
    }
}

@Composable
private fun Photo(f: Finding) {
    val path = f.imagePath?.takeIf { f.kind == FindingKind.IR_POINT || f.kind == FindingKind.LENS_GLINT } ?: return
    val bitmap by produceState<Bitmap?>(null, path) {
        value = withContext(Dispatchers.IO) { runCatching { BitmapFactory.decodeFile(path) }.getOrNull() }
    }
    bitmap?.let {
        Image(
            it.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(RoundedCornerShape(Tokens.radius.xl)),
        )
    }
}

private fun openPhoto(context: Context, file: File) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val view = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "image/jpeg")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(view, null))
    }
}
