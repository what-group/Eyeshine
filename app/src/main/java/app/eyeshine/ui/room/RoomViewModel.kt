package app.eyeshine.ui.room

import android.app.Application
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.eyeshine.R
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
import app.eyeshine.model.ParamKeys
import app.eyeshine.model.Places
import app.eyeshine.model.Presence
import app.eyeshine.model.RadioSnapshot
import app.eyeshine.model.SweepChecks
import app.eyeshine.model.UltrasoundTone
import app.eyeshine.model.UnplugResult
import app.eyeshine.model.VisionKind
import app.eyeshine.model.VisionMark
import app.eyeshine.sensors.Locator
import app.eyeshine.ui.camera.CameraCheckResult
import app.eyeshine.vision.CloseLookGuide
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class UnplugPhase { IDLE, SAVING, READY, WAITING, SCANNING, RESULT, WAITING_ON, SCANNING_ON }

enum class StepOutPhase { IDLE, LEAVE, LISTEN, DONE }

data class RadioUi(
    val running: Boolean = false,
    val startedAt: Long = 0L,
    val durationMs: Long = RADIO_BLE_MS,
    val liveBle: Int = 0,
    val liveLan: Int = 0,
    val snapshot: RadioSnapshot? = null,
    val nextWifiScanAt: Long = 0L,
)

data class StepOutUi(
    val phase: StepOutPhase = StepOutPhase.IDLE,
    val endsAt: Long = 0L,
    val presence: Map<String, Presence> = emptyMap(),
)

data class UnplugUi(
    val phase: UnplugPhase = UnplugPhase.IDLE,
    val objectName: String = "",
    val startedAt: Long = 0L,
    val before: RadioSnapshot? = null,
    val after: RadioSnapshot? = null,
    val waitStartedAt: Long = 0L,
    val scanNotBefore: Long = 0L,
    val result: UnplugResult? = null,
    val magnetic: MagneticComparison? = null,
)

data class RoomUi(
    val sweepId: Long = 0L,
    val startedAt: Long = 0L,
    val location: LocationStamp? = null,
    val checks: SweepChecks = SweepChecks(),
    val radio: RadioUi = RadioUi(),
    val stepOut: StepOutUi = StepOutUi(),
    val unplug: UnplugUi = UnplugUi(),
    val unplugResults: List<UnplugResult> = emptyList(),
    val findings: List<StoredFinding> = emptyList(),
    val manualChecked: Set<Int> = emptySet(),
    val explaining: Boolean = false,
    val aiOffer: Boolean = false,
) {
    val started: Boolean get() = sweepId != 0L
    val flags: List<StoredFinding> get() = findings.filter { it.finding.level == FindingLevel.LOOK_CLOSER && !it.dismissed }
}

const val RADIO_BLE_MS = 25_000L
const val RADIO_LAN_MS = 8_000L
const val UNPLUG_BLE_MS = 12_000L
const val UNPLUG_LAN_MS = 5_000L
const val UNPLUG_WAIT_MS = 45_000L
const val STEP_OUT_LEAVE_MS = 10_000L
const val STEP_OUT_LISTEN_MS = 10_000L
private const val RESUME_WINDOW_MS = 12 * 60 * 60 * 1000L

val radioKinds = setOf(FindingKind.WIFI_HOTSPOT, FindingKind.BLE_DEVICE, FindingKind.LAN_DEVICE, FindingKind.TRACKER, FindingKind.MICROPHONE)

class RoomViewModel(app: Application) : AndroidViewModel(app) {
    private val c = app.container
    private val _ui = MutableStateFlow(RoomUi())
    val ui: StateFlow<RoomUi> = _ui.asStateFlow()

    private val creating = Mutex()

    var guide = CloseLookGuide(Places.spots(app))
        private set

    var closeLookOn by mutableStateOf(false)

    var cameraMode by mutableStateOf<VisionKind?>(null)

    /**
     * Night mode, picked by the light sensor (which faces the person), found this room lit
     * through the camera. Kept for the room so opening the camera again doesn't try night mode
     * (and reopen the camera) every time; cleared when the sensor reads a lit room.
     */
    var nightVeto by mutableStateOf(false)
    private var findingsJob: Job? = null
    private val ctx get() = getApplication<Application>()

    private val explainRequests = Channel<Unit>(Channel.CONFLATED)
    private val keptFixed = mutableSetOf<Long>()

