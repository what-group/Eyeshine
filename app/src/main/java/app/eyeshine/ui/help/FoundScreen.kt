package app.eyeshine.ui.help

import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.eyeshine.R
import app.eyeshine.ui.Page
import app.eyeshine.ui.components.Button
import app.eyeshine.ui.components.Card
import app.eyeshine.ui.components.Group
import app.eyeshine.ui.components.Heading
import app.eyeshine.ui.components.Icon
import app.eyeshine.ui.components.IconTile
import app.eyeshine.ui.components.ListRow
import app.eyeshine.ui.components.Muted
import app.eyeshine.ui.components.SectionLabel
import app.eyeshine.ui.components.Separator
import app.eyeshine.ui.components.Variant
import app.eyeshine.ui.theme.Tokens

private data class Helpline(val number: String, val label: Int)

private val helplines = listOf(
    Helpline("112", R.string.found_112),
    Helpline("181", R.string.found_181),
    Helpline("1930", R.string.found_1930),
)

@Composable
fun FoundScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    fun dial(number: String) = runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number"))) }
    Page(stringResource(R.string.tool_found), onBack = onBack) {
        Card(Modifier.fillMaxWidth(), accent = Tokens.colors.destructive) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                IconTile(Icon.ALERT, Tokens.colors.destructive, size = 44.dp)
                Heading(stringResource(R.string.found_body), Modifier.weight(1f), style = Tokens.type.heading)
            }
        }
        SectionLabel(stringResource(R.string.found_now))
        Group {
            ListRow(title = stringResource(R.string.found_dont_touch), icon = Icon.CLOSE)
            Separator()
            ListRow(title = stringResource(R.string.found_photo), icon = Icon.CAMERA, onClick = {
                runCatching { context.startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) }
            })
            Separator()
            ListRow(title = stringResource(R.string.found_leave), icon = Icon.DOOR)
        }
        SectionLabel(stringResource(R.string.found_call))
        helplines.forEach { h ->
            Button(stringResource(h.label), { dial(h.number) }, Modifier.fillMaxWidth(), variant = if (h.number == "112") Variant.DESTRUCTIVE else Variant.SECONDARY, icon = Icon.PHONE, big = h.number == "112")
        }
        Muted(stringResource(R.string.found_online))
    }
}
