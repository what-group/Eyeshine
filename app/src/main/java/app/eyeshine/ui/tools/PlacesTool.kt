package app.eyeshine.ui.tools

import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.eyeshine.AppContainer
import app.eyeshine.R
import app.eyeshine.ui.LocalShort
import app.eyeshine.ui.LocalWide
import app.eyeshine.ui.TopBar
import app.eyeshine.ui.components.BLINK_MS
import app.eyeshine.ui.components.Button
import app.eyeshine.ui.components.CheckRow
import app.eyeshine.ui.components.Heading
import app.eyeshine.ui.components.Headline
import app.eyeshine.ui.components.Muted
import app.eyeshine.ui.components.Variant
import app.eyeshine.ui.components.blink
import app.eyeshine.ui.components.rememberReducedMotion
import app.eyeshine.ui.room.RoomViewModel
import app.eyeshine.ui.screenEdge
import app.eyeshine.ui.theme.Tokens
import app.eyeshine.ui.theme.ToneSurface
import com.composeunstyled.Text
import com.composeunstyled.UnstyledButton
import kotlinx.coroutines.delay

private val SmallestRoom = 390.dp
private val SidePanel = 340.dp
private const val BLINK_GAP_MS = 900L
private const val WIGGLE_GAP_MS = 2_400L

