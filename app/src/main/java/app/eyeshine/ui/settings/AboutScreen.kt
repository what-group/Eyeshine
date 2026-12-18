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
import app.eyeshine.ui.components.Lottie
import app.eyeshine.ui.components.Motion
import app.eyeshine.ui.components.Muted
import app.eyeshine.ui.components.SectionLabel
import app.eyeshine.ui.components.Separator
import app.eyeshine.ui.theme.Tokens

private val people = listOf("anishshobithps", "SANTHSIM22")

private val credits = listOf(
    R.string.about_credit_compose,
    R.string.about_credit_unstyled,
    R.string.about_credit_lottie,
    R.string.about_credit_opencv,
    R.string.about_credit_litert,
    R.string.about_credit_oui,
)

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    fun open(url: String) = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    Page(stringResource(R.string.settings_about), onBack = onBack) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Lottie(Motion.SPLASH, Modifier.size(72.dp))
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
            people.forEach { handle ->
                Separator()
                ListRow(title = "@$handle", icon = Icon.EYE, onClick = { open("https://github.com/$handle") })
            }
        }
        Group {
            ListRow(title = stringResource(R.string.about_source), icon = Icon.GITHUB, onClick = { open(Issues.REPO) })
        }
        SectionLabel(stringResource(R.string.about_credits))
        Muted(credits.map { stringResource(it) }.joinToString("\n"), Modifier.fillMaxWidth())
        Muted(stringResource(R.string.about_license))
    }
}

private val terms = listOf(R.string.terms_1, R.string.terms_2, R.string.terms_3, R.string.terms_4, R.string.terms_5)

@Composable
fun TermsList() {
    Group {
        terms.forEachIndexed { i, res ->
            if (i > 0) Separator()
            ListRow(title = stringResource(res), icon = Icon.CHECK, iconTint = Tokens.colors.glow)
        }
    }
}

@Composable
fun TermsScreen(onBack: () -> Unit) {
    Page(stringResource(R.string.settings_terms), onBack = onBack) {
        TermsList()
    }
}
