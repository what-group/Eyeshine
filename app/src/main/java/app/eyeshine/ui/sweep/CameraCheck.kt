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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.eyeshine.AppContainer
import app.eyeshine.R
import app.eyeshine.capability.Perms
import app.eyeshine.model.RoomCatalog
import app.eyeshine.model.SkipReason
import app.eyeshine.model.VisionKind
import app.eyeshine.model.VisionMark
import app.eyeshine.sensors.CoverageMap
import app.eyeshine.sensors.LightMonitor
import app.eyeshine.sensors.MotionMonitor
import app.eyeshine.sensors.OrientationMonitor
import app.eyeshine.ui.components.ButtonRow
import app.eyeshine.ui.components.CoverageRing
import app.eyeshine.ui.components.Gap
import app.eyeshine.ui.components.GhostButton
import app.eyeshine.ui.components.Headline
import app.eyeshine.ui.components.Label
import app.eyeshine.ui.components.LinkText
import app.eyeshine.ui.components.Page
import app.eyeshine.ui.components.Panel
import app.eyeshine.ui.components.PrimaryButton
import app.eyeshine.ui.components.StepHeader
import app.eyeshine.ui.components.Tag
import app.eyeshine.ui.components.Tone
import app.eyeshine.ui.theme.Es
import app.eyeshine.ui.theme.EsType
import app.eyeshine.vision.CameraRig
import app.eyeshine.vision.CloseLookGuide
import app.eyeshine.vision.Directions
import app.eyeshine.vision.TorchBlinker
import app.eyeshine.vision.VisionSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** What a camera check reports when the user moves on. */
data class CameraCheckResult(
    val coverage: List<Boolean>,
    val marks: Int,
    val coverageAvailable: Boolean,
    val closeLookSpots: Int = 0,
    val closeLookChecked: Int = 0,
    val closeLookZoom: Float = 1f,
    val closeLookOptical: Boolean = false,
)

private enum class LensPhase { PAN, CLOSE }

/** "3×", "3.6×". */
fun zoomText(z: Float): String =
    if (abs(z - z.roundToInt()) < 0.05f) "${z.roundToInt()}×" else String.format(Locale.US, "%.1f×", z)

/**
 * Takes a full-resolution photo of each new mark, one at a time. For the lens check the
 * torch is held on for the photo so the glint shows, then blinking resumes.
 */
private class EvidencePhotos(private val rig: CameraRig, private val scope: CoroutineScope, private val dir: File) {
    var session: VisionSession? = null
    private val busy = AtomicBoolean(false)
    private val taken = AtomicInteger(0)

    fun take(mark: VisionMark, onSaved: (String) -> Unit) {
        if (!rig.photoAvailable || taken.get() >= MAX_PHOTOS || !busy.compareAndSet(false, true)) return
        scope.launch {
            try {
                val blinker = session?.blinker
                val blinking = blinker?.running == true
                val torch = mark.kind == VisionKind.LENS && rig.hasTorch
                if (torch) {
                    blinker?.stop()
                    rig.setTorch(true)
                    delay(250)
                }
                val file = File(dir, "photo_${mark.kind.name.lowercase(Locale.ROOT)}_${mark.seenAt}_${mark.id}.jpg")
                val path = rig.takePhoto(file)
                if (torch) {
                    rig.setTorch(false)
                    if (blinking) blinker.start()
                }
                if (path != null) {
                    taken.incrementAndGet()
                    onSaved(path)
                }
            } finally {
                busy.set(false)
            }
        }
    }

    companion object {
        const val MAX_PHOTOS = 40
    }
}

