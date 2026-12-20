package app.eyeshine.ui.settings

import android.net.ConnectivityManager
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.eyeshine.AppContainer
import app.eyeshine.R
import app.eyeshine.data.ExplanationSource
import app.eyeshine.explain.Download
import app.eyeshine.explain.LlmExplainer
import app.eyeshine.explain.NanoStatus
import app.eyeshine.model.Finding
import app.eyeshine.model.FindingKind
import app.eyeshine.model.FindingLevel
import app.eyeshine.model.ParamKeys
import app.eyeshine.model.Reason
import app.eyeshine.ui.Page
import app.eyeshine.ui.components.Button
import app.eyeshine.ui.components.Card
import app.eyeshine.ui.components.Group
import app.eyeshine.ui.components.Heading
import app.eyeshine.ui.components.Icon
import app.eyeshine.ui.components.IconTile
import app.eyeshine.ui.components.Muted
import app.eyeshine.ui.components.Progress
import app.eyeshine.ui.components.ToggleRow
import app.eyeshine.ui.components.Variant
import app.eyeshine.ui.theme.Tokens
import com.composeunstyled.Text
import com.google.mlkit.genai.common.DownloadStatus
import kotlinx.coroutines.launch

@Composable
fun ModelScreen(container: AppContainer, onBack: () -> Unit) {
    val explainer = container.explainer
    var enabled by remember { mutableStateOf(container.prefs.languageModelOn) }
    var nano by remember { mutableStateOf<NanoStatus?>(null) }
    var nanoOn by remember { mutableStateOf(container.prefs.nanoOn) }
    LaunchedEffect(nanoOn) { nano = explainer.nano.status() }
    Page(stringResource(R.string.settings_ai), onBack = onBack) {
        Muted(stringResource(R.string.model_intro), style = Tokens.type.body)
        Group {
            ToggleRow(stringResource(R.string.model_enabled), null, Icon.SPARK, enabled) {
                enabled = it
                container.prefs.languageModelOn = it
            }
        }
        if (explainer.nano.offered) {
            NanoCard(container, nanoOn, nano, onTurn = {
                container.prefs.nanoOn = it
                nanoOn = it
            }, onStatus = { nano = it })
        }
        if (nano != NanoStatus.READY) DownloadCard(container)
        TryCard(container)
    }
}

@Composable
private fun NanoCard(container: AppContainer, on: Boolean, status: NanoStatus?, onTurn: (Boolean) -> Unit, onStatus: (NanoStatus) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Heading(stringResource(R.string.model_nano), style = Tokens.type.heading)
        Muted(stringResource(R.string.model_nano_about), style = Tokens.type.body)
        if (on) {
            NanoProgress(container, status, onStatus)
            Button(stringResource(R.string.model_nano_turn_off), { onTurn(false) }, Modifier.fillMaxWidth(), variant = Variant.GHOST)
        } else {
            Button(stringResource(R.string.model_nano_turn_on), { onTurn(true) }, Modifier.fillMaxWidth(), variant = Variant.SECONDARY)
        }
    }
}

@Composable
private fun NanoProgress(container: AppContainer, status: NanoStatus?, onStatus: (NanoStatus) -> Unit) {
    var progress by remember { mutableStateOf<Float?>(null) }
    var total by remember { mutableStateOf(0L) }
    val scope = rememberCoroutineScope()
    val text = when (status) {
        NanoStatus.READY -> R.string.model_nano_ready
        NanoStatus.UNAVAILABLE -> R.string.model_nano_unavailable
        NanoStatus.DOWNLOADABLE, NanoStatus.DOWNLOADING -> R.string.model_nano_get
        null -> null
    }
    if (text != null) Text(stringResource(text), style = Tokens.type.bodyStrong)
    if (status == NanoStatus.DOWNLOADABLE && progress == null) {
        Button(stringResource(R.string.model_nano_button), {
            progress = 0f
            scope.launch {
                container.explainer.nano.download().collect { s ->
                    when (s) {
                        is DownloadStatus.DownloadStarted -> total = s.bytesToDownload
                        is DownloadStatus.DownloadProgress -> progress = if (total > 0) s.totalBytesDownloaded.toFloat() / total else null
                        is DownloadStatus.DownloadCompleted -> onStatus(NanoStatus.READY)
                        is DownloadStatus.DownloadFailed -> progress = null
                    }
                }
            }
        }, Modifier.fillMaxWidth(), icon = Icon.DOWNLOAD)
    }
    if (status == null || status == NanoStatus.DOWNLOADING || progress != null) Progress(progress)
}

