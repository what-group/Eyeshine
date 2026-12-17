package app.eyeshine.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.eyeshine.AppContainer
import app.eyeshine.R
import app.eyeshine.model.RoomCatalog
import app.eyeshine.ui.Nav
import app.eyeshine.ui.Route
import app.eyeshine.ui.components.EyeMark
import app.eyeshine.ui.components.Gap
import app.eyeshine.ui.components.Label
import app.eyeshine.ui.components.LinkText
import app.eyeshine.ui.components.Page
import app.eyeshine.ui.components.Panel
import app.eyeshine.ui.components.PrimaryButton
import app.eyeshine.ui.components.Tag
import app.eyeshine.ui.components.Tone
import app.eyeshine.ui.theme.Es
import app.eyeshine.ui.theme.EsType
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Composable
fun HomeScreen(container: AppContainer, nav: Nav) {
    val history by container.repository.observeHistory().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var voice by remember { mutableStateOf(container.prefs.voiceOn) }
    var vibration by remember { mutableStateOf(container.prefs.vibrationOn) }
    var sound by remember { mutableStateOf(container.prefs.soundOn) }
    val df = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }

    Page {
        Gap(20.dp)
        EyeMark(size = 40.dp)
        Gap(10.dp)
        Row(verticalAlignment = Alignment.Bottom) {
            Text("EYESHINE", style = EsType.Display.copy(fontSize = 44.sp, lineHeight = 46.sp))
            Box(Modifier.padding(bottom = 9.dp, start = 3.dp).size(10.dp).background(Es.Yellow))
        }
        Gap(8.dp)
        Text(stringResource(R.string.tagline), style = EsType.Title.copy(fontWeight = FontWeight.Normal, fontSize = 19.sp, lineHeight = 25.sp, color = Es.TextDim))
        Gap(6.dp)
        Text(stringResource(R.string.tagline_sub), style = EsType.Mono)
        Gap(28.dp)
        PrimaryButton(stringResource(R.string.home_start), { nav.push(Route.Sweep(System.nanoTime())) }, Modifier.fillMaxWidth())
        Gap(10.dp)
        LinkText(stringResource(R.string.home_found), { nav.push(Route.Found) })

        Gap(20.dp)
        Label(stringResource(R.string.home_history))
        Gap(8.dp)
        if (history.isEmpty()) {
            Text(stringResource(R.string.home_history_empty), style = EsType.Small)
        }
        history.forEach { s ->
            Panel(Modifier.fillMaxWidth().padding(vertical = 4.dp), padding = 14.dp, onClick = { nav.push(Route.Report(s.id)) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(RoomCatalog.title(s.room)) + if (s.place.isNotBlank()) " · ${s.place}" else "", style = EsType.Title)
                        Text(df.format(Date(s.startedAt)), style = EsType.Mono)
                    }
                    Spacer(Modifier.width(8.dp))
                    when {
                        s.endedAt == null -> Tag(stringResource(R.string.home_not_finished), Tone.PLAIN)
                        s.flagCount > 0 -> Tag(pluralStringResource(R.plurals.home_flag_count, s.flagCount, s.flagCount), Tone.FLAG)
                        else -> Tag(stringResource(R.string.home_nothing_flagged), Tone.PLAIN)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End) {
                    Text(
                        stringResource(R.string.home_delete),
                        style = EsType.Small,
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .clickable { scope.launch { container.repository.delete(s.id) } }
                            .padding(4.dp),
                    )
                }
            }
        }

        Gap(24.dp)
        Label(stringResource(R.string.app_name))
        Gap(4.dp)
        LinkText(stringResource(R.string.home_limits), { nav.push(Route.Limits) }, color = Es.Text)
        LinkText(stringResource(R.string.home_caps), { nav.push(Route.Capabilities(firstRun = false)) }, color = Es.Text)
        LinkText(stringResource(R.string.home_model), { nav.push(Route.Model) }, color = Es.Text)
        LinkText(stringResource(R.string.home_permissions), { nav.push(Route.Permissions(firstRun = false)) }, color = Es.Text)
        ToggleRow(stringResource(R.string.home_voice), voice) {
            voice = it
            container.prefs.voiceOn = it
            container.speaker.enabled = it
        }
        ToggleRow(stringResource(R.string.home_vibration), vibration) {
            vibration = it
            container.prefs.vibrationOn = it
            container.haptics.enabled = it
        }
        ToggleRow(stringResource(R.string.home_sound), sound) {
            sound = it
            container.prefs.soundOn = it
            container.beeper.enabled = it
        }
        Gap(24.dp)
    }
}

@Composable
fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = EsType.Body, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = Es.Yellow, checkedThumbColor = Es.OnYellow),
        )
    }
}
