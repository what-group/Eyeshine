package app.eyeshine.ui.camera

import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import app.eyeshine.AppContainer
import app.eyeshine.R
import app.eyeshine.capability.Perms
import app.eyeshine.model.VisionKind
import app.eyeshine.sensors.LightMonitor
import app.eyeshine.ui.LocalWide
import app.eyeshine.ui.ReadingWidth
import app.eyeshine.ui.components.Button
import app.eyeshine.ui.components.Glyph
import app.eyeshine.ui.components.Heading
import app.eyeshine.ui.components.Icon
import app.eyeshine.ui.room.RoomUi
import app.eyeshine.ui.room.RoomViewModel
import app.eyeshine.ui.screenEdge
import app.eyeshine.ui.theme.NightSurface
import app.eyeshine.ui.theme.Tokens
import app.eyeshine.ui.theme.ToneSurface
import com.composeunstyled.Text
import kotlinx.coroutines.delay

@Composable
fun CameraTab(room: RoomViewModel, ui: RoomUi, container: AppContainer, bar: @Composable () -> Unit) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(Perms.camera(context)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }
    when {
        !allowed -> Gate(Icon.CAMERA, stringResource(R.string.cam_permission), stringResource(R.string.cam_allow), bar) {
            launcher.launch(android.Manifest.permission.CAMERA)
        }
        !container.openCvReady -> Gate(Icon.ALERT, stringResource(R.string.cam_failed), null, bar) {}
        else -> Ready(room, ui, container, bar)
    }
}

@Composable
private fun Ready(room: RoomViewModel, ui: RoomUi, container: AppContainer, bar: @Composable () -> Unit) {
    val context = LocalContext.current
    var roomId by remember { mutableLongStateOf(ui.sweepId) }
    LaunchedEffect(Unit) { roomId = room.roomId() }
    val light = remember { LightMonitor(context) }
    DisposableEffect(Unit) {
        light.start()
        onDispose { light.stop() }
    }
    val dark = rememberDark(light)
    // Night mode, picked because the light sensor (which faces you) read dark, found the room lit
    // through the camera: stay on the lens check until the sensor reads a lit room again.
    val lux by light.lux.collectAsState()
    val sensorLit = lux?.let { it > LightMonitor.DARK_LUX * 3 } == true
    LaunchedEffect(sensorLit) { if (sensorLit) room.nightVeto = false }
    val kind = room.cameraMode ?: if (dark && !room.nightVeto) VisionKind.IR else VisionKind.LENS
    CheckSurface(kind) {
        Box(Modifier.fillMaxSize().background(Tokens.colors.background)) {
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
                        onSwitch = { room.cameraMode = if (kind == VisionKind.LENS) VisionKind.IR else VisionKind.LENS },
                        onTooBright = { room.nightVeto = true },
                        bar = bar,
                    )
                }
            }
        }
    }
}

/** Finding a lens is on yellow. With the lights off the screen stays dark in every theme. */
@Composable
private fun CheckSurface(kind: VisionKind, content: @Composable () -> Unit) {
    if (kind == VisionKind.LENS) return ToneSurface(Tokens.colors.light, content)
    LightStatusIcons()
    NightSurface(content)
}

@Composable
private fun LightStatusIcons() {
    val view = LocalView.current
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(Unit) {
        val bars = WindowCompat.getInsetsController(window, view)
        val before = bars.isAppearanceLightStatusBars
        bars.isAppearanceLightStatusBars = false
        onDispose { bars.isAppearanceLightStatusBars = before }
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
private fun Gate(icon: Icon, text: String, action: String?, bar: @Composable () -> Unit, onAction: () -> Unit) {
    ToneSurface(Tokens.colors.light) {
        Column(Modifier.fillMaxSize().background(Tokens.colors.background), horizontalAlignment = Alignment.CenterHorizontally) {
            val wide = LocalWide.current
            if (wide) bar() else Box(Modifier.statusBarsPadding())
            Column(
                Modifier.weight(1f).screenEdge().widthIn(max = ReadingWidth).verticalScroll(rememberScrollState()).padding(top = 40.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Glyph(icon, size = 56.dp)
                Heading(stringResource(R.string.tab_camera), style = Tokens.type.display)
                Text(text, style = Tokens.type.body)
                if (action != null) Button(action, onAction, Modifier.fillMaxWidth())
            }
            if (!wide) Box(Modifier.screenEdge()) { bar() }
        }
    }
}