    init {
        viewModelScope.launch {
            forgetOldRooms()
            resume()
        }
        viewModelScope.launch { for (request in explainRequests) explainResults() }
    }

    private suspend fun forgetOldRooms() =
        c.repository.startedBefore(System.currentTimeMillis() - RESUME_WINDOW_MS).forEach { forget(it) }

    private suspend fun resume() {
        val r = c.repository.latestOpen(System.currentTimeMillis() - RESUME_WINDOW_MS) ?: return
        _ui.value = RoomUi(
            sweepId = r.id,
            startedAt = r.startedAt,
            location = r.location,
            checks = r.checks,
            radio = RadioUi(snapshot = r.radio),
            unplugResults = c.repository.unplugResults(r.id),
            manualChecked = r.manualChecked,
        )
        observeFindings(r.id)
    }

    private suspend fun ensureRoom(): Long = creating.withLock {
        _ui.value.sweepId.takeIf { it != 0L } ?: createRoom()
    }

    private suspend fun createRoom(): Long {
        val id = c.repository.createSweep()
        _ui.value = RoomUi(sweepId = id, startedAt = System.currentTimeMillis())
        observeFindings(id)
        viewModelScope.launch {
            Locator.stamp(ctx)?.let { stamp ->
                c.repository.saveLocation(id, stamp)
                _ui.update { it.copy(location = stamp) }
            }
        }
        return id
    }

    private fun observeFindings(id: Long) {
        findingsJob?.cancel()
        findingsJob = viewModelScope.launch {
            c.repository.observeFindings(id).collect { list -> _ui.update { it.copy(findings = list) } }
        }
    }

    private suspend fun updateChecks(change: (SweepChecks) -> SweepChecks) {
        val id = ensureRoom()
        val next = change(_ui.value.checks)
        _ui.update { it.copy(checks = next) }
        c.repository.saveChecks(id, next)
    }

    private suspend fun addFinding(f: Finding) {
        storeFinding(f)
        requestExplanations()
    }

    private suspend fun storeFinding(f: Finding) {
        val id = ensureRoom()
        val (_, isNew) = c.repository.addFinding(id, f, c.explainer.fixed(f))
        if (isNew && f.level == FindingLevel.LOOK_CLOSER) {
            c.haptics.flag()
            c.speaker.speak(FindingText.title(ctx, f))
        }
    }

    fun startOver() = viewModelScope.launch {
        val id = _ui.value.sweepId
        findingsJob?.cancel()
        _ui.value = RoomUi()
        guide = CloseLookGuide(Places.spots(ctx))
        closeLookOn = false
        cameraMode = null
        nightVeto = false
        if (id != 0L) forget(id)
    }

    private suspend fun forget(id: Long) = withContext(Dispatchers.IO) {
        c.repository.delete(id)
        File(ctx.filesDir, "evidence/sweep_$id").deleteRecursively()
        File(ctx.filesDir, "reports").listFiles { f -> f.name.endsWith("-$id.pdf") }?.forEach { it.delete() }
    }

