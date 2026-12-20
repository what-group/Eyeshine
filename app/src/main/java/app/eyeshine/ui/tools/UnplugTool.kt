package app.eyeshine.ui.tools

import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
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
import app.eyeshine.model.UnplugResult
import app.eyeshine.ui.LocalWide
import app.eyeshine.ui.Page
import app.eyeshine.ui.components.Actions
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
import app.eyeshine.ui.components.Tone
import app.eyeshine.ui.components.Variant
import app.eyeshine.ui.components.rememberBlink
import app.eyeshine.ui.components.rememberReducedMotion
import app.eyeshine.ui.room.RoomUi
import app.eyeshine.ui.room.RoomViewModel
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
    val scroll = rememberScrollState()
    LaunchedEffect(Unit) { room.unplugStart() }
    LaunchedEffect(ui.unplug.phase) { scroll.scrollTo(0) }
    Page(null, onBack = onBack, tone = Tokens.colors.calm, scroll = scroll, lead = { Stages(ui.unplug.phase, Modifier.weight(1f)) }) {
        when (ui.unplug.phase) {
            UnplugPhase.IDLE, UnplugPhase.SAVING -> Listening(ui, R.string.unplug_saving, on = true)
            UnplugPhase.READY -> Ready(room, ui, container)
            UnplugPhase.WAITING -> Waiting(ui, R.string.unplug_waiting_why, on = false)
            UnplugPhase.SCANNING -> Listening(ui, R.string.unplug_scanning, on = false)
            UnplugPhase.RESULT -> Result(room, ui, container, onBack)
            UnplugPhase.WAITING_ON -> Waiting(ui, R.string.unplug_waiting_on_why, on = true)
            UnplugPhase.SCANNING_ON -> Listening(ui, R.string.unplug_scanning_on, on = true)
        }
    }
}

@Composable
private fun Stages(phase: UnplugPhase, modifier: Modifier) {
    val active = when (phase) {
        UnplugPhase.IDLE, UnplugPhase.SAVING -> 0
        UnplugPhase.READY -> 1
        UnplugPhase.WAITING, UnplugPhase.WAITING_ON -> 2
        UnplugPhase.SCANNING, UnplugPhase.SCANNING_ON, UnplugPhase.RESULT -> 3
    }
    val labels = listOf(R.string.unplug_s1, R.string.unplug_s2, R.string.unplug_s3, R.string.unplug_s4)
    Steps(active, labels.size, stringResource(labels[active]), modifier)
}

private val suspectSpots = listOf(CHARGER, CLOCK, BOARD, TV, LAMP, FAN, ROUTER)

/** The object being tested, as a character. Its eye shuts when it is switched off. */
@Composable
private fun Suspect(name: String, on: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    val spot = suspectSpots.getOrElse(Places.plugSuspects(context).indexOf(name)) { CHARGER }
    val thing = remember(spot) { roomThings.first { it.spot == spot } }
    val blink = rememberBlink(enabled = on && !rememberReducedMotion())
    val lid by animateFloatAsState(if (on) 1f else 0f, tween(BLINK_MS, easing = EaseOut), label = "lid")
    Canvas(modifier.clearAndSetSemantics { }) {
        val unit = minOf(size.width / thing.box.width, size.height / thing.box.height)
        withTransform({
            translate((size.width - thing.box.width * unit) / 2, (size.height - thing.box.height * unit) / 2)
            scale(unit, unit, Offset.Zero)
        }) { thing.draw(this, lid * blink.value) }
    }
}

/** Words, the object, then what to do. On wide screens the object stands next to them, so nothing drops out of view. */
@Composable
private fun Scene(name: String, on: Boolean, words: @Composable () -> Unit, rest: @Composable () -> Unit) {
    if (LocalWide.current) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(32.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                words()
                rest()
            }
            Suspect(name, on, Modifier.size(200.dp))
        }
    } else {
        words()
        Suspect(name, on, Modifier.fillMaxWidth().padding(vertical = 20.dp).height(220.dp))
        rest()
    }
}

@Composable
private fun Listening(ui: RoomUi, title: Int, on: Boolean) {
    val now = rememberNow()
    val u = ui.unplug
    Scene(u.objectName, on, words = {
        Heading(stringResource(title), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = Tokens.type.display)
    }) {
        Progress(null)
        if (u.scanNotBefore > now) Text(stringResource(R.string.unplug_budget, formatCountdown(u.scanNotBefore - now)), style = Tokens.type.small)
    }
}

