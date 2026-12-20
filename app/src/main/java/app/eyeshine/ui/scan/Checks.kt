package app.eyeshine.ui.scan

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.eyeshine.R
import app.eyeshine.model.BleDevice
import app.eyeshine.model.FindingKind
import app.eyeshine.model.FindingLevel
import app.eyeshine.model.Places
import app.eyeshine.radio.CameraSignatures
import app.eyeshine.radio.TrackerSignatures
import app.eyeshine.ui.CountDot
import app.eyeshine.ui.components.Button
import app.eyeshine.ui.components.Eye
import app.eyeshine.ui.components.Glyph
import app.eyeshine.ui.components.Group
import app.eyeshine.ui.components.Hint
import app.eyeshine.ui.components.Icon
import app.eyeshine.ui.components.ListRow
import app.eyeshine.ui.components.Muted
import app.eyeshine.ui.components.SectionLabel
import app.eyeshine.ui.components.Segmented
import app.eyeshine.ui.components.Separator
import app.eyeshine.ui.components.Sheet
import app.eyeshine.ui.components.Variant
import app.eyeshine.ui.components.outlined
import app.eyeshine.ui.components.pressScale
import app.eyeshine.ui.room.RoomUi
import app.eyeshine.ui.theme.Tokens
import com.composeunstyled.Text
import com.composeunstyled.UnstyledButton

private data class Check(val icon: Icon, val label: Int, val fill: Color, val ran: Boolean?, val flags: Int, val open: (Offset) -> Unit)

class CheckActions(
    val camera: () -> Unit,
    val unplug: (Offset) -> Unit,
    val magnet: (Offset) -> Unit,
    val listen: (Offset) -> Unit,
    val places: (Offset) -> Unit,
    val tube: () -> Unit,
    val found: () -> Unit,
)

private val RoomyTiles = 560.dp

@Composable
fun MoreChecks(ui: RoomUi, actions: CheckActions) {
    SectionLabel(stringResource(R.string.progress_title), trailing = {
        Hint(stringResource(R.string.progress_hint), stringResource(R.string.progress_hint_label))
    })
    val bigText = LocalDensity.current.fontScale >= 1.5f
    BoxWithConstraints {
        val columns = when {
            bigText -> 2
            maxWidth >= RoomyTiles -> 4
            else -> 3
        }
        CheckTiles(checksOf(ui, actions).chunked(columns))
    }
    Group {
        ListRow(
            title = stringResource(R.string.tool_found),
            icon = Icon.ALERT,
            iconTint = Tokens.colors.alarm,
            onClick = actions.found,
        )
    }
}

@Composable
private fun CheckTiles(rows: List<List<Check>>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { CheckTile(it, wide = row.size == 1, Modifier.weight(1f).fillMaxHeight()) }
            }
        }
    }
}

@Composable
private fun checksOf(ui: RoomUi, actions: CheckActions): List<Check> {
    val context = LocalContext.current
    val spots = remember { Places.spots(context).size }
    val c = Tokens.colors
    val ch = ui.checks
    return listOf(
        Check(Icon.SPARK, R.string.check_row_lens, c.light, ch.lens.ran, flagsOf(ui, setOf(FindingKind.LENS_GLINT))) { actions.camera() },
        Check(Icon.MOON, R.string.check_row_night, if (c.dark) c.card else c.ink, ch.ir.ran, flagsOf(ui, setOf(FindingKind.IR_POINT))) { actions.camera() },
        Check(Icon.PLUG, R.string.check_row_unplug, c.calm, ch.unplug.ran, flagsOf(ui, unplugKinds), actions.unplug),
        Check(Icon.MAGNET, R.string.check_row_magnet, c.leaf, ch.magnetic.ran, flagsOf(ui, setOf(FindingKind.MAGNETIC_OBJECT)), actions.magnet),
        Check(Icon.LIST, R.string.tool_places, c.alarm, if (ui.manualChecked.isEmpty()) null else ui.manualChecked.size >= spots, 0, actions.places),
        Check(Icon.TUBE, R.string.tool_tube, c.signal, null, 0) { actions.tube() },
        Check(Icon.WAVE, R.string.check_row_listen, c.signal, ch.ultrasound.ran, flagsOf(ui, setOf(FindingKind.ULTRASOUND)), actions.listen),
    )
}

@Composable
private fun CheckTile(check: Check, wide: Boolean, modifier: Modifier) {
    val c = Tokens.colors
    val color = if (c.isTone(check.fill)) c.ink else c.eyeWhite
    val label = stringResource(check.label)
    val state = when {
        check.flags > 0 -> pluralStringResource(R.plurals.check_done_flags, check.flags, check.flags)
        check.ran == true -> stringResource(R.string.check_done_none)
        else -> null
    }
    var center by remember { mutableStateOf(Offset.Zero) }
    val source = remember { MutableInteractionSource() }
    UnstyledButton(
        onClick = { check.open(center) },
        modifier = modifier
            .onGloballyPositioned { center = it.boundsInRoot().center }
            .pressScale(source)
            .heightIn(min = if (wide) 64.dp else 104.dp)
            .clip(RoundedCornerShape(Tokens.radius.xl))
            .background(check.fill)
            .outlined(!c.isTone(check.fill), RoundedCornerShape(Tokens.radius.xl))
            .semantics(mergeDescendants = true) {
                contentDescription = label
                if (state != null) stateDescription = state
            },
        indication = LocalIndication.current,
        interactionSource = source,
        contentAlignment = Alignment.TopStart,
    ) {
        if (wide) {
            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TileMark(check, color)
                TileLabel(label, color, Modifier.weight(1f))
            }
        } else {
            Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
                TileMark(check, color)
                TileLabel(label, color)
            }
        }
    }
}

@Composable
private fun TileMark(check: Check, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (check.ran == true) Eye(check.fill, Modifier.size(30.dp), open = 0f, ring = color) else Glyph(check.icon, size = 30.dp, color = color)
        if (check.flags > 0) CountDot(check.flags, color, if (color == Tokens.colors.ink) Tokens.colors.eyeWhite else Tokens.colors.ink)
    }
}

@Composable
private fun TileLabel(label: String, color: Color, modifier: Modifier = Modifier) =
    Text(label, style = Tokens.type.caption, color = color, maxLines = 2, modifier = modifier.clearAndSetSemantics { })

private val unplugKinds = setOf(FindingKind.UNPLUG_VANISHED, FindingKind.UNPLUG_MAGNETIC, FindingKind.UNPLUG_NOTHING)

private fun flagsOf(ui: RoomUi, kinds: Set<FindingKind>) =
    ui.findings.count { it.finding.kind in kinds && it.finding.level == FindingLevel.LOOK_CLOSER && !it.dismissed }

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
                        Button(stringResource(R.string.finding_find), { onFind(d.address) }, variant = Variant.GHOST, compact = true)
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
    d.tracker?.let { stringResource(R.string.scan_tracker_device, TrackerSignatures.label(it.brand)) }
        ?: d.name
        ?: CameraSignatures.brandOf(d.companyIds)?.let { stringResource(R.string.scan_brand_device, it) }
        ?: stringResource(R.string.scan_unnamed)

@Composable
fun strengthLabel(rssi: Int): String = stringResource(
    when {
        rssi >= -60 -> R.string.signal_strong
        rssi >= -75 -> R.string.signal_medium
        else -> R.string.signal_weak
    },
)
