package app.eyeshine.ui.camera

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.os.SystemClock
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.eyeshine.AppContainer
import app.eyeshine.R
import app.eyeshine.capability.DeviceCapabilities
import app.eyeshine.model.Places
import app.eyeshine.model.VisionKind
import app.eyeshine.model.VisionMark
import app.eyeshine.sensors.CoverageMap
import app.eyeshine.sensors.MotionMonitor
import app.eyeshine.sensors.OrientationMonitor
import app.eyeshine.sensors.rememberScreenRotation
import app.eyeshine.ui.LocalWide
import app.eyeshine.ui.components.Button
import app.eyeshine.ui.components.Glyph
import app.eyeshine.ui.components.Heading
import app.eyeshine.ui.components.Headline
import app.eyeshine.ui.components.Icon
import app.eyeshine.ui.components.Progress
import app.eyeshine.ui.components.Sheet
import app.eyeshine.ui.components.TickRow
import app.eyeshine.ui.components.Variant
import app.eyeshine.ui.screenEdge
import app.eyeshine.ui.theme.DarkPalette
import app.eyeshine.ui.theme.Tokens
import app.eyeshine.vision.CameraAbilities
import app.eyeshine.vision.CameraRig
import app.eyeshine.vision.CapturePlan
import app.eyeshine.vision.CloseLookGuide
import app.eyeshine.vision.Exposure
import app.eyeshine.vision.ManualSettings
import app.eyeshine.vision.Directions
import app.eyeshine.vision.GroupColors
import app.eyeshine.vision.SpotBox
import app.eyeshine.vision.SpotGroup
import app.eyeshine.vision.SpotGroups
import app.eyeshine.vision.SpotOverlay
import app.eyeshine.vision.TorchBlinker
import app.eyeshine.vision.VisionOverlay
import app.eyeshine.vision.VisionSession
import com.composeunstyled.Text
import com.composeunstyled.UnstyledButton
import java.io.File
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

private val Glow = DarkPalette.glow
private val Danger = DarkPalette.alarm
private val Ink = DarkPalette.onMedia
private val Shade = DarkPalette.media
private val PlaceTones = listOf(DarkPalette.light, DarkPalette.signal, DarkPalette.calm, DarkPalette.leaf)
private val ControlsWidth = 320.dp