@Composable
private fun Ready(room: RoomViewModel, ui: RoomUi, container: AppContainer) {
    Scene(ui.unplug.objectName, on = true, words = {
        Heading(stringResource(R.string.unplug_switch_one), style = Tokens.type.display)
        Text(stringResource(R.string.unplug_at_the_wall), style = Tokens.type.body)
    }) { MagneticUnplugPanel(room, container) }
    if (ui.unplugResults.isNotEmpty()) Done(ui.unplugResults)
}

@Composable
private fun Waiting(ui: RoomUi, why: Int, on: Boolean) {
    val context = LocalContext.current
    val u = ui.unplug
    val waited = rememberNow() - u.waitStartedAt
    Scene(u.objectName, on, words = {
        Heading(stringResource(R.string.unplug_waiting, secondsLeft(UNPLUG_WAIT_MS - waited)), style = Tokens.type.display)
        Text(stringResource(why), style = Tokens.type.body)
    }) {
        Progress(waited.toFloat() / UNPLUG_WAIT_MS)
        if (!on) u.magnetic?.let { PowerCheck(FindingText.magnetic(context, it)) }
    }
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
    if (r.vanished.isNotEmpty()) {
        if (r.cameBack == null) Button(stringResource(R.string.unplug_back_on), room::unplugSwitchedOn, Modifier.fillMaxWidth(), icon = Icon.PLUG)
        Changes(r)
    }
    if (!r.comparedWifi && !r.comparedBle && !r.comparedLan) {
        val why = listOfNotNull(u.after?.wifiStatus?.reason, u.after?.bleStatus?.reason).firstOrNull()?.let { FindingText.reason(context, it) }.orEmpty()
        Muted(stringResource(R.string.unplug_not_compared, why))
    }
    Actions(Modifier.padding(top = 8.dp)) {
        Button(stringResource(R.string.action_done), {
            room.unplugReset()
            onBack()
        }, Modifier.fillMaxWidth(), variant = if (r.vanished.isNotEmpty() && r.cameBack == null) Variant.SECONDARY else Variant.PRIMARY)
        Button(stringResource(R.string.unplug_another), {
            room.unplugReset()
            room.unplugStart()
        }, Modifier.fillMaxWidth(), variant = Variant.SECONDARY)
    }
    if (r.vanished.isNotEmpty()) NameIt(r.objectName, room::unplugName)
}

/** Naming the object is optional. It only makes the report easier to read. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NameIt(name: String, onName: (String) -> Unit) {
    val context = LocalContext.current
    val names = remember { Places.plugSuspects(context) }
    var open by rememberSaveable { mutableStateOf(false) }
    if (!open) {
        Button(name.ifBlank { stringResource(R.string.unplug_choose) }, { open = true }, Modifier.fillMaxWidth(), variant = Variant.GHOST)
        return
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        names.forEach { Button(it, {
            onName(it)
            open = false
        }, variant = if (it == name) Variant.PRIMARY else Variant.SECONDARY, compact = true) }
    }
}

@Composable
private fun Changes(r: UnplugResult) {
    SectionLabel(stringResource(R.string.unplug_changes))
    Group {
        r.vanished.forEachIndexed { i, d ->
            if (i > 0) Separator()
            ListRow(title = FindingText.deviceName(LocalContext.current, d.label).replaceFirstChar(Char::uppercase), icon = Icon.CLOSE, iconTint = Tokens.colors.alarm, trailing = { Badge(stringResource(R.string.unplug_gone), Tone.DANGER) })
        }
        r.weaker.forEachIndexed { i, d ->
            if (i > 0 || r.vanished.isNotEmpty()) Separator()
            ListRow(title = FindingText.deviceName(LocalContext.current, d.label).replaceFirstChar(Char::uppercase), icon = Icon.WIFI, trailing = { Badge(stringResource(R.string.unplug_weaker), Tone.WARN) })
        }
    }
}

@Composable
private fun Done(results: List<UnplugResult>) {
    SectionLabel(stringResource(R.string.unplug_tested))
    Group {
        results.forEachIndexed { i, r ->
            if (i > 0) Separator()
            val gone = r.cameBack == true || r.magnetic?.verdict == MagneticVerdict.CHANGED
            ListRow(
                title = r.objectName.ifBlank { stringResource(R.string.unplug_unnamed) },
                icon = Icon.PLUG,
                iconTint = if (gone) Tokens.colors.alarm else Tokens.colors.foreground,
                trailing = { Badge(stringResource(if (gone) R.string.level_look_here else R.string.check_done_none), if (gone) Tone.DANGER else Tone.DONE) },
            )
        }
    }
}
