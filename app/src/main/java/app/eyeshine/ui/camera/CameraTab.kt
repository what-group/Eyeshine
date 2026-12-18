package app.eyeshine.ui.camera

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.eyeshine.AppContainer
import app.eyeshine.R
import app.eyeshine.capability.Perms
import app.eyeshine.model.VisionKind
import app.eyeshine.sensors.LightMonitor
import app.eyeshine.ui.components.Button
import app.eyeshine.ui.components.Glyph
import app.eyeshine.ui.components.Heading
import app.eyeshine.ui.components.Icon
import app.eyeshine.ui.components.Muted
import app.eyeshine.ui.room.RoomUi
import app.eyeshine.ui.room.RoomViewModel
import app.eyeshine.ui.theme.Tokens
import com.composeunstyled.Text
import com.composeunstyled.UnstyledButton
import kotlinx.coroutines.delay

@Composable
fun CameraTab(room: RoomViewModel, ui: RoomUi, container: AppContainer) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(Perms.camera(context)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }
    when {
        !allowed -> Gate(Icon.CAMERA, stringResource(R.string.cam_permission), stringResource(R.string.cam_allow)) {
            launcher.launch(android.Manifest.permission.CAMERA)
        }
        !container.openCvReady -> Gate(Icon.ALERT, stringResource(R.string.cam_failed), null) {}
        else -> Ready(room, ui, container)
    }
}

@Composable
private fun Ready(room: RoomViewModel, ui: RoomUi, container: AppContainer) {
    val context = LocalContext.current
    var roomId by remember { mutableLongStateOf(ui.sweepId) }
    LaunchedEffect(Unit) { roomId = room.roomId() }
    val light = remember { LightMonitor(context) }
    DisposableEffect(Unit) {
        light.start()
        onDispose { light.stop() }
    }
    val dark = rememberDark(light)
    val kind = room.cameraMode ?: if (dark) VisionKind.IR else VisionKind.LENS
    Box(Modifier.fillMaxSize().background(Tokens.colors.media)) {
        if (roomId != 0L) {
            key(kind, roomId) {
                CameraView(
                    kind = kind,
                    container = container,
                    sweepId = roomId,
                    auto = room.cameraMode == null,
                    onMark = room::onVisionMark,
                    onPhoto = room::attachPhoto,
                    onSave = { room.saveCamera(kind, it) },
                    closeLookGuide = room.guide,
                    closeLook = room.closeLookOn,
                    onCloseLook = { room.closeLookOn = it },
                )
            }
        }
        ModeChip(kind, room.cameraMode == null, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 10.dp)) {
            room.cameraMode = if (kind == VisionKind.LENS) VisionKind.IR else VisionKind.LENS
        }
    }
}

@Composable
private fun rememberDark(light: LightMonitor): Boolean {
    val lux by light.lux.collectAsState()
    var dark by remember { mutableStateOf(false) }
    val below = lux?.let { it <= LightMonitor.DARK_LUX } == true
    val bright = lux?.let { it > LightMonitor.DARK_LUX * 3 } == true
    LaunchedEffect(below) {
        if (below && !dark) {
            delay(LightMonitor.DARK_HOLD_MS)
            dark = true
        }
    }
    LaunchedEffect(bright) { if (bright) dark = false }
    return dark
}

@Composable
private fun ModeChip(kind: VisionKind, auto: Boolean, modifier: Modifier, onToggle: () -> Unit) {
    val c = Tokens.colors
    val name = stringResource(if (kind == VisionKind.LENS) R.string.cam_mode_lens else R.string.cam_mode_night)
    val other = stringResource(if (kind == VisionKind.LENS) R.string.cam_mode_night else R.string.cam_mode_lens)
    val switchLabel = stringResource(R.string.cam_switch_to, other)
    UnstyledButton(
        onClick = onToggle,
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(50))
            .background(c.media.copy(alpha = 0.55f))
            .semantics { onClick(label = switchLabel) { onToggle(); true } },
        contentPadding = PaddingValues(horizontal = 18.dp),
        indication = LocalIndication.current,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Glyph(if (kind == VisionKind.LENS) Icon.LENS else Icon.MOON, size = 18.dp, color = c.onMedia)
            Text(if (auto) stringResource(R.string.cam_mode_auto_named, name) else name, style = Tokens.type.label, color = c.onMedia)
            Glyph(Icon.FLIP, size = 16.dp, color = c.onMedia.copy(alpha = 0.7f))
        }
    }
}

@Composable
private fun Gate(icon: Icon, text: String, action: String?, onAction: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Glyph(icon, size = 48.dp, color = Tokens.colors.mutedForeground)
        Heading(stringResource(R.string.tab_camera))
        Muted(text, style = Tokens.type.body, align = TextAlign.Center)
        if (action != null) Button(action, onAction, Modifier.fillMaxWidth(), big = true)
    }
}
