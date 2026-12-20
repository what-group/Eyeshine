package app.eyeshine.ui.shared

import androidx.annotation.PluralsRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.eyeshine.R
import app.eyeshine.data.StoredFinding
import app.eyeshine.model.FindingKind
import app.eyeshine.model.Presence
import app.eyeshine.ui.components.SectionLabel

enum class FindingSort(@param:PluralsRes val label: Int) {
    WIFI(R.plurals.group_wifi),
    BLUETOOTH(R.plurals.group_ble),
    NETWORK(R.plurals.group_lan),
    INFRARED(R.plurals.group_ir),
    LENS(R.plurals.group_lens),
    POWER_CUT(R.plurals.group_unplug),
    MAGNETIC(R.plurals.group_magnetic),
    TRACKER(R.plurals.group_tracker),
    MICROPHONE(R.plurals.group_mic),
    ULTRASOUND(R.plurals.group_ultrasound),
}

fun sortOf(kind: FindingKind): FindingSort = when (kind) {
    FindingKind.WIFI_HOTSPOT -> FindingSort.WIFI
    FindingKind.BLE_DEVICE -> FindingSort.BLUETOOTH
    FindingKind.LAN_DEVICE -> FindingSort.NETWORK
    FindingKind.IR_POINT -> FindingSort.INFRARED
    FindingKind.LENS_GLINT -> FindingSort.LENS
    FindingKind.UNPLUG_VANISHED, FindingKind.UNPLUG_NOTHING, FindingKind.UNPLUG_MAGNETIC -> FindingSort.POWER_CUT
    FindingKind.MAGNETIC_OBJECT -> FindingSort.MAGNETIC
    FindingKind.TRACKER -> FindingSort.TRACKER
    FindingKind.MICROPHONE -> FindingSort.MICROPHONE
    FindingKind.ULTRASOUND -> FindingSort.ULTRASOUND
}

/** Sorts come in the order their first finding was made. */
fun groupFindings(findings: List<StoredFinding>): Map<FindingSort, List<StoredFinding>> = findings.groupBy { sortOf(it.finding.kind) }

/** One heading with its findings. Several of one sort share a card that opens, so ten shines don't bury a camera on the Wi-Fi. */
@Composable
fun FindingSection(title: String, findings: List<StoredFinding>, presence: Map<String, Presence>, onOpen: (StoredFinding) -> Unit) {
    if (findings.isEmpty()) return
    SectionLabel(title)
    groupFindings(findings).forEach { (sort, group) ->
        key(sort) {
            if (group.size == 1) {
                FindingRow(group.single(), presence[group.single().finding.key]) { onOpen(group.single()) }
            } else {
                FindingGroup(sort, group, presence, onOpen)
            }
        }
    }
}

@Composable
private fun FindingGroup(sort: FindingSort, findings: List<StoredFinding>, presence: Map<String, Presence>, onOpen: (StoredFinding) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column {
        FindingGroupRow(sort, findings, inRoom = findings.count { presence[it.finding.key] == Presence.IN_ROOM }, open = open, turn = chevronTurn(open)) { open = !open }
        AnimatedVisibility(open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column(Modifier.padding(start = 16.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                findings.forEach { FindingRow(it, presence[it.finding.key]) { onOpen(it) } }
            }
        }
    }
}

/** The chevron points along the line of text, and down once the group is open. */
@Composable
private fun chevronTurn(open: Boolean): Float {
    val down = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -90f else 90f
    val turn by animateFloatAsState(if (open) down else 0f, label = "chevron")
    return turn
}
