package app.eyeshine.ui.welcome

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.eyeshine.R
import app.eyeshine.ui.ScreenEdge
import app.eyeshine.ui.components.Button
import app.eyeshine.ui.components.Heading
import app.eyeshine.ui.components.Headline
import app.eyeshine.ui.components.Icon
import app.eyeshine.ui.components.IconTile
import app.eyeshine.ui.components.Logo
import app.eyeshine.ui.components.OpeningLogo
import app.eyeshine.ui.components.Sheet
import app.eyeshine.ui.components.TickRow
import app.eyeshine.ui.components.Variant
import app.eyeshine.ui.settings.TermsList
import app.eyeshine.ui.theme.ToneSurface
import app.eyeshine.ui.theme.Tokens
import com.composeunstyled.Text

private val points = listOf(
    Icon.SCAN to R.string.welcome_point_1,
    Icon.LENS to R.string.welcome_point_2,
    Icon.PLUG to R.string.welcome_point_3,
)

@Composable
fun WelcomeScreen(onStart: () -> Unit) {
    var agreed by rememberSaveable { mutableStateOf(false) }
    var terms by rememberSaveable { mutableStateOf(false) }
    ToneSurface(Tokens.colors.signal) {
        Column(
            Modifier.fillMaxSize().background(Tokens.colors.background).statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = ScreenEdge, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Logo(Modifier.size(72.dp))
            Headline(stringResource(R.string.welcome_title), Tokens.colors.irisOn(Tokens.colors.signal), Modifier.padding(top = 16.dp, bottom = 8.dp))
            points.forEach { (icon, res) ->
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconTile(icon, Tokens.colors.secondaryForeground, size = 44.dp)
                    Text(stringResource(res), style = Tokens.type.bodyStrong, modifier = Modifier.weight(1f))
                }
            }
            Text(stringResource(R.string.welcome_never), style = Tokens.type.body)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                TickRow(stringResource(R.string.welcome_agree), agreed, { agreed = !agreed })
                Button(stringResource(R.string.welcome_read_terms), { terms = true }, variant = Variant.GHOST)
            }
            Button(stringResource(R.string.welcome_start), onStart, Modifier.fillMaxWidth(), enabled = agreed)
        }
    }
    Sheet(visible = terms, onDismiss = { terms = false }, title = stringResource(R.string.settings_terms)) {
        TermsList()
        Button(stringResource(R.string.welcome_agree_button), {
            agreed = true
            terms = false
        }, Modifier.fillMaxWidth())
    }
}

@Composable
fun SplashScreen(onDone: () -> Unit) {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        OpeningLogo(Modifier.size(144.dp), onOpened = onDone)
        Heading(stringResource(R.string.app_name), style = Tokens.type.title)
    }
}