@Composable
private fun DownloadCard(container: AppContainer) {
    val context = LocalContext.current
    val explainer = container.explainer
    val downloader = explainer.downloader
    val option = remember { explainer.option }
    val state by downloader.state.collectAsState()
    var version by remember { mutableIntStateOf(0) }
    val file = remember(version, state) { explainer.modelFile() }
    val crashed = remember(version) { explainer.llm.crashed }
    val metered = remember { context.getSystemService(ConnectivityManager::class.java)?.isActiveNetworkMetered == true }
    val size = Formatter.formatShortFileSize(context, option.bytes)
    val remove: () -> Unit = {
        container.scope.launch {
            explainer.removeModel()
            version++
        }
    }
    Card(Modifier.fillMaxWidth()) {
        if (!explainer.canRunModel) {
            Muted(stringResource(if (explainer.modelSpeaks) R.string.model_unsupported else R.string.model_english_only), style = Tokens.type.body)
            // A model downloaded before this phone failed the check, or in English before
            // switching to Hindi. It isn't loaded here, so offer to free the space.
            if (file != null) RemoveButton(remove)
            return@Card
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconTile(Icon.SPARK, if (file != null) Tokens.colors.leaf else Tokens.colors.light, size = 48.dp)
            Heading(if (file != null) stringResource(R.string.model_ready_named, option.name) else option.name, style = Tokens.type.heading)
        }
        when (val s = state) {
            Download.Starting, is Download.Running -> {
                if (s is Download.Running) {
                    Progress(s.done.toFloat() / s.total)
                    Muted(stringResource(R.string.model_progress, Formatter.formatShortFileSize(context, s.done), size))
                } else {
                    Progress(null)
                    Muted(stringResource(R.string.model_connecting))
                }
                Button(stringResource(R.string.action_cancel), downloader::cancel, Modifier.fillMaxWidth(), variant = Variant.SECONDARY)
            }
            Download.Checking -> {
                Progress(null)
                Muted(stringResource(R.string.model_checking))
            }
            else -> {
                if (s is Download.Failed) Text(stringResource(failText(s.reason)), style = Tokens.type.small, color = Tokens.colors.destructive)
                if (file == null) {
                    Muted(stringResource(if (metered) R.string.model_size_metered else R.string.model_size, size))
                    Button(stringResource(R.string.model_download, size), { downloader.start(option) }, Modifier.fillMaxWidth(), icon = Icon.DOWNLOAD)
                } else {
                    if (crashed.isNotEmpty()) {
                        Muted(
                            stringResource(if (LlmExplainer.CPU in crashed) R.string.model_crashed_all else R.string.model_crashed_gpu),
                            style = Tokens.type.body,
                        )
                        Button(stringResource(R.string.model_try_again), {
                            explainer.llm.forgetCrashes()
                            version++
                        }, Modifier.fillMaxWidth(), variant = Variant.SECONDARY)
                    }
                    RemoveButton(remove)
                }
            }
        }
    }
}

@Composable
private fun RemoveButton(onClick: () -> Unit) {
    Button(stringResource(R.string.model_remove), onClick, Modifier.fillMaxWidth(), variant = Variant.GHOST, icon = Icon.TRASH)
}

private fun failText(reason: Download.Reason): Int = when (reason) {
    Download.Reason.NO_SPACE -> R.string.model_fail_space
    Download.Reason.NETWORK -> R.string.model_fail_network
    Download.Reason.CORRUPT -> R.string.model_fail_corrupt
}

@Composable
private fun TryCard(container: AppContainer) {
    val scope = rememberCoroutineScope()
    var output by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }
    val blocked = stringResource(R.string.model_blocked)
    Button(stringResource(if (testing) R.string.model_testing else R.string.model_test), {
        testing = true
        scope.launch {
            val e = container.explainer.explain(sampleFinding())
            output = when {
                e.source == ExplanationSource.LANGUAGE_MODEL -> e.text
                e.blocked -> blocked + "\n\n" + e.text
                else -> e.text
            }
            testing = false
        }
    }, Modifier.fillMaxWidth(), enabled = !testing, variant = Variant.SECONDARY, icon = Icon.SPARK)
    output?.let { Card(Modifier.fillMaxWidth()) { Text(it, style = Tokens.type.body) } }
}

private fun sampleFinding() = Finding(
    key = "sample",
    kind = FindingKind.WIFI_HOTSPOT,
    level = FindingLevel.LOOK_CLOSER,
    subject = "CAM-7F21",
    reasons = listOf(Reason.CAMERA_NAME, Reason.STRONG_SIGNAL),
    params = mapOf(ParamKeys.RSSI to "-38", ParamKeys.FAMILY to "camera names"),
)
