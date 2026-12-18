package app.eyeshine.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composeunstyled.theme.Theme
import com.composeunstyled.theme.buildThemeV2

@Immutable
data class Palette(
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
)

val DarkPalette = Palette(
    background = Color(0xFF0A0A0A),
    foreground = Color(0xFFFAFAFA),
    card = Color(0xFF171717),
    popover = Color(0xFF1F1F1F),
    primary = Color(0xFFE5E5E5),
    primaryForeground = Color(0xFF171717),
    secondary = Color(0xFF262626),
    secondaryForeground = Color(0xFFFAFAFA),
    muted = Color(0xFF262626),
    mutedForeground = Color(0xFFA3A3A3),
    border = Color(0x1AFFFFFF),
    input = Color(0x26FFFFFF),
    ring = Color(0xFF737373),
    destructive = Color(0xFFFF6467),
    destructiveForeground = Color(0xFF0A0A0A),
    warning = Color(0xFFFBBF24),
    glow = Color(0xFFF0B41C),
    scrim = Color(0x99000000),
    media = Color(0xFF000000),
    onMedia = Color(0xFFFFFFFF),
)

val LightPalette = Palette(
    background = Color(0xFFFFFFFF),
    foreground = Color(0xFF0A0A0A),
    card = Color(0xFFFFFFFF),
    popover = Color(0xFFFFFFFF),
    primary = Color(0xFF171717),
    primaryForeground = Color(0xFFFAFAFA),
    secondary = Color(0xFFF5F5F5),
    secondaryForeground = Color(0xFF171717),
    muted = Color(0xFFF5F5F5),
    mutedForeground = Color(0xFF737373),
    border = Color(0xFFE5E5E5),
    input = Color(0xFFE5E5E5),
    ring = Color(0xFFA3A3A3),
    destructive = Color(0xFFE7000B),
    destructiveForeground = Color(0xFFFFFFFF),
    warning = Color(0xFFB45309),
    glow = Color(0xFFD49A00),
    scrim = Color(0x66000000),
    media = Color(0xFF000000),
    onMedia = Color(0xFFFFFFFF),
)

@Immutable
data class Type(
    val display: TextStyle,
    val title: TextStyle,
    val heading: TextStyle,
    val body: TextStyle,
    val bodyStrong: TextStyle,
    val small: TextStyle,
    val caption: TextStyle,
    val label: TextStyle,
    val mono: TextStyle,
)

private val Sans = FontFamily.SansSerif

val AppType = Type(
    display = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.6).sp),
    title = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.3).sp),
    heading = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp),
    body = TextStyle(fontFamily = Sans, fontSize = 15.sp, lineHeight = 22.sp),
    bodyStrong = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 22.sp),
    small = TextStyle(fontFamily = Sans, fontSize = 13.sp, lineHeight = 18.sp),
    caption = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    label = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    mono = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 16.sp),
)

@Immutable
data class Radius(val sm: Dp = 6.dp, val lg: Dp = 10.dp, val xl: Dp = 16.dp)

enum class Appearance { SYSTEM, DARK, LIGHT }

object Tokens {
    val colors: Palette @Composable get() = Theme.get<Palette>()
    val type: Type @Composable get() = Theme.get<Type>()
    val radius: Radius @Composable get() = Theme.get<Radius>()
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
    val theme = remember(palette) {
        buildThemeV2 {
            name = "Eyeshine"
            provide(palette)
            provide(AppType)
            provide(Radius())
            defaultContentColor = palette.foreground
            defaultTextStyle = AppType.body
            defaultIndication = PressIndication(palette.foreground)
            defaultTextSelectionColors = TextSelectionColors(palette.glow, palette.glow.copy(alpha = 0.3f))
        }
    }
    theme(content)
}
