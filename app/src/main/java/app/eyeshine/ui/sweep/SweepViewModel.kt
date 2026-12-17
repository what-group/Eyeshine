package app.eyeshine.ui.sweep

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.eyeshine.container
import app.eyeshine.data.ExplanationSource
import app.eyeshine.data.StoredFinding
import app.eyeshine.explain.FindingText
import app.eyeshine.model.CheckState
import app.eyeshine.model.CheckStatus
import app.eyeshine.model.Finding
import app.eyeshine.model.FindingKind
import app.eyeshine.model.FindingLevel
import app.eyeshine.model.LocationStamp
import app.eyeshine.model.MagneticComparison
import app.eyeshine.model.MagneticLevel
import app.eyeshine.model.MagneticScan
import app.eyeshine.model.RadioSnapshot
import app.eyeshine.model.RoomType
import app.eyeshine.model.SkipReason
import app.eyeshine.model.SweepChecks
import app.eyeshine.model.UnplugResult
import app.eyeshine.model.VisionMark
import app.eyeshine.sensors.Locator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class Step(val number: Int) { ROOM(1), RADIO(2), LIGHTS(3), LENS(4), UNPLUG(5), SUMMARY(6) }

enum class UnplugPhase { CHOOSE, SAVING, READY, WAITING, SCANNING, RESULT }

data class RadioUi(
    val running: Boolean = false,
    val startedAt: Long = 0L,
    val durationMs: Long = RADIO_BLE_MS,
    val liveBle: Int = 0,
    val liveLan: Int = 0,
    val snapshot: RadioSnapshot? = null,
    /** elapsedRealtime when Android will allow the next Wi-Fi scan. */
    val nextWifiScanAt: Long = 0L,
)

data class UnplugUi(
    val phase: UnplugPhase = UnplugPhase.CHOOSE,
    val objectName: String = "",
    val startedAt: Long = 0L,
    val before: RadioSnapshot? = null,
    val after: RadioSnapshot? = null,
    val waitStartedAt: Long = 0L,
    val scanNotBefore: Long = 0L,
    val result: UnplugResult? = null,
    /** The magnetic reading taken as the object was switched off, if the user ran it. */
    val magnetic: MagneticComparison? = null,
)

data class SweepUi(
    val sweepId: Long = 0L,
    val step: Step = Step.ROOM,
    val room: RoomType? = null,
    val place: String = "",
    val startedAt: Long = 0L,
    val endedAt: Long? = null,
    val location: LocationStamp? = null,
    val checks: SweepChecks = SweepChecks(),
    val radio: RadioUi = RadioUi(),
    val irStarted: Boolean = false,
    val unplug: UnplugUi = UnplugUi(),
    val unplugResults: List<UnplugResult> = emptyList(),
    val findings: List<StoredFinding> = emptyList(),
    val manualChecked: Set<Int> = emptySet(),
    val explaining: Boolean = false,
    val readOnly: Boolean = false,
)

const val RADIO_BLE_MS = 25_000L
const val RADIO_LAN_MS = 8_000L
const val UNPLUG_BLE_MS = 12_000L
const val UNPLUG_LAN_MS = 5_000L
const val UNPLUG_WAIT_MIN_MS = 30_000L
const val UNPLUG_WAIT_MS = 45_000L

/**
 * The six-step sweep: pick the room, radio check, lights off (IR), lens check, unplug
 * test, summary. Every result is written to the database as soon as it exists, so an
 * interrupted check still leaves a record.
 */
class SweepViewModel(app: Application) : AndroidViewModel(app) {
    private val c = app.container
    private val _ui = MutableStateFlow(SweepUi())
    val ui: StateFlow<SweepUi> = _ui.asStateFlow()

    private var findingsJob: Job? = null
    private var radioJob: Job? = null

    private val ctx get() = getApplication<Application>()

    // --- set-up -------------------------------------------------------------------

