package app.eyeshine.ui.help

import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.eyeshine.R
import app.eyeshine.ui.Page
import app.eyeshine.ui.components.Card
import app.eyeshine.ui.components.Glyph
import app.eyeshine.ui.components.Heading
import app.eyeshine.ui.components.Icon
import app.eyeshine.ui.components.pressScale
import app.eyeshine.ui.theme.Tokens
import com.composeunstyled.Text
import com.composeunstyled.UnstyledButton

private class Helpline(val number: String, val name: Int)

private val emergency = Helpline("112", R.string.found_112)
private val others = listOf(Helpline("181", R.string.found_181), Helpline("1930", R.string.found_1930))

@Composable
fun FoundScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val dial = { number: String -> runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number"))) } }
    Page(null, onBack = onBack, tone = Tokens.colors.alarm) {
        Heading(stringResource(R.string.found_title), style = Tokens.type.display)
        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Action(Icon.HAND, R.string.found_dont_touch)
            Action(Icon.CAMERA, R.string.found_photo) { runCatching { context.startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) } }
            Action(Icon.DOOR, R.string.found_leave)
        }
        Call(emergency, Tokens.type.display.copy(fontSize = 60.sp, lineHeight = 60.sp), Modifier.fillMaxWidth().padding(top = 4.dp), icon = true) { dial(it) }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            others.forEach { Call(it, Tokens.type.title, Modifier.weight(1f).fillMaxHeight()) { number -> dial(number) } }
        }
        Text(stringResource(R.string.found_online), style = Tokens.type.small, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
    }
}

@Composable
private fun Action(icon: Icon, text: Int, onClick: (() -> Unit)? = null) {
    Card(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Glyph(icon, size = 28.dp)
            Text(stringResource(text), style = Tokens.type.bodyStrong, modifier = Modifier.weight(1f))
            if (onClick != null) Glyph(Icon.CHEVRON, size = 18.dp)
        }
    }
}

@Composable
private fun Call(line: Helpline, number: TextStyle, modifier: Modifier, icon: Boolean = false, onCall: (String) -> Unit) {
    val c = Tokens.colors
    val name = stringResource(line.name)
    val label = stringResource(R.string.found_call, line.number, name)
    val source = remember { MutableInteractionSource() }
    UnstyledButton(
        onClick = { onCall(line.number) },
        modifier = modifier
            .pressScale(source)
            .clip(RoundedCornerShape(if (icon) Tokens.radius.sheet else Tokens.radius.xl))
            .background(c.primary)
            .semantics(mergeDescendants = true) { contentDescription = label },
        indication = LocalIndication.current,
        interactionSource = source,
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(line.number, style = number, color = c.primaryForeground)
                Text(name, style = Tokens.type.bodyStrong, color = c.primaryForeground)
            }
            if (icon) Box(Modifier.padding(end = 8.dp)) { Glyph(Icon.CALL, size = 40.dp, color = c.primaryForeground) }
        }
    }
}