@Composable
fun CameraView(
    kind: VisionKind,
    container: AppContainer,
    sweepId: Long,
    auto: Boolean,
    onMark: (VisionMark) -> Unit,
    onPhoto: (VisionMark, String) -> Unit,
    onSave: (CameraCheckResult) -> Unit,
    closeLookGuide: CloseLookGuide,
    closeLook: Boolean,
    onCloseLook: (Boolean) -> Unit,
    onSwitch: () -> Unit,
    onTooBright: () -> Unit,
    bar: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val rotation = rememberScreenRotation()
    val caps = remember { container.capabilities() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val orientation = remember { OrientationMonitor(context) }
    val motion = remember { MotionMonitor(context) }
    val rig = remember { CameraRig(context) }
    val coverage = remember { CoverageMap() }
    val startedAt = remember { SystemClock.elapsedRealtime() }
    val evidenceDir = remember(sweepId) { File(context.filesDir, "evidence/sweep_$sweepId") }
    val guide = closeLookGuide.takeIf { kind == VisionKind.LENS }
    val shortNames = remember { Places.shortSpots(context) }
    val cameraNames = remember { Places.cameras(context) }
    val groupColors = remember { GroupColors(PlaceTones.size) }
    val closeSpot = remember { AtomicReference<String?>(null) }
    val photos = remember { EvidencePhotos(rig, scope, evidenceDir) }
    val mark by rememberUpdatedState(onMark)
    val photo by rememberUpdatedState(onPhoto)
    val session = remember {
        VisionSession(rig, orientation, evidenceDir) { raw ->
            val m = if (raw.kind == VisionKind.LENS) raw.copy(spot = closeSpot.get()) else raw
            mark(m)
            photos.take(m) { path -> photo(m, path) }
        }.also {
            it.kind = kind
            photos.session = it
        }
    }
    val previewView = remember { PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        } }

    var useFront by remember { mutableStateOf(!caps.rearCamera && caps.frontCamera) }
    var cameraFailed by remember { mutableStateOf(false) }
    var frontOnly by remember { mutableStateOf(!caps.rearCamera && caps.frontCamera) }
    var bound by remember { mutableStateOf(false) }
    var maxZoom by remember { mutableFloatStateOf(1f) }
    var usedOptical by remember { mutableStateOf(false) }
    var covered by remember { mutableStateOf(coverage.covered()) }
    var heading by remember { mutableStateOf<Float?>(null) }
    var marks by remember { mutableIntStateOf(0) }
    var pointing by remember { mutableStateOf(false) }
    var guideView by remember { mutableStateOf(guide?.view()) }
    var voice by remember { mutableStateOf(container.voiceOn) }
    /** The list of places is open: [NO_SPOT] from the button, or the place whose box was tapped. */
    var picking by remember { mutableStateOf<Int?>(null) }
    /** The places the hiding-spot model can recognise; null when it isn't running. */
    var aiCovers by remember { mutableStateOf<Set<Int>?>(null) }
    val still by motion.still.collectAsState()
    val overlay by session.overlay.collectAsState()
    val spotOverlay by session.spots.collectAsState()
    val noiseReductionOff = caps.noiseReductionOff && !useFront
    val closeZoom = closeZoomOf(caps, maxZoom)
    // Camera controls: Auto unless turned by hand. Each check starts on Auto.
    var manual by remember { mutableStateOf(ManualSettings()) }
    var proOpen by remember { mutableStateOf(false) }
    var abilities by remember { mutableStateOf<CameraAbilities?>(null) }
    var live by remember { mutableStateOf<Exposure?>(null) }
    /** Which camera the controls were last set up for: front (true) or back. */
    var boundFront by remember { mutableStateOf<Boolean?>(null) }
    val zoom = if (closeLook && guide != null) closeZoom else manual.zoom ?: 1f
    val save by rememberUpdatedState(onSave)

    fun result() = CameraCheckResult(
        coverage = coverage.covered(),
        marks = session.engine(kind).markCount,
        coverageAvailable = caps.directionMap,
        seconds = ((SystemClock.elapsedRealtime() - startedAt) / 1000).toInt(),
        closeLookSpots = guide?.pickedCount ?: 0,
        closeLookChecked = guide?.checked ?: 0,
        closeLookZoom = if (usedOptical || zoom > 1.05f) zoom else 1f,
        closeLookOptical = usedOptical,
    )

    DisposableEffect(Unit) {
        orientation.start()
        motion.start()
        onDispose {
            save(result())
            orientation.stop()
            motion.stop()
            session.blinker?.stop()
            rig.setTorch(false)
            rig.unbind()
            session.close()
        }
    }
    DimForNight(kind)
    SpeakPlace(container, guide?.currentSpot.takeIf { closeLook })

    // The hiding-spot model needs light, so only the lens check uses it.
    LaunchedEffect(kind) {
        if (kind != VisionKind.LENS) return@LaunchedEffect
        val detector = withContext(Dispatchers.Default) { container.spotDetector }
        if (detector != null) {
            session.enableSpots(detector)
            aiCovers = detector.config.spots.values.toSet()
        }
    }
    // Remember every place the model boxes in this room, to tick it in the list of places.
    LaunchedEffect(spotOverlay) { spotOverlay?.boxes?.filterNot { it.camera }?.forEach { guide?.noteSeen(it.spot) } }

    LaunchedEffect(useFront, rotation) {
        bound = false
        session.blinker?.stop()
        session.blinker = null
        val cam = runCatching { rig.bind(lifecycleOwner, previewView, useFront, rotation, session.executor, session.analyzer) }.getOrNull()
        if (cam == null && !useFront && caps.frontCamera) {
            frontOnly = true
            useFront = true
            return@LaunchedEffect
        }
        if (cam == null) {
            cameraFailed = true
            return@LaunchedEffect
        }
        cameraFailed = false
        delay(400)
        maxZoom = rig.maxZoom
        abilities = rig.abilities()
        // Values set by hand for the other camera may not suit this one. Turning the phone keeps them.
        if (boundFront != null && boundFront != useFront) {
            manual = manual.copy(iso = null, exposureNs = null, focusDiopters = null, aperture = null)
        }
        boundFront = useFront
        bound = true
    }

    // Exposure and focus, set the best way this phone allows for the check (and by hand on top).
    LaunchedEffect(bound, zoom, manual.exposureAndFocus, abilities) {
        if (!bound) return@LaunchedEffect
        rig.setZoom(zoom)
        val plan = CapturePlan.of(
            night = kind == VisionKind.IR,
            abilities = abilities,
            manual = manual,
            aeLock = kind == VisionKind.LENS,
            noiseReductionOff = noiseReductionOff,
            allowLongExposure = !useFront,
        )
        when (kind) {
            VisionKind.IR -> {
                rig.apply(plan)
                session.engine(VisionKind.IR).forgetTracks()
            }
            VisionKind.LENS -> while (true) {
                session.blinker?.stop()
                if (plan.manualExposure) {
                    rig.apply(plan)
                } else {
                    // Metered with the torch off, then locked so the blinking doesn't make it swing.
                    rig.apply(plan.copy(aeLock = false))
                    rig.awaitExposureSettled()
                    rig.apply(plan)
                }
                session.engine(VisionKind.LENS).forgetTracks()
                if (rig.hasTorch) {
                    val blinker = session.blinker ?: TorchBlinker(scope, rig::setTorch).also { session.blinker = it }
                    blinker.start()
                }
                // Exposure set by hand stays as it is; there is nothing to meter.
                if (plan.manualExposure) awaitCancellation()
                // Locked while facing something dark, then turned to a lit room: everything is
                // washed out. Meter again (after giving the new lock a moment to show).
                delay(1_500)
                session.overlay.first { it?.washedOut == true }
            }
        }
    }

    // Night mode picked by the light sensor, which faces you, while the camera sees a lit room.
    val tooBright = overlay?.tooBright == true
    LaunchedEffect(tooBright) {
        if (tooBright && kind == VisionKind.IR && auto) {
            delay(1_500)
            onTooBright()
        }
    }

    LaunchedEffect(Unit) {
        var last = System.currentTimeMillis()
        var lastBuzz = 0L
        var tick = 0
        while (true) {
            delay(100)
            val now = System.currentTimeMillis()
            val dt = now - last
            last = now
            val axis = orientation.rotation()?.let { Directions.cameraAxis(it, rig.front) }
            if (guide != null && closeLook) {
                when (guide.tick(dt, motion.angularSpeedDps, axis)) {
                    CloseLookGuide.Event.ANGLE_DONE -> {
                        container.beeper.beep()
                        container.haptics.tick()
                    }
                    CloseLookGuide.Event.SPOT_DONE, CloseLookGuide.Event.ALL_DONE -> {
                        container.beeper.twice()
                        container.haptics.tick()
                    }
                    null -> Unit
                }
                closeSpot.set(guide.currentSpot)
                guideView = guide.view()
            }
            if (++tick % 5 == 0) {
                live = rig.exposure
                marks = session.engine(kind).markCount
                covered = coverage.covered()
                val ratio = caps.lensRatio(rig.activePhysicalId)
                if (closeLook && ratio != null && ratio >= 1.8f) usedOptical = true
            }
            if (axis == null) continue
            val az = Directions.azimuth(axis)
            heading = az
            if (abs(Directions.elevation(axis)) < 60f && motion.angularSpeedDps < 30f) coverage.add(az, dt)
            val nearest = session.engine(kind).markDirections().minOfOrNull { Directions.angleDeg(it, axis) }
            pointing = nearest != null && nearest < 8f
            if (pointing && now - lastBuzz > 450) {
                lastBuzz = now
                container.haptics.proximity(1f - (nearest ?: 8f) / 8f)
            }
        }
    }

    // During the close look, only the place being checked keeps its box.
    val spotBoxes = spotOverlay?.boxes.orEmpty().filter { guide != null && (!closeLook || (!it.camera && it.spot == guideView?.current)) }
    // Grouped by place: six lamps read "Lamp ×6" once, not six labels on top of each other.
    val spotGroups = remember(spotBoxes) { SpotGroups.of(spotBoxes) }
    val (cameraGroups, placeGroups) = spotGroups.partition { it.camera }
    val placeColors = remember(spotGroups) { groupColors.of(placeGroups.map { it.spot }) }
    val camerasInView = cameraGroups.mapNotNull { cameraNames.getOrNull(it.spot) }.joinToString(", ")

    val problem = when {
        cameraFailed -> stringResource(R.string.cam_failed)
        frontOnly && kind == VisionKind.LENS -> stringResource(R.string.cam_front_only_lens)
        frontOnly -> stringResource(R.string.cam_front_only)
        kind == VisionKind.LENS && useFront -> stringResource(R.string.cam_front_no_light)
        kind == VisionKind.LENS && !rig.hasTorch && bound -> stringResource(R.string.cam_no_torch)
        overlay?.tooBright == true -> stringResource(R.string.cam_too_bright)
        else -> null
    }
    val beginCloseLook = {
        onCloseLook(true)
        closeSpot.set(guide?.currentSpot)
        guideView = guide?.view()
        container.beeper.beep()
    }
    // Not every room has all 14 places: the person ticks the ones this room has first. Once
    // they have, tapping a box goes straight to that place.
    val startCloseLook = { spot: Int? ->
        if (guide != null && guide.hasPicked && spot != null) {
            guide.select(spot)
            beginCloseLook()
        } else {
            picking = spot ?: NO_SPOT
        }
    }
    val place = guideView.takeIf { closeLook }

    val words: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 96.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (guide != null && place != null) {
                CloseLookPanel(guide, place)
                if (problem != null) Message(problem, urgent = true)
            } else {
                Title(kind, found = marks > 0 || cameraGroups.isNotEmpty(), problem = problem != null)
                Message(
                    when {
                        problem != null -> problem
                        pointing -> stringResource(R.string.cam_pointing)
                        marks > 0 -> pluralStringResource(if (kind == VisionKind.LENS) R.plurals.cam_found_lens else R.plurals.cam_found_night, marks, marks)
                        cameraGroups.isNotEmpty() -> stringResource(R.string.cam_in_view, camerasInView)
                        placeGroups.isNotEmpty() -> stringResource(R.string.cam_ai_tap)
                        else -> stringResource(hintOf(kind, auto))
                    },
                    urgent = problem != null || pointing,
                )
            }
        }
    }
    val picture: @Composable (Modifier) -> Unit = { modifier ->
        Box(modifier.clip(RoundedCornerShape(Tokens.radius.sheet)).background(Shade)) {
            AndroidView({ previewView.apply { (parent as? ViewGroup)?.removeView(this) } }, Modifier.fillMaxSize().nightBoost(kind == VisionKind.IR))
            if (guide != null) {
                SpotBoxes(
                    spotOverlay, spotGroups, useFront,
                    nameOf = { g -> (if (g.camera) cameraNames else shortNames.takeIf { it.size == guide.spots.size } ?: guide.spots).getOrNull(g.spot) },
                    colorOf = { g -> if (g.camera) Danger else PlaceTones[placeColors[g.spot] ?: 0] },
                    // Elsewhere, a tap focuses there, unless focus is set by hand.
                    onMiss = { x, y -> if (abilities?.tapFocus == true && manual.focusDiopters == null) rig.focusAt(previewView, x, y) },
                ) { startCloseLook(it) }
            }
            Marks(overlay, useFront)
            if (closeLook || kind == VisionKind.IR) {
                Pills(marks, still, Modifier.align(Alignment.TopStart).padding(12.dp))
                if (caps.directionMap) Coverage(covered, heading, Modifier.align(Alignment.TopEnd).padding(12.dp))
            }
            val a = abilities
            if (proOpen && a != null) {
                ProPanel(
                    abilities = a,
                    manual = manual,
                    live = live,
                    zoomNow = zoom,
                    onChange = { manual = it },
                    onTick = container.haptics::tick,
                    onClose = { proOpen = false },
                    modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp).fillMaxWidth(),
                )
            } else {
                if (a != null && proControls(a).isNotEmpty()) {
                    ProButton(manual = !manual.allAuto, Modifier.align(Alignment.BottomStart).padding(12.dp)) { proOpen = true }
                }
                Column(
                    Modifier.align(Alignment.BottomEnd).padding(12.dp),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    RoundButton(
                        if (voice) Icon.SPEAKER else Icon.SPEAKER_OFF,
                        stringResource(if (voice) R.string.cam_voice_off else R.string.cam_voice_on),
                    ) {
                        voice = !voice
                        container.voiceOn = voice
                    }
                    if (caps.frontCamera && caps.rearCamera && !frontOnly) {
                        FlipButton(stringResource(if (useFront) R.string.cam_back else R.string.cam_front), Modifier) { useFront = !useFront }
                    }
                }
            }
        }
    }
    val actions: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (guide != null && closeLook) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(stringResource(R.string.close_next), {
                        guide.skip()
                        guideView = guide.view()
                        closeSpot.set(guide.currentSpot)
                    }, Modifier.weight(1.5f))
                    Button(stringResource(R.string.close_stop), {
                        onCloseLook(false)
                        closeSpot.set(null)
                    }, Modifier.weight(1f), variant = Variant.SECONDARY)
                }
            } else {
                if (guide != null) Button(stringResource(R.string.cam_close_look), { startCloseLook(null) }, Modifier.fillMaxWidth())
                SwitchCheck(kind, onSwitch)
            }
        }
    }
    if (LocalWide.current) {
        Column(Modifier.fillMaxSize()) {
            bar()
            Row(Modifier.weight(1f).screenEdge(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                picture(Modifier.weight(1f).fillMaxHeight().padding(bottom = 12.dp).navigationBarsPadding())
                Column(Modifier.width(ControlsWidth).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    words()
                    actions()
                }
            }
        }
    } else {
        Column(Modifier.fillMaxSize().statusBarsPadding().screenEdge(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            words()
            picture(Modifier.fillMaxWidth().weight(1f))
            Column {
                actions()
                bar()
            }
        }
    }
    if (guide != null) {
        PlacesSheet(
            visible = picking != null,
            guide = guide,
            tapped = picking?.takeIf { it != NO_SPOT },
            aiCovers = aiCovers,
            onDismiss = { picking = null },
        ) { places ->
            guide.pick(places, first = picking?.takeIf { it != NO_SPOT })
            picking = null
            beginCloseLook()
        }
    }
}

private const val NO_SPOT = -1

/**
 * Which of the 14 places this room has, before the close look starts. The places the AI boxed
 * are ticked, and so are the ones it can't recognise (smoke detectors, holes in walls), which
 * only an eye can rule out. Without the AI every place is ticked, as before.
 */
@Composable
private fun PlacesSheet(
    visible: Boolean,
    guide: CloseLookGuide,
    tapped: Int?,
    aiCovers: Set<Int>?,
    onDismiss: () -> Unit,
    onStart: (Set<Int>) -> Unit,
) {
    val ticks = remember(visible, tapped) {
        guide.spots.indices.map { i ->
            when {
                i == tapped -> true
                guide.hasPicked -> guide.isPicked(i)
                aiCovers == null -> true
                else -> guide.seenByAi(i) || i !in aiCovers
            }
        }.toMutableStateList()
    }
    val aiSaw = stringResource(R.string.close_pick_ai)
    val byEye = stringResource(R.string.close_pick_eye)
    Sheet(visible = visible, onDismiss = onDismiss, title = stringResource(R.string.close_pick_title)) {
        Text(stringResource(R.string.close_pick_hint), style = Tokens.type.body)
        guide.spots.forEachIndexed { i, name ->
            val note = when {
                guide.seenByAi(i) -> aiSaw
                aiCovers != null && i !in aiCovers -> byEye
                else -> null
            }
            TickRow(if (note != null) "$name · $note" else name, ticks[i], onToggle = { ticks[i] = !ticks[i] })
        }
        val n = ticks.count { it }
        Button(
            pluralStringResource(R.plurals.close_pick_go, n, n),
            { onStart(ticks.indices.filter { ticks[it] }.toSet()) },
            Modifier.fillMaxWidth(),
            enabled = n > 0,
        )
    }
}

/** The eyes stay out of the dark: they would be the brightest thing on screen. */
@Composable
private fun Title(kind: VisionKind, found: Boolean, problem: Boolean) {
    val text = stringResource(
        when {
            problem -> R.string.tab_camera
            found -> R.string.cam_look_there
            else -> R.string.cam_looking
        },
    )
    if (kind == VisionKind.LENS && !problem) {
        Headline(text, Tokens.colors.irisOn(Tokens.colors.light))
    } else {
        Heading(text, style = Tokens.type.display)
    }
}

@Composable
private fun Message(text: String, urgent: Boolean) {
    Text(
        text,
        style = Tokens.type.body,
        modifier = Modifier.semantics { liveRegion = if (urgent) LiveRegionMode.Assertive else LiveRegionMode.Polite },
    )
}

@Composable
private fun SwitchCheck(kind: VisionKind, onSwitch: () -> Unit) {
    val lens = kind == VisionKind.LENS
    Button(
        stringResource(if (lens) R.string.cam_try_night else R.string.cam_try_lens),
        onSwitch,
        Modifier.fillMaxWidth(),
        variant = Variant.GHOST,
        icon = if (lens) Icon.MOON else Icon.SPARK,
    )
}

private fun hintOf(kind: VisionKind, auto: Boolean): Int = when {
    kind == VisionKind.IR && auto -> R.string.cam_auto_night
    kind == VisionKind.IR -> R.string.cam_night_hint
    auto -> R.string.cam_auto_lens
    else -> R.string.cam_lens_hint
}

private fun closeZoomOf(caps: DeviceCapabilities, maxZoom: Float): Float {
    val tele = caps.teleRatio
    return when {
        tele != null && maxZoom >= tele * 0.98f -> min(maxZoom, tele * 1.02f)
        maxZoom >= 2f -> 2f
        else -> 1f
    }
}

@Composable
private fun SpeakPlace(container: AppContainer, place: String?) {
    LaunchedEffect(place) { place?.let { container.speaker.speak(it, interrupt = true) } }
}

@Composable
private fun DimForNight(kind: VisionKind) {
    val activity = LocalActivity.current
    DisposableEffect(kind) {
        val window = activity?.window
        val previous = window?.attributes?.screenBrightness
        if (kind == VisionKind.IR && window != null) window.attributes = window.attributes.apply { screenBrightness = 0.15f }
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            if (window != null) {
                window.attributes = window.attributes.apply { screenBrightness = previous ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE }
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }
}

@Composable
private fun Marks(overlay: VisionOverlay?, mirrored: Boolean) {
    Canvas(Modifier.fillMaxSize()) {
        val o = overlay ?: return@Canvas
        val scale = max(size.width / o.imageWidth, size.height / o.imageHeight)
        val dx = (size.width - o.imageWidth * scale) / 2
        val dy = (size.height - o.imageHeight * scale) / 2
        fun map(x: Float, y: Float): Offset {
            val vx = x * scale + dx
            return Offset(if (mirrored) size.width - vx else vx, y * scale + dy)
        }
        o.candidates.forEach { drawCircle(Glow.copy(alpha = 0.6f), 10.dp.toPx(), map(it.x, it.y), style = Stroke(1.5.dp.toPx())) }
        o.marks.forEach {
            val c = map(it.x, it.y)
            drawCircle(Danger, 30.dp.toPx(), c, style = Stroke(6.dp.toPx()))
        }
    }
}

@Composable
private fun Pills(marks: Int, still: Boolean, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Pill(pluralStringResource(R.plurals.cam_marked, marks, marks), if (marks > 0) Danger else Ink)
        if (!still) Pill(stringResource(R.string.cam_hold_still), Glow)
    }
}

/** Where a camera-image point lands on screen, the same way [Marks] places its rings. */
private class ImageFit(width: Float, height: Float, imageWidth: Int, imageHeight: Int, private val mirrored: Boolean, private val screenWidth: Float) {
    val scale = max(width / imageWidth, height / imageHeight)
    private val dx = (width - imageWidth * scale) / 2
    private val dy = (height - imageHeight * scale) / 2

    fun x(ix: Float): Float = (ix * scale + dx).let { if (mirrored) screenWidth - it else it }
    fun y(iy: Float): Float = iy * scale + dy

    fun imageX(sx: Float): Float = ((if (mirrored) screenWidth - sx else sx) - dx) / scale
    fun imageY(sy: Float): Float = (sy - dy) / scale
}

/**
 * What the hiding-spot model sees, boxed and named, with one color for each kind of thing.
 * Tapping a place starts the close look there; a camera in plain sight only gets the focus.
 */
@Composable
private fun SpotBoxes(
    overlay: SpotOverlay?,
    groups: List<SpotGroup>,
    mirrored: Boolean,
    nameOf: (SpotGroup) -> String?,
    colorOf: (SpotGroup) -> Color,
    onMiss: (Float, Float) -> Unit,
    onTap: (Int) -> Unit,
) {
    val measurer = rememberTextMeasurer()
    val labelStyle = Tokens.type.caption.copy(color = Shade)
    val tap by rememberUpdatedState(onTap)
    val miss by rememberUpdatedState(onMiss)
    val shown by rememberUpdatedState(groups.flatMap { it.boxes })
    Canvas(
        Modifier.fillMaxSize().pointerInput(overlay, mirrored) {
            detectTapGestures { pos ->
                val o = overlay
                val hit = if (o == null) {
                    null
                } else {
                    val fit = ImageFit(size.width.toFloat(), size.height.toFloat(), o.imageWidth, o.imageHeight, mirrored, size.width.toFloat())
                    val x = fit.imageX(pos.x)
                    val y = fit.imageY(pos.y)
                    shown.filter { it.contains(x, y) }.minByOrNull { (it.right - it.left) * (it.bottom - it.top) }
                }
                if (hit != null && !hit.camera) tap(hit.spot) else miss(pos.x, pos.y)
            }
        },
    ) {
        val o = overlay ?: return@Canvas
        val fit = ImageFit(size.width, size.height, o.imageWidth, o.imageHeight, mirrored, size.width)
        val pad = 6.dp.toPx()
        fun screen(b: SpotBox): Rect = Rect(min(fit.x(b.left), fit.x(b.right)), fit.y(b.top), max(fit.x(b.left), fit.x(b.right)), fit.y(b.bottom))
        val labels = ArrayList<Rect>()
        for (g in groups) {
            val color = colorOf(g)
            for (b in g.boxes) {
                val r = screen(b)
                if (r.width < 8f || r.height < 8f) continue
                drawRoundRect(color, r.topLeft, r.size, CornerRadius(12.dp.toPx()), style = Stroke(3.dp.toPx()))
            }
            // One label per place, with how many the model sees.
            val name = nameOf(g) ?: continue
            val text = measurer.measure(
                if (g.count > 1) "$name ×${g.count}" else name,
                labelStyle,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
                constraints = Constraints(maxWidth = (size.width * 0.6f).toInt().coerceAtLeast(1)),
            )
            val anchor = screen(g.anchor)
            val chipW = text.size.width + pad * 2
            val chipH = text.size.height + pad
            val chipX = anchor.left.coerceIn(0f, (size.width - chipW).coerceAtLeast(0f))
            var chipY = (anchor.top - chipH - pad).let { if (it < 0f) anchor.top + pad else it }
            // Step below any label already there, and leave this one out if there's still no room.
            var chip = Rect(chipX, chipY, chipX + chipW, chipY + chipH)
            var tries = 0
            while (tries++ < 3) {
                val hit = labels.firstOrNull { it.overlaps(chip) } ?: break
                chipY = hit.bottom + pad / 2
                chip = Rect(chipX, chipY, chipX + chipW, chipY + chipH)
            }
            if (labels.any { it.overlaps(chip) } || chip.bottom > size.height) continue
            labels += chip
            drawRoundRect(color, chip.topLeft, chip.size, CornerRadius(chipH / 2))
            drawText(text, topLeft = Offset(chipX + pad, chipY + pad / 2))
        }
    }
}

@Composable
private fun Pill(text: String, color: Color) {
    Text(
        text,
        style = Tokens.type.caption,
        color = color,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(Shade.copy(alpha = 0.55f)).padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
private fun Coverage(covered: List<Boolean>, heading: Float?, modifier: Modifier) {
    val label = stringResource(R.string.cam_covered, covered.count { it } * 100 / max(1, covered.size))
    CoverageRing(covered, heading, modifier.size(64.dp).semantics { contentDescription = label })
}

@Composable
private fun CoverageRing(covered: List<Boolean>, heading: Float?, modifier: Modifier) {
    Canvas(modifier) {
        val n = covered.size.takeIf { it > 0 } ?: 36
        val sweep = 360f / n
        val stroke = size.minDimension * 0.14f
        val inset = stroke / 2
        drawCircle(Shade.copy(alpha = 0.45f), size.minDimension / 2)
        for (i in 0 until n) {
            drawArc(
                color = if (covered.getOrElse(i) { false }) Glow else Ink.copy(alpha = 0.25f),
                startAngle = -90f + i * sweep + 0.8f,
                sweepAngle = sweep - 1.6f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(width = stroke),
            )
        }
        heading?.let { h ->
            val a = Math.toRadians((h - 90f).toDouble())
            val r = size.minDimension / 2 - stroke * 1.4f
            drawLine(Ink, center, Offset(center.x + (r * cos(a)).toFloat(), center.y + (r * sin(a)).toFloat()), 2.dp.toPx())
        }
    }
}

@Composable
private fun CloseLookPanel(guide: CloseLookGuide, view: CloseLookGuide.View) {
    val spotDone = view.done.getOrElse(view.current) { false }
    val prompt = when {
        view.allDone -> R.string.close_all_done
        spotDone -> R.string.close_spot_done
        view.needsMove -> R.string.close_move
        view.angle <= 0 -> R.string.close_angle_1
        view.angle == 1 -> R.string.close_angle_2
        else -> R.string.close_angle_3
    }
    val place = guide.spots.getOrElse(view.current) { "" }
    Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.close_progress, view.position, view.count), style = Tokens.type.caption)
        Heading(place)
        Text(stringResource(prompt), style = Tokens.type.body)
    }
    Progress(if (spotDone) 1f else (view.angle + view.progress) / guide.anglesPerSpot)
}

