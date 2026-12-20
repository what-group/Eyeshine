package app.eyeshine.ui.scan

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.eyeshine.AppContainer
import app.eyeshine.R
import app.eyeshine.capability.Perms
import app.eyeshine.data.StoredFinding
import app.eyeshine.model.FindingKind
import app.eyeshine.model.FindingLevel
import app.eyeshine.model.Presence
import app.eyeshine.ui.FloatingBar
import app.eyeshine.ui.LocalShort
import app.eyeshine.ui.LocalWide
import app.eyeshine.ui.Nav
import app.eyeshine.ui.Route
import app.eyeshine.ui.SplitPage
import app.eyeshine.ui.Tab
import app.eyeshine.ui.components.Actions
import app.eyeshine.ui.components.Button
import app.eyeshine.ui.components.Card
import app.eyeshine.ui.components.Dialog
import app.eyeshine.ui.components.EyeState
import app.eyeshine.ui.components.Group
import app.eyeshine.ui.components.Heading
import app.eyeshine.ui.components.Headline
import app.eyeshine.ui.components.Icon
import app.eyeshine.ui.components.IconButton
import app.eyeshine.ui.components.ListRow
import app.eyeshine.ui.components.LiveEye
import app.eyeshine.ui.components.Muted
import app.eyeshine.ui.components.Progress
import app.eyeshine.ui.components.SectionLabel
import app.eyeshine.ui.components.Sheet
import app.eyeshine.ui.components.Variant
import app.eyeshine.ui.room.RoomUi
import app.eyeshine.ui.room.RoomViewModel
import app.eyeshine.ui.room.STEP_OUT_LEAVE_MS
import app.eyeshine.ui.room.StepOutPhase
import app.eyeshine.ui.room.radioKinds
import app.eyeshine.ui.shared.FindingRow
import app.eyeshine.ui.shared.FindingSheet
import app.eyeshine.ui.shared.bluetoothAddress
import app.eyeshine.ui.shared.formatCountdown
import app.eyeshine.ui.shared.rememberNow
import app.eyeshine.ui.shared.secondsLeft
import app.eyeshine.ui.theme.Tokens
import app.eyeshine.ui.tools.FinderSheet
import app.eyeshine.ui.tools.TubeSheet
import com.composeunstyled.Text
import kotlinx.coroutines.launch

private enum class ScanSheet { NONE, NEARBY, TUBE }

@Composable
fun ScanTab(room: RoomViewModel, ui: RoomUi, container: AppContainer, nav: Nav, bar: @Composable () -> Unit) {
    var openKey by rememberSaveable { mutableStateOf<String?>(null) }
    var finding by rememberSaveable { mutableStateOf<String?>(null) }
    var sheet by rememberSaveable { mutableStateOf(ScanSheet.NONE) }
    var confirmDone by rememberSaveable { mutableStateOf(false) }
    val presence = ui.stepOut.presence
    val actions = CheckActions(
        camera = { nav.tab = Tab.CAMERA },
        unplug = { nav.open(Route.Unplug, it) },
        magnet = { nav.open(Route.Magnet, it) },
        listen = { nav.open(Route.Listen, it) },
        places = { nav.open(Route.Places, it) },
        tube = { sheet = ScanSheet.TUBE },
        found = { nav.push(Route.Found) },
    )

    LaunchedEffect(Unit) { room.requestExplanations() }

    Box(Modifier.fillMaxSize()) {
        if (ui.radio.running) {
            Scanning(ui, bar)
        } else {
            SplitPage(
                tone = Tokens.colors.signal,
                title = stringResource(R.string.app_name),
                bar = bar,
                actions = { IconButton(Icon.SETTINGS, stringResource(R.string.action_settings), { nav.push(Route.Settings) }) },
                top = { ScanHero(room, ui, onNearby = { sheet = ScanSheet.NEARBY }) },
            ) {
                Results(ui, presence, onOpen = { openKey = it.finding.key })
                if (ui.aiOffer && ui.findings.isNotEmpty()) AiOffer { nav.push(Route.Model) }
                StepOutRow(room, ui)
                MoreChecks(ui, actions)
                if (ui.started) RoomActions(room, onPreview = { nav.push(Route.Preview(it)) }, onStartOver = { confirmDone = true })
            }
        }
        FloatingBar(Tokens.colors.signal, bar)
    }

    val open = ui.findings.firstOrNull { it.finding.key == openKey }
    FindingSheet(
        sf = open,
        presence = open?.let { presence[it.finding.key] },
        onDismiss = { openKey = null },
        onSpeak = room::speak,
        onNotCamera = { d -> open?.let { room.setDismissed(it.id, d) } },
        onFind = {
            openKey = null
            finding = it
        },
    )
    NearbySheet(sheet == ScanSheet.NEARBY, ui, onDismiss = { sheet = ScanSheet.NONE }, onFind = {
        sheet = ScanSheet.NONE
        finding = it
    })
    FinderSheet(container, finding, ui.radio.snapshot, onDismiss = { finding = null })
    TubeSheet(sheet == ScanSheet.TUBE, onDismiss = { sheet = ScanSheet.NONE })
    Dialog(
        visible = confirmDone,
        title = stringResource(R.string.room_new_title),
        body = stringResource(R.string.room_new_body),
        confirm = stringResource(R.string.room_start_over),
        onConfirm = {
            confirmDone = false
            room.startOver()
        },
        dismiss = stringResource(R.string.action_cancel),
        onDismiss = { confirmDone = false },
        destructive = true,
    )
    StepOutOverlay(room, ui)
}

