package app.eyeshine.ui.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.eyeshine.R
import app.eyeshine.model.Places
import app.eyeshine.sensors.SystemTorch
import app.eyeshine.ui.components.Button
import app.eyeshine.ui.components.CheckRow
import app.eyeshine.ui.components.Group
import app.eyeshine.ui.components.Icon
import app.eyeshine.ui.components.Muted
import app.eyeshine.ui.components.Separator
import app.eyeshine.ui.components.Sheet
import app.eyeshine.ui.components.Variant
import app.eyeshine.ui.room.RoomUi
import app.eyeshine.ui.room.RoomViewModel
import app.eyeshine.ui.theme.Tokens
import com.composeunstyled.Text

@Composable
fun PlacesSheet(visible: Boolean, ui: RoomUi, room: RoomViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val spots = remember { Places.spots(context) }
    Sheet(visible = visible, onDismiss = onDismiss, title = stringResource(R.string.tool_places)) {
        Muted(stringResource(R.string.places_hint), style = Tokens.type.body)
        Group {
            spots.forEachIndexed { i, spot ->
                if (i > 0) Separator()
                CheckRow(spot, i in ui.manualChecked, { room.toggleManual(i) }, Modifier.padding(horizontal = 16.dp))
            }
        }
    }
}

@Composable
fun TubeSheet(visible: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val torch = remember { SystemTorch(context) }
    var on by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { torch.release() } }
    Sheet(visible = visible, onDismiss = {
        torch.release()
        on = false
        onDismiss()
    }, title = stringResource(R.string.tube_title)) {
        listOf(R.string.tube_1, R.string.tube_2, R.string.tube_3, R.string.tube_4).forEachIndexed { i, res ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${i + 1}", style = Tokens.type.heading, color = Tokens.colors.glow)
                Text(stringResource(res), style = Tokens.type.body, modifier = Modifier.weight(1f))
            }
        }
        if (torch.available) {
            Button(
                stringResource(if (on) R.string.tube_torch_off else R.string.tube_torch_on),
                {
                    on = !on
                    torch.set(on)
                },
                Modifier.fillMaxWidth(),
                variant = Variant.SECONDARY,
                icon = Icon.TORCH,
            )
        }
    }
}
