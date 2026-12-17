package app.eyeshine.ui.sweep

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import app.eyeshine.AppContainer
import app.eyeshine.R
import app.eyeshine.model.CheckStatus
import app.eyeshine.model.FindingLevel
import app.eyeshine.model.RoomCatalog
import app.eyeshine.model.SweepChecks
import app.eyeshine.sensors.SystemTorch
import app.eyeshine.ui.Nav
import app.eyeshine.ui.Route
import app.eyeshine.ui.components.ButtonRow
import app.eyeshine.ui.components.CoverageRing
import app.eyeshine.ui.components.Gap
import app.eyeshine.ui.components.GhostButton
import app.eyeshine.ui.components.Headline
import app.eyeshine.ui.components.Label
import app.eyeshine.ui.components.LinkText
import app.eyeshine.ui.components.Page
import app.eyeshine.ui.components.Panel
import app.eyeshine.ui.components.PrimaryButton
import app.eyeshine.ui.components.StepHeader
import app.eyeshine.ui.theme.Es
import app.eyeshine.ui.theme.EsType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

/** 06: a record of what the app checked, plus the spots to still look at by hand. */
@Composable
fun SummaryStep(vm: SweepViewModel, ui: SweepUi, container: AppContainer, nav: Nav) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pdf by remember { mutableStateOf<File?>(null) }
    var making by remember { mutableStateOf(false) }
    val df = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    val room = ui.room ?: return
    val flags = ui.findings.filter { it.finding.level == FindingLevel.LOOK_CLOSER && !it.dismissed }
    val dismissed = ui.findings.filter { it.finding.level == FindingLevel.LOOK_CLOSER && it.dismissed }
    val notes = ui.findings.filter { it.finding.level == FindingLevel.NOTE }
    val spots = remember(room) { RoomCatalog.spots(context, room) }
    var showTube by remember { mutableStateOf(false) }
    val torch = remember { SystemTorch(context) }
    DisposableEffect(Unit) { onDispose { torch.release() } }

    Page(onBack = if (ui.readOnly) ({ nav.pop() }) else null) {
        StepHeader(6, stringResource(R.string.step_summary))
        Gap(10.dp)
        Headline(stringResource(R.string.summary_title))
        Gap(6.dp)
        Text(
            stringResource(R.string.summary_room_place, stringResource(RoomCatalog.title(room)), df.format(Date(ui.startedAt))) +
                if (ui.place.isNotBlank()) " · ${ui.place}" else "",
            style = EsType.Small,
        )
        Text(
            ui.location?.let {
                stringResource(R.string.summary_location, it.latitude, it.longitude, it.accuracyMeters.roundToInt())
            } ?: stringResource(R.string.summary_no_location),
            style = EsType.Mono,
        )
        Gap(14.dp)
        Panel(Modifier.fillMaxWidth(), highlight = flags.isNotEmpty()) {
            Text(
                if (flags.isNotEmpty()) pluralStringResource(R.plurals.summary_flags, flags.size, flags.size)
                else stringResource(R.string.summary_none),
                style = EsType.Title,
            )
        }
        if (ui.explaining) {
            Gap(10.dp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.padding(end = 10.dp), color = Es.Yellow, strokeWidth = 2.dp)
                Text(stringResource(R.string.summary_explaining), style = EsType.Small)
            }
        }

        if (flags.isNotEmpty() || dismissed.isNotEmpty()) {
            Gap(16.dp)
            Label(stringResource(R.string.summary_findings), color = Es.Yellow)
            (flags + dismissed).forEach { sf ->
                FindingCard(sf, onSpeak = vm::speak, onDismiss = if (ui.readOnly) null else { d -> vm.setDismissed(sf.id, d) })
            }
        }
        if (notes.isNotEmpty()) {
            Gap(12.dp)
            Label(stringResource(R.string.summary_notes))
            notes.forEach { FindingCard(it, onSpeak = vm::speak) }
        }

        Gap(16.dp)
        Label(stringResource(R.string.summary_checked))
        Gap(6.dp)
        val ch = ui.checks
        Panel(Modifier.fillMaxWidth()) {
            CheckLine(stringResource(R.string.check_wifi), ch.wifi, seenDetail(context, ch.wifi))
            CheckLine(stringResource(R.string.check_ble), ch.ble, seenDetail(context, ch.ble))
            CheckLine(stringResource(R.string.check_lan), ch.lan, listOfNotNull(ch.networkName, seenDetail(context, ch.lan)).joinToString(" · "))
            CheckLine(stringResource(R.string.check_ir), ch.ir, markDetail(context, ch.ir, ch.irCoverage, ch.coverageAvailable))
            CheckLine(
                stringResource(R.string.check_lens),
                ch.lens,
                listOfNotNull(markDetail(context, ch.lens, ch.lensCoverage, ch.coverageAvailable), closeLookDetail(context, ch)).joinToString(" · ").ifBlank { null },
            )
            CheckLine(
                stringResource(R.string.check_unplug),
                ch.unplug,
                if (ui.unplugResults.isNotEmpty()) pluralStringResource(R.plurals.check_objects, ui.unplugResults.size, ui.unplugResults.size) else null,
            )
            CheckLine(stringResource(R.string.check_magnetic), ch.magnetic, magneticDetail(context, ch))
            if (ch.coverageAvailable && (ch.irCoverage.isNotEmpty() || ch.lensCoverage.isNotEmpty())) {
                Gap(10.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    if (ch.irCoverage.isNotEmpty()) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CoverageRing(ch.irCoverage)
                            Text(stringResource(R.string.check_ir), style = EsType.Mono)
                        }
                    }
                    if (ch.lensCoverage.isNotEmpty()) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CoverageRing(ch.lensCoverage)
                            Text(stringResource(R.string.check_lens), style = EsType.Mono)
                        }
                    }
                }
            }
        }

        Gap(16.dp)
        Label(stringResource(R.string.summary_manual))
        Gap(4.dp)
        Text(stringResource(R.string.summary_manual_hint), style = EsType.Small)
        if (!ui.readOnly) LinkText(stringResource(R.string.tube_link), { showTube = true })
        Gap(6.dp)
        Panel(Modifier.fillMaxWidth(), padding = 8.dp) {
            spots.forEachIndexed { i, spot ->
                Row(
                    Modifier.fillMaxWidth().clickableSimple { vm.toggleManual(i) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = i in ui.manualChecked,
                        onCheckedChange = { vm.toggleManual(i) },
                        colors = CheckboxDefaults.colors(checkedColor = Es.Yellow, checkmarkColor = Es.OnYellow, uncheckedColor = Es.LineStrong),
                    )
                    Text(spot, style = EsType.Body)
                }
            }
        }

        Gap(20.dp)
        if (pdf == null) {
            PrimaryButton(
                stringResource(R.string.summary_pdf),
                {
                    making = true
                    scope.launch {
                        pdf = runCatching { vm.makePdf() }.getOrNull()
                        making = false
                    }
                },
                Modifier.fillMaxWidth(),
                enabled = !making,
            )
        } else {
            ButtonRow {
                PrimaryButton(stringResource(R.string.summary_share), { sharePdf(context, pdf!!) }, Modifier.weight(1f))
                GhostButton(stringResource(R.string.summary_downloads), {
                    scope.launch {
                        val ok = saveToDownloads(context, pdf!!)
                        if (ok) Toast.makeText(context, R.string.summary_saved_downloads, Toast.LENGTH_SHORT).show()
                    }
                }, Modifier.weight(1f))
            }
        }
        Gap(10.dp)
        GhostButton(stringResource(R.string.summary_found), { nav.push(Route.Found) }, Modifier.fillMaxWidth())
        Gap(10.dp)
        GhostButton(stringResource(R.string.summary_done), { if (ui.readOnly) nav.pop() else nav.replaceAll(Route.Home) }, Modifier.fillMaxWidth())
        Gap(16.dp)
    }

    if (showTube) {
        TubeTrickDialog(torchAvailable = torch.available, onTorch = { torch.set(it) }, onClose = {
            torch.release()
            showTube = false
        })
    }
}