private fun nearbyCount(ui: RoomUi): Int = ui.radio.snapshot?.let { it.wifi.size + it.ble.size + it.lan.size } ?: 0

private fun scanFlags(ui: RoomUi): Int =
    ui.findings.count { it.finding.kind in radioKinds && it.finding.level == FindingLevel.LOOK_CLOSER && !it.dismissed }

@Composable
private fun ScanHero(room: RoomViewModel, ui: RoomUi, onNearby: () -> Unit) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { room.scan() }
    val start = {
        val missing = scanPermissions().filterNot { Perms.has(context, it) }
        if (missing.isEmpty()) room.scan() else launcher.launch(missing.toTypedArray())
    }
    if (ui.radio.snapshot == null) {
        Headline(stringResource(R.string.scan_title), Tokens.colors.irisOn(Tokens.colors.signal), Modifier.padding(top = 8.dp))
        Text(stringResource(R.string.scan_idle), style = Tokens.type.body, modifier = Modifier.padding(top = 6.dp, bottom = 24.dp))
        Button(stringResource(R.string.scan_button), start, Modifier.fillMaxWidth(), big = true, icon = Icon.SCAN)
    } else {
        ScanOutcome(ui, scanFlags(ui))
        Actions(Modifier.padding(top = if (LocalShort.current) 12.dp else 20.dp)) {
            Button(stringResource(R.string.scan_again), start, Modifier.fillMaxWidth(), icon = Icon.SCAN)
            Button(
                pluralStringResource(R.plurals.scan_nearby_count, nearbyCount(ui), nearbyCount(ui)),
                onNearby,
                Modifier.fillMaxWidth(),
                variant = Variant.GHOST,
            )
        }
        WifiBudget(ui)
    }
}

@Composable
private fun ScanOutcome(ui: RoomUi, flags: Int) {
    val short = LocalShort.current
    if (LocalWide.current && !short) {
        HeroMotion(ui, flags, Modifier.padding(start = 16.dp, bottom = 40.dp).size(180.dp))
        OutcomeText(flags, Tokens.type.display)
        return
    }
    Row(
        Modifier.fillMaxWidth().padding(top = if (short) 0.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (short) 16.dp else 24.dp),
    ) {
        HeroMotion(ui, flags, Modifier.padding(start = if (short) 6.dp else 10.dp).size(if (short) 56.dp else 88.dp))
        Box(Modifier.weight(1f)) { OutcomeText(flags, if (short) Tokens.type.heading else Tokens.type.title) }
    }
}