    suspend fun report(): File? = withContext(Dispatchers.IO) {
        val id = _ui.value.sweepId.takeIf { it != 0L } ?: return@withContext null
        val record = c.repository.sweep(id) ?: return@withContext null
        val stamp = SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.ROOT).format(Date(record.startedAt))
        val out = File(File(ctx.filesDir, "reports"), "eyeshine-$stamp-$id.pdf")
        c.pdf.write(record, c.repository.findings(id), c.repository.unplugResults(id), out)
        c.repository.setPdfPath(id, out.absolutePath)
        out
    }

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

    fun scan() {
        if (_ui.value.radio.running) return
        viewModelScope.launch {
            val id = ensureRoom()
            _ui.update {
                it.copy(
                    radio = it.radio.copy(running = true, startedAt = SystemClock.elapsedRealtime(), liveBle = 0, liveLan = 0),
                    stepOut = StepOutUi(),
                )
            }
            val snap = snapshot(RADIO_BLE_MS, RADIO_LAN_MS, live = true)
            val wifiFindings = c.rules.wifiFindings(snap.wifi)
            val bleFindings = c.rules.bleFindings(snap.ble)
            val lanFindings = c.rules.lanFindings(snap.lan)
            (lanFindings + wifiFindings + bleFindings).forEach { addFinding(it) }
            val counted = snap.copy(
                wifiStatus = snap.wifiStatus.copy(flagged = flagged(wifiFindings)),
                bleStatus = snap.bleStatus.copy(flagged = flagged(bleFindings)),
                lanStatus = snap.lanStatus.copy(flagged = flagged(lanFindings)),
            )
            c.repository.saveRadio(id, counted)
            updateChecks {
                it.copy(
                    wifi = mergeStatus(it.wifi, counted.wifiStatus),
                    ble = mergeStatus(it.ble, counted.bleStatus),
                    lan = mergeStatus(it.lan, counted.lanStatus),
                    networkName = counted.networkName ?: it.networkName,
                )
            }
            _ui.update { it.copy(radio = it.radio.copy(running = false, snapshot = counted)) }
            keptFixed.clear()
            requestExplanations()
        }
    }

    private fun flagged(list: List<Finding>) = list.count { it.level == FindingLevel.LOOK_CLOSER }

    private fun mergeStatus(old: CheckStatus, new: CheckStatus): CheckStatus = when {
        new.ran -> new.copy(flagged = maxOf(new.flagged, if (old.ran) old.flagged else 0))
        old.ran -> old
        else -> new
    }

    fun stepOut() {
        val inside = _ui.value.radio.snapshot ?: return
        if (_ui.value.stepOut.phase in setOf(StepOutPhase.LEAVE, StepOutPhase.LISTEN)) return
        viewModelScope.launch {
            _ui.update { it.copy(stepOut = StepOutUi(StepOutPhase.LEAVE, SystemClock.elapsedRealtime() + STEP_OUT_LEAVE_MS)) }
            c.speaker.speak(ctx.getString(R.string.stepout_speak_leave), interrupt = true)
            delay(STEP_OUT_LEAVE_MS)
            c.beeper.beep()
            _ui.update { it.copy(stepOut = it.stepOut.copy(phase = StepOutPhase.LISTEN, endsAt = SystemClock.elapsedRealtime() + STEP_OUT_LISTEN_MS)) }
            val outside = outsideSnapshot()
            val presence = presenceOf(inside, outside)
            c.beeper.done()
            c.haptics.tick()
            c.speaker.speak(ctx.getString(R.string.stepout_speak_back), interrupt = true)
            _ui.update { it.copy(stepOut = StepOutUi(StepOutPhase.DONE, presence = presence)) }
        }
    }

    private suspend fun outsideSnapshot(): RadioSnapshot = coroutineScope {
        val wifi = async { c.wifiScanner.scan() }
        val ble = async { c.bleScanner.scan(STEP_OUT_LISTEN_MS) { } }
        val w = wifi.await()
        RadioSnapshot(takenAt = System.currentTimeMillis(), wifi = w.aps, ble = ble.await().first, wifiFresh = w.fresh)
    }

    private fun presenceOf(inside: RadioSnapshot, outside: RadioSnapshot): Map<String, Presence> {
        val keys = _ui.value.findings.map { it.finding }.filter { it.kind in radioKinds }
        return keys.mapNotNull { f -> presenceFor(f, inside, outside)?.let { f.key to it } }.toMap()
    }

    private fun presenceFor(f: Finding, inside: RadioSnapshot, outside: RadioSnapshot): Presence? = when (f.kind) {
        FindingKind.BLE_DEVICE, FindingKind.TRACKER, FindingKind.MICROPHONE -> {
            val address = f.params[ParamKeys.ADDRESS]
            val before = inside.ble.firstOrNull { it.address == address }
            before?.let { b -> c.rules.presence(b.maxRssi, outside.ble.firstOrNull { it.address == address || (b.fingerprint != null && it.fingerprint == b.fingerprint) }?.maxRssi) }
        }
        FindingKind.WIFI_HOTSPOT -> {
            if (!outside.wifiFresh) {
                null
            } else {
                val bssid = f.key.removePrefix("wifi:")
                val before = inside.wifi.firstOrNull { it.bssid.equals(bssid, ignoreCase = true) }
                before?.let { b -> c.rules.presence(b.rssi, outside.wifi.firstOrNull { it.bssid.equals(bssid, ignoreCase = true) }?.rssi) }
            }
        }
        else -> null
    }

    fun closeStepOut() = _ui.update { it.copy(stepOut = it.stepOut.copy(phase = StepOutPhase.IDLE)) }

    fun onVisionMark(mark: VisionMark) = viewModelScope.launch { storeFinding(c.rules.visionFinding(mark)) }

    fun attachPhoto(mark: VisionMark, path: String) = viewModelScope.launch {
        val id = ensureRoom()
        val key = c.rules.visionKey(mark)
        if (!c.repository.setFindingPhoto(id, key, path)) {
            delay(800)
            c.repository.setFindingPhoto(id, key, path)
        }
    }

    suspend fun roomId(): Long = ensureRoom()

    fun saveCamera(kind: VisionKind, r: CameraCheckResult) = viewModelScope.launch {
        requestExplanations()
        if (r.seconds < 2 && r.marks == 0) return@launch
        updateChecks {
            when (kind) {
                VisionKind.IR -> it.copy(
                    ir = CheckStatus(CheckState.DONE, count = maxOf(r.marks, it.ir.count), flagged = maxOf(r.marks, it.ir.flagged)),
                    irCoverage = merge(it.irCoverage, r.coverage),
                    coverageAvailable = r.coverageAvailable || it.coverageAvailable,
                )
                VisionKind.LENS -> it.copy(
                    lens = CheckStatus(CheckState.DONE, count = maxOf(r.marks, it.lens.count), flagged = maxOf(r.marks, it.lens.flagged)),
                    lensCoverage = merge(it.lensCoverage, r.coverage),
                    coverageAvailable = r.coverageAvailable || it.coverageAvailable,
                    closeLookSpots = maxOf(it.closeLookSpots, r.closeLookSpots),
                    closeLookChecked = maxOf(it.closeLookChecked, r.closeLookChecked),
                    closeLookZoom = maxOf(it.closeLookZoom, r.closeLookZoom),
                    closeLookOptical = it.closeLookOptical || r.closeLookOptical,
                )
            }
        }
    }

    private fun merge(a: List<Boolean>, b: List<Boolean>): List<Boolean> =
        if (a.isEmpty()) b else List(maxOf(a.size, b.size)) { a.getOrElse(it) { false } || b.getOrElse(it) { false } }

    fun unplugStart() {
        if (_ui.value.unplug.phase != UnplugPhase.IDLE) return
        _ui.update { it.copy(unplug = UnplugUi(phase = UnplugPhase.SAVING, startedAt = System.currentTimeMillis())) }
        viewModelScope.launch {
            ensureRoom()
            waitForWifiBudget(2)
            val before = snapshot(UNPLUG_BLE_MS, UNPLUG_LAN_MS, live = false)
            _ui.update { it.copy(unplug = it.unplug.copy(phase = UnplugPhase.READY, before = before)) }
        }
    }

    private fun listenAfterWait(phase: UnplugPhase, since: Long, listen: suspend () -> Unit) = viewModelScope.launch {
        val test = _ui.value.unplug.startedAt
        delay((since + UNPLUG_WAIT_MS - SystemClock.elapsedRealtime()).coerceAtLeast(0))
        val u = _ui.value.unplug
        if (u.phase == phase && u.startedAt == test) listen()
    }

    fun unplugSwitchedOff(magnetic: MagneticComparison? = null, at: Long = SystemClock.elapsedRealtime()) {
        _ui.update { it.copy(unplug = it.unplug.copy(phase = UnplugPhase.WAITING, magnetic = magnetic, waitStartedAt = at)) }
        listenAfterWait(UnplugPhase.WAITING, at) { listenWhileOff() }
    }

    fun unplugSwitchedOn() {
        val now = SystemClock.elapsedRealtime()
        _ui.update { it.copy(unplug = it.unplug.copy(phase = UnplugPhase.WAITING_ON, waitStartedAt = now)) }
        listenAfterWait(UnplugPhase.WAITING_ON, now) { listenWhileOn() }
    }

    private suspend fun waitForWifiBudget(scans: Int) {
        if (c.wifiScanner.precheck() != null) return
        val wait = c.wifiScanner.budgetWaitMs(scans)
        if (wait > 0) {
            _ui.update { it.copy(unplug = it.unplug.copy(scanNotBefore = SystemClock.elapsedRealtime() + wait)) }
            delay(wait + 300)
        }
    }

    private suspend fun listenAgain(phase: UnplugPhase): RadioSnapshot {
        _ui.update { it.copy(unplug = it.unplug.copy(phase = phase)) }
        waitForWifiBudget(1)
        return snapshot(UNPLUG_BLE_MS, UNPLUG_LAN_MS, live = false)
    }

    private suspend fun listenWhileOff() {
        val u = _ui.value.unplug
        val before = u.before ?: return
        val id = ensureRoom()
        val after = listenAgain(UnplugPhase.SCANNING)
        val result = c.rules.unplug(u.objectName, u.startedAt, before, after).copy(magnetic = u.magnetic)
        c.repository.addUnplug(id, result, before, after)
        addFinding(c.rules.unplugFinding(result))
        _ui.update { it.copy(unplug = it.unplug.copy(phase = UnplugPhase.RESULT, after = after, result = result), unplugResults = it.unplugResults + result) }
        countUnplugs()
    }

    private suspend fun listenWhileOn() {
        val u = _ui.value.unplug
        val off = u.after ?: return
        val result = u.result ?: return
        val on = listenAgain(UnplugPhase.SCANNING_ON)
        updateUnplug(c.rules.checkReturn(result, off, on))
        _ui.update { it.copy(unplug = it.unplug.copy(phase = UnplugPhase.RESULT)) }
        if (_ui.value.unplug.result?.cameBack == true) c.haptics.flag()
    }

    fun unplugName(name: String) {
        val result = _ui.value.unplug.result ?: return
        viewModelScope.launch { updateUnplug(result.copy(objectName = name)) }
    }

    private suspend fun updateUnplug(r: UnplugResult) {
        val f = c.rules.unplugFinding(r)
        c.repository.updateUnplug(ensureRoom(), r, f, c.explainer.fixed(f))
        _ui.update { ui ->
            ui.copy(unplug = ui.unplug.copy(objectName = r.objectName, result = r), unplugResults = ui.unplugResults.map { if (it.startedAt == r.startedAt) r else it })
        }
        countUnplugs()
        keptFixed.clear()
        requestExplanations()
    }

    private suspend fun countUnplugs() {
        val done = _ui.value.unplugResults
        updateChecks { it.copy(unplug = CheckStatus(CheckState.DONE, count = done.size, flagged = done.count { r -> r.cameBack == true })) }
    }

    fun unplugReset() = _ui.update { it.copy(unplug = UnplugUi()) }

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

    /** Saves a listening session: every steady tone becomes a note. Very short sessions don't count. */
    fun addUltrasound(tones: List<UltrasoundTone>, seconds: Int) = viewModelScope.launch {
        if (seconds < 5 && tones.isEmpty()) return@launch
        tones.forEach { addFinding(c.rules.ultrasoundFinding(it)) }
        updateChecks { it.copy(ultrasound = CheckStatus(CheckState.DONE, count = maxOf(tones.size, it.ultrasound.count))) }
    }

    fun requestExplanations() {
        explainRequests.trySend(Unit)
    }

    private suspend fun explainResults() {
        _ui.update { it.copy(aiOffer = c.explainer.needsSetup()) }
        val id = _ui.value.sweepId
        if (id == 0L || !c.explainer.ready()) return
        _ui.update { it.copy(explaining = true) }
        try {
            c.repository.findings(id).filter(::needsExplanation).forEach { explain(it) }
        } finally {
            _ui.update { it.copy(explaining = false) }
        }
    }

    private fun needsExplanation(sf: StoredFinding): Boolean =
        sf.source != ExplanationSource.LANGUAGE_MODEL && !sf.dismissed && sf.id !in keptFixed

    private suspend fun explain(sf: StoredFinding) {
        val e = c.explainer.explain(sf.finding)
        if (e.source == ExplanationSource.LANGUAGE_MODEL) c.repository.setExplanation(sf.id, e.text, e.source) else keptFixed += sf.id
    }

    fun toggleManual(index: Int) = viewModelScope.launch {
        val id = ensureRoom()
        val next = _ui.value.manualChecked.let { if (index in it) it - index else it + index }
        _ui.update { it.copy(manualChecked = next) }
        c.repository.saveManual(id, next)
    }

    fun setDismissed(findingId: Long, dismissed: Boolean) = viewModelScope.launch { c.repository.setDismissed(findingId, dismissed) }

    fun speak(text: String) = c.speaker.speak(text, interrupt = true)
}
