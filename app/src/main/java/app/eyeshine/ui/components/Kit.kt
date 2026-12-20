package app.eyeshine.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.eyeshine.ui.LocalShort
import app.eyeshine.ui.LocalWide
import app.eyeshine.ui.theme.BaseSurface
import app.eyeshine.ui.theme.CardSurface
import app.eyeshine.ui.theme.LightPalette
import app.eyeshine.ui.theme.Tokens
import com.composeunstyled.Indicator
import com.composeunstyled.Text
import com.composeunstyled.TextInput
import com.composeunstyled.Thumb
import com.composeunstyled.Track
import com.composeunstyled.UnstyledButton
import com.composeunstyled.UnstyledHorizontalSeparator
import com.composeunstyled.UnstyledProgress
import com.composeunstyled.UnstyledSwitch
import com.composeunstyled.UnstyledTextField

enum class Variant { PRIMARY, SECONDARY, GHOST, DESTRUCTIVE }

enum class Tone { DANGER, WARN, NEUTRAL, DONE }

private val Pill = RoundedCornerShape(50)
private val FittedMin = 180.dp
private val FittedMax = 420.dp

/** [big] is for Scan alone. [compact] is for choices and actions that sit side by side. */
@Composable
fun Button(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: Variant = Variant.PRIMARY,
    icon: Icon? = null,
    enabled: Boolean = true,
    big: Boolean = false,
    compact: Boolean = false,
) {
    val c = Tokens.colors
    val (bg, fg) = when (variant) {
        Variant.PRIMARY, Variant.DESTRUCTIVE -> c.primary to c.primaryForeground
        Variant.SECONDARY -> c.secondary to c.secondaryForeground
        Variant.GHOST -> Color.Transparent to c.foreground
    }
    val height = when {
        big && !LocalShort.current -> 80.dp
        compact || LocalShort.current -> 48.dp
        else -> 60.dp
    }
    val style = when {
        big -> Tokens.type.label.copy(fontSize = 24.sp, lineHeight = 28.sp)
        compact -> Tokens.type.bodyStrong
        else -> Tokens.type.label
    }
    val source = remember { MutableInteractionSource() }
    UnstyledButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fitted(LocalWide.current && !compact)
            .then(modifier)
            .pressScale(source)
            .heightIn(min = height)
            .clip(Pill)
            .background(if (enabled) bg else bg.copy(alpha = bg.alpha * 0.4f))
            .outlined(variant == Variant.SECONDARY || variant == Variant.GHOST, Pill),
        contentPadding = PaddingValues(horizontal = if (compact) 18.dp else 22.dp, vertical = 10.dp),
        indication = LocalIndication.current,
        interactionSource = source,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) Glyph(icon, size = if (big) 26.dp else 20.dp, color = fg)
            Text(text, style = style, color = fg, textAlign = TextAlign.Center)
        }
    }
}

/** On wide screens a button is as wide as its words, as on a website. Phones keep it full width, for thumbs. */
private fun Modifier.fitted(on: Boolean): Modifier =
    if (on) widthIn(min = FittedMin, max = FittedMax).width(IntrinsicSize.Max) else this

