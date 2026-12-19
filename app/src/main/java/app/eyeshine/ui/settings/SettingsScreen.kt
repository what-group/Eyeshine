package app.eyeshine.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import app.eyeshine.AppContainer
import app.eyeshine.R
import app.eyeshine.ui.Nav
import app.eyeshine.ui.Page
import app.eyeshine.ui.Route
import app.eyeshine.ui.components.Group
import app.eyeshine.ui.components.Icon
import app.eyeshine.ui.components.ListRow
import app.eyeshine.ui.components.SectionLabel
import app.eyeshine.ui.components.Segmented
import app.eyeshine.ui.components.Separator
import app.eyeshine.ui.components.ToggleRow
import app.eyeshine.ui.theme.Appearance
import app.eyeshine.ui.theme.Tokens

@Composable
fun SettingsScreen(container: AppContainer, nav: Nav, onProblem: () -> Unit) {
    val prefs = container.prefs
    var voice by remember { mutableStateOf(prefs.voiceOn) }
    var vibration by remember { mutableStateOf(prefs.vibrationOn) }
    var sound by remember { mutableStateOf(prefs.soundOn) }
    val appearance by container.appearance.collectAsState()
    Page(stringResource(R.string.action_settings), onBack = nav::pop) {
        SectionLabel(stringResource(R.string.settings_feedback))
        Group {
            ToggleRow(stringResource(R.string.settings_voice), null, Icon.SPEAKER, voice) {
                voice = it
                prefs.voiceOn = it
                container.speaker.enabled = it
            }
            Separator()
            ToggleRow(stringResource(R.string.settings_vibration), null, Icon.PHONE, vibration) {
                vibration = it
                prefs.vibrationOn = it
                container.haptics.enabled = it
            }
            Separator()
            ToggleRow(stringResource(R.string.settings_sound), null, Icon.BELL, sound) {
                sound = it
                prefs.soundOn = it
                container.beeper.enabled = it
            }
        }
        SectionLabel(stringResource(R.string.settings_appearance))
        AppearancePicker(appearance) {
            prefs.appearance = it
            container.appearance.value = it
        }
        SectionLabel(stringResource(R.string.settings_more))
        Group {
            ListRow(title = stringResource(R.string.settings_ai), icon = Icon.SPARK, iconTint = Tokens.colors.light, onClick = { nav.push(Route.Model) })
            Separator()
            ListRow(title = stringResource(R.string.settings_phone), icon = Icon.PHONE, onClick = { nav.push(Route.Capabilities) })
            Separator()
            ListRow(title = stringResource(R.string.settings_permissions), icon = Icon.CHECK, onClick = { nav.push(Route.Permissions) })
            Separator()
            ListRow(title = stringResource(R.string.settings_limits), icon = Icon.INFO, onClick = { nav.push(Route.Limits) })
        }
        SectionLabel(stringResource(R.string.update_title))
        UpdatesGroup(container)
        Group {
            ListRow(title = stringResource(R.string.settings_problem), icon = Icon.ALERT, onClick = onProblem)
            Separator()
            ListRow(title = stringResource(R.string.settings_terms), icon = Icon.LIST, onClick = { nav.push(Route.Terms) })
            Separator()
            ListRow(title = stringResource(R.string.settings_about), icon = Icon.EYE, onClick = { nav.push(Route.About) })
        }
    }
}

@Composable
private fun AppearancePicker(current: Appearance, onChange: (Appearance) -> Unit) {
    Segmented(
        options = listOf(
            Appearance.SYSTEM to stringResource(R.string.appearance_system),
            Appearance.DARK to stringResource(R.string.appearance_dark),
            Appearance.LIGHT to stringResource(R.string.appearance_light),
        ),
        selected = current,
        onSelect = onChange,
    )
}
