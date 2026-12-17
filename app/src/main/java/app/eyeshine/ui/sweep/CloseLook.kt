package app.eyeshine.ui.sweep

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.eyeshine.R
import app.eyeshine.ui.components.Bullet
import app.eyeshine.ui.components.Gap
import app.eyeshine.ui.components.GhostButton
import app.eyeshine.ui.components.Label
import app.eyeshine.ui.components.LinkText
import app.eyeshine.ui.theme.Es
import app.eyeshine.ui.theme.EsType
import app.eyeshine.vision.CloseLookGuide

/** The close look's panel: which spot, which angle, how long to hold, and all the spots. */
@Composable
fun CloseLookInfo(guide: CloseLookGuide, view: CloseLookGuide.View, onSelect: (Int) -> Unit, onTube: () -> Unit) {
    val total = guide.spots.size
    val spotDone = view.done.getOrElse(view.current) { false }
    Label(stringResource(R.string.close_title) + " · " + stringResource(R.string.close_progress, view.checked, total), color = Es.Yellow)
    Gap(4.dp)
    Text(guide.spots.getOrElse(view.current) { "" }, style = EsType.Title)
    Gap(4.dp)
    val prompt = when {
        view.allDone -> R.string.close_all_done
        spotDone -> R.string.close_spot_done
        view.needsMove -> R.string.close_move
        view.angle <= 0 -> R.string.close_angle_1
        view.angle == 1 -> R.string.close_angle_2
        else -> R.string.close_angle_3
    }
    Text(stringResource(prompt), style = EsType.Body)
    Gap(6.dp)
    LinearProgressIndicator(
        progress = { if (spotDone) 1f else ((view.angle + view.progress) / guide.anglesPerSpot).coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
        color = Es.Yellow,
        trackColor = Es.Panel2,
        drawStopIndicator = {},
    )
    Gap(8.dp)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        guide.spots.forEachIndexed { i, spot ->
            val selected = i == view.current
            val done = view.done.getOrElse(i) { false }
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (selected) Es.Yellow else Es.Panel2)
                    .clickableSimple { onSelect(i) }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            ) {
                Text(
                    (if (done) "✓ " else "") + spot,
                    style = EsType.Small.copy(color = if (selected) Es.OnYellow else Es.Text),
                    maxLines = 1,
                )
            }
        }
    }
    Gap(8.dp)
    Text(stringResource(R.string.close_watch_tip), style = EsType.Small)
    LinkText(stringResource(R.string.tube_link), onTube)
}

/**
 * The tube trick: look down a paper tube with a light next to your eye. A lens shows a
 * tiny steady dot, and the tube blocks the light around it. [onClose] must turn the torch
 * off again.
 */
@Composable
fun TubeTrickDialog(torchAvailable: Boolean, onTorch: (Boolean) -> Unit, onClose: () -> Unit) {
    var torchOn by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Es.Panel2,
        title = { Text(stringResource(R.string.tube_title), style = EsType.Title) },
        text = {
            Column {
                Bullet(stringResource(R.string.tube_1), style = EsType.Small)
                Bullet(stringResource(R.string.tube_2), style = EsType.Small)
                Bullet(stringResource(R.string.tube_3), style = EsType.Small)
                Bullet(stringResource(R.string.tube_4), style = EsType.Small)
                if (torchAvailable) {
                    Gap(10.dp)
                    GhostButton(stringResource(if (torchOn) R.string.tube_torch_off else R.string.tube_torch_on), {
                        torchOn = !torchOn
                        onTorch(torchOn)
                    }, Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = { TextButton(onClose) { Text(stringResource(R.string.action_close), color = Es.Yellow) } },
    )
}