/** Buttons that belong together: next to each other when there is room, otherwise stacked. */
@Composable
fun Actions(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (LocalWide.current) {
        FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
    } else {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

/** Buttons without a strong fill get an edge, or they read as plain text. */
@Composable
fun Modifier.outlined(on: Boolean, shape: Shape): Modifier = if (on) border(1.5.dp, Tokens.colors.input, shape) else this

@Composable
fun IconButton(icon: Icon, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Tokens.colors
    val source = remember { MutableInteractionSource() }
    UnstyledButton(
        onClick = onClick,
        modifier = modifier
            .pressScale(source)
            .size(48.dp)
            .clip(CircleShape)
            .background(c.secondary)
            .outlined(true, CircleShape)
            .semantics { contentDescription = label },
        indication = LocalIndication.current,
        interactionSource = source,
    ) {
        Glyph(icon, size = 22.dp, color = c.secondaryForeground)
    }
}

@Composable
fun Card(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: Dp = 16.dp,
    gap: Dp = 8.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val onTone = Tokens.onTone
    val c = Tokens.colors
    val base = modifier.clip(RoundedCornerShape(Tokens.radius.xl)).background(if (onTone) c.card else c.muted)
    val body: @Composable () -> Unit = {
        val column: @Composable () -> Unit = {
            Column(Modifier.fillMaxWidth().padding(padding), verticalArrangement = Arrangement.spacedBy(gap), content = content)
        }
        if (onTone && !c.dark) BaseSurface(column) else CardSurface(column)
    }
    if (onClick == null) {
        Box(base) { body() }
    } else {
        UnstyledButton(onClick = onClick, modifier = base, indication = LocalIndication.current, contentAlignment = Alignment.TopStart) { body() }
    }
}

@Composable
fun toneColor(tone: Tone): Color = when (tone) {
    Tone.DANGER -> Tokens.colors.alarm
    Tone.WARN -> Tokens.colors.light
    Tone.NEUTRAL, Tone.DONE -> Tokens.colors.secondary
}

@Composable
fun Badge(text: String, tone: Tone, modifier: Modifier = Modifier) {
    val c = Tokens.colors
    val fill = toneColor(tone)
    val color = if (c.isTone(fill)) c.ink else c.foreground
    Row(
        modifier.clip(Pill).background(fill).padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (tone == Tone.DONE) Glyph(Icon.CHECK, size = 12.dp, color = color)
        Text(text, style = Tokens.type.caption, color = color, maxLines = 1)
    }
}

@Composable
fun Separator(modifier: Modifier = Modifier) = UnstyledHorizontalSeparator(Tokens.colors.border, modifier.fillMaxWidth(), 1.dp)

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: (@Composable RowScope.() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Heading(text, Modifier.weight(1f), style = Tokens.type.heading)
        trailing?.invoke(this)
    }
}

@Composable
fun Heading(text: String, modifier: Modifier = Modifier, style: TextStyle = Tokens.type.title) {
    Text(text, style = style, modifier = modifier.semantics { heading() })
}

@Composable
fun Muted(text: String, modifier: Modifier = Modifier, style: TextStyle = Tokens.type.small, align: TextAlign = TextAlign.Unspecified) {
    Text(text, style = style, color = Tokens.colors.mutedForeground, modifier = modifier, textAlign = align)
}

@Composable
fun Switch(checked: Boolean, onChange: (Boolean) -> Unit, label: String) {
    val c = Tokens.colors
    UnstyledSwitch(
        checked = checked,
        onCheckedChange = onChange,
        accessibilityLabel = label,
        modifier = Modifier
            .width(52.dp)
            .height(30.dp)
            .clip(Pill)
            .background(if (checked) c.primary else c.input),
    ) {
        Track(Modifier.fillMaxWidth().fillMaxHeight().padding(4.dp)) {
            Thumb(animationSpec = tween(160), modifier = Modifier.size(22.dp).clip(CircleShape).background(if (checked) c.primaryForeground else c.background))
        }
    }
}

@Composable
fun Progress(value: Float?, modifier: Modifier = Modifier, color: Color = Tokens.colors.foreground) {
    val track = modifier.fillMaxWidth().height(10.dp).clip(Pill).background(Tokens.colors.foreground.copy(alpha = 0.16f))
    if (value == null) {
        UnstyledProgress(track) { Indeterminate(color) }
    } else {
        val animated by animateFloatAsState(value.coerceIn(0f, 1f), tween(250))
        UnstyledProgress(animated, track) {
            Indicator(Modifier.clip(Pill).background(color))
        }
    }
}

@Composable
private fun Indeterminate(color: Color) {
    val t = rememberLoop(1400)
    Box(Modifier.fillMaxWidth().fillMaxHeight()) {
        Box(
            Modifier
                .fillMaxWidth(0.35f)
                .fillMaxHeight()
                .align(BiasAlignment(t * 2.6f - 1.3f, 0f))
                .clip(Pill)
                .background(color),
        )
    }
}

@Composable
fun Steps(current: Int, count: Int, label: String, modifier: Modifier = Modifier) {
    val color = Tokens.colors.foreground
    Row(modifier.clearAndSetSemantics { contentDescription = label }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(count) { i ->
            Box(Modifier.weight(1f).height(10.dp).clip(Pill).background(if (i <= current) color else color.copy(alpha = 0.2f)))
        }
    }
}

@Composable
fun TextField(state: TextFieldState, label: String, placeholder: String, modifier: Modifier = Modifier) {
    val c = Tokens.colors
    val shape = RoundedCornerShape(Tokens.radius.xl)
    var focused by remember { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = Tokens.type.bodyStrong)
        UnstyledTextField(
            state = state,
            accessibilityLabel = label,
            textStyle = Tokens.type.body,
            textColor = c.secondaryForeground,
            cursorBrush = SolidColor(c.secondaryForeground),
            lineLimits = TextFieldLineLimits.SingleLine,
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focused = it.hasFocus }
                .heightIn(min = 56.dp)
                .clip(shape)
                .background(if (Tokens.onTone) c.secondary else c.background)
                .border(2.dp, if (focused) c.foreground else c.input, shape)
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            TextInput(placeholder = { Text(placeholder, color = if (c.dark) c.mutedForeground else LightPalette.mutedForeground) })
        }
    }
}

