package app.eyeshine.ui.model

import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.eyeshine.AppContainer
import app.eyeshine.R
import app.eyeshine.data.ExplanationSource
import app.eyeshine.explain.LlmExplainer
import app.eyeshine.model.Finding
import app.eyeshine.model.FindingKind
import app.eyeshine.model.FindingLevel
import app.eyeshine.model.ParamKeys
import app.eyeshine.model.Reason
import app.eyeshine.model.RoomType
import app.eyeshine.ui.components.Gap
import app.eyeshine.ui.components.GhostButton
import app.eyeshine.ui.components.Headline
import app.eyeshine.ui.components.Label
import app.eyeshine.ui.components.Page
import app.eyeshine.ui.components.Panel
import app.eyeshine.ui.components.PrimaryButton
import app.eyeshine.ui.home.ToggleRow
import app.eyeshine.ui.theme.Es
import app.eyeshine.ui.theme.EsType
import kotlinx.coroutines.launch

/** Add, test or remove the on-device language model. Nothing here uses the internet. */
@Composable
fun ModelScreen(container: AppContainer, onBack: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val explainer = container.explainer
    val caps = remember { container.capabilities() }
    val state by explainer.llm.state.collectAsState()
    var version by remember { mutableIntStateOf(0) }
    var importing by remember { mutableStateOf<Int?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var testOutput by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }
    var enabled by remember { mutableStateOf(container.prefs.languageModelOn) }

    @Suppress("UNUSED_EXPRESSION") version
    val file = explainer.modelFile()

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            importing = 0
            error = null
            explainer.importModel(uri) { importing = it }
                .onFailure { error = it.message }
            importing = null
            version++
        }
    }

    Page(onBack = onBack) {
        Headline(stringResource(R.string.model_title))
        Gap(8.dp)
        Text(stringResource(R.string.model_intro), style = EsType.BodyDim)
        Gap(16.dp)
        ToggleRow(stringResource(R.string.model_enabled), enabled) {
            enabled = it
            container.prefs.languageModelOn = it
        }
        Gap(8.dp)
        Panel(Modifier.fillMaxWidth(), highlight = state is LlmExplainer.State.Ready) {
            if (!caps.languageModelCapable) {
                Text(stringResource(R.string.model_unsupported), style = EsType.Body)
            } else {
                val status = when (val s = state) {
                    LlmExplainer.State.Loading -> stringResource(R.string.model_loading)
                    is LlmExplainer.State.Ready -> stringResource(R.string.model_ready, s.backend)
                    is LlmExplainer.State.Failed -> stringResource(R.string.model_failed, s.message)
                    LlmExplainer.State.None -> if (file == null) stringResource(R.string.model_none) else ""
                }
                if (status.isNotBlank()) Text(status, style = EsType.Body)
                if (file != null) {
                    Text(stringResource(R.string.model_file, file.name, Formatter.formatFileSize(context, file.length())), style = EsType.Mono)
                }
            }
            importing?.let { Text(stringResource(R.string.model_importing, it), style = EsType.Small.copy(color = Es.Yellow)) }
            error?.let { Text(it, style = EsType.Small.copy(color = Es.Red)) }
        }
        Gap(14.dp)
        PrimaryButton(stringResource(R.string.model_import), { picker.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth(), enabled = importing == null)
        Gap(10.dp)
        Label(stringResource(R.string.model_adb))
        Gap(4.dp)
        SelectionContainer { Text(stringResource(R.string.model_adb_cmd), style = EsType.Mono) }
        if (file != null && caps.languageModelCapable) {
            Gap(16.dp)
            GhostButton(
                stringResource(if (testing) R.string.model_testing else R.string.model_test),
                {
                    testing = true
                    testOutput = null
                    scope.launch {
                        val e = explainer.explain(sampleFinding(), RoomType.HOTEL)
                        testOutput = when {
                            e.source == ExplanationSource.LANGUAGE_MODEL -> e.text
                            e.blocked -> resources.getString(R.string.model_blocked) + "\n\n" + e.text
                            else -> e.text
                        }
                        testing = false
                    }
                },
                Modifier.fillMaxWidth(),
                enabled = !testing,
            )
            testOutput?.let {
                Gap(8.dp)
                Panel(Modifier.fillMaxWidth()) { Text(it, style = EsType.Body) }
            }
            Gap(10.dp)
            GhostButton(stringResource(R.string.model_remove), {
                scope.launch {
                    explainer.removeModel()
                    version++
                }
            }, Modifier.fillMaxWidth())
        }
    }
}

/** The example from the unplug-test slide. */
private fun sampleFinding() = Finding(
    key = "sample",
    kind = FindingKind.WIFI_HOTSPOT,
    level = FindingLevel.LOOK_CLOSER,
    subject = "CAM-7F21",
    reasons = listOf(Reason.CAMERA_NAME, Reason.STRONG_SIGNAL),
    params = mapOf(ParamKeys.RSSI to "-38", ParamKeys.FAMILY to "camera names"),
)