    fun start(room: RoomType, place: String) {
        viewModelScope.launch {
            val id = c.repository.createSweep(room, place)
            _ui.value = SweepUi(sweepId = id, step = Step.RADIO, room = room, place = place.trim(), startedAt = System.currentTimeMillis())
            observeFindings(id)
            launch {
                Locator.stamp(ctx)?.let { stamp ->
                    c.repository.saveLocation(id, stamp)
                    _ui.update { it.copy(location = stamp) }
                }
            }
            runRadioCheck()
        }
    }

    /** Opens a finished (or abandoned) sweep read-only, on its summary. */
    fun load(sweepId: Long) {
        if (_ui.value.sweepId == sweepId) return
        viewModelScope.launch {
            val r = c.repository.sweep(sweepId) ?: return@launch
            _ui.value = SweepUi(
                sweepId = r.id,
                step = Step.SUMMARY,
                room = r.room,
                place = r.place,
                startedAt = r.startedAt,
                endedAt = r.endedAt,
                location = r.location,
                checks = r.checks,
                radio = RadioUi(snapshot = r.radio),
                unplugResults = c.repository.unplugResults(r.id),
                manualChecked = r.manualChecked,
                readOnly = true,
            )
            observeFindings(r.id)
        }
    }

    private fun observeFindings(id: Long) {
        findingsJob?.cancel()
        findingsJob = viewModelScope.launch {
            c.repository.observeFindings(id).collect { list -> _ui.update { it.copy(findings = list) } }
        }
    }

    private suspend fun updateChecks(change: (SweepChecks) -> SweepChecks) {
        val next = change(_ui.value.checks)
        _ui.update { it.copy(checks = next) }
        val id = _ui.value.sweepId
        if (id != 0L) c.repository.saveChecks(id, next)
    }

    private suspend fun addFinding(f: Finding) {
        val id = _ui.value.sweepId
        if (id == 0L) return
        val (_, isNew) = c.repository.addFinding(id, f, c.explainer.fixed(f))
        if (isNew && f.level == FindingLevel.LOOK_CLOSER) {
            c.haptics.flag()
            c.speaker.speak(FindingText.title(ctx, f))
        }
    }

    fun goTo(step: Step) = _ui.update { it.copy(step = step) }

    fun back(): Boolean {
        val s = _ui.value
        if (s.readOnly) return false
        return when (s.step) {
            Step.ROOM, Step.RADIO -> false
            Step.LIGHTS -> if (s.irStarted) {
                _ui.update { it.copy(irStarted = false) }
                true
            } else {
                goTo(Step.RADIO)
                true
            }
            Step.LENS -> {
                goTo(Step.LIGHTS)
                true
            }
            Step.UNPLUG -> {
                goTo(Step.LENS)
                true
            }
            Step.SUMMARY -> {
                goTo(Step.UNPLUG)
                true
            }
        }
    }

    // --- 02 radio check -----------------------------------------------------------

    private suspend fun snapshot(bleMs: Long, lanMs: Long, live: Boolean): RadioSnapshot = coroutineScope {
        val wifi = async { c.wifiScanner.scan() }
        val ble = async {
            c.bleScanner.scan(bleMs) { devices ->
                if (live) _ui.update { it.copy(radio = it.radio.copy(liveBle = devices.size)) }
            }
        }
        val lan = async {
            c.lanDiscovery.discover(lanMs) { devices ->
                if (live) _ui.update { it.copy(radio = it.radio.copy(liveLan = devices.size)) }
            }
        }
        val w = wifi.await()
        val (b, bs) = ble.await()
        val (l, ls) = lan.await()
        _ui.update { it.copy(radio = it.radio.copy(nextWifiScanAt = w.nextScanAt)) }
        RadioSnapshot(
            takenAt = System.currentTimeMillis(),
            wifi = w.aps,
            ble = b,
            lan = l,
            wifiStatus = w.status,
            bleStatus = bs,
            lanStatus = ls,
            wifiFresh = w.fresh,
            networkName = c.lanDiscovery.wifiLink()?.ssid,
        )
    }

