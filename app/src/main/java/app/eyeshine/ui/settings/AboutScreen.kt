package app.eyeshine.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.eyeshine.BuildConfig
import app.eyeshine.R
import app.eyeshine.report.Issues
import app.eyeshine.ui.Page
import app.eyeshine.ui.components.Group
import app.eyeshine.ui.components.Heading
import app.eyeshine.ui.components.Icon
import app.eyeshine.ui.components.ListRow
import app.eyeshine.ui.components.Logo
import app.eyeshine.ui.components.Muted
import app.eyeshine.ui.components.SectionLabel
import app.eyeshine.ui.theme.Tokens
import com.composeunstyled.Text

private val credits = listOf(
    R.string.about_credit_compose,
    R.string.about_credit_unstyled,
    R.string.about_credit_opencv,
    R.string.about_credit_dfine,
    R.string.about_credit_onnx,
    R.string.about_credit_litert,
    R.string.about_credit_oui,
    R.string.about_credit_fonts,
)

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    fun open(url: String) = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    Page(stringResource(R.string.settings_about), onBack = onBack) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Logo(Modifier.size(72.dp))
            Column {
                Heading(stringResource(R.string.app_name))
                Muted(stringResource(R.string.settings_version, BuildConfig.VERSION_NAME))
            }
        }
        Muted(stringResource(R.string.about_line), style = Tokens.type.body)
        SectionLabel(stringResource(R.string.about_why_title))
        Muted(stringResource(R.string.about_why), style = Tokens.type.body)
        SectionLabel(stringResource(R.string.about_made_by))
        Group {
            ListRow(title = stringResource(R.string.about_team), icon = Icon.GITHUB, onClick = { open("https://github.com/what-group") })
        }
        Group {
            ListRow(title = stringResource(R.string.about_source), icon = Icon.GITHUB, onClick = { open(Issues.REPO) })
        }
        SectionLabel(stringResource(R.string.about_credits))
        Muted(credits.map { stringResource(it) }.joinToString("\n"), Modifier.fillMaxWidth())
        Muted(stringResource(R.string.about_license))
    }
}

@Composable
fun TermsText() {
    val bodies = stringArrayResource(R.array.terms_bodies)
    stringArrayResource(R.array.terms_titles).forEachIndexed { i, title ->
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Heading(title, style = Tokens.type.heading)
            Text(bodies[i], style = Tokens.type.body)
        }
    }
    Muted(stringResource(R.string.terms_date))
}

@Composable
fun TermsScreen(onBack: () -> Unit) {
    Page(stringResource(R.string.settings_terms), onBack = onBack) { TermsText() }
}
