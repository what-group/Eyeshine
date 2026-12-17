package app.eyeshine.ui.sweep

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.eyeshine.AppContainer
import app.eyeshine.R
import app.eyeshine.model.RoomCatalog
import app.eyeshine.model.RoomType
import app.eyeshine.ui.Nav
import app.eyeshine.ui.components.Gap
import app.eyeshine.ui.components.Glyph
import app.eyeshine.ui.components.GlyphIcon
import app.eyeshine.ui.components.Headline
import app.eyeshine.ui.components.Page
import app.eyeshine.ui.components.Panel
import app.eyeshine.ui.components.PrimaryButton
import app.eyeshine.ui.components.StepHeader
import app.eyeshine.ui.theme.Es
import app.eyeshine.ui.theme.EsType

@Composable
fun SweepScreen(vm: SweepViewModel, container: AppContainer, nav: Nav) {
    val ui by vm.ui.collectAsState()
    var confirmExit by rememberSaveable { mutableStateOf(false) }

    BackHandler {
        when {
            ui.readOnly || ui.step == Step.ROOM -> nav.pop()
            !vm.back() -> confirmExit = true
        }
    }

    Column(Modifier.fillMaxSize()) {
        if (!ui.readOnly) StepRail(ui.step, Modifier.statusBarsPadding())
        Box(Modifier.weight(1f)) {
            when (ui.step) {
                Step.ROOM -> RoomStep(onStart = vm::start)
                Step.RADIO -> RadioStep(vm, ui, container)
                Step.LIGHTS -> LightsStep(vm, ui, container)
                Step.LENS -> LensStep(vm, ui, container)
                Step.UNPLUG -> UnplugStep(vm, ui, container)
                Step.SUMMARY -> SummaryStep(vm, ui, container, nav)
            }
        }
    }

    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text(stringResource(R.string.step_exit_title)) },
            text = { Text(stringResource(R.string.step_exit_body)) },
            confirmButton = {
                TextButton({
                    confirmExit = false
                    nav.pop()
                }) { Text(stringResource(R.string.step_exit_confirm), color = Es.Yellow) }
            },
            dismissButton = { TextButton({ confirmExit = false }) { Text(stringResource(R.string.action_cancel), color = Es.Text) } },
            containerColor = Es.Panel2,
        )
    }
}

@Composable
private fun StepRail(current: Step, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Step.entries.forEach { s ->
            val active = s == current
            val done = s.ordinal < current.ordinal
            Box(
                Modifier
                    .weight(1f)
                    .height(26.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (active) Es.Yellow else if (done) Es.Panel2 else Es.Panel),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "%02d".format(s.number),
                    style = EsType.Label.copy(color = if (active) Es.OnYellow else if (done) Es.Text else Es.TextFaint, letterSpacing = EsType.Label.letterSpacing * 0.5f),
                )
            }
        }
    }
}

fun stepLabel(step: Step): Int = when (step) {
    Step.ROOM -> R.string.step_room
    Step.RADIO -> R.string.step_radio
    Step.LIGHTS -> R.string.step_lights
    Step.LENS -> R.string.step_lens
    Step.UNPLUG -> R.string.step_unplug
    Step.SUMMARY -> R.string.step_summary
}

/** 01: pick the room. Each type comes with its own hiding spots. */
@Composable
private fun RoomStep(onStart: (RoomType, String) -> Unit) {
    val context = LocalContext.current
    var room by rememberSaveable { mutableStateOf<RoomType?>(null) }
    var place by rememberSaveable { mutableStateOf("") }
    Page {
        StepHeader(1, stringResource(R.string.step_room))
        Gap(10.dp)
        Headline(stringResource(R.string.room_title))
        Gap(16.dp)
        RoomType.entries.forEach { type ->
            val spots = RoomCatalog.spots(context, type).size
            Panel(
                Modifier.fillMaxWidth().padding(vertical = 5.dp),
                highlight = room == type,
                onClick = { room = type },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlyphIcon(Glyph.ROOM, size = 28.dp, color = if (room == type) Es.Yellow else Es.TextDim)
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text(stringResource(RoomCatalog.title(type)), style = EsType.Title)
                        Text(pluralStringResource(R.plurals.room_spots, spots, spots), style = EsType.Mono)
                    }
                }
            }
        }
        Gap(12.dp)
        OutlinedTextField(
            value = place,
            onValueChange = { place = it.take(80) },
            label = { Text(stringResource(R.string.room_place_label)) },
            placeholder = { Text(stringResource(R.string.room_place_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Es.Yellow,
                unfocusedBorderColor = Es.Line,
                focusedLabelColor = Es.Yellow,
                cursorColor = Es.Yellow,
            ),
        )
        Gap(20.dp)
        PrimaryButton(
            stringResource(R.string.room_start),
            { room?.let { onStart(it, place) } },
            Modifier.fillMaxWidth(),
            enabled = room != null,
        )
    }
}
