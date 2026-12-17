package app.eyeshine.ui.sweep

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.eyeshine.AppContainer
import app.eyeshine.R
import app.eyeshine.model.BleDevice
import app.eyeshine.model.CheckState
import app.eyeshine.model.CheckStatus
import app.eyeshine.model.FindingKind
import app.eyeshine.model.FindingLevel
import app.eyeshine.model.LanDevice
import app.eyeshine.model.WifiAp
import app.eyeshine.radio.CameraSignatures
import app.eyeshine.ui.components.ButtonRow
import app.eyeshine.ui.components.Gap
import app.eyeshine.ui.components.GhostButton
import app.eyeshine.ui.components.Glyph
import app.eyeshine.ui.components.GlyphIcon
import app.eyeshine.ui.components.Headline
import app.eyeshine.ui.components.Label
import app.eyeshine.ui.components.Page
import app.eyeshine.ui.components.Panel
import app.eyeshine.ui.components.PrimaryButton
import app.eyeshine.ui.components.SignalBars
import app.eyeshine.ui.components.StepHeader
import app.eyeshine.ui.components.Tag
import app.eyeshine.ui.components.Tone
import app.eyeshine.ui.theme.Es
import app.eyeshine.ui.theme.EsType

private val radioKinds = setOf(FindingKind.WIFI_HOTSPOT, FindingKind.BLE_DEVICE, FindingKind.LAN_DEVICE)

@Composable
fun RadioStep(vm: SweepViewModel, ui: SweepUi, container: AppContainer) {
    val now = rememberNow()
    val radio = ui.radio
    val snap = radio.snapshot
    var finding by rememberSaveable { mutableStateOf<String?>(null) }
    val findings = ui.findings.filter { it.finding.kind in radioKinds }
    val flagged = findings.filter { it.finding.level == FindingLevel.LOOK_CLOSER }
    val notes = findings.filter { it.finding.level == FindingLevel.NOTE }
    val flaggedKeys = flagged.map { it.finding.key }.toSet()

    Page {
        StepHeader(2, stringResource(R.string.step_radio))
        Gap(10.dp)
        Headline(stringResource(R.string.radio_title))
        Gap(6.dp)
        Text(stringResource(R.string.radio_intro), style = EsType.BodyDim)
        Gap(14.dp)

        if (radio.running || snap == null) {
            val progress = if (radio.startedAt == 0L) 0f else ((now - radio.startedAt).toFloat() / radio.durationMs).coerceIn(0f, 1f)
            Panel(Modifier.fillMaxWidth()) {
                LiveRow(Glyph.WIFI, stringResource(R.string.radio_wifi), null)
                LiveRow(Glyph.BLUETOOTH, stringResource(R.string.radio_ble), radio.liveBle)
                LiveRow(Glyph.NETWORK, stringResource(R.string.radio_lan), radio.liveLan)
                Gap(10.dp)
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = Es.Yellow,
                    trackColor = Es.Panel2,
                    drawStopIndicator = {},
                )
            }
        } else {
            Panel(Modifier.fillMaxWidth()) {
                StatusLine(stringResource(R.string.radio_wifi), snap.wifiStatus, onRetry = vm::runRadioCheck)
                StatusLine(stringResource(R.string.radio_ble), snap.bleStatus, onRetry = vm::runRadioCheck)
                StatusLine(
                    stringResource(R.string.radio_lan),
                    snap.lanStatus,
                    detail = snap.networkName?.let { stringResource(R.string.radio_connected, it) },
                    onRetry = vm::runRadioCheck,
                )
            }
            if (!snap.wifiFresh && snap.wifiStatus.state == CheckState.PARTIAL) {
                Gap(8.dp)
                Text(
                    stringResource(R.string.radio_scan_limit, formatCountdown(radio.nextWifiScanAt - now)),
                    style = EsType.Small.copy(color = Es.Yellow),
                )
            }
            if (snap.lanStatus.reason == app.eyeshine.model.SkipReason.NOT_ON_WIFI) {
                Gap(8.dp)
                Text(stringResource(R.string.radio_not_on_wifi), style = EsType.Small)
            }
        }

        Gap(18.dp)
        if (flagged.isNotEmpty()) {
            Label(stringResource(R.string.radio_flagged), color = Es.Yellow)
            flagged.forEach { sf ->
                FindingCard(sf, onSpeak = vm::speak, action = bleFindAction(sf.finding, onFind = { finding = it }))
            }
            Gap(10.dp)
        } else if (snap != null && !radio.running) {
            Text(stringResource(R.string.radio_nothing_flagged), style = EsType.Body)
            Gap(10.dp)
        }
        if (notes.isNotEmpty()) {
            Label(stringResource(R.string.radio_notes))
            notes.forEach { sf ->
                FindingCard(sf, action = bleFindAction(sf.finding, onFind = { finding = it }))
            }
            Gap(10.dp)
        }

        if (snap != null) {
            Nearby(snap.wifi, snap.ble, snap.lan, flaggedKeys, onFind = { finding = it })
        }

        Gap(20.dp)
        ButtonRow {
            GhostButton(
                stringResource(R.string.radio_rescan),
                vm::runRadioCheck,
                Modifier.weight(1f),
                enabled = !radio.running,
            )
            PrimaryButton(
                stringResource(R.string.radio_next),
                { vm.goTo(Step.LIGHTS) },
                Modifier.weight(1.3f),
                enabled = !radio.running,
            )
        }
    }

    finding?.let { address ->
        val device = snap?.ble?.firstOrNull { it.address == address }
        BleFinderDialog(container, address, device?.name ?: address, onClose = { finding = null })
    }
}