@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: Icon? = null,
    iconTint: Color = Tokens.colors.foreground,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val row: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (icon != null) IconTile(icon, iconTint)
            Column(Modifier.weight(1f)) {
                Text(title, style = Tokens.type.bodyStrong)
                if (subtitle != null) Muted(subtitle)
            }
            trailing?.invoke(this)
            if (onClick != null && trailing == null) Glyph(Icon.CHEVRON, size = 18.dp, color = Tokens.colors.mutedForeground)
        }
    }
    if (onClick == null) {
        Box(modifier) { row() }
    } else {
        UnstyledButton(onClick = onClick, modifier = modifier, indication = LocalIndication.current, contentAlignment = Alignment.CenterStart) { row() }
    }
}

/** A tone fills the tile and the icon turns ink, because a tone is too pale to draw an icon with. */
@Composable
fun IconTile(icon: Icon, tint: Color, size: Dp = 40.dp) {
    val c = Tokens.colors
    val filled = c.isTone(tint)
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.32f)).background(if (filled) tint else c.secondary).clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Glyph(icon, size = size * 0.55f, color = if (filled) c.ink else tint)
    }
}

@Composable
fun ToggleRow(title: String, subtitle: String?, icon: Icon, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListRow(
        title = title,
        subtitle = subtitle,
        icon = icon,
        onClick = { onChange(!checked) },
        trailing = { Switch(checked, onChange, title) },
    )
}

@Composable
fun Group(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier.fillMaxWidth(), padding = 0.dp, gap = 0.dp) { content() }
}

@Composable
fun TickRow(text: String, checked: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val c = Tokens.colors
    val shape = RoundedCornerShape(Tokens.radius.sm)
    UnstyledButton(
        onClick = onToggle,
        role = Role.Checkbox,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked),
        indication = LocalIndication.current,
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(28.dp).clip(shape).background(if (checked) c.primary else Color.Transparent).border(2.dp, if (checked) c.primary else c.input, shape),
                contentAlignment = Alignment.Center,
            ) {
                if (checked) Glyph(Icon.CHECK, size = 18.dp, color = c.primaryForeground)
            }
            Text(text, style = Tokens.type.body)
        }
    }
}

/** A place to look at. Its eye shuts once it has been checked. */
@Composable
fun CheckRow(text: String, checked: Boolean, iris: Color, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val c = Tokens.colors
    val open by animateFloatAsState(if (checked) 0f else 1f, tween(BLINK_MS, easing = EaseOut), label = "lid")
    val fill by animateColorAsState(if (checked) c.primary else c.secondary, label = "pill")
    val color = if (checked) c.primaryForeground else c.secondaryForeground
    val source = remember { MutableInteractionSource() }
    UnstyledButton(
        onClick = onToggle,
        role = Role.Checkbox,
        modifier = modifier.pressScale(source).fillMaxWidth().heightIn(min = 56.dp).clip(Pill).background(fill).toggleable(checked),
        indication = LocalIndication.current,
        interactionSource = source,
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(Modifier.padding(start = 20.dp, end = 10.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(text, style = Tokens.type.bodyStrong, color = color, modifier = Modifier.weight(1f))
            Eye(iris, Modifier.size(38.dp), open = open, ring = color)
        }
    }
}

private fun Modifier.toggleable(checked: Boolean): Modifier =
    semantics { toggleableState = if (checked) ToggleableState.On else ToggleableState.Off }

@Composable
fun <T> Segmented(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val c = Tokens.colors
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Tokens.radius.xl))
            .background(c.muted)
            .padding(4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (value, label) ->
            val on = value == selected
            UnstyledButton(
                onClick = { onSelect(value) },
                role = Role.RadioButton,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (on) c.primary else Color.Transparent)
                    .semantics { this.selected = on },
                indication = LocalIndication.current,
            ) {
                Text(label, style = Tokens.type.small.copy(fontWeight = FontWeight.Bold), color = if (on) c.primaryForeground else c.foreground, textAlign = TextAlign.Center)
            }
        }
    }
}