private fun closeLookDetail(c: Context, ch: SweepChecks): String? {
    if (!ch.lens.ran || ch.closeLookSpots == 0) return null
    val base = c.getString(R.string.check_close_look, ch.closeLookChecked, ch.closeLookSpots)
    if (ch.closeLookChecked == 0 || ch.closeLookZoom <= 1.05f) return base
    val zoom = zoomText(ch.closeLookZoom)
    return base + " (" + c.getString(if (ch.closeLookOptical) R.string.cam_zoom_optical else R.string.cam_zoom_plain, zoom) + ")"
}

private fun magneticDetail(c: Context, ch: SweepChecks): String? =
    if (ch.magnetic.ran) c.getString(R.string.check_magnetic_detail, ch.magnetic.count, ch.magnetic.flagged) else null

@Composable
private fun CheckLine(label: String, status: CheckStatus, detail: String?) {
    StatusLine(label, status, detail)
}

private fun seenDetail(c: Context, s: CheckStatus) = if (s.ran) c.getString(R.string.check_seen, s.count, s.flagged) else null

private fun markDetail(c: Context, s: CheckStatus, cov: List<Boolean>, available: Boolean): String? {
    if (!s.ran) return null
    return if (available && cov.isNotEmpty()) {
        c.getString(R.string.check_marked_coverage, s.count, cov.count { it } * 100 / cov.size)
    } else {
        c.getString(R.string.check_marked, s.count)
    }
}

private fun sharePdf(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, null))
}

/** Android 10+ lets apps add to Downloads without any storage permission. */
private suspend fun saveToDownloads(context: Context, file: File): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, file.name)
            put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return@runCatching false
        resolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
        values.clear()
        values.put(MediaStore.Downloads.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        true
    }.getOrDefault(false)
}
