package app.eyeshine.ui.tools

import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.eyeshine.AppContainer
import app.eyeshine.R
import app.eyeshine.explain.FindingText
import app.eyeshine.model.FindingLevel
import app.eyeshine.model.MagneticVerdict
import app.eyeshine.model.Places
import app.eyeshine.model.RadioSnapshot
import app.eyeshine.model.UnplugResult
import app.eyeshine.ui.Page
import app.eyeshine.ui.components.BLINK_MS
import app.eyeshine.ui.components.Badge
import app.eyeshine.ui.components.Button
import app.eyeshine.ui.components.Card
import app.eyeshine.ui.components.Group
import app.eyeshine.ui.components.Heading
import app.eyeshine.ui.components.Icon
import app.eyeshine.ui.components.ListRow
import app.eyeshine.ui.components.Muted
import app.eyeshine.ui.components.Progress
import app.eyeshine.ui.components.SectionLabel
import app.eyeshine.ui.components.Separator
import app.eyeshine.ui.components.Steps
import app.eyeshine.ui.components.TextField
import app.eyeshine.ui.components.Tone
import app.eyeshine.ui.components.Variant
import app.eyeshine.ui.components.rememberBlink
import app.eyeshine.ui.components.rememberReducedMotion
import app.eyeshine.ui.room.RoomUi
import app.eyeshine.ui.room.RoomViewModel
import app.eyeshine.ui.room.UNPLUG_WAIT_MIN_MS
import app.eyeshine.ui.room.UNPLUG_WAIT_MS
import app.eyeshine.ui.room.UnplugPhase
import app.eyeshine.ui.shared.formatCountdown
import app.eyeshine.ui.shared.rememberNow
import app.eyeshine.ui.shared.secondsLeft
import app.eyeshine.ui.theme.Tokens
import com.composeunstyled.Text

@Composable
fun UnplugTool(room: RoomViewModel, container: AppContainer, onBack: () -> Unit) {
    val ui by room.ui.collectAsState()
    Page(null, onBack = onBack, tone = Tokens.colors.calm, lead = { Stages(ui.unplug.phase, Modifier.weight(1f)) }) {
        when (ui.unplug.phase) {
            UnplugPhase.CHOOSE -> Choose(room, ui)
            UnplugPhase.SAVING, UnplugPhase.SCANNING -> Listening(ui)
            UnplugPhase.READY -> Ready(room, ui, container)
            UnplugPhase.WAITING -> Waiting(room, ui)
            UnplugPhase.RESULT -> Result(room, ui, container, onBack)
        }
    }
}

@Composable
private fun Stages(phase: UnplugPhase, modifier: Modifier) {
    val active = when (phase) {
        UnplugPhase.CHOOSE, UnplugPhase.SAVING -> 0
        UnplugPhase.READY -> 1
        UnplugPhase.WAITING -> 2
        UnplugPhase.SCANNING, UnplugPhase.RESULT -> 3
    }
    val labels = listOf(R.string.unplug_s1, R.string.unplug_s2, R.string.unplug_s3, R.string.unplug_s4)
    Steps(active, labels.size, stringResource(labels[active]), modifier)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Choose(room: RoomViewModel, ui: RoomUi) {
    val context = LocalContext.current
    val suspects = remember { Places.plugSuspects(context) }
    val custom = rememberTextFieldState()
    LaunchedEffect(custom) {
        snapshotFlow { custom.text.toString() }.collect { if (it.isNotBlank()) room.unplugChoose(it.take(40)) }
    }
    Heading(stringResource(R.string.unplug_title), style = Tokens.type.display)
    Text(stringResource(R.string.unplug_intro), style = Tokens.type.body)
    SectionLabel(stringResource(R.string.unplug_choose))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        suspects.forEach { s ->
            Button(s, { room.unplugChoose(s) }, variant = if (ui.unplug.objectName == s) Variant.PRIMARY else Variant.SECONDARY, compact = true)
        }
    }
    TextField(custom, stringResource(R.string.unplug_other), stringResource(R.string.unplug_other_hint), Modifier.padding(vertical = 8.dp))
    Button(stringResource(R.string.unplug_save), room::unplugSave, Modifier.fillMaxWidth(), enabled = ui.unplug.objectName.isNotBlank())
    if (ui.unplugResults.isNotEmpty()) Done(ui.unplugResults)
}

private val suspectSpots = listOf(CHARGER, CLOCK, BOARD, TV, LAMP, FAN, ROUTER)

/** The object being tested, as a character. Its eye shuts when it is switched off. */
@Composable
private fun Suspect(name: String, on: Boolean) {
    val context = LocalContext.current
    val spot = suspectSpots.getOrElse(Places.plugSuspects(context).indexOf(name)) { CHARGER }
    val thing = remember(spot) { roomThings.first { it.spot == spot } }
    val blink = rememberBlink(enabled = on && !rememberReducedMotion())
    val lid by animateFloatAsState(if (on) 1f else 0f, tween(BLINK_MS, easing = EaseOut), label = "lid")
    Canvas(Modifier.fillMaxWidth().padding(vertical = 20.dp).height(220.dp).clearAndSetSemantics { }) {
        val unit = minOf(size.width / thing.box.width, size.height / thing.box.height)
        withTransform({
            translate((size.width - thing.box.width * unit) / 2, (size.height - thing.box.height * unit) / 2)
            scale(unit, unit, Offset.Zero)
        }) { thing.draw(this, lid * blink.value) }
    }
}