@Composable
fun PlacesScreen(room: RoomViewModel, container: AppContainer, onBack: () -> Unit) {
    val ui by room.ui.collectAsState()
    val needsList = rememberNeedsList()
    var asList by rememberSaveable { mutableStateOf(needsList) }
    val looked = ui.manualChecked
    val toggle: (Int) -> Unit = { spot ->
        container.haptics.tick()
        room.toggleManual(spot)
    }
    Column(Modifier.fillMaxSize().background(Tokens.colors.background)) {
        ToneSurface(Tokens.colors.light) {
            Column(Modifier.background(Tokens.colors.background)) {
                TopBar(null, onBack = onBack, lead = { Headline(stringResource(R.string.tool_places), Tokens.colors.irisOn(Tokens.colors.light), style = Tokens.type.display.copy(fontSize = 38.sp)) })
            }
        }
        val places: @Composable (Modifier) -> Unit = { modifier ->
            BoxWithConstraints(modifier) {
                if (asList || maxHeight < SmallestRoom) PlaceList(looked, toggle) else RoomPicture(looked, toggle)
            }
        }
        val next: @Composable (Modifier) -> Unit = { NextPlace(looked, toggle, asList, it, onSwitch = { asList = !asList }, onDone = onBack) }
        if (LocalWide.current) {
            Row(Modifier.weight(1f)) {
                places(Modifier.weight(1f).fillMaxHeight())
                next(Modifier.width(SidePanel).fillMaxHeight().verticalScroll(rememberScrollState()))
            }
        } else {
            places(Modifier.weight(1f))
            next(Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun rememberNeedsList(): Boolean {
    val context = LocalContext.current
    val talkBack = remember { context.getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled == true }
    return talkBack || LocalDensity.current.fontScale >= 1.5f
}

@Composable
private fun PlaceList(looked: Set<Int>, onToggle: (Int) -> Unit) {
    val names = stringArrayResource(R.array.place_names)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).screenEdge(WindowInsetsSides.Start).padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Muted(stringResource(R.string.places_hint), style = Tokens.type.body)
        roomThings.forEach { CheckRow(names[it.spot], it.spot in looked, it.iris, { onToggle(it.spot) }) }
    }
}

@Composable
private fun RoomPicture(looked: Set<Int>, onToggle: (Int) -> Unit) {
    val next = nextThing(looked)
    val still = rememberReducedMotion()
    var blinking by remember { mutableIntStateOf(-1) }
    LaunchedEffect(still) {
        while (!still) {
            delay(BLINK_GAP_MS)
            blinking = (roomThings.indices - blinking).random()
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
        val unit = minOf(maxWidth / RoomGrid.width, maxHeight / RoomGrid.height)
        val left = (maxWidth - unit * RoomGrid.width) / 2
        val top = (maxHeight - unit * RoomGrid.height) / 2
        Canvas(Modifier.fillMaxSize()) {
            translate(left.toPx(), top.toPx()) {
                scale(unit.toPx(), Offset.Zero) { drawRoom() }
            }
        }
        roomThings.forEachIndexed { i, thing ->
            RoomThing(
                thing,
                unit,
                Modifier.offset(left + unit * thing.box.left, top + unit * thing.box.top),
                looked = thing.spot in looked,
                blinking = blinking == i,
                wiggling = !still && thing == next,
                onClick = { onToggle(thing.spot) },
            )
        }
    }
}

@Composable
private fun RoomThing(thing: Thing, unit: Dp, modifier: Modifier, looked: Boolean, blinking: Boolean, wiggling: Boolean, onClick: () -> Unit) {
    val name = stringArrayResource(R.array.place_names)[thing.spot]
    val state = stringResource(if (looked) R.string.places_checked else R.string.places_unchecked)
    val lid by animateFloatAsState(if (looked) 0f else 1f, tween(BLINK_MS, easing = EaseOut), label = "lid")
    val blink = remember { Animatable(1f) }
    LaunchedEffect(blinking) { if (blinking) blink.blink() else blink.snapTo(1f) }
    val turn = rememberWiggle(wiggling)
    UnstyledButton(
        onClick = onClick,
        role = Role.Checkbox,
        modifier = modifier
            .size(unit * thing.box.width, unit * thing.box.height)
            .semantics {
                contentDescription = name
                stateDescription = state
                toggleableState = if (looked) ToggleableState.On else ToggleableState.Off
            },
        indication = null,
    ) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { rotationZ = turn.value }) {
            scale(size.width / thing.box.width, Offset.Zero) { thing.draw(this, lid * blink.value) }
        }
    }
}

@Composable
private fun rememberWiggle(on: Boolean): Animatable<Float, *> {
    val turn = remember { Animatable(0f) }
    LaunchedEffect(on) {
        turn.animateTo(0f)
        while (on) {
            listOf(7f, -7f, 5f, -5f, 0f).forEach { turn.animateTo(it, tween(90)) }
            delay(WIGGLE_GAP_MS)
        }
    }
    return turn
}

private fun nextThing(looked: Set<Int>): Thing? = roomThings.firstOrNull { it.spot !in looked }

@Composable
private fun NextPlace(looked: Set<Int>, onLook: (Int) -> Unit, asList: Boolean, modifier: Modifier, onSwitch: () -> Unit, onDone: () -> Unit) {
    val names = stringArrayResource(R.array.place_names)
    val lines = stringArrayResource(R.array.place_lines)
    val next = nextThing(looked)
    Column(
        modifier.background(Tokens.colors.background).navigationBarsPadding().screenEdge(WindowInsetsSides.End).padding(top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.places_count, looked.size, roomThings.size), style = Tokens.type.small, modifier = Modifier.weight(1f))
            if (!LocalShort.current) Button(stringResource(if (asList) R.string.places_as_room else R.string.places_as_list), onSwitch, variant = Variant.GHOST, compact = true)
        }
        Column(Modifier.fillMaxWidth().heightIn(min = 80.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Heading(next?.let { names[it.spot] } ?: stringResource(R.string.places_done))
            Text(next?.let { lines[it.spot] } ?: stringResource(R.string.places_done_body), style = Tokens.type.body)
        }
        Box(Modifier.padding(top = 8.dp)) {
            if (next != null) {
                Button(stringResource(R.string.places_next), { onLook(next.spot) }, Modifier.fillMaxWidth())
            } else {
                Button(stringResource(R.string.action_done), onDone, Modifier.fillMaxWidth())
            }
        }
    }
}
