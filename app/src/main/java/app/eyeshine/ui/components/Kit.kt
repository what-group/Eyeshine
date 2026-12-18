package app.eyeshine.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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

enum class Variant { PRIMARY, SECONDARY, OUTLINE, GHOST, DESTRUCTIVE }

enum class Tone { DANGER, WARN, NEUTRAL, DONE }

@Composable
fun Button(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: Variant = Variant.PRIMARY,
    icon: Icon? = null,
    enabled: Boolean = true,
    big: Boolean = false,
) {
    val c = Tokens.colors
    val (bg, fg) = when (variant) {
        Variant.PRIMARY -> c.primary to c.primaryForeground
        Variant.SECONDARY -> c.secondary to c.secondaryForeground
        Variant.OUTLINE, Variant.GHOST -> Color.Transparent to c.foreground
        Variant.DESTRUCTIVE -> c.destructive to c.destructiveForeground
    }
    val shape = RoundedCornerShape(if (big) Tokens.radius.xl else Tokens.radius.lg)
    UnstyledButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = if (big) 56.dp else 44.dp)
            .clip(shape)
            .background(bg)
            .then(if (variant == Variant.OUTLINE) Modifier.border(1.dp, c.input, shape) else Modifier),
        contentPadding = PaddingValues(horizontal = if (big) 22.dp else 16.dp, vertical = 10.dp),
        indication = LocalIndication.current,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val tint = if (enabled) fg else fg.copy(alpha = 0.45f)
            if (icon != null) Glyph(icon, size = if (big) 20.dp else 18.dp, color = tint)
            Text(text, style = if (big) Tokens.type.heading else Tokens.type.label, color = tint, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun IconButton(icon: Icon, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = Tokens.colors.foreground, filled: Boolean = false) {
    val c = Tokens.colors
    UnstyledButton(
        onClick = onClick,
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(if (filled) c.secondary else Color.Transparent)
            .semantics { contentDescription = label },
        indication = LocalIndication.current,
    ) {
        Glyph(icon, size = 20.dp, color = tint)
    }
}

@Composable
fun Card(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    accent: Color? = null,
    padding: Dp = 16.dp,
    gap: Dp = 8.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Tokens.colors
    val shape = RoundedCornerShape(Tokens.radius.xl)
    val base = modifier
        .clip(shape)
        .background(c.card)
        .border(1.dp, accent?.copy(alpha = 0.55f) ?: c.border, shape)
    val body: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().padding(padding), verticalArrangement = Arrangement.spacedBy(gap), content = content)
    }
    if (onClick == null) {
        Box(base) { body() }
    } else {
        UnstyledButton(onClick = onClick, modifier = base, indication = LocalIndication.current, contentAlignment = Alignment.TopStart) { body() }
    }
}

@Composable
fun toneColor(tone: Tone): Color = when (tone) {
    Tone.DANGER -> Tokens.colors.destructive
    Tone.WARN -> Tokens.colors.warning
    Tone.NEUTRAL -> Tokens.colors.mutedForeground
    Tone.DONE -> Tokens.colors.foreground
}

@Composable
fun Badge(text: String, tone: Tone, modifier: Modifier = Modifier, solid: Boolean = false) {
    val color = toneColor(tone)
    val c = Tokens.colors
    val shape = RoundedCornerShape(50)
    Row(
        modifier
            .clip(shape)
            .background(if (solid) color else color.copy(alpha = if (tone == Tone.DONE) 0.08f else 0.14f))
            .padding(horizontal = 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        when {
            tone == Tone.DONE -> Glyph(Icon.CHECK, size = 12.dp, color = color)
            !solid -> Box(Modifier.size(6.dp).clip(CircleShape).background(color))
        }
        Text(text, style = Tokens.type.caption, color = if (solid) c.background else color, maxLines = 1)
    }
}

@Composable
fun Separator(modifier: Modifier = Modifier) = UnstyledHorizontalSeparator(Tokens.colors.border, modifier.fillMaxWidth(), 1.dp)

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: (@Composable RowScope.() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text,
            style = Tokens.type.caption,
            color = Tokens.colors.mutedForeground,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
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
            .width(46.dp)
            .height(26.dp)
            .clip(RoundedCornerShape(50))
            .background(if (checked) c.primary else c.input),
    ) {
        Track(Modifier.fillMaxWidth().fillMaxHeight().padding(3.dp)) {
            Thumb(animationSpec = tween(160), modifier = Modifier.size(20.dp).clip(CircleShape).background(if (checked) c.primaryForeground else c.foreground))
        }
    }
}

@Composable
fun Progress(value: Float?, modifier: Modifier = Modifier, color: Color = Tokens.colors.primary) {
    val c = Tokens.colors
    val shape = RoundedCornerShape(50)
    val track = modifier.fillMaxWidth().height(6.dp).clip(shape).background(c.muted)
    if (value == null) {
        UnstyledProgress(track) { Indeterminate(color) }
    } else {
        val animated by animateFloatAsState(value.coerceIn(0f, 1f), tween(250))
        UnstyledProgress(animated, track) {
            Indicator(Modifier.clip(shape).background(color))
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
                .align(BiasStart(t * 2.6f - 1.3f))
                .clip(RoundedCornerShape(50))
                .background(color),
        )
    }
}

private fun BiasStart(bias: Float) = BiasAlignment(bias, 0f)

@Composable
fun TextField(state: TextFieldState, label: String, placeholder: String, modifier: Modifier = Modifier) {
    val c = Tokens.colors
    val shape = RoundedCornerShape(Tokens.radius.lg)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = Tokens.type.label)
        UnstyledTextField(
            state = state,
            accessibilityLabel = label,
            textStyle = Tokens.type.body,
            textColor = c.foreground,
            cursorBrush = SolidColor(c.foreground),
            lineLimits = TextFieldLineLimits.SingleLine,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 46.dp)
                .clip(shape)
                .background(c.background)
                .border(1.dp, c.input, shape)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            TextInput(placeholder = { Text(placeholder, color = c.mutedForeground) })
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
            Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 10.dp),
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

@Composable
fun IconTile(icon: Icon, tint: Color, size: Dp = 36.dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(Tokens.radius.lg)).background(tint.copy(alpha = 0.12f)).clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Glyph(icon, size = size * 0.55f, color = tint)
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
fun CheckRow(text: String, checked: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val c = Tokens.colors
    val shape = RoundedCornerShape(Tokens.radius.sm)
    UnstyledButton(
        onClick = onToggle,
        role = Role.Checkbox,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { toggleableState = if (checked) ToggleableState.On else ToggleableState.Off },
        indication = LocalIndication.current,
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(22.dp).clip(shape).background(if (checked) c.primary else Color.Transparent).border(1.5.dp, if (checked) c.primary else c.ring, shape),
                contentAlignment = Alignment.Center,
            ) {
                if (checked) Glyph(Icon.CHECK, size = 16.dp, color = c.primaryForeground)
            }
            Text(text, style = Tokens.type.body, color = if (checked) c.mutedForeground else c.foreground)
        }
    }
}

@Composable
fun <T> Segmented(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val c = Tokens.colors
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Tokens.radius.lg))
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
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(Tokens.radius.sm))
                    .background(if (on) c.background else Color.Transparent)
                    .semantics { this.selected = on },
                indication = LocalIndication.current,
            ) {
                Text(label, style = Tokens.type.label, color = if (on) c.foreground else c.mutedForeground, maxLines = 1)
            }
        }
    }
}