@Composable
private fun OutcomeText(flags: Int, style: TextStyle) {
    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Heading(if (flags > 0) pluralStringResource(R.plurals.scan_result_flags, flags, flags) else stringResource(R.string.scan_result_none), style = style)
        Text(stringResource(if (flags > 0) R.string.scan_result_flags_body else R.string.scan_result_none_body), style = if (LocalShort.current) Tokens.type.small else Tokens.type.body)
    }
}

@Composable
private fun WifiBudget(ui: RoomUi) {
    val now = rememberNow()
    val wait = ui.radio.nextWifiScanAt - now
    if (ui.radio.snapshot?.wifiFresh != false || wait <= 0) return
    Muted(stringResource(R.string.scan_wait, formatCountdown(wait)), Modifier.fillMaxWidth().padding(top = 4.dp), align = TextAlign.Center)
}

@Composable
private fun HeroMotion(ui: RoomUi, flags: Int, modifier: Modifier) {
    val state = when {
        ui.radio.running -> EyeState.SCANNING
        ui.radio.snapshot == null -> EyeState.IDLE
        flags > 0 -> EyeState.ALERT
        else -> EyeState.DONE
    }
    LiveEye(state, Tokens.colors.irisOn(Tokens.colors.signal), modifier)
}

@Composable
private fun Scanning(ui: RoomUi, bar: @Composable () -> Unit) {
    SplitPage(
        tone = Tokens.colors.signal,
        bar = bar,
        top = {
            Heading(
                stringResource(R.string.scan_running),
                Modifier.padding(top = 20.dp).align(Alignment.CenterHorizontally).semantics { liveRegion = LiveRegionMode.Polite },
                style = Tokens.type.display,
            )
            Text(stringResource(R.string.scan_running_body), style = Tokens.type.body, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
            HeroMotion(ui, 0, Modifier.padding(vertical = if (LocalShort.current) 24.dp else 80.dp).size(if (LocalShort.current) 110.dp else 160.dp).align(Alignment.CenterHorizontally))
        },
    ) {
        SecondsLeft(ui)
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Heard(ui.radio.liveBle, stringResource(R.string.scan_heard_bluetooth))
            Heard(ui.radio.liveLan, stringResource(R.string.scan_heard_lan))
        }
    }
}

@Composable
private fun SecondsLeft(ui: RoomUi) {
    val left = secondsLeft(ui.radio.startedAt + ui.radio.durationMs - rememberNow())
    Column(Modifier.fillMaxWidth().padding(top = 12.dp).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(left.toString(), style = Tokens.type.display.copy(fontSize = 64.sp, lineHeight = 68.sp))
        Text(stringResource(R.string.scan_seconds), style = Tokens.type.label)
    }
}