/**
 * One camera check (IR or lens). Marks are anchored to world directions, so they stay on
 * the right spot as you pan, and the phone buzzes when you point back at one.
 *
 * With [spots], the lens check has a second phase, the close look: the room's hiding
 * spots one by one, from three angles each, zoomed in (through the telephoto lens when
 * the phone has one).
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
    onPhoto: (VisionMark, String) -> Unit,
    onDone: (CameraCheckResult) -> Unit,
    onSkip: () -> Unit,
    footer: @Composable () -> Unit = {},
    spots: List<String> = emptyList(),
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
    val guide = remember(spots) { if (kind == VisionKind.LENS && spots.isNotEmpty()) CloseLookGuide(spots) else null }
    // Read on the camera thread: the close-look spot a new mark belongs to.
    val closeSpot = remember { AtomicReference<String?>(null) }
    val photos = remember { EvidencePhotos(rig, scope, evidenceDir) }
    val session = remember {
        VisionSession(rig, orientation, evidenceDir) { raw ->
            val mark = if (raw.kind == VisionKind.LENS) raw.copy(spot = closeSpot.get()) else raw
            onMark(mark)
            photos.take(mark) { path -> onPhoto(mark, path) }
        }.also {
            it.kind = kind
            photos.session = it
        }
    }
    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }

    var phase by remember { mutableStateOf(LensPhase.PAN) }
    var useFront by remember { mutableStateOf(false) }
    var cameraFailed by remember { mutableStateOf(false) }
    var bound by remember { mutableStateOf(false) }
    var maxZoom by remember { mutableFloatStateOf(1f) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var activeLensRatio by remember { mutableStateOf<Float?>(null) }
    var usedOptical by remember { mutableStateOf(false) }
    var covered by remember { mutableStateOf(coverage.covered()) }
    var heading by remember { mutableStateOf<Float?>(null) }
    var marks by remember { mutableIntStateOf(0) }
    var pointing by remember { mutableStateOf(false) }
    var guideView by remember { mutableStateOf(guide?.view()) }
    var showTube by remember { mutableStateOf(false) }
    val still by motion.still.collectAsState()
    val overlay by session.overlay.collectAsState()

    // Noise reduction is only known for the main rear camera.
    val noiseReductionOff = caps.noiseReductionOff && !useFront
    // Close looks zoom through the telephoto lens if there is one, else 2× digital.
    val tele = caps.teleRatio
    val closeZoom = when {
        tele != null && maxZoom >= tele * 0.98f -> min(maxZoom, tele * 1.02f)
        maxZoom >= 2f -> 2f
        else -> 1f
    }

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
        bound = false
        session.blinker?.stop()
        session.blinker = null
        val cam = runCatching { rig.bind(lifecycleOwner, previewView, useFront, session.executor, session.analyzer) }.getOrNull()
        if (cam == null) {
            cameraFailed = true
            return@LaunchedEffect
        }
        cameraFailed = false
        delay(400)
        maxZoom = rig.maxZoom
        bound = true
    }

    // Zoom and exposure, again whenever the zoom changes.
    LaunchedEffect(bound, zoom) {
        if (!bound) return@LaunchedEffect
        rig.setZoom(zoom)
        when (kind) {
            VisionKind.IR -> rig.setCaptureOptions(
                longExposure = caps.manualCameraControl && !useFront,
                aeLock = false,
                noiseReductionOff = noiseReductionOff,
            )
            VisionKind.LENS -> {
                // Let exposure settle with the torch off, lock it, then start blinking.
                session.blinker?.stop()
                rig.setCaptureOptions(longExposure = false, aeLock = false, noiseReductionOff = noiseReductionOff)
                delay(600)
                rig.setCaptureOptions(longExposure = false, aeLock = true, noiseReductionOff = noiseReductionOff)
                if (rig.hasTorch && !showTube) {
                    val blinker = session.blinker ?: TorchBlinker(scope, rig::setTorch).also { session.blinker = it }
                    blinker.start()
                }
            }
        }
    }

    // Coverage map, mark count, "pointing at a mark" buzz and the close-look guide.
    LaunchedEffect(Unit) {
        var last = System.currentTimeMillis()
        var lastBuzz = 0L
        var tick = 0
        while (true) {
            delay(100)
            val now = System.currentTimeMillis()
            val dt = now - last
            last = now
            val r = orientation.rotation()
            val axis = r?.let { Directions.cameraAxis(it, rig.front) }
            if (guide != null && phase == LensPhase.CLOSE) {
                when (guide.tick(dt, motion.angularSpeedDps, axis)) {
                    CloseLookGuide.Event.ANGLE_DONE -> container.beeper.beep()
                    CloseLookGuide.Event.SPOT_DONE -> {
                        container.beeper.twice()
                        container.haptics.tick()
                    }
                    CloseLookGuide.Event.ALL_DONE -> {
                        container.beeper.done()
                        container.haptics.tick()
                    }
                    null -> Unit
                }
                closeSpot.set(guide.currentSpot)
                guideView = guide.view()
            }
            if (++tick % 5 == 0) {
                marks = session.engine(kind).markCount
                covered = coverage.covered()
                val ratio = caps.lensRatio(rig.activePhysicalId)
                activeLensRatio = ratio
                if (phase == LensPhase.CLOSE && ratio != null && ratio >= 1.8f) usedOptical = true
            }
            if (axis == null) continue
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
        }
    }

    fun finish() {
        session.blinker?.stop()
        val close = phase == LensPhase.CLOSE
        onDone(
            CameraCheckResult(
                coverage = coverage.covered(),
                marks = session.engine(kind).markCount,
                coverageAvailable = caps.directionMap,
                closeLookSpots = guide?.spots?.size ?: 0,
                closeLookChecked = if (close) guide?.checked ?: 0 else 0,
                closeLookZoom = if (close) zoom else 1f,
                closeLookOptical = usedOptical,
            ),
        )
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
            Column(Modifier.align(Alignment.TopStart).padding(10.dp)) {
                Row {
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
                if (zoom > 1.05f) {
                    Spacer(Modifier.height(6.dp))
                    val ratio = activeLensRatio
                    val zoomTag = when {
                        ratio != null && ratio >= 1.8f -> stringResource(R.string.cam_zoom_optical, zoomText(zoom))
                        ratio != null -> stringResource(R.string.cam_zoom_digital, zoomText(zoom))
                        else -> stringResource(R.string.cam_zoom_plain, zoomText(zoom))
                    }
                    Tag(zoomTag, Tone.PLAIN, scrim)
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
            // The text scrolls on small screens; the buttons stay put.
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                val view = guideView
                if (guide != null && view != null && phase == LensPhase.CLOSE) {
                    CloseLookInfo(
                        guide = guide,
                        view = view,
                        onSelect = {
                            guide.select(it)
                            guideView = guide.view()
                        },
                        onTube = {
                            session.blinker?.stop()
                            showTube = true
                        },
                    )
                } else {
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
                }
            }
            Gap(8.dp)
            ButtonRow {
                if (closeZoom > 1.05f) {
                    val target = if (zoom > 1.05f) 1f else closeZoom
                    GhostButton(stringResource(R.string.cam_zoom) + " " + zoomText(target), { zoom = target })
                }
                if (kind == VisionKind.IR && caps.frontCamera) {
                    GhostButton(stringResource(if (useFront) R.string.ir_use_back else R.string.ir_use_front), { useFront = !useFront })
                }
                if (guide != null && phase == LensPhase.PAN) {
                    GhostButton(stringResource(R.string.lens_skip_close), { finish() })
                }
                if (guide != null && phase == LensPhase.CLOSE) {
                    GhostButton(
                        stringResource(R.string.close_skip_spot),
                        {
                            guide.skip()
                            guideView = guide.view()
                        },
                        enabled = guideView?.allDone == false,
                    )
                }
            }
            Gap(8.dp)
            if (guide != null && phase == LensPhase.PAN) {
                PrimaryButton(stringResource(R.string.lens_next_close), {
                    phase = LensPhase.CLOSE
                    zoom = closeZoom
                    closeSpot.set(guide.currentSpot)
                    guideView = guide.view()
                    container.beeper.beep()
                }, Modifier.fillMaxWidth())
            } else {
                PrimaryButton(doneLabel, { finish() }, Modifier.fillMaxWidth())
            }
        }
    }

    if (showTube) {
        TubeTrickDialog(
            torchAvailable = rig.hasTorch,
            onTorch = { on -> rig.setTorch(on) },
            onClose = {
                showTube = false
                rig.setTorch(false)
                if (bound && rig.hasTorch) session.blinker?.start()
            },
        )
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
            onPhoto = { mark, path -> vm.attachPhoto(mark, path) },
            onDone = { vm.finishIr(it) },
            onSkip = { vm.skipCameraChecks(SkipReason.PERMISSION_REFUSED) },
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
    val light = remember { LightMonitor(context) }
    DisposableEffect(Unit) {
        light.start()
        onDispose { light.stop() }
    }
    val lux by light.lux.collectAsState()
    var darkSince by remember { mutableStateOf<Long?>(null) }
    val now = rememberNow(200)
    LaunchedEffect(lux) {
        val l = lux
        darkSince = if (l != null && l <= LightMonitor.DARK_LUX) darkSince ?: android.os.SystemClock.elapsedRealtime() else null
    }
    val isDark = darkSince?.let { now - it >= LightMonitor.DARK_HOLD_MS } == true
    LaunchedEffect(isDark) {
        if (isDark) {
            container.haptics.tick()
            delay(700)
            vm.startIr()
        }
    }

    Page {
        StepHeader(3, stringResource(R.string.step_lights))
        Gap(10.dp)
        Headline(stringResource(R.string.lights_title))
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

/**
 * 04: lens check. The torch blinks; anything that reflects like a lens gets marked. Then
 * the close look goes through the room's hiding spots, zoomed in.
 */
