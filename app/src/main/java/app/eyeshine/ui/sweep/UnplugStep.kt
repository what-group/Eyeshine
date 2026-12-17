package app.eyeshine.ui.sweep

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.eyeshine.AppContainer
import app.eyeshine.R
import app.eyeshine.explain.FindingText
import app.eyeshine.model.ChangedDevice
import app.eyeshine.model.DeviceChannel
import app.eyeshine.model.FindingLevel
import app.eyeshine.model.MagneticVerdict
import app.eyeshine.model.RadioSnapshot
import app.eyeshine.model.RoomCatalog
import app.eyeshine.ui.components.ButtonRow
import app.eyeshine.ui.components.EyeMark
import app.eyeshine.ui.components.Gap
import app.eyeshine.ui.components.GhostButton
import app.eyeshine.ui.components.Headline
import app.eyeshine.ui.components.Label
import app.eyeshine.ui.components.Page
import app.eyeshine.ui.components.Panel
import app.eyeshine.ui.components.PrimaryButton
import app.eyeshine.ui.components.StepHeader
import app.eyeshine.ui.components.Tag
import app.eyeshine.ui.components.Tone
import app.eyeshine.ui.theme.Es
import app.eyeshine.ui.theme.EsType

/** Two tabs: plugged-in objects get the unplug test, other objects the magnetic scan. */
@Composable
private fun Tabs(selected: Int, labels: List<String>, onSelect: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(Es.Panel2)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(if (on) Es.Yellow else Color.Transparent)
                    .clickableSimple { onSelect(i) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label.uppercase(), style = EsType.Label.copy(color = if (on) Es.OnYellow else Es.Text))
            }
        }
    }
}

/**
 * 05: switch off a suspect object, scan again and see which device has gone. A magnetic
 * reading as it is switched off catches wired cameras too. The second tab scans objects
 * that aren't plugged in with the compass.
 */