    fun runRadioCheck() {
        if (_ui.value.radio.running || _ui.value.readOnly) return
        radioJob = viewModelScope.launch {
            _ui.update { it.copy(radio = it.radio.copy(running = true, startedAt = SystemClock.elapsedRealtime(), liveBle = 0, liveLan = 0)) }
            val snap = snapshot(RADIO_BLE_MS, RADIO_LAN_MS, live = true)
            val wifiFindings = c.rules.wifiFindings(snap.wifi)
            val bleFindings = c.rules.bleFindings(snap.ble)
            val lanFindings = c.rules.lanFindings(snap.lan)
            (lanFindings + wifiFindings + bleFindings).forEach { addFinding(it) }
            fun flagged(list: List<Finding>) = list.count { it.level == FindingLevel.LOOK_CLOSER }
            val counted = snap.copy(
                wifiStatus = snap.wifiStatus.copy(flagged = flagged(wifiFindings)),
                bleStatus = snap.bleStatus.copy(flagged = flagged(bleFindings)),
                lanStatus = snap.lanStatus.copy(flagged = flagged(lanFindings)),
            )
            c.repository.saveRadio(_ui.value.sweepId, counted)
            updateChecks {
                it.copy(
                    wifi = mergeStatus(it.wifi, counted.wifiStatus),
                    ble = mergeStatus(it.ble, counted.bleStatus),
                    lan = mergeStatus(it.lan, counted.lanStatus),
                    networkName = counted.networkName ?: it.networkName,
                )
            }
            _ui.update { it.copy(radio = it.radio.copy(running = false, snapshot = counted)) }
        }
    }

    /** A re-scan never downgrades a check that already ran. */
    private fun mergeStatus(old: CheckStatus, new: CheckStatus): CheckStatus = when {
        new.ran -> new.copy(flagged = maxOf(new.flagged, if (old.ran) old.flagged else 0))
        old.ran -> old
        else -> new
    }

    // --- 03 lights off + IR, 04 lens ----------------------------------------------

    fun startIr() = _ui.update { it.copy(irStarted = true) }

    fun roomCantGoDark() = viewModelScope.launch {
        updateChecks { it.copy(ir = CheckStatus(CheckState.NOT_RUN, SkipReason.ROOM_NOT_DARK)) }
        _ui.update { it.copy(step = Step.LENS, irStarted = false) }
    }

    fun onVisionMark(mark: VisionMark) = viewModelScope.launch { addFinding(c.rules.visionFinding(mark)) }

    /** The full-resolution photo arrives a moment after its mark; attach it to that finding. */
    fun attachPhoto(mark: VisionMark, path: String) = viewModelScope.launch {
        val id = _ui.value.sweepId
        if (id == 0L) return@launch
        val key = c.rules.visionKey(mark)
        if (!c.repository.setFindingPhoto(id, key, path)) {
            delay(800)
            c.repository.setFindingPhoto(id, key, path)
        }
    }

    fun finishIr(r: CameraCheckResult) = viewModelScope.launch {
        updateChecks {
            it.copy(
                ir = CheckStatus(CheckState.DONE, count = r.marks, flagged = r.marks),
                irCoverage = r.coverage,
                coverageAvailable = r.coverageAvailable,
            )
        }
        _ui.update { it.copy(step = Step.LENS, irStarted = false) }
    }

    fun finishLens(r: CameraCheckResult) = viewModelScope.launch {
        updateChecks {
            it.copy(
                lens = CheckStatus(CheckState.DONE, count = r.marks, flagged = r.marks),
                lensCoverage = r.coverage,
                coverageAvailable = r.coverageAvailable || it.coverageAvailable,
                closeLookSpots = r.closeLookSpots,
                closeLookChecked = r.closeLookChecked,
                closeLookZoom = r.closeLookZoom,
                closeLookOptical = r.closeLookOptical,
            )
        }
        goTo(Step.UNPLUG)
    }