@Composable
fun LensStep(vm: SweepViewModel, ui: SweepUi, container: AppContainer) {
    val context = LocalContext.current
    val caps = remember { container.capabilities() }
    if (!caps.torch) {
        var showTube by remember { mutableStateOf(false) }
        Page {
            StepHeader(4, stringResource(R.string.step_lens))
            Gap(10.dp)
            Text(stringResource(R.string.lens_no_torch), style = EsType.Body)
            Gap(8.dp)
            LinkText(stringResource(R.string.tube_link), { showTube = true })
            Gap(16.dp)
            PrimaryButton(
                stringResource(R.string.lens_done),
                { vm.skipLens(SkipReason.NO_HARDWARE) },
                Modifier.fillMaxWidth(),
            )
        }
        if (showTube) TubeTrickDialog(torchAvailable = false, onTorch = {}, onClose = { showTube = false })
        return
    }
    val spots = remember(ui.room) { ui.room?.let { RoomCatalog.spots(context, it) }.orEmpty() }
    CameraCheck(
        kind = VisionKind.LENS,
        container = container,
        sweepId = ui.sweepId,
        title = stringResource(R.string.lens_title),
        intro = stringResource(R.string.lens_intro),
        doneLabel = stringResource(R.string.lens_done),
        onMark = { vm.onVisionMark(it) },
        onPhoto = { mark, path -> vm.attachPhoto(mark, path) },
        onDone = { vm.finishLens(it) },
        onSkip = { vm.skipCameraChecks(SkipReason.PERMISSION_REFUSED) },
        spots = spots,
    )
}
