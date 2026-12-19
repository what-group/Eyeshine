package app.eyeshine.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.em
import app.eyeshine.ui.theme.Tokens
import app.eyeshine.ui.theme.isHindi

private const val EYE = "eye"
private const val EYE_EM = 0.66f
private const val DROP_EM = 0.075f
private const val NO_BREAK = "\u2060"

/** The one headline of a screen. In English its "oo" looks back; in Hindi one eye sits beside it. */
@Composable
fun Headline(text: String, iris: Color, modifier: Modifier = Modifier, style: TextStyle = Tokens.type.display) {
    val words = if (isHindi()) besideIt(text) else insideIt(text)
    BasicText(
        words,
        modifier.clearAndSetSemantics {
            contentDescription = text
            heading()
        },
        style = style.copy(color = Tokens.colors.foreground),
        inlineContent = mapOf(EYE to inlineEye(iris)),
    )
}

private fun insideIt(text: String): AnnotatedString = buildAnnotatedString {
    val at = text.indexOf("oo")
    if (at < 0) return@buildAnnotatedString append(text)
    append(text.take(at) + NO_BREAK)
    appendInlineContent(EYE, "o")
    append(NO_BREAK)
    appendInlineContent(EYE, "o")
    append(NO_BREAK + text.drop(at + 2))
}

private fun besideIt(text: String): AnnotatedString = buildAnnotatedString {
    append("$text\u00A0$NO_BREAK")
    appendInlineContent(EYE, " ")
}

@Composable
private fun inlineEye(iris: Color): InlineTextContent {
    val ring = Tokens.colors.foreground
    val open = rememberBlink(enabled = !rememberReducedMotion())
    return InlineTextContent(Placeholder(EYE_EM.em, EYE_EM.em, PlaceholderVerticalAlign.AboveBaseline)) {
        Box(Modifier.fillMaxSize().graphicsLayer { translationY = size.height * DROP_EM / EYE_EM }) {
            Eye(iris, Modifier.fillMaxSize(), open = open.value, ring = ring)
        }
    }
}