    /** Camera refused or missing: both camera checks are skipped, the sweep carries on. */
    fun skipCameraChecks(reason: SkipReason) = viewModelScope.launch {
        updateChecks {
            it.copy(
                ir = if (it.ir.ran || it.ir.state == CheckState.NOT_RUN) it.ir else CheckStatus(CheckState.SKIPPED, reason),
                lens = if (it.lens.ran) it.lens else CheckStatus(CheckState.SKIPPED, reason),
            )
        }
        _ui.update { it.copy(step = Step.UNPLUG, irStarted = false) }
    }

    fun skipLens(reason: SkipReason) = viewModelScope.launch {
        updateChecks { it.copy(lens = CheckStatus(CheckState.SKIPPED, reason)) }
        goTo(Step.UNPLUG)
    }

    // --- 05 unplug test -----------------------------------------------------------

    fun unplugChoose(name: String) = _ui.update {
        it.copy(unplug = UnplugUi(phase = UnplugPhase.CHOOSE, objectName = name.trim()))
    }

    fun unplugSave() {
        val name = _ui.value.unplug.objectName
        if (name.isBlank()) return
        viewModelScope.launch {
            _ui.update { it.copy(unplug = it.unplug.copy(phase = UnplugPhase.SAVING, startedAt = System.currentTimeMillis())) }
            // The test needs two fresh Wi-Fi scans; wait for the budget before the first.
            waitForWifiBudget(2)
            val before = snapshot(UNPLUG_BLE_MS, UNPLUG_LAN_MS, live = false)
            _ui.update { it.copy(unplug = it.unplug.copy(phase = UnplugPhase.READY, before = before)) }
        }
    }

    fun unplugUnplugged() {
        val now = SystemClock.elapsedRealtime()
        _ui.update {
            it.copy(
                unplug = it.unplug.copy(
                    phase = UnplugPhase.WAITING,
                    waitStartedAt = now,
                    scanNotBefore = now + c.wifiScanner.budgetWaitMs(1),
                ),
            )
        }
    }

    /**
     * The magnetic check ran while the user switched the object off: the radio test goes
     * on from the moment it was switched off, as if they had tapped "I've unplugged it".
     */
    fun unplugMagneticDone(m: MagneticComparison, switchedOffAt: Long) {
        _ui.update {
            it.copy(
                unplug = it.unplug.copy(
                    phase = UnplugPhase.WAITING,
                    magnetic = m,
                    waitStartedAt = switchedOffAt,
                    scanNotBefore = SystemClock.elapsedRealtime() + c.wifiScanner.budgetWaitMs(1),
                ),
            )
        }
    }

    private suspend fun waitForWifiBudget(scans: Int) {
        if (c.wifiScanner.precheck() != null) return
        val wait = c.wifiScanner.budgetWaitMs(scans)
        if (wait > 0) {
            _ui.update { it.copy(unplug = it.unplug.copy(scanNotBefore = SystemClock.elapsedRealtime() + wait)) }
            delay(wait + 300)
        }
    }

    fun unplugScanAgain() {
        val u = _ui.value.unplug
        val before = u.before ?: return
        viewModelScope.launch {
            _ui.update { it.copy(unplug = it.unplug.copy(phase = UnplugPhase.SCANNING)) }
            waitForWifiBudget(1)
            val after = snapshot(UNPLUG_BLE_MS, UNPLUG_LAN_MS, live = false)
            val result = c.rules.unplug(u.objectName, u.startedAt, before, after).copy(magnetic = u.magnetic)
            c.repository.addUnplug(_ui.value.sweepId, result, before, after)
            addFinding(c.rules.unplugFinding(result))
            _ui.update {
                it.copy(
                    unplug = it.unplug.copy(phase = UnplugPhase.RESULT, after = after, result = result),
                    unplugResults = it.unplugResults + result,
                )
            }
            updateChecks {
                val done = _ui.value.unplugResults
                it.copy(unplug = CheckStatus(CheckState.DONE, count = done.size, flagged = done.count { r -> r.vanished.isNotEmpty() }))
            }
        }
    }

