package app.eyeshine.ui.welcome

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.eyeshine.R
import app.eyeshine.ui.Page
import app.eyeshine.ui.components.Actions
import app.eyeshine.ui.components.Button
import app.eyeshine.ui.components.TickRow
import app.eyeshine.ui.components.Variant
import app.eyeshine.ui.settings.TermsText
import app.eyeshine.ui.theme.Tokens
import com.composeunstyled.Text

/** The full terms, shown before anything else works. [updated] is for people who agreed to older ones. */
@Composable
fun TermsGate(updated: Boolean, onAgree: () -> Unit, onDecline: () -> Unit) {
    var agreed by rememberSaveable { mutableStateOf(false) }
    Page(stringResource(R.string.settings_terms)) {
        Text(stringResource(if (updated) R.string.terms_updated else R.string.terms_intro), style = Tokens.type.bodyStrong)
        TermsText()
        TickRow(stringResource(R.string.welcome_agree), agreed, { agreed = !agreed })
        Actions {
            Button(stringResource(R.string.terms_agree_button), onAgree, Modifier.fillMaxWidth(), enabled = agreed)
            Button(stringResource(R.string.terms_decline), onDecline, Modifier.fillMaxWidth(), variant = Variant.GHOST)
        }
    }
}
