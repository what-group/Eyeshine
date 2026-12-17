package app.eyeshine.ui.sweep

import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.eyeshine.AppContainer
import app.eyeshine.R
import app.eyeshine.capability.Perms
import app.eyeshine.model.VisionKind
import app.eyeshine.model.VisionMark
import app.eyeshine.sensors.CoverageMap
import app.eyeshine.sensors.MotionMonitor
import app.eyeshine.sensors.OrientationMonitor
import app.eyeshine.ui.components.ButtonRow
import app.eyeshine.ui.components.CoverageRing
import app.eyeshine.ui.components.Gap
import app.eyeshine.ui.components.GhostButton
import app.eyeshine.ui.components.Label
import app.eyeshine.ui.components.Panel
import app.eyeshine.ui.components.PrimaryButton
import app.eyeshine.ui.components.Tag
import app.eyeshine.ui.components.Tone
import app.eyeshine.ui.theme.Es
import app.eyeshine.ui.theme.EsType
import app.eyeshine.vision.CameraRig
import app.eyeshine.vision.Directions
import app.eyeshine.vision.TorchBlinker
import app.eyeshine.vision.VisionSession
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * One camera check (IR or lens). Marks are anchored to world directions, so they stay on
 * the right spot as you pan, and the phone buzzes when you point back at one.
 */
