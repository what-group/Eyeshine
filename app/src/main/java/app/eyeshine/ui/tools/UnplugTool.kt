package app.eyeshine.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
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
import app.eyeshine.ui.components.Badge
import app.eyeshine.ui.components.Button
import app.eyeshine.ui.components.Card
import app.eyeshine.ui.components.Group
import app.eyeshine.ui.components.Heading
import app.eyeshine.ui.components.Icon
import app.eyeshine.ui.components.IconTile
import app.eyeshine.ui.components.ListRow
import app.eyeshine.ui.components.Muted
import app.eyeshine.ui.components.Progress
import app.eyeshine.ui.components.SectionLabel
import app.eyeshine.ui.components.Separator
import app.eyeshine.ui.components.TextField
import app.eyeshine.ui.components.Tone
import app.eyeshine.ui.components.Variant
import app.eyeshine.ui.components.toneColor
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
    Page(stringResource(R.string.tool_unplug), onBack = onBack) {
        Stages(ui.unplug.phase)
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
private fun Stages(phase: UnplugPhase) {
    val active = when (phase) {
        UnplugPhase.CHOOSE, UnplugPhase.SAVING -> 0
        UnplugPhase.READY -> 1
        UnplugPhase.WAITING -> 2
        UnplugPhase.SCANNING, UnplugPhase.RESULT -> 3
    }
    val labels = listOf(R.string.unplug_s1, R.string.unplug_s2, R.string.unplug_s3, R.string.unplug_s4)
    val c = Tokens.colors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        labels.indices.forEach { i ->
            Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(50)).background(if (i <= active) c.primary else c.muted))
        }
    }
    Muted(stringResource(labels[active]), style = Tokens.type.caption)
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
    Heading(stringResource(R.string.unplug_title))
    Muted(stringResource(R.string.unplug_intro), style = Tokens.type.body)
    SectionLabel(stringResource(R.string.unplug_choose))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        suspects.forEach { s ->
            Button(s, { room.unplugChoose(s) }, variant = if (ui.unplug.objectName == s) Variant.PRIMARY else Variant.SECONDARY)
        }
    }
    TextField(custom, stringResource(R.string.unplug_other), stringResource(R.string.unplug_other_hint))
    Button(stringResource(R.string.unplug_save), room::unplugSave, Modifier.fillMaxWidth(), enabled = ui.unplug.objectName.isNotBlank(), big = true)
    if (ui.unplugResults.isNotEmpty()) Done(ui.unplugResults)
}

@Composable
private fun Listening(ui: RoomUi) {
    val now = rememberNow()
    val u = ui.unplug
    Card(Modifier.fillMaxWidth()) {
        Heading(
            stringResource(if (u.phase == UnplugPhase.SAVING) R.string.unplug_saving else R.string.unplug_scanning),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = Tokens.type.heading,
        )
        Progress(null)
        if (u.scanNotBefore > now) Muted(stringResource(R.string.unplug_budget, formatCountdown(u.scanNotBefore - now)))
    }
}

@Composable
private fun Ready(room: RoomViewModel, ui: RoomUi, container: AppContainer) {
    val u = ui.unplug
    Card(Modifier.fillMaxWidth(), accent = Tokens.colors.glow) {
        Muted(stringResource(R.string.unplug_saved, u.before?.let(::count) ?: 0))
        Heading(stringResource(R.string.unplug_now, u.objectName), style = Tokens.type.heading)
    }
    MagneticUnplugPanel(room, container)
}

@Composable
private fun Waiting(room: RoomViewModel, ui: RoomUi) {
    val context = LocalContext.current
    val now = rememberNow()
    val u = ui.unplug
    val waited = now - u.waitStartedAt
    u.magnetic?.let { m ->
        Card(Modifier.fillMaxWidth()) {
            SectionLabel(stringResource(R.string.umag_title))
            Text(FindingText.magnetic(context, m), style = Tokens.type.body)
        }
    }
    Card(Modifier.fillMaxWidth()) {
        Heading(stringResource(R.string.unplug_waiting, secondsLeft(UNPLUG_WAIT_MS - waited)), style = Tokens.type.heading)
        Muted(stringResource(R.string.unplug_waiting_why))
        Progress(waited.toFloat() / UNPLUG_WAIT_MS)
        if (u.scanNotBefore > now) Muted(stringResource(R.string.unplug_budget, formatCountdown(u.scanNotBefore - now)))
    }
    Button(stringResource(R.string.unplug_scan_again), room::unplugScanAgain, Modifier.fillMaxWidth(), enabled = waited >= UNPLUG_WAIT_MIN_MS, big = true)
}

@Composable
private fun Result(room: RoomViewModel, ui: RoomUi, container: AppContainer, onBack: () -> Unit) {
    val context = LocalContext.current
    val u = ui.unplug
    val r = u.result ?: return
    val finding = remember(r) { container.rules.unplugFinding(r) }
    val flagged = finding.level == FindingLevel.LOOK_CLOSER
    val tone = if (flagged) Tone.DANGER else Tone.NEUTRAL
    Card(Modifier.fillMaxWidth(), accent = if (flagged) toneColor(tone) else null) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            IconTile(Icon.PLUG, toneColor(tone), size = 44.dp)
            Heading(FindingText.title(context, finding), Modifier.weight(1f), style = Tokens.type.heading)
        }
        Text(FindingText.fixedExplanation(context, finding), style = Tokens.type.body, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
    r.magnetic?.let { m ->
        Card(Modifier.fillMaxWidth(), accent = if (m.verdict == MagneticVerdict.CHANGED) Tokens.colors.destructive else null) {
            SectionLabel(stringResource(R.string.umag_title))
            Text(FindingText.magnetic(context, m), style = Tokens.type.body)
        }
    }
    Changes(r)
    if (!r.comparedWifi && !r.comparedBle && !r.comparedLan) {
        val why = listOfNotNull(u.after?.wifiStatus?.reason, u.after?.bleStatus?.reason).firstOrNull()?.let { FindingText.reason(context, it) }.orEmpty()
        Muted(stringResource(R.string.unplug_not_compared, why))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(stringResource(R.string.unplug_another), room::unplugReset, Modifier.weight(1f), variant = Variant.OUTLINE)
        Button(stringResource(R.string.action_done), {
            room.unplugReset()
            onBack()
        }, Modifier.weight(1f))
    }
}

@Composable
private fun Changes(r: UnplugResult) {
    if (r.vanished.isEmpty() && r.weaker.isEmpty()) return
    SectionLabel(stringResource(R.string.unplug_changes))
    Group {
        r.vanished.forEachIndexed { i, d ->
            if (i > 0) Separator()
            ListRow(title = d.label, icon = Icon.CLOSE, iconTint = Tokens.colors.destructive, trailing = { Badge(stringResource(R.string.unplug_gone), Tone.DANGER) })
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
                iconTint = if (gone) Tokens.colors.destructive else Tokens.colors.foreground,
                trailing = { Badge(stringResource(if (gone) R.string.level_look_here else R.string.check_done_none), if (gone) Tone.DANGER else Tone.DONE) },
            )
        }
    }
}

private fun count(s: RadioSnapshot) = s.wifi.size + s.ble.size + s.lan.size