/** A round button on the camera picture, with an icon and no words. */
@Composable
private fun RoundButton(icon: Icon, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    UnstyledButton(
        onClick = onClick,
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Shade.copy(alpha = 0.7f))
            .border(1.5.dp, Ink.copy(alpha = 0.6f), CircleShape)
            .semantics { contentDescription = label },
        indication = LocalIndication.current,
        contentAlignment = Alignment.Center,
    ) {
        Glyph(icon, size = 22.dp, color = Ink)
    }
}

@Composable
private fun FlipButton(label: String, modifier: Modifier, onClick: () -> Unit) {
    UnstyledButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp).clip(CircleShape).background(Shade.copy(alpha = 0.7f)).border(1.5.dp, Ink.copy(alpha = 0.6f), CircleShape),
        contentPadding = PaddingValues(horizontal = 18.dp),
        indication = LocalIndication.current,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Glyph(Icon.FLIP, size = 20.dp, color = Ink)
            Text(label, style = Tokens.type.bodyStrong, color = Ink)
        }
    }
}

private val boost = ColorMatrix(
    floatArrayOf(
        0.55f, 1.1f, 0.2f, 0f, 12f,
        0.65f, 1.3f, 0.25f, 0f, 18f,
        0.5f, 1.0f, 0.2f, 0f, 10f,
        0f, 0f, 0f, 1f, 0f,
    ),
)

private fun Modifier.nightBoost(on: Boolean): Modifier =
    if (!on) this else graphicsLayer { renderEffect = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(boost)).asComposeRenderEffect() }