@Composable
fun UnplugStep(vm: SweepViewModel, ui: SweepUi, container: AppContainer) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Page {
        StepHeader(5, stringResource(R.string.step_unplug))
        Gap(10.dp)
        Headline(stringResource(if (tab == 0) R.string.unplug_title else R.string.mag_title))
        Gap(12.dp)
        Tabs(tab, listOf(stringResource(R.string.unplug_tab), stringResource(R.string.mag_tab))) { tab = it }
        Gap(14.dp)
        if (tab == 0) UnplugTab(vm, ui, container) else MagneticScanTab(vm, ui, container)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnplugTab(vm: SweepViewModel, ui: SweepUi, container: AppContainer) {
    val context = LocalContext.current
    val u = ui.unplug
    val now = rememberNow()
    val suspects = remember(ui.room) { ui.room?.let { RoomCatalog.plugSuspects(context, it) }.orEmpty() }
    var custom by rememberSaveable { mutableStateOf("") }

    Column {
        Text(stringResource(R.string.unplug_intro), style = EsType.BodyDim)
        Gap(14.dp)
        Panel(Modifier.fillMaxWidth()) {
            val active = when (u.phase) {
                UnplugPhase.CHOOSE -> 1
                UnplugPhase.SAVING -> 2
                UnplugPhase.READY, UnplugPhase.WAITING -> 3
                UnplugPhase.SCANNING, UnplugPhase.RESULT -> 4
            }
            listOf(R.string.unplug_s1, R.string.unplug_s2, R.string.unplug_s3, R.string.unplug_s4).forEachIndexed { i, res ->
                Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (i + 1 == active) Es.Yellow else Es.Panel2)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text("%02d".format(i + 1), style = EsType.Label.copy(color = if (i + 1 == active) Es.OnYellow else Es.Text))
                    }
                    Text(stringResource(res), style = EsType.Body.copy(color = if (i + 1 <= active) Es.Text else Es.TextFaint), modifier = Modifier.padding(start = 10.dp))
                }
            }
        }
        Gap(16.dp)

        when (u.phase) {
            UnplugPhase.CHOOSE -> {
                Label(stringResource(R.string.unplug_choose))
                Gap(8.dp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    suspects.forEach { s ->
                        val selected = u.objectName == s
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) Es.Yellow else Es.Panel2)
                                .clickableSimple { vm.unplugChoose(s) }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                        ) { Text(s, style = EsType.Small.copy(color = if (selected) Es.OnYellow else Es.Text)) }
                    }
                }
                Gap(10.dp)
                OutlinedTextField(
                    value = custom,
                    onValueChange = {
                        custom = it.take(40)
                        vm.unplugChoose(custom)
                    },
                    label = { Text(stringResource(R.string.unplug_other)) },
                    placeholder = { Text(stringResource(R.string.unplug_other_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Es.Yellow, unfocusedBorderColor = Es.Line, cursorColor = Es.Yellow, focusedLabelColor = Es.Yellow),
                )
                Gap(16.dp)
                PrimaryButton(stringResource(R.string.unplug_save), vm::unplugSave, Modifier.fillMaxWidth(), enabled = u.objectName.isNotBlank())
                Gap(10.dp)
                if (ui.unplugResults.isEmpty()) {
                    GhostButton(stringResource(R.string.unplug_skip), { vm.unplugFinish() }, Modifier.fillMaxWidth())
                } else {
                    GhostButton(stringResource(R.string.unplug_next), { vm.unplugFinish() }, Modifier.fillMaxWidth())
                }
            }

            UnplugPhase.SAVING, UnplugPhase.SCANNING -> {
                Panel(Modifier.fillMaxWidth()) {
                    Text(stringResource(if (u.phase == UnplugPhase.SAVING) R.string.unplug_saving else R.string.unplug_scanning), style = EsType.Title)
                    Gap(10.dp)
                    LinearProgressIndicator(Modifier.fillMaxWidth().height(4.dp), color = Es.Yellow, trackColor = Es.Panel2)
                    if (u.scanNotBefore > now) {
                        Gap(10.dp)
                        Text(stringResource(R.string.unplug_budget, formatCountdown(u.scanNotBefore - now)), style = EsType.Small.copy(color = Es.Yellow))
                    }
                }
            }

            UnplugPhase.READY -> {
                Panel(Modifier.fillMaxWidth(), highlight = true) {
                    Text(stringResource(R.string.unplug_saved, u.before?.let { count(it) } ?: 0), style = EsType.Small)
                    Gap(6.dp)
                    Text(stringResource(R.string.unplug_now, u.objectName), style = EsType.Title)
                }
                Gap(14.dp)
                MagneticUnplugPanel(vm, container)
            }

            UnplugPhase.WAITING -> {
                val waited = now - u.waitStartedAt
                val remaining = UNPLUG_WAIT_MS - waited
                val budgetLeft = u.scanNotBefore - now
                u.magnetic?.let { m ->
                    Panel(Modifier.fillMaxWidth(), padding = 12.dp) {
                        Label(stringResource(R.string.umag_title))
                        Gap(4.dp)
                        Text(FindingText.magnetic(context, m), style = EsType.Body)
                    }
                    Gap(10.dp)
                }
                Panel(Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.unplug_waiting, ((remaining.coerceAtLeast(0) + 999) / 1000).toInt()), style = EsType.Title)
                    Gap(10.dp)
                    LinearProgressIndicator(
                        progress = { (waited.toFloat() / UNPLUG_WAIT_MS).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = Es.Yellow,
                        trackColor = Es.Panel2,
                        drawStopIndicator = {},
                    )
                    if (budgetLeft > 0) {
                        Gap(10.dp)
                        Text(stringResource(R.string.unplug_budget, formatCountdown(budgetLeft)), style = EsType.Small.copy(color = Es.Yellow))
                    }
                }
                Gap(16.dp)
                PrimaryButton(
                    stringResource(R.string.unplug_scan_again),
                    vm::unplugScanAgain,
                    Modifier.fillMaxWidth(),
                    enabled = waited >= UNPLUG_WAIT_MIN_MS,
                )
            }

            UnplugPhase.RESULT -> {
                val r = u.result
                val before = u.before
                if (r != null && before != null) {
                    ScanList(stringResource(R.string.unplug_first_scan), before, emptySet(), highlight = false, flagged = r.vanished.map { it.label }.toSet())
                    Gap(10.dp)
                    ScanList(
                        stringResource(R.string.unplug_second_scan, u.objectName),
                        u.after ?: before,
                        r.vanished.map { it.label }.toSet(),
                        highlight = true,
                        weaker = r.weaker,
                    )
                    r.magnetic?.let { m ->
                        Gap(10.dp)
                        Panel(Modifier.fillMaxWidth(), padding = 12.dp, highlight = m.verdict == MagneticVerdict.CHANGED) {
                            Label(stringResource(R.string.umag_title), color = if (m.verdict == MagneticVerdict.CHANGED) Es.Yellow else Es.TextDim)
                            Gap(4.dp)
                            Text(FindingText.magnetic(context, m), style = EsType.Body)
                        }
                    }
                    Gap(10.dp)
                    val finding = remember(r) { container.rules.unplugFinding(r) }
                    Panel(Modifier.fillMaxWidth(), highlight = finding.level == FindingLevel.LOOK_CLOSER) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            EyeMark(size = 30.dp)
                            Text(
                                FindingText.fixedExplanation(context, finding),
                                style = EsType.Body,
                                modifier = Modifier.padding(start = 12.dp),
                            )
                        }
                    }
                    if (!r.comparedWifi && !r.comparedBle && !r.comparedLan) {
                        Gap(8.dp)
                        val why = listOfNotNull(
                            u.after?.wifiStatus?.reason, u.after?.bleStatus?.reason,
                        ).firstOrNull()?.let { FindingText.reason(context, it) } ?: ""
                        Text(stringResource(R.string.unplug_not_compared, why), style = EsType.Small.copy(color = Es.Yellow))
                    }
                }
                Gap(16.dp)
                ButtonRow {
                    GhostButton(stringResource(R.string.unplug_another), vm::unplugAnother, Modifier.weight(1f))
                    PrimaryButton(stringResource(R.string.unplug_next), { vm.unplugFinish() }, Modifier.weight(1f))
                }
            }
        }
    }
}