@Composable
private fun RowScope.Heard(count: Int, label: String) {
    Card(Modifier.weight(1f).semantics(mergeDescendants = true) {}, gap = 0.dp) {
        Text(count.toString(), style = Tokens.type.title, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Text(label, style = Tokens.type.caption, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

fun scanPermissions(): List<String> = (Perms.locationPermissions() + Perms.blePermissions() + Perms.localNetworkPermissions()).distinct()

@Composable
private fun Results(ui: RoomUi, presence: Map<String, Presence>, onOpen: (StoredFinding) -> Unit) {
    val look = ui.findings.filter { it.finding.level == FindingLevel.LOOK_CLOSER && !it.dismissed }
    val worth = ui.findings.filter { it.finding.level == FindingLevel.NOTE }
    val dismissed = ui.findings.filter { it.finding.level == FindingLevel.LOOK_CLOSER && it.dismissed }
    if (look.isNotEmpty()) {
        SectionLabel(stringResource(R.string.level_look_here))
        look.forEach { FindingRow(it, presence[it.finding.key]) { onOpen(it) } }
    }
    if (worth.isNotEmpty()) {
        SectionLabel(stringResource(R.string.level_worth_a_look))
        worth.forEach { FindingRow(it, presence[it.finding.key]) { onOpen(it) } }
    }
    if (dismissed.isNotEmpty()) {
        SectionLabel(stringResource(R.string.finding_dismissed_section))
        dismissed.forEach { FindingRow(it, presence[it.finding.key]) { onOpen(it) } }
    }
}

@Composable
private fun AiOffer(onOpen: () -> Unit) {
    Group {
        ListRow(
            title = stringResource(R.string.ai_offer_title),
            subtitle = stringResource(R.string.ai_offer_body),
            icon = Icon.SPARK,
            iconTint = Tokens.colors.light,
            onClick = onOpen,
        )
    }
}

@Composable
private fun StepOutRow(room: RoomViewModel, ui: RoomUi) {
    val candidates = ui.findings.count { (it.finding.kind == FindingKind.WIFI_HOTSPOT || bluetoothAddress(it.finding) != null) && !it.dismissed }
    if (candidates == 0 || ui.radio.running || ui.radio.snapshot == null) return
    Group {
        ListRow(
            title = stringResource(R.string.stepout_button),
            subtitle = stringResource(R.string.stepout_desc),
            icon = Icon.DOOR,
            iconTint = Tokens.colors.signal,
            onClick = room::stepOut,
        )
    }
}

@Composable
private fun StepOutOverlay(room: RoomViewModel, ui: RoomUi) {
    val s = ui.stepOut
    val now = rememberNow()
    val visible = s.phase != StepOutPhase.IDLE
    val inRoom = s.presence.values.count { it == Presence.IN_ROOM }
    Sheet(visible = visible, onDismiss = room::closeStepOut, title = stringResource(R.string.stepout_title)) {
        when (s.phase) {
            StepOutPhase.LEAVE -> {
                Text(stringResource(R.string.stepout_leave), style = Tokens.type.body)
                Text(secondsLeft(s.endsAt - now).toString(), style = Tokens.type.display, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                Progress(1f - (s.endsAt - now).toFloat() / STEP_OUT_LEAVE_MS)
            }
            StepOutPhase.LISTEN -> {
                StepOutEye(EyeState.SCANNING)
                Text(stringResource(R.string.stepout_listen), style = Tokens.type.body)
            }
            StepOutPhase.DONE -> {
                StepOutEye(if (inRoom > 0) EyeState.ALERT else EyeState.DONE)
                Text(
                    if (inRoom > 0) pluralStringResource(R.plurals.stepout_in_room, inRoom, inRoom) else stringResource(R.string.stepout_none_in_room),
                    style = Tokens.type.heading,
                )
                Muted(stringResource(R.string.stepout_back), style = Tokens.type.body)
                Button(stringResource(R.string.action_done), room::closeStepOut, Modifier.fillMaxWidth())
            }
            StepOutPhase.IDLE -> Unit
        }
    }
}

@Composable
private fun ColumnScope.StepOutEye(state: EyeState) =
    LiveEye(state, Tokens.colors.signal, Modifier.padding(vertical = 40.dp).size(88.dp).align(Alignment.CenterHorizontally))

@Composable
private fun RoomActions(room: RoomViewModel, onPreview: (String) -> Unit, onStartOver: () -> Unit) {
    val scope = rememberCoroutineScope()
    var making by remember { mutableStateOf(false) }
    Actions(Modifier.padding(top = 8.dp)) {
        Button(
            stringResource(if (making) R.string.report_making else R.string.report_share),
            {
                making = true
                scope.launch {
                    room.report()?.let { onPreview(it.absolutePath) }
                    making = false
                }
            },
            Modifier.fillMaxWidth(),
            variant = Variant.SECONDARY,
            icon = Icon.SHARE,
            enabled = !making,
        )
        Button(stringResource(R.string.room_start_over), onStartOver, Modifier.fillMaxWidth(), variant = Variant.GHOST, icon = Icon.TRASH)
    }
}
