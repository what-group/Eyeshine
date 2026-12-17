package app.eyeshine.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * The pitch deck's look: near-black panels, off-white text, one yellow accent.
 * There is deliberately no green "all good" colour anywhere in the app.
 */
object Es {
    val Bg = Color(0xFF101010)
    val Panel = Color(0xFF19191A)
    val Panel2 = Color(0xFF212123)
    val Line = Color(0xFF2E2E31)
    val LineStrong = Color(0xFF4A4A4E)
    val Text = Color(0xFFF2F0EB)
    val TextDim = Color(0xFFA3A19C)
    val TextFaint = Color(0xFF6E6C68)
    val Yellow = Color(0xFFF0B41C)
    val YellowSoft = Color(0x26F0B41C)
    val OnYellow = Color(0xFF141414)
    val Red = Color(0xFFFF6B5E)

    val Mono = FontFamily.Monospace
}

object EsType {
    val Display = TextStyle(fontWeight = FontWeight.Black, fontSize = 30.sp, lineHeight = 32.sp, letterSpacing = 0.5.sp, color = Es.Text)
    val Headline = TextStyle(fontWeight = FontWeight.Black, fontSize = 22.sp, lineHeight = 26.sp, letterSpacing = 0.4.sp, color = Es.Text)
    val Title = TextStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 21.sp, color = Es.Text)
    val Body = TextStyle(fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 21.sp, color = Es.Text)
    val BodyDim = Body.copy(color = Es.TextDim)
    val Small = TextStyle(fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp, color = Es.TextDim)
    val Label = TextStyle(fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 2.sp, color = Es.TextDim)
    val Mono = TextStyle(fontFamily = Es.Mono, fontSize = 12.sp, lineHeight = 16.sp, color = Es.TextDim)
    val Button = TextStyle(fontWeight = FontWeight.Black, fontSize = 13.sp, letterSpacing = 2.sp)
}

@Composable
fun EyeshineTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Es.Yellow,
            onPrimary = Es.OnYellow,
            secondary = Es.Yellow,
            onSecondary = Es.OnYellow,
            background = Es.Bg,
            onBackground = Es.Text,
            surface = Es.Panel,
            onSurface = Es.Text,
            surfaceVariant = Es.Panel2,
            onSurfaceVariant = Es.TextDim,
            surfaceContainerHigh = Es.Panel2,
            outline = Es.Line,
            error = Es.Red,
        ),
        typography = Typography(bodyLarge = EsType.Body, bodyMedium = EsType.Small),
        content = content,
    )
}