private fun count(s: RadioSnapshot) = s.wifi.size + s.ble.size + s.lan.size

/** The two scans side by side, as on the unplug-test slide. */
@Composable
private fun ScanList(
    title: String,
    snap: RadioSnapshot,
    gone: Set<String>,
    highlight: Boolean,
    flagged: Set<String> = emptySet(),
    weaker: List<ChangedDevice> = emptyList(),
) {
    Panel(Modifier.fillMaxWidth(), highlight = highlight, padding = 12.dp) {
        Label(title, color = if (highlight) Es.Yellow else Es.TextDim)
        Gap(8.dp)
        val rows = buildList {
            snap.wifi.take(6).forEach { add(Triple(it.ssid.ifBlank { it.bssid }, "AP", it.rssi)) }
            snap.ble.take(6).forEach { add(Triple(it.name ?: it.address, "BLE", it.maxRssi)) }
            snap.lan.take(4).forEach { add(Triple(it.name, "LAN", null)) }
        }
        gone.forEach { label ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .border(1.dp, Es.Yellow.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, style = EsType.Mono.copy(color = Es.TextDim), modifier = Modifier.weight(1f))
                Tag(stringResource(R.string.unplug_gone), Tone.GONE)
            }
        }
        rows.forEach { (name, type, rssi) ->
            val isFlagged = name in flagged
            val isWeaker = weaker.any { it.label == name }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .then(if (isFlagged) Modifier.border(1.dp, Es.Yellow, RoundedCornerShape(4.dp)) else Modifier)
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(name, style = EsType.Mono.copy(color = Es.Text), modifier = Modifier.weight(1f), maxLines = 1)
                Text(type, style = EsType.Mono, modifier = Modifier.padding(horizontal = 8.dp))
                Text(rssi?.let { "$it dBm" } ?: "", style = EsType.Mono)
                if (isFlagged) Tag(stringResource(R.string.unplug_flag), Tone.FLAG, Modifier.padding(start = 8.dp))
                if (isWeaker) Tag(stringResource(R.string.unplug_weaker), Tone.NOTE, Modifier.padding(start = 8.dp))
            }
        }
    }
}
