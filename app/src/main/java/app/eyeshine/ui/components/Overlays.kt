package app.eyeshine.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.eyeshine.ui.theme.BaseSurface
import app.eyeshine.ui.theme.CardSurface
import app.eyeshine.ui.theme.Tokens
import com.composeunstyled.AnchorSide
import com.composeunstyled.DialogPanel
import com.composeunstyled.DragHandle
import com.composeunstyled.DrawerSnapPoint
import com.composeunstyled.DrawerSnapPoints
import com.composeunstyled.Overlay
import com.composeunstyled.Panel
import com.composeunstyled.Scrim
import com.composeunstyled.Text
import com.composeunstyled.TooltipPanel
import com.composeunstyled.UnstyledButton
import com.composeunstyled.UnstyledDialog
import com.composeunstyled.UnstyledDrawer
import com.composeunstyled.UnstyledDrawerState
import com.composeunstyled.UnstyledTooltip
import com.composeunstyled.Viewport
import kotlinx.coroutines.delay

enum class SheetValue { CLOSED, OPEN }

@Composable
fun rememberSheetState(): UnstyledDrawerState<SheetValue> = remember {
    UnstyledDrawerState(
        initialValue = SheetValue.CLOSED,
        snapPoints = DrawerSnapPoints {
            SheetValue.CLOSED at DrawerSnapPoint.Zero
            SheetValue.OPEN at DrawerSnapPoint.ContentSize
        },
        animationSpec = tween(350),
    )
}

@Composable
fun Sheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val state = rememberSheetState()
    LaunchedEffect(visible) { state.targetValue = if (visible) SheetValue.OPEN else SheetValue.CLOSED }
    BaseSurface {
        val c = Tokens.colors
        UnstyledDrawer(
            state = state,
            onDismissed = { onDismiss() },
            overlay = { Overlay(Modifier.fillMaxSize().background(c.scrim), enter = fadeIn(), exit = fadeOut()) },
        ) {
            Viewport<SheetValue>(windowInsets = WindowInsets.systemBars) {
                Panel(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = Tokens.radius.sheet, topEnd = Tokens.radius.sheet))
                        .background(c.background),
                ) {
                    Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
                        DragHandle(Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp, bottom = 6.dp)) {
                            Box(Modifier.size(width = 40.dp, height = 5.dp).clip(RoundedCornerShape(50)).background(c.input))
                        }
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(max = 640.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (title != null) Heading(title, style = Tokens.type.title)
                            content()
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun Dialog(
    visible: Boolean,
    title: String,
    body: String,
    confirm: String,
    onConfirm: () -> Unit,
    dismiss: String,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
) {
    val c = Tokens.colors
    UnstyledDialog(visible = visible, onDismissRequest = onDismiss, overlay = { Scrim(scrimColor = c.scrim, enter = fadeIn(), exit = fadeOut()) }) {
        DialogPanel(
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(Tokens.radius.xl))
                .background(c.popover)
                .padding(24.dp),
            paneTitle = title,
            enter = scaleIn(initialScale = 0.96f) + fadeIn(),
            exit = fadeOut(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Heading(title)
                Muted(body, style = Tokens.type.body)
                val buttons: @Composable () -> Unit = {
                    Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(dismiss, onDismiss, Modifier.fillMaxWidth(), variant = Variant.SECONDARY)
                        Button(confirm, onConfirm, Modifier.fillMaxWidth(), variant = if (destructive) Variant.DESTRUCTIVE else Variant.PRIMARY, icon = Icon.TRASH.takeIf { destructive })
                    }
                }
                if (c.dark) CardSurface(buttons) else BaseSurface(buttons)
            }
        }
    }
}

@Composable
fun Hint(text: String, label: String) {
    val c = Tokens.colors
    UnstyledTooltip(
        side = AnchorSide.Top,
        sideOffset = 6.dp,
        longPressShowDurationMillis = 4000L,
        panel = {
            TooltipPanel(
                modifier = Modifier
                    .widthIn(max = 260.dp)
                    .clip(RoundedCornerShape(Tokens.radius.lg))
                    .background(c.primary)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Text(text, style = Tokens.type.small, color = c.primaryForeground)
            }
        },
    ) {
        val toaster = LocalToaster.current
        UnstyledButton(
            onClick = { toaster.show(text) },
            modifier = Modifier.size(48.dp).clip(CircleShape).semantics { contentDescription = label },
            indication = LocalIndication.current,
        ) {
            Glyph(Icon.INFO, size = 20.dp, color = c.mutedForeground)
        }
    }
}

class Toaster {
    var message by mutableStateOf<String?>(null)
        private set
    private var serial by mutableStateOf(0)

    fun show(text: String) {
        message = text
        serial++
    }

    @Composable
    fun Host(modifier: Modifier = Modifier) {
        val c = Tokens.colors
        val current = message
        LaunchedEffect(serial) {
            if (current != null) {
                delay(2800)
                message = null
            }
        }
        AnimatedVisibility(
            visible = current != null,
            modifier = modifier,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            Text(
                current.orEmpty(),
                style = Tokens.type.label,
                color = c.primaryForeground,
                modifier = Modifier
                    .padding(16.dp)
                    .clip(RoundedCornerShape(Tokens.radius.lg))
                    .background(c.primary)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

val LocalToaster = staticCompositionLocalOf { Toaster() }

@Composable
fun rememberLoop(periodMs: Int): Float {
    val t = rememberInfiniteTransition(label = "loop")
    val v by t.animateFloat(0f, 1f, infiniteRepeatable(tween(periodMs, easing = LinearEasing), RepeatMode.Restart), label = "loop")
    return v
}