    fun unplugAnother() = _ui.update { it.copy(unplug = UnplugUi()) }

    // --- 05 magnetic scan ---------------------------------------------------------

    /** One object from the magnetic scan, with the biggest change from the open-air reading. */
    fun addMagneticScan(objectName: String, peakUt: Float) = viewModelScope.launch {
        val scan = MagneticScan(objectName.trim(), peakUt, c.rules.magneticLevel(peakUt), System.currentTimeMillis())
        c.rules.magneticScanFinding(scan)?.let { addFinding(it) }
        updateChecks {
            val scans = it.magneticScans + scan
            it.copy(
                magneticScans = scans,
                magnetic = CheckStatus(CheckState.DONE, count = scans.size, flagged = scans.count { s -> s.level == MagneticLevel.STRONG }),
            )
        }
    }

    fun unplugFinish() = viewModelScope.launch {
        if (_ui.value.unplugResults.isEmpty()) {
            updateChecks { it.copy(unplug = CheckStatus(CheckState.SKIPPED, SkipReason.USER_SKIPPED)) }
        }
        val hasCompass = c.capabilities().magnetometer
        updateChecks {
            when {
                it.magnetic.ran -> it
                hasCompass -> it.copy(magnetic = CheckStatus(CheckState.SKIPPED, SkipReason.USER_SKIPPED))
                else -> it.copy(magnetic = CheckStatus(CheckState.NOT_RUN, SkipReason.NO_HARDWARE))
            }
        }
        enterSummary()
    }

    // --- 06 summary ---------------------------------------------------------------

    private suspend fun enterSummary() {
        val id = _ui.value.sweepId
        c.repository.finish(id)
        _ui.update { it.copy(step = Step.SUMMARY, endedAt = it.endedAt ?: System.currentTimeMillis()) }
        explainWithModel()
    }

    /** Re-explains findings with the on-device model, when this phone has one. */
    fun explainWithModel() {
        if (!c.explainer.modelActive || _ui.value.explaining) return
        viewModelScope.launch {
            _ui.update { it.copy(explaining = true) }
            try {
                for (sf in _ui.value.findings) {
                    if (sf.source == ExplanationSource.LANGUAGE_MODEL || sf.dismissed) continue
                    val e = c.explainer.explain(sf.finding, _ui.value.room)
                    if (e.source == ExplanationSource.LANGUAGE_MODEL) c.repository.setExplanation(sf.id, e.text, e.source)
                }
            } finally {
                _ui.update { it.copy(explaining = false) }
            }
        }
    }

    fun toggleManual(index: Int) = viewModelScope.launch {
        val next = _ui.value.manualChecked.let { if (index in it) it - index else it + index }
        _ui.update { it.copy(manualChecked = next) }
        c.repository.saveManual(_ui.value.sweepId, next)
    }

    fun setDismissed(findingId: Long, dismissed: Boolean) = viewModelScope.launch {
        c.repository.setDismissed(findingId, dismissed)
    }

    fun speak(text: String) = c.speaker.speak(text, interrupt = true)

    suspend fun makePdf(): File = withContext(Dispatchers.IO) {
        val id = _ui.value.sweepId
        val record = requireNotNull(c.repository.sweep(id)) { "No sweep $id" }
        val stamp = SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.ROOT).format(Date(record.startedAt))
        val out = File(File(ctx.filesDir, "reports"), "eyeshine-$stamp-$id.pdf")
        c.pdf.write(record, c.repository.findings(id), c.repository.unplugResults(id), out)
        c.repository.setPdfPath(id, out.absolutePath)
        out
    }

    val flagCount: Int
        get() = _ui.value.findings.count { it.finding.level == FindingLevel.LOOK_CLOSER && !it.dismissed }

    fun findingsOf(kind: FindingKind) = _ui.value.findings.filter { it.finding.kind == kind }
}
