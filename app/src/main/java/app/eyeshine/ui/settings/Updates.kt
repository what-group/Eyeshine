package app.eyeshine.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.eyeshine.AppContainer
import app.eyeshine.BuildConfig
import app.eyeshine.R
import app.eyeshine.report.Issues
import app.eyeshine.ui.components.Dialog
import app.eyeshine.ui.components.Group
import app.eyeshine.ui.components.Icon
import app.eyeshine.ui.components.ListRow
import app.eyeshine.ui.components.Separator
import app.eyeshine.ui.components.ToggleRow
import app.eyeshine.update.Release
import app.eyeshine.update.UpdateState
import kotlinx.coroutines.launch

@Composable
fun UpdatesGroup(container: AppContainer) {
    val context = LocalContext.current
    val updater = container.updater
    val state by updater.state.collectAsState()
    var auto by remember { mutableStateOf(container.prefs.autoUpdate) }
    Group {
        ToggleRow(stringResource(R.string.update_auto), null, Icon.DOWNLOAD, auto) {
            auto = it
            container.prefs.autoUpdate = it
        }
        Separator()
        ListRow(
            title = stringResource(R.string.update_check),
            subtitle = statusText(context, state),
            icon = Icon.SCAN,
            onClick = { act(context, container, state) },
        )
    }
}

@Composable
fun UpdateReadyDialog(container: AppContainer) {
    val context = LocalContext.current
    val state by container.updater.state.collectAsState()
    var later by rememberSaveable { mutableStateOf(false) }
    val ready = state as? UpdateState.Ready
    Dialog(
        visible = ready != null && !later && !container.autoUpdate.canInstallAlone,
        title = stringResource(R.string.update_ready_title),
        body = stringResource(R.string.update_ready_body, ready?.release?.version.orEmpty()),
        confirm = stringResource(R.string.update_install),
        onConfirm = {
            later = true
            install(context, container)
        },
        dismiss = stringResource(R.string.update_later),
        onDismiss = { later = true },
    )
}

@Composable
private fun statusText(context: Context, state: UpdateState): String = when (state) {
    UpdateState.Idle -> stringResource(R.string.update_version, BuildConfig.VERSION_NAME)
    UpdateState.Checking -> stringResource(R.string.update_checking)
    UpdateState.UpToDate -> stringResource(R.string.update_latest, BuildConfig.VERSION_NAME)
    is UpdateState.Available -> if (!BuildConfig.DEBUG) {
        stringResource(R.string.update_available, state.release.version, size(context, state.release))
    } else {
        stringResource(R.string.update_dev_build, state.release.version)
    }
    is UpdateState.Downloading -> stringResource(R.string.update_downloading, Formatter.formatShortFileSize(context, state.done), size(context, state.release))
    is UpdateState.Ready -> stringResource(R.string.update_ready, state.release.version)
    UpdateState.Installing -> stringResource(R.string.update_installing)
    is UpdateState.Failed -> stringResource(failText(state.reason))
}

private fun size(context: Context, r: Release) = Formatter.formatShortFileSize(context, r.bytes)

private fun failText(reason: UpdateState.Reason): Int = when (reason) {
    UpdateState.Reason.NETWORK -> R.string.update_fail_network
    UpdateState.Reason.CORRUPT -> R.string.update_fail_corrupt
    UpdateState.Reason.INSTALL -> R.string.update_fail_install
    UpdateState.Reason.SIGNATURE -> R.string.update_fail_signature
}

private fun act(context: Context, container: AppContainer, state: UpdateState) {
    val updater = container.updater
    when (state) {
        is UpdateState.Available -> if (updater.selfUpdating) {
            container.scope.launch { updater.download(state.release) }
        } else {
            open(context, "${Issues.REPO}/releases/latest")
        }
        is UpdateState.Ready -> install(context, container)
        is UpdateState.Failed -> if (state.reason == UpdateState.Reason.SIGNATURE) {
            open(context, "${Issues.REPO}/releases/latest")
        } else {
            check(container)
        }
        UpdateState.Checking, is UpdateState.Downloading, UpdateState.Installing -> Unit
        UpdateState.Idle, UpdateState.UpToDate -> check(container)
    }
}

private fun check(container: AppContainer) {
    container.prefs.lastUpdateCheck = System.currentTimeMillis()
    container.scope.launch { container.updater.check() }
}

private fun install(context: Context, container: AppContainer) {
    if (!context.packageManager.canRequestPackageInstalls()) {
        open(context, null, Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")))
        return
    }
    container.updater.pending()?.let(container.updater::install)
}

private fun open(context: Context, url: String?, intent: Intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))) {
    runCatching { context.startActivity(intent) }
}
