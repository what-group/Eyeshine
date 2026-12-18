package app.eyeshine.ui.scan

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.eyeshine.R
import app.eyeshine.model.BleDevice
import app.eyeshine.model.FindingKind
import app.eyeshine.model.FindingLevel
import app.eyeshine.model.Places
import app.eyeshine.radio.CameraSignatures
import app.eyeshine.ui.components.Badge
import app.eyeshine.ui.components.Button
import app.eyeshine.ui.components.Group
import app.eyeshine.ui.components.Hint
import app.eyeshine.ui.components.Icon
import app.eyeshine.ui.components.ListRow
import app.eyeshine.ui.components.Muted
import app.eyeshine.ui.components.SectionLabel
import app.eyeshine.ui.components.Segmented
import app.eyeshine.ui.components.Separator
import app.eyeshine.ui.components.Sheet
import app.eyeshine.ui.components.Tone
import app.eyeshine.ui.components.Variant
import app.eyeshine.ui.room.RoomUi
import app.eyeshine.ui.theme.Tokens

private data class Check(val icon: Icon, val label: Int, val ran: Boolean?, val flags: Int, val open: () -> Unit)

class CheckActions(
    val camera: () -> Unit,
    val unplug: () -> Unit,
    val magnet: () -> Unit,
    val places: () -> Unit,
    val tube: () -> Unit,
    val found: () -> Unit,
)

@Composable
fun MoreChecks(ui: RoomUi, actions: CheckActions) {
    val context = LocalContext.current
    val spots = remember { Places.spots(context).size }
    val ch = ui.checks
    val checks = listOf(
        Check(Icon.LENS, R.string.check_row_lens, ch.lens.ran, flagsOf(ui, setOf(FindingKind.LENS_GLINT)), actions.camera),
        Check(Icon.MOON, R.string.check_row_night, ch.ir.ran, flagsOf(ui, setOf(FindingKind.IR_POINT)), actions.camera),
        Check(Icon.PLUG, R.string.check_row_unplug, ch.unplug.ran, flagsOf(ui, unplugKinds), actions.unplug),
        Check(Icon.MAGNET, R.string.check_row_magnet, ch.magnetic.ran, flagsOf(ui, setOf(FindingKind.MAGNETIC_OBJECT)), actions.magnet),
        Check(Icon.TUBE, R.string.tool_tube, null, 0, actions.tube),
    )
    SectionLabel(stringResource(R.string.progress_title), trailing = {
        Hint(stringResource(R.string.progress_hint), stringResource(R.string.progress_hint_label))
    })
    Group {
        checks.forEachIndexed { i, check ->
            if (i > 0) Separator()
            ListRow(
                title = stringResource(check.label),
                icon = check.icon,
                iconTint = if (check.flags > 0) Tokens.colors.destructive else Tokens.colors.foreground,
                onClick = check.open,
                trailing = { CheckBadge(check) },
            )
        }
        Separator()
        ListRow(
            title = stringResource(R.string.tool_places),
            icon = Icon.LIST,
            onClick = actions.places,
            trailing = { Badge(stringResource(R.string.check_places_count, ui.manualChecked.size, spots), if (ui.manualChecked.isEmpty()) Tone.NEUTRAL else Tone.DONE) },
        )
        Separator()
        ListRow(
            title = stringResource(R.string.tool_found),
            icon = Icon.ALERT,
            iconTint = Tokens.colors.destructive,
            onClick = actions.found,
        )
    }
}

private val unplugKinds = setOf(FindingKind.UNPLUG_VANISHED, FindingKind.UNPLUG_MAGNETIC, FindingKind.UNPLUG_NOTHING)

private fun flagsOf(ui: RoomUi, kinds: Set<FindingKind>) =
    ui.findings.count { it.finding.kind in kinds && it.finding.level == FindingLevel.LOOK_CLOSER && !it.dismissed }

@Composable
private fun CheckBadge(check: Check) {
    when {
        check.ran == null -> Unit
        check.flags > 0 -> Badge(pluralStringResource(R.plurals.check_done_flags, check.flags, check.flags), Tone.DANGER)
        check.ran -> Badge(stringResource(R.string.check_done_none), Tone.DONE)
        else -> Unit
    }
}

private enum class NearbyTab { BLE, WIFI, LAN }

@Composable
fun NearbySheet(visible: Boolean, ui: RoomUi, onDismiss: () -> Unit, onFind: (String) -> Unit) {
    var tab by rememberSaveable { mutableStateOf(NearbyTab.BLE) }
    val snap = ui.radio.snapshot
    Sheet(visible = visible, onDismiss = onDismiss, title = stringResource(R.string.scan_nearby)) {
        Muted(stringResource(R.string.scan_nearby_hint), style = Tokens.type.body)
        if (snap == null) return@Sheet
        Segmented(
            options = listOf(
                NearbyTab.BLE to stringResource(R.string.scan_bluetooth, snap.ble.size),
                NearbyTab.WIFI to stringResource(R.string.scan_wifi, snap.wifi.size),
                NearbyTab.LAN to stringResource(R.string.scan_same_wifi, snap.lan.size),
            ),
            selected = tab,
            onSelect = { tab = it },
        )
        Group {
            when (tab) {
                NearbyTab.BLE -> snap.ble.sortedByDescending { it.maxRssi }.forEachIndexed { i, d ->
                    if (i > 0) Separator()
                    ListRow(title = bleName(d), subtitle = strengthLabel(d.maxRssi), icon = Icon.BLUETOOTH, trailing = {
                        Button(stringResource(R.string.finding_find), { onFind(d.address) }, variant = Variant.GHOST)
                    })
                }
                NearbyTab.WIFI -> snap.wifi.sortedByDescending { it.rssi }.forEachIndexed { i, ap ->
                    if (i > 0) Separator()
                    ListRow(title = ap.ssid.ifBlank { stringResource(R.string.scan_hidden) }, subtitle = strengthLabel(ap.rssi), icon = Icon.WIFI)
                }
                NearbyTab.LAN -> snap.lan.forEachIndexed { i, d ->
                    if (i > 0) Separator()
                    ListRow(title = d.name, subtitle = d.details["model"], icon = Icon.NETWORK)
                }
            }
            if (countOf(tab, ui) == 0) Muted(stringResource(R.string.scan_empty), Modifier.padding(16.dp))
        }
    }
}

private fun countOf(tab: NearbyTab, ui: RoomUi): Int {
    val s = ui.radio.snapshot ?: return 0
    return when (tab) {
        NearbyTab.BLE -> s.ble.size
        NearbyTab.WIFI -> s.wifi.size
        NearbyTab.LAN -> s.lan.size
    }
}

@Composable
private fun bleName(d: BleDevice): String =
    d.name ?: CameraSignatures.brandOf(d.companyIds)?.let { stringResource(R.string.scan_brand_device, it) } ?: stringResource(R.string.scan_unnamed)

@Composable
fun strengthLabel(rssi: Int): String = stringResource(
    when {
        rssi >= -60 -> R.string.signal_strong
        rssi >= -75 -> R.string.signal_medium
        else -> R.string.signal_weak
    },
)
