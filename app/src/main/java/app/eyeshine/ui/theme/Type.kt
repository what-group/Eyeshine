@file:OptIn(ExperimentalTextApi::class)

package app.eyeshine.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.eyeshine.R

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

private fun variable(font: Int, weight: FontWeight) =
    Font(font, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

private val BagelFatOne = FontFamily(Font(R.font.bagel_fat_one, FontWeight.Normal))
private val Figtree = FontFamily(variable(R.font.figtree, FontWeight.Medium), variable(R.font.figtree, FontWeight.Bold))
private val Baloo = FontFamily(variable(R.font.baloo2, FontWeight.ExtraBold))
private val Mukta = FontFamily(Font(R.font.mukta_medium, FontWeight.Medium), Font(R.font.mukta_bold, FontWeight.Bold))

private class Voice(val family: FontFamily, val weight: FontWeight, val strong: FontWeight, val stretch: Float)

private fun Voice.style(size: Int, line: Int, bold: Boolean = false, tight: Boolean = false) = TextStyle(
    fontFamily = family,
    fontWeight = if (bold) strong else weight,
    fontSize = size.sp,
    lineHeight = (line * stretch).sp,
    letterSpacing = if (tight) (-0.025).em else 0.em,
)

private fun typeOf(loud: Voice, plain: Voice) = Type(
    display = loud.style(44, 42, tight = true),
    title = loud.style(28, 28, tight = true),
    heading = loud.style(22, 24, tight = true),
    body = plain.style(16, 23),
    bodyStrong = plain.style(16, 22, bold = true),
    small = plain.style(14, 20),
    caption = plain.style(12, 16, bold = true),
    label = plain.style(17, 22, bold = true),
    mono = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 16.sp),
)

val LatinType = typeOf(
    loud = Voice(BagelFatOne, FontWeight.Normal, FontWeight.Normal, 1f),
    plain = Voice(Figtree, FontWeight.Medium, FontWeight.Bold, 1f),
)

val HindiType = typeOf(
    loud = Voice(Baloo, FontWeight.ExtraBold, FontWeight.ExtraBold, 1.2f),
    plain = Voice(Mukta, FontWeight.Medium, FontWeight.Bold, 1.2f),
)