@Composable
private fun Listening(ui: RoomUi) {
    val now = rememberNow()
    val u = ui.unplug
    Heading(
        stringResource(if (u.phase == UnplugPhase.SAVING) R.string.unplug_saving else R.string.unplug_scanning),
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = Tokens.type.display,
    )
    Suspect(u.objectName, on = u.phase == UnplugPhase.SAVING)
    Progress(null)
    if (u.scanNotBefore > now) Text(stringResource(R.string.unplug_budget, formatCountdown(u.scanNotBefore - now)), style = Tokens.type.small)
}

@Composable
private fun Ready(room: RoomViewModel, ui: RoomUi, container: AppContainer) {
    val context = LocalContext.current
    val u = ui.unplug
    val orders = stringArrayResource(R.array.plug_suspects_off)
    Heading(orders.getOrElse(Places.plugSuspects(context).indexOf(u.objectName)) { stringResource(R.string.unplug_s2) }, style = Tokens.type.display)
    Text(stringResource(R.string.unplug_at_the_wall), style = Tokens.type.body)
    Text(stringResource(R.string.unplug_saved, u.before?.let(::count) ?: 0), style = Tokens.type.small)
    Suspect(u.objectName, on = true)
    MagneticUnplugPanel(room, container)
}

@Composable
private fun Waiting(room: RoomViewModel, ui: RoomUi) {
    val context = LocalContext.current
    val now = rememberNow()
    val u = ui.unplug
    val waited = now - u.waitStartedAt
    Heading(stringResource(R.string.unplug_waiting, secondsLeft(UNPLUG_WAIT_MS - waited)), style = Tokens.type.display)
    Text(stringResource(R.string.unplug_waiting_why), style = Tokens.type.body)
    Suspect(u.objectName, on = false)
    Progress(waited.toFloat() / UNPLUG_WAIT_MS)
    if (u.scanNotBefore > now) Text(stringResource(R.string.unplug_budget, formatCountdown(u.scanNotBefore - now)), style = Tokens.type.small)
    Button(stringResource(R.string.unplug_scan_again), room::unplugScanAgain, Modifier.fillMaxWidth(), enabled = waited >= UNPLUG_WAIT_MIN_MS)
    u.magnetic?.let { PowerCheck(FindingText.magnetic(context, it)) }
}

@Composable
private fun PowerCheck(text: String) = Card(Modifier.fillMaxWidth()) {
    Text(stringResource(R.string.umag_title), style = Tokens.type.bodyStrong)
    Text(text, style = Tokens.type.body)
}

@Composable
private fun Result(room: RoomViewModel, ui: RoomUi, container: AppContainer, onBack: () -> Unit) {
    val context = LocalContext.current
    val u = ui.unplug
    val r = u.result ?: return
    val finding = remember(r) { container.rules.unplugFinding(r) }
    val flagged = finding.level == FindingLevel.LOOK_CLOSER
    Heading(FindingText.title(context, finding))
    Card(Modifier.fillMaxWidth()) {
        if (flagged) Badge(stringResource(R.string.level_look_here), Tone.DANGER)
        Text(FindingText.fixedExplanation(context, finding), style = Tokens.type.body, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
    r.magnetic?.let { PowerCheck(FindingText.magnetic(context, it)) }
    Changes(r)
    if (!r.comparedWifi && !r.comparedBle && !r.comparedLan) {
        val why = listOfNotNull(u.after?.wifiStatus?.reason, u.after?.bleStatus?.reason).firstOrNull()?.let { FindingText.reason(context, it) }.orEmpty()
        Muted(stringResource(R.string.unplug_not_compared, why))
    }
    Button(stringResource(R.string.action_done), {
        room.unplugReset()
        onBack()
    }, Modifier.fillMaxWidth().padding(top = 8.dp))
    Button(stringResource(R.string.unplug_another), room::unplugReset, Modifier.fillMaxWidth(), variant = Variant.SECONDARY)
}

@Composable
private fun Changes(r: UnplugResult) {
    if (r.vanished.isEmpty() && r.weaker.isEmpty()) return
    SectionLabel(stringResource(R.string.unplug_changes))
    Group {
        r.vanished.forEachIndexed { i, d ->
            if (i > 0) Separator()
            ListRow(title = d.label, icon = Icon.CLOSE, iconTint = Tokens.colors.alarm, trailing = { Badge(stringResource(R.string.unplug_gone), Tone.DANGER) })
        }
        r.weaker.forEachIndexed { i, d ->
            if (i > 0 || r.vanished.isNotEmpty()) Separator()
            ListRow(title = d.label, icon = Icon.WIFI, trailing = { Badge(stringResource(R.string.unplug_weaker), Tone.WARN) })
        }
    }
}

@Composable
private fun Done(results: List<UnplugResult>) {
    SectionLabel(stringResource(R.string.unplug_tested))
    Group {
        results.forEachIndexed { i, r ->
            if (i > 0) Separator()
            val gone = r.vanished.isNotEmpty() || r.magnetic?.verdict == MagneticVerdict.CHANGED
            ListRow(
                title = r.objectName,
                icon = Icon.PLUG,
                iconTint = if (gone) Tokens.colors.alarm else Tokens.colors.foreground,
                trailing = { Badge(stringResource(if (gone) R.string.level_look_here else R.string.check_done_none), if (gone) Tone.DANGER else Tone.DONE) },
            )
        }
    }
}

private fun count(s: RadioSnapshot) = s.wifi.size + s.ble.size + s.lan.size