private fun bleFindAction(f: app.eyeshine.model.Finding, onFind: (String) -> Unit): (@Composable () -> Unit)? {
    if (f.kind != FindingKind.BLE_DEVICE) return null
    val address = f.params[app.eyeshine.model.ParamKeys.ADDRESS] ?: return null
    return {
        Text(
            stringResource(R.string.radio_find),
            style = EsType.Small.copy(color = Es.Yellow),
            modifier = Modifier.padding(end = 18.dp, top = 6.dp, bottom = 6.dp).clickableSimple { onFind(address) },
        )
    }
}

@Composable
private fun LiveRow(glyph: Glyph, label: String, count: Int?) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        GlyphIcon(glyph, size = 20.dp, color = Es.TextDim)
        Text(label, style = EsType.Title, modifier = Modifier.weight(1f).padding(start = 12.dp))
        Text(
            if (count == null || count == 0) stringResource(R.string.radio_scanning) else stringResource(R.string.radio_found, count),
            style = EsType.Mono,
        )
    }
}

private enum class NearbyTab { WIFI, BLE, LAN }

@Composable
private fun Nearby(
    wifi: List<WifiAp>,
    ble: List<BleDevice>,
    lan: List<LanDevice>,
    flaggedKeys: Set<String>,
    onFind: (String) -> Unit,
) {
    val context = LocalContext.current
    var tab by rememberSaveable { mutableStateOf(NearbyTab.WIFI) }
    Label(stringResource(R.string.radio_nearby))
    Gap(4.dp)
    Text(stringResource(R.string.radio_nearby_hint), style = EsType.Small)
    Gap(10.dp)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TabChip(stringResource(R.string.radio_wifi_tab) + " ${wifi.size}", tab == NearbyTab.WIFI) { tab = NearbyTab.WIFI }
        TabChip(stringResource(R.string.radio_ble_tab) + " ${ble.size}", tab == NearbyTab.BLE) { tab = NearbyTab.BLE }
        TabChip(stringResource(R.string.radio_lan_tab) + " ${lan.size}", tab == NearbyTab.LAN) { tab = NearbyTab.LAN }
    }
    Gap(8.dp)
    Panel(Modifier.fillMaxWidth(), padding = 10.dp) {
        when (tab) {
            NearbyTab.WIFI -> if (wifi.isEmpty()) Empty() else wifi.forEach { ap ->
                val flagged = "wifi:${ap.bssid.lowercase()}" in flaggedKeys
                DeviceRow(
                    name = ap.ssid.ifBlank { context.getString(R.string.radio_hidden_network) },
                    detail = "${ap.bssid} · ${ap.frequencyMhz} MHz",
                    rssi = ap.rssi,
                    flagged = flagged,
                )
            }
            NearbyTab.BLE -> if (ble.isEmpty()) Empty() else ble.forEach { d ->
                val flagged = "ble:${d.address.uppercase()}" in flaggedKeys
                val brand = CameraSignatures.brandOf(d.companyIds)
                DeviceRow(
                    name = d.name ?: brand?.let { "$it device" } ?: context.getString(R.string.radio_unnamed),
                    detail = listOfNotNull(d.address, brand?.takeIf { d.name != null }).joinToString(" · "),
                    rssi = d.maxRssi,
                    flagged = flagged,
                    onFind = { onFind(d.address) },
                )
            }
            NearbyTab.LAN -> if (lan.isEmpty()) Empty() else lan.forEach { d ->
                val flagged = "lan:${d.key}" in flaggedKeys
                DeviceRow(
                    name = d.name,
                    detail = listOfNotNull(d.address, d.details["model"], d.services.take(2).joinToString().ifBlank { null }).joinToString(" · "),
                    rssi = null,
                    flagged = flagged,
                )
            }
        }
    }
}

@Composable
private fun Empty() = Text(stringResource(R.string.radio_empty), style = EsType.Small, modifier = Modifier.padding(6.dp))

@Composable
private fun TabChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Es.Yellow else Es.Panel2)
            .clickableSimple(onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(text, style = EsType.Small.copy(color = if (selected) Es.OnYellow else Es.Text))
    }
}

@Composable
private fun DeviceRow(name: String, detail: String, rssi: Int?, flagged: Boolean, onFind: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(name, style = EsType.Body.copy(color = if (flagged) Es.Yellow else Es.Text), maxLines = 1)
            Text(detail, style = EsType.Mono, maxLines = 1)
        }
        if (onFind != null) {
            Text(
                stringResource(R.string.radio_find),
                style = EsType.Small.copy(color = Es.Yellow),
                modifier = Modifier.padding(horizontal = 8.dp).clickableSimple(onFind),
            )
        }
        if (flagged) Tag(stringResource(R.string.unplug_flag), Tone.FLAG, Modifier.padding(end = 8.dp))
        if (rssi != null) {
            Column(horizontalAlignment = Alignment.End) {
                SignalBars(rssi, highlight = flagged)
                Text("$rssi dBm", style = EsType.Mono)
            }
        }
    }
}
