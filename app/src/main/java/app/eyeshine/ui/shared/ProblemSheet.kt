package app.eyeshine.ui.shared

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.eyeshine.R
import app.eyeshine.report.Issues
import app.eyeshine.ui.components.Button
import app.eyeshine.ui.components.Icon
import app.eyeshine.ui.components.LocalToaster
import app.eyeshine.ui.components.Muted
import app.eyeshine.ui.components.Sheet
import app.eyeshine.ui.components.Variant
import app.eyeshine.ui.theme.Tokens
import com.composeunstyled.Text

class Problem(val text: String, val crash: Boolean)

@Composable
fun ProblemSheet(problem: Problem?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val toaster = LocalToaster.current
    val copied = stringResource(R.string.problem_copied)
    val title = stringResource(if (problem?.crash == true) R.string.problem_crash_title else R.string.settings_problem)
    Sheet(visible = problem != null, onDismiss = onDismiss, title = title) {
        val p = problem ?: return@Sheet
        Muted(stringResource(R.string.problem_intro), style = Tokens.type.body)
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 220.dp)
                .clip(RoundedCornerShape(Tokens.radius.lg))
                .background(Tokens.colors.muted)
                .verticalScroll(rememberScrollState())
                .horizontalScroll(rememberScrollState())
                .padding(12.dp),
        ) {
            SelectionContainer { Text(p.text, style = Tokens.type.mono) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(stringResource(R.string.problem_copy), {
                copy(context, p.text)
                toaster.show(copied)
            }, Modifier.weight(1f), variant = Variant.SECONDARY)
            Button(stringResource(R.string.problem_github), {
                copy(context, p.text)
                val uri = if (p.crash) Issues.crash(p.text) else Issues.problem(p.text)
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
            }, Modifier.weight(1f), icon = Icon.GITHUB)
        }
    }
}

private fun copy(context: Context, text: String) {
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Eyeshine", text))
}