@Composable
fun CameraCheck(
    kind: VisionKind,
    container: AppContainer,
    sweepId: Long,
    title: String,
    intro: String,
    doneLabel: String,
    onMark: (VisionMark) -> Unit,
    onDone: (coverage: List<Boolean>, marks: Int, coverageAvailable: Boolean) -> Unit,
    onSkip: () -> Unit,
    footer: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    var hasCamera by remember { mutableStateOf(Perms.camera(context)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasCamera = it }

    if (!hasCamera) {
        Column(Modifier.fillMaxSize().padding(20.dp)) {
            Label(title, color = Es.Yellow)
            Gap(10.dp)
            Text(stringResource(R.string.cam_permission), style = EsType.Body)
            Gap(16.dp)
            PrimaryButton(stringResource(R.string.cam_allow), { launcher.launch(android.Manifest.permission.CAMERA) }, Modifier.fillMaxWidth())
            Gap(10.dp)
            GhostButton(stringResource(R.string.cam_skip), onSkip, Modifier.fillMaxWidth())
        }
        return
    }

    if (!container.openCvReady) {
        Column(Modifier.fillMaxSize().padding(20.dp)) {
            Text(stringResource(R.string.cam_failed), style = EsType.Body)
            Gap(16.dp)
            GhostButton(stringResource(R.string.cam_skip), onSkip, Modifier.fillMaxWidth())
        }
        return
    }

    val caps = remember { container.capabilities() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val orientation = remember { OrientationMonitor(context) }
    val motion = remember { MotionMonitor(context) }
    val rig = remember { CameraRig(context) }
    val coverage = remember { CoverageMap() }
    val evidenceDir = remember(sweepId) { File(context.filesDir, "evidence/sweep_$sweepId") }
    val session = remember { VisionSession(rig, orientation, evidenceDir, onMark).also { it.kind = kind } }
    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }

    var useFront by remember { mutableStateOf(false) }
    var cameraFailed by remember { mutableStateOf(false) }
    var zoomed by remember { mutableStateOf(false) }
    var covered by remember { mutableStateOf(coverage.covered()) }
    var heading by remember { mutableStateOf<Float?>(null) }
    var marks by remember { mutableIntStateOf(0) }
    var pointing by remember { mutableStateOf(false) }
    var maxZoom by remember { mutableFloatStateOf(1f) }
    val still by motion.still.collectAsState()
    val overlay by session.overlay.collectAsState()

    // Sensors on while this check is on screen.
    DisposableEffect(Unit) {
        orientation.start()
        motion.start()
        onDispose {
            orientation.stop()
            motion.stop()
            // Torch off while the camera is still bound, then unbind so CameraX stops
            // sending frames, and only then shut the analysis executor down.
            session.blinker?.stop()
            rig.setTorch(false)
            rig.unbind()
            session.close()
        }
    }

    // A dim screen during the IR check, so the phone itself doesn't light the room.
    val activity = LocalActivity.current
    DisposableEffect(kind) {
        val window = activity?.window
        val previous = window?.attributes?.screenBrightness
        if (kind == VisionKind.IR && window != null) {
            window.attributes = window.attributes.apply { screenBrightness = 0.08f }
        }
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            if (window != null) {
                window.attributes = window.attributes.apply {
                    screenBrightness = previous ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                }
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    // Bind the camera (again when switching front/back).
    LaunchedEffect(useFront) {
        session.blinker?.stop()
        session.blinker = null
        val cam = runCatching { rig.bind(lifecycleOwner, previewView, useFront, session.executor, session.analyzer) }.getOrNull()
        if (cam == null) {
            cameraFailed = true
            return@LaunchedEffect
        }
        cameraFailed = false
        zoomed = false
        delay(400)
        maxZoom = rig.maxZoom
        when (kind) {
            VisionKind.IR -> if (caps.manualCameraControl && !useFront) rig.setCaptureOptions(longExposure = true, aeLock = false)
            VisionKind.LENS -> {
                // Let exposure settle with the torch off, lock it, then start blinking.
                delay(600)
                rig.setCaptureOptions(longExposure = false, aeLock = true)
                if (rig.hasTorch) {
                    val blinker = TorchBlinker(scope, rig::setTorch)
                    session.blinker = blinker
                    blinker.start()
                }
            }
        }
    }

    // Coverage map, mark count and "pointing at a mark" buzz.
    LaunchedEffect(Unit) {
        var last = System.currentTimeMillis()
        var lastBuzz = 0L
        var tick = 0
        while (true) {
            delay(100)
            val now = System.currentTimeMillis()
            val dt = now - last
            last = now
            val r = orientation.rotation() ?: continue
            val axis = Directions.cameraAxis(r, rig.front)
            val az = Directions.azimuth(axis)
            val el = Directions.elevation(axis)
            heading = az
            if (abs(el) < 60f && motion.angularSpeedDps < 30f) coverage.add(az, dt)
            val dirs = session.engine(kind).markDirections()
            val nearest = dirs.minOfOrNull { Directions.angleDeg(it, axis) }
            pointing = nearest != null && nearest < 8f
            if (pointing && now - lastBuzz > 450) {
                lastBuzz = now
                container.haptics.proximity(1f - (nearest ?: 8f) / 8f)
            }
            if (++tick % 5 == 0) {
                covered = coverage.covered()
                marks = session.engine(kind).markCount
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(3f / 4f)
                .background(Es.Bg),
        ) {
            AndroidView({ previewView }, Modifier.fillMaxSize())
            Canvas(Modifier.fillMaxSize()) {
                val o = overlay ?: return@Canvas
                val scale = max(size.width / o.imageWidth, size.height / o.imageHeight)
                val dx = (size.width - o.imageWidth * scale) / 2
                val dy = (size.height - o.imageHeight * scale) / 2
                fun map(x: Float, y: Float): Offset {
                    val vx = x * scale + dx
                    return Offset(if (useFront) size.width - vx else vx, y * scale + dy)
                }
                o.candidates.forEach { drawCircle(Es.Yellow.copy(alpha = 0.55f), 10.dp.toPx(), map(it.x, it.y), style = Stroke(1.5.dp.toPx())) }
                o.marks.forEach {
                    val c = map(it.x, it.y)
                    drawCircle(Es.Yellow, 18.dp.toPx(), c, style = Stroke(3.dp.toPx()))
                    drawCircle(Es.Yellow, 3.dp.toPx(), c)
                }
            }
            val scrim = Modifier.background(Es.Bg.copy(alpha = 0.75f), RoundedCornerShape(4.dp))
            Row(Modifier.align(Alignment.TopStart).padding(10.dp)) {
                Tag(stringResource(R.string.cam_marked, marks), if (marks > 0) Tone.FLAG else Tone.PLAIN, scrim)
                Spacer(Modifier.width(6.dp))
                Tag(
                    stringResource(if (still) R.string.cam_steady else R.string.cam_hold_still),
                    if (still) Tone.PLAIN else Tone.NOTE,
                    scrim,
                )
                if (kind == VisionKind.IR && caps.manualCameraControl && !useFront) {
                    Spacer(Modifier.width(6.dp))
                    Tag(stringResource(R.string.ir_long_exposure), Tone.PLAIN, scrim)
                }
            }
            if (caps.directionMap) {
                CoverageRing(covered, Modifier.align(Alignment.TopEnd).padding(10.dp), heading = heading, size = 64.dp)
            }
            val banner = when {
                cameraFailed -> stringResource(R.string.cam_failed)
                overlay?.tooBright == true -> stringResource(R.string.ir_too_bright)
                pointing -> stringResource(R.string.cam_pointing)
                else -> null
            }
            if (banner != null) {
                Text(
                    banner,
                    style = EsType.Small.copy(color = Es.OnYellow),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Es.Yellow)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .navigationBarsPadding(),
        ) {
            Label(title, color = Es.Yellow)
            Gap(4.dp)
            Text(intro, style = EsType.Small)
            Gap(4.dp)
            Text(
                if (caps.directionMap) stringResource(R.string.cam_coverage, (covered.count { it } * 100) / max(1, covered.size))
                else stringResource(R.string.cam_coverage_unavailable),
                style = EsType.Mono,
            )
            footer()
            Spacer(Modifier.weight(1f))
            ButtonRow {
                if (maxZoom >= 2f) {
                    GhostButton(stringResource(R.string.cam_zoom) + if (zoomed) " 1×" else " ${min(maxZoom, 4f).toInt()}×", {
                        zoomed = !zoomed
                        rig.setZoom(if (zoomed) min(maxZoom, 4f) else 1f)
                    })
                }
                if (kind == VisionKind.IR && caps.frontCamera) {
                    GhostButton(stringResource(if (useFront) R.string.ir_use_back else R.string.ir_use_front), { useFront = !useFront })
                }
            }
            Gap(8.dp)
            PrimaryButton(doneLabel, {
                session.blinker?.stop()
                onDone(coverage.covered(), session.engine(kind).markCount, caps.directionMap)
            }, Modifier.fillMaxWidth())
        }
    }
}

/** 03: lights off. The IR check only starts once the light sensor says the room is dark. */
@Composable
fun LightsStep(vm: SweepViewModel, ui: SweepUi, container: AppContainer) {
    if (ui.irStarted) {
        CameraCheck(
            kind = VisionKind.IR,
            container = container,
            sweepId = ui.sweepId,
            title = stringResource(R.string.ir_title),
            intro = stringResource(R.string.ir_intro),
            doneLabel = stringResource(R.string.ir_done),
            onMark = { vm.onVisionMark(it) },
            onDone = { cov, n, available -> vm.finishIr(cov, n, available) },
            onSkip = { vm.skipCameraChecks(app.eyeshine.model.SkipReason.PERMISSION_REFUSED) },
            footer = {
                Gap(4.dp)
                Text(stringResource(R.string.ir_visible_hint), style = EsType.Small)
                Text(stringResource(R.string.ir_front_hint), style = EsType.Small)
            },
        )
        return
    }
    LightsGate(vm, container)
}

@Composable
private fun LightsGate(vm: SweepViewModel, container: AppContainer) {
    val context = LocalContext.current
    val light = remember { app.eyeshine.sensors.LightMonitor(context) }
    DisposableEffect(Unit) {
        light.start()
        onDispose { light.stop() }
    }
    val lux by light.lux.collectAsState()
    var darkSince by remember { mutableStateOf<Long?>(null) }
    val now = rememberNow(200)
    LaunchedEffect(lux) {
        val l = lux
        darkSince = if (l != null && l <= app.eyeshine.sensors.LightMonitor.DARK_LUX) darkSince ?: android.os.SystemClock.elapsedRealtime() else null
    }
    val isDark = darkSince?.let { now - it >= app.eyeshine.sensors.LightMonitor.DARK_HOLD_MS } == true
    LaunchedEffect(isDark) {
        if (isDark) {
            container.haptics.tick()
            delay(700)
            vm.startIr()
        }
    }

    app.eyeshine.ui.components.Page {
        app.eyeshine.ui.components.StepHeader(3, stringResource(R.string.step_lights))
        Gap(10.dp)
        app.eyeshine.ui.components.Headline(stringResource(R.string.lights_title))
        Gap(6.dp)
        Text(stringResource(R.string.lights_intro), style = EsType.BodyDim)
        Gap(24.dp)
        Panel(Modifier.fillMaxWidth(), highlight = isDark) {
            if (light.available) {
                Text(
                    lux?.let { stringResource(R.string.lights_lux, it) } ?: "…",
                    style = EsType.Display.copy(color = if (isDark) Es.Yellow else Es.Text),
                )
                Gap(4.dp)
                Text(stringResource(if (darkSince != null) R.string.lights_dark else R.string.lights_not_dark), style = EsType.Title)
            } else {
                Text(stringResource(R.string.lights_no_sensor), style = EsType.Body)
            }
        }
        Gap(24.dp)
        PrimaryButton(
            stringResource(R.string.lights_start_ir),
            vm::startIr,
            Modifier.fillMaxWidth(),
            enabled = !light.available || darkSince != null,
        )
        Gap(10.dp)
        GhostButton(stringResource(R.string.lights_cant_dark), { vm.roomCantGoDark() }, Modifier.fillMaxWidth())
    }
}

/** 04: lens check. The torch blinks; anything that reflects like a lens gets marked. */
@Composable
fun LensStep(vm: SweepViewModel, ui: SweepUi, container: AppContainer) {
    val caps = remember { container.capabilities() }
    if (!caps.torch) {
        app.eyeshine.ui.components.Page {
            app.eyeshine.ui.components.StepHeader(4, stringResource(R.string.step_lens))
            Gap(10.dp)
            Text(stringResource(R.string.lens_no_torch), style = EsType.Body)
            Gap(16.dp)
            PrimaryButton(
                stringResource(R.string.lens_done),
                { vm.skipLens(app.eyeshine.model.SkipReason.NO_HARDWARE) },
                Modifier.fillMaxWidth(),
            )
        }
        return
    }
    CameraCheck(
        kind = VisionKind.LENS,
        container = container,
        sweepId = ui.sweepId,
        title = stringResource(R.string.lens_title),
        intro = stringResource(R.string.lens_intro),
        doneLabel = stringResource(R.string.lens_done),
        onMark = { vm.onVisionMark(it) },
        onDone = { cov, n, available -> vm.finishLens(cov, n, available) },
        onSkip = { vm.skipCameraChecks(app.eyeshine.model.SkipReason.PERMISSION_REFUSED) },
    )
}
