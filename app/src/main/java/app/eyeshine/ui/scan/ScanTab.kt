package app.eyeshine.ui.scan

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.eyeshine.AppContainer
import app.eyeshine.R
import app.eyeshine.capability.Perms
import app.eyeshine.data.StoredFinding
import app.eyeshine.model.FindingKind
import app.eyeshine.model.FindingLevel
import app.eyeshine.model.Presence
import app.eyeshine.ui.Nav
import app.eyeshine.ui.Route
import app.eyeshine.ui.Tab
import app.eyeshine.ui.TabPage
import app.eyeshine.ui.components.Button
import app.eyeshine.ui.components.Card
import app.eyeshine.ui.components.Dialog
import app.eyeshine.ui.components.Group
import app.eyeshine.ui.components.Heading
import app.eyeshine.ui.components.Icon
import app.eyeshine.ui.components.Lottie
import app.eyeshine.ui.components.Motion
import app.eyeshine.ui.components.IconButton
import app.eyeshine.ui.components.ListRow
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
import app.eyeshine.ui.tools.PlacesSheet
import app.eyeshine.ui.tools.TubeSheet
import com.composeunstyled.Text
import kotlinx.coroutines.launch

private enum class ScanSheet { NONE, NEARBY, PLACES, TUBE }

@Composable
fun ScanTab(room: RoomViewModel, ui: RoomUi, container: AppContainer, nav: Nav) {
    var openKey by rememberSaveable { mutableStateOf<String?>(null) }
    var finding by rememberSaveable { mutableStateOf<String?>(null) }
    var sheet by rememberSaveable { mutableStateOf(ScanSheet.NONE) }
    var confirmDone by rememberSaveable { mutableStateOf(false) }
    val presence = ui.stepOut.presence
    val actions = CheckActions(
        camera = { nav.tab = Tab.CAMERA },
        unplug = { nav.push(Route.Unplug) },
        magnet = { nav.push(Route.Magnet) },
        listen = { nav.push(Route.Listen) },
        places = { sheet = ScanSheet.PLACES },
        tube = { sheet = ScanSheet.TUBE },
        found = { nav.push(Route.Found) },
    )

    TabPage(
        title = stringResource(R.string.app_name),
        actions = { IconButton(Icon.SETTINGS, stringResource(R.string.action_settings), { nav.push(Route.Settings) }) },
    ) {
        ScanHero(room, ui, onNearby = { sheet = ScanSheet.NEARBY })
        Results(ui, presence, onOpen = { openKey = it.finding.key })
        StepOutRow(room, ui)
        MoreChecks(ui, actions)
        if (ui.started) RoomActions(room, onPreview = { nav.push(Route.Preview(it)) }, onStartOver = { confirmDone = true })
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
    PlacesSheet(sheet == ScanSheet.PLACES, ui, room, onDismiss = { sheet = ScanSheet.NONE })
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

@Composable
private fun ScanHero(room: RoomViewModel, ui: RoomUi, onNearby: () -> Unit) {
    val context = LocalContext.current
    val now = rememberNow()
    val radio = ui.radio
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { room.scan() }
    val start = {
        val missing = scanPermissions().filterNot { Perms.has(context, it) }
        if (missing.isEmpty()) room.scan() else launcher.launch(missing.toTypedArray())
    }
    val flags = ui.findings.count { it.finding.kind in radioKinds && it.finding.level == FindingLevel.LOOK_CLOSER && !it.dismissed }
    Card(Modifier.fillMaxWidth(), padding = 20.dp) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            HeroMotion(ui, flags, Modifier.size(140.dp))
            val (title, body) = heroText(ui, flags, now)
            Heading(title, style = Tokens.type.title, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            Muted(body, style = Tokens.type.body, align = TextAlign.Center)
            if (radio.running) {
                val progress = ((now - radio.startedAt).toFloat() / radio.durationMs).coerceIn(0f, 1f)
                Progress(progress)
            } else {
                Button(
                    stringResource(if (radio.snapshot == null) R.string.scan_button else R.string.scan_again),
                    start,
                    Modifier.fillMaxWidth(),
                    big = true,
                    icon = Icon.SCAN,
                )
            }
            val snap = radio.snapshot
            if (snap != null && !radio.running) {
                Button(pluralStringResource(R.plurals.scan_nearby_count, nearbyCount(ui), nearbyCount(ui)), onNearby, variant = Variant.GHOST)
            }
            if (snap != null && !snap.wifiFresh && radio.nextWifiScanAt > now) {
                Muted(stringResource(R.string.scan_wait, formatCountdown(radio.nextWifiScanAt - now)), align = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun HeroMotion(ui: RoomUi, flags: Int, modifier: Modifier) {
    val motion = when {
        ui.radio.running -> Motion.SCANNING
        ui.radio.snapshot == null -> Motion.IDLE
        flags > 0 -> Motion.ALERT
        else -> Motion.DONE
    }
    Lottie(motion, modifier, loop = motion != Motion.DONE)
}

@Composable
private fun heroText(ui: RoomUi, flags: Int, now: Long): Pair<String, String> {
    val radio = ui.radio
    return when {
        radio.running -> stringResource(R.string.scan_running) to
            stringResource(R.string.scan_live, secondsLeft(radio.startedAt + radio.durationMs - now))
        radio.snapshot == null -> stringResource(R.string.scan_title) to stringResource(R.string.scan_idle)
        flags > 0 -> pluralStringResource(R.plurals.scan_result_flags, flags, flags) to stringResource(R.string.scan_result_flags_body)
        else -> stringResource(R.string.scan_result_none) to stringResource(R.string.scan_result_none_body)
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
private fun StepOutRow(room: RoomViewModel, ui: RoomUi) {
    val candidates = ui.findings.count { (it.finding.kind == FindingKind.WIFI_HOTSPOT || bluetoothAddress(it.finding) != null) && !it.dismissed }
    if (candidates == 0 || ui.radio.running || ui.radio.snapshot == null) return
    Group {
        ListRow(
            title = stringResource(R.string.stepout_button),
            subtitle = stringResource(R.string.stepout_desc),
            icon = Icon.DOOR,
            iconTint = Tokens.colors.glow,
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
                Lottie(Motion.DOOR, Modifier.size(120.dp).align(Alignment.CenterHorizontally))
                Text(stringResource(R.string.stepout_leave), style = Tokens.type.body)
                Text(secondsLeft(s.endsAt - now).toString(), style = Tokens.type.display, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                Progress(1f - (s.endsAt - now).toFloat() / STEP_OUT_LEAVE_MS)
            }
            StepOutPhase.LISTEN -> {
                Lottie(Motion.SCANNING, Modifier.size(120.dp).align(Alignment.CenterHorizontally), loop = true)
                Text(stringResource(R.string.stepout_listen), style = Tokens.type.body)
            }
            StepOutPhase.DONE -> {
                Lottie(if (inRoom > 0) Motion.ALERT else Motion.DONE, Modifier.size(120.dp).align(Alignment.CenterHorizontally), loop = inRoom > 0)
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
private fun RoomActions(room: RoomViewModel, onPreview: (String) -> Unit, onStartOver: () -> Unit) {
    val scope = rememberCoroutineScope()
    var making by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
            stringResource(if (making) R.string.report_making else R.string.report_share),
            {
                making = true
                scope.launch {
                    room.report()?.let { onPreview(it.absolutePath) }
                    making = false
                }
            },
            Modifier.weight(1f),
            variant = Variant.SECONDARY,
            icon = Icon.SHARE,
            enabled = !making,
        )
        Button(stringResource(R.string.room_start_over), onStartOver, Modifier.weight(1f), variant = Variant.OUTLINE, icon = Icon.TRASH)
    }
}
