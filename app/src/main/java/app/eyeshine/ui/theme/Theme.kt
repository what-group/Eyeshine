package app.eyeshine.ui.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.composeunstyled.LocalContentColor
import com.composeunstyled.theme.Theme
import com.composeunstyled.theme.buildThemeV2

@Immutable
data class Palette(
    val dark: Boolean,
    val background: Color,
    val foreground: Color,
    val card: Color,
    val popover: Color,
    val primary: Color,
    val primaryForeground: Color,
    val secondary: Color,
    val secondaryForeground: Color,
    val muted: Color,
    val mutedForeground: Color,
    val border: Color,
    val input: Color,
    val ring: Color,
    val destructive: Color,
    val destructiveForeground: Color,
    val warning: Color,
    val glow: Color,
    val scrim: Color,
    val media: Color,
    val onMedia: Color,
) {
    val alarm = Color(0xFFFF5A36)
    val signal = Color(0xFF8CCBFF)
    val light = Color(0xFFFFCE3A)
    val calm = Color(0xFFFFA9C6)
    val leaf = Color(0xFF35C27E)
    val ink = Color(0xFF1A1230)
    val eyeWhite = Color(0xFFFFFCFA)

    fun isTone(color: Color): Boolean = color == alarm || color == signal || color == light || color == calm || color == leaf

    /** The iris that stands out on a screen of this tone. In the dark theme the iris is where the tone goes. */
    fun irisOn(tone: Color): Color = when {
        dark -> tone
        tone == calm || tone == alarm -> light
        else -> alarm
    }

    /** The same roles, for things that sit directly on a tone. The dark theme keeps its background and moves the tone to the main button. */
    fun on(tone: Color): Palette = if (dark) {
        copy(primary = tone, primaryForeground = ink)
    } else {
        copy(
            background = tone,
            foreground = ink,
            primary = ink,
            primaryForeground = eyeWhite,
            secondary = eyeWhite,
            secondaryForeground = ink,
            muted = ink.copy(alpha = 0.2f),
            mutedForeground = ink,
            border = ink.copy(alpha = 0.2f),
            input = ink,
            ring = ink,
            destructive = ink,
            destructiveForeground = eyeWhite,
            warning = ink,
        )
    }
}

val DarkPalette = Palette(
    dark = true,
    background = Color(0xFF120C22),
    foreground = Color(0xFFF3F0F6),
    card = Color(0xFF241A3D),
    popover = Color(0xFF241A3D),
    primary = Color(0xFFFFFCFA),
    primaryForeground = Color(0xFF1A1230),
    secondary = Color(0xFF241A3D),
    secondaryForeground = Color(0xFFF3F0F6),
    muted = Color(0xFF241A3D),
    mutedForeground = Color(0xFFB9B0CC),
    border = Color(0x24FFFCFA),
    input = Color(0xFF7B6F95),
    ring = Color(0xFFFFCE3A),
    destructive = Color(0xFFFF8A6E),
    destructiveForeground = Color(0xFF1A1230),
    warning = Color(0xFFFFCE3A),
    glow = Color(0xFFFFCE3A),
    scrim = Color(0xB3000000),
    media = Color(0xFF120C22),
    onMedia = Color(0xFFFFFCFA),
)

val LightPalette = Palette(
    dark = false,
    background = Color(0xFFFFFCFA),
    foreground = Color(0xFF1A1230),
    card = Color(0xFFFFFCFA),
    popover = Color(0xFFFFFCFA),
    primary = Color(0xFF1A1230),
    primaryForeground = Color(0xFFFFFCFA),
    secondary = Color(0xFFF3F0F6),
    secondaryForeground = Color(0xFF1A1230),
    muted = Color(0xFFF3F0F6),
    mutedForeground = Color(0xFF5B536E),
    border = Color(0x1F1A1230),
    input = Color(0xFF857B99),
    ring = Color(0xFF1A1230),
    destructive = Color(0xFFB8320F),
    destructiveForeground = Color(0xFFFFFCFA),
    warning = Color(0xFF8A5200),
    glow = Color(0xFFFFCE3A),
    scrim = Color(0x991A1230),
    media = Color(0xFF120C22),
    onMedia = Color(0xFFFFFCFA),
)

/** The lights-off camera check: nothing on screen is brighter than the text. */
private val NightPalette = DarkPalette.copy(
    primary = DarkPalette.foreground.copy(alpha = 0.34f).compositeOver(DarkPalette.background),
    primaryForeground = DarkPalette.foreground,
)

@Immutable
data class Radius(val sm: Dp = 10.dp, val lg: Dp = 16.dp, val xl: Dp = 22.dp, val sheet: Dp = 32.dp)

enum class Appearance { SYSTEM, DARK, LIGHT }

private val LocalPalette = compositionLocalOf<Palette?> { null }

object Tokens {
    val colors: Palette @Composable get() = LocalPalette.current ?: Theme.get<Palette>()
    val type: Type @Composable get() = Theme.get<Type>()
    val radius: Radius @Composable get() = Theme.get<Radius>()
    val onTone: Boolean @Composable get() = LocalPalette.current != null
}

@Composable
fun EyeshineTheme(appearance: Appearance, content: @Composable () -> Unit) {
    val system = isSystemInDarkTheme()
    val dark = when (appearance) {
        Appearance.SYSTEM -> system
        Appearance.DARK -> true
        Appearance.LIGHT -> false
    }
    val palette = if (dark) DarkPalette else LightPalette
    val type = if (isHindi()) HindiType else LatinType
    val theme = remember(palette, type) {
        buildThemeV2 {
            name = "Eyeshine"
            provide(palette)
            provide(type)
            provide(Radius())
            defaultContentColor = palette.foreground
            defaultTextStyle = type.body
            defaultIndication = PressIndication(palette.foreground)
            defaultTextSelectionColors = TextSelectionColors(palette.foreground, palette.glow.copy(alpha = 0.4f))
        }
    }
    theme(content)
}

@Composable
fun isHindi(): Boolean = LocalConfiguration.current.locales[0].language == "hi"

@Composable
fun ToneSurface(tone: Color, content: @Composable () -> Unit) = Surface(Theme.get<Palette>().on(tone), content)

@Composable
fun NightSurface(content: @Composable () -> Unit) = Surface(NightPalette, content)

@Composable
fun BaseSurface(content: @Composable () -> Unit) = Surface(null, content)

/** Inside a card, buttons and tiles swap to the page colour so they don't vanish into the card's fill. */
@Composable
fun CardSurface(content: @Composable () -> Unit) {
    val base = Theme.get<Palette>()
    Surface(base.copy(secondary = base.background, muted = base.background), content)
}

@Composable
private fun Surface(palette: Palette?, content: @Composable () -> Unit) {
    val foreground = (palette ?: Theme.get<Palette>()).foreground
    CompositionLocalProvider(
        LocalPalette provides palette,
        LocalContentColor provides foreground,
        LocalIndication provides PressIndication(foreground),
        content = content,
    )
}
