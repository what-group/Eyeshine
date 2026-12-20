package app.eyeshine.data

import app.eyeshine.model.Finding
import app.eyeshine.model.FindingLevel
import app.eyeshine.model.LocationStamp
import app.eyeshine.model.RadioSnapshot
import app.eyeshine.model.SweepChecks
import app.eyeshine.model.UnplugResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class ExplanationSource { FIXED, LANGUAGE_MODEL }

data class StoredFinding(
    val id: Long,
    val finding: Finding,
    val createdAt: Long,
    val explanation: String?,
    val source: ExplanationSource?,
    val dismissed: Boolean,
)

data class SweepRecord(
    val id: Long,
    val startedAt: Long,
    val endedAt: Long?,
    val place: String,
    val location: LocationStamp?,
    val checks: SweepChecks,
    val radio: RadioSnapshot?,
    val manualChecked: Set<Int>,
    val pdfPath: String?,
)

/** Sweep records stay in the app's private database on this phone. */
class SweepRepository(private val dao: SweepDao) {

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun createSweep(now: Long = System.currentTimeMillis()): Long =
        dao.insertSweep(SweepEntity(startedAt = now, roomType = "", placeLabel = ""))

    suspend fun latestOpen(since: Long): SweepRecord? = dao.latestOpen(since)?.toRecord()


    suspend fun sweep(id: Long): SweepRecord? = dao.sweep(id)?.toRecord()

    private suspend fun edit(id: Long, change: (SweepEntity) -> SweepEntity) {
        dao.sweep(id)?.let { dao.updateSweep(change(it)) }
    }

    suspend fun saveChecks(id: Long, checks: SweepChecks) = edit(id) { it.copy(checksJson = json.encodeToString(checks)) }

    suspend fun saveRadio(id: Long, snapshot: RadioSnapshot) = edit(id) { it.copy(radioJson = json.encodeToString(snapshot)) }

    suspend fun saveLocation(id: Long, l: LocationStamp) = edit(id) {
        it.copy(latitude = l.latitude, longitude = l.longitude, accuracyMeters = l.accuracyMeters)
    }

    suspend fun saveManual(id: Long, checked: Set<Int>) = edit(id) { it.copy(manualJson = json.encodeToString(checked.sorted())) }

    suspend fun setPdfPath(id: Long, path: String) = edit(id) { it.copy(pdfPath = path) }

    suspend fun finish(id: Long, now: Long = System.currentTimeMillis()) = edit(id) { it.copy(endedAt = it.endedAt ?: now) }

    suspend fun startedBefore(time: Long): List<Long> = dao.startedBefore(time)

    suspend fun delete(id: Long) = dao.deleteSweep(id)

    /**
     * Stores a finding once per key. If the same thing is seen again with stronger
     * evidence (e.g. a hotspot that was weak and is now strong), it is upgraded.
     * Returns the row id and whether it is new.
     */
    suspend fun addFinding(sweepId: Long, f: Finding, explanation: String): Pair<Long, Boolean> {
        val existing = dao.findingByKey(sweepId, f.key)
        if (existing == null) {
            val id = dao.insertFinding(
                FindingEntity(
                    sweepId = sweepId,
                    findingKey = f.key,
                    createdAt = System.currentTimeMillis(),
                    kind = f.kind.name,
                    level = f.level.name,
                    findingJson = json.encodeToString(f),
                    explanation = explanation,
                    explanationSource = ExplanationSource.FIXED.name,
                ),
            )
            return id to true
        }
        if (existing.level == FindingLevel.NOTE.name && f.level == FindingLevel.LOOK_CLOSER) {
            dao.updateFinding(
                existing.copy(
                    level = f.level.name,
                    findingJson = json.encodeToString(f),
                    explanation = explanation,
                    explanationSource = ExplanationSource.FIXED.name,
                ),
            )
            return existing.id to true
        }
        return existing.id to false
    }

    fun observeFindings(sweepId: Long): Flow<List<StoredFinding>> =
        dao.observeFindings(sweepId).map { rows -> rows.mapNotNull { it.toStored() } }

    suspend fun findings(sweepId: Long): List<StoredFinding> = dao.findings(sweepId).mapNotNull { it.toStored() }

    suspend fun setExplanation(id: Long, text: String, source: ExplanationSource) = dao.setExplanation(id, text, source.name)

    suspend fun setDismissed(id: Long, dismissed: Boolean) = dao.setDismissed(id, dismissed)

    /** Adds the full-resolution photo to a finding saved earlier. False if it isn't stored yet. */
    suspend fun setFindingPhoto(sweepId: Long, key: String, path: String): Boolean {
        val row = dao.findingByKey(sweepId, key) ?: return false
        val f = runCatching { json.decodeFromString<Finding>(row.findingJson) }.getOrNull() ?: return false
        dao.updateFinding(row.copy(findingJson = json.encodeToString(f.copy(photoPath = path))))
        return true
    }

    suspend fun addUnplug(sweepId: Long, r: UnplugResult, before: RadioSnapshot, after: RadioSnapshot) {
        dao.insertUnplug(
            UnplugEntity(
                sweepId = sweepId,
                objectName = r.objectName,
                startedAt = r.startedAt,
                resultJson = json.encodeToString(r),
                beforeJson = json.encodeToString(before),
                afterJson = json.encodeToString(after),
            ),
        )
    }

    /** Saves what was learned about a test and its finding after they were first stored. */
    suspend fun updateUnplug(sweepId: Long, r: UnplugResult, f: Finding, explanation: String) {
        dao.unplugTests(sweepId).firstOrNull { it.startedAt == r.startedAt }?.let {
            dao.updateUnplug(it.copy(objectName = r.objectName, resultJson = json.encodeToString(r)))
        }
        dao.findingByKey(sweepId, f.key)?.let {
            dao.updateFinding(it.copy(level = f.level.name, findingJson = json.encodeToString(f), explanation = explanation, explanationSource = ExplanationSource.FIXED.name))
        }
    }

    suspend fun unplugResults(sweepId: Long): List<UnplugResult> =
        dao.unplugTests(sweepId).mapNotNull { runCatching { json.decodeFromString<UnplugResult>(it.resultJson) }.getOrNull() }

    private fun FindingEntity.toStored(): StoredFinding? {
        val f = runCatching { json.decodeFromString<Finding>(findingJson) }.getOrNull() ?: return null
        return StoredFinding(
            id = id,
            finding = f,
            createdAt = createdAt,
            explanation = explanation,
            source = explanationSource?.let { runCatching { ExplanationSource.valueOf(it) }.getOrNull() },
            dismissed = dismissed,
        )
    }

    private fun SweepEntity.toRecord() = SweepRecord(
        id = id,
        startedAt = startedAt,
        endedAt = endedAt,
        place = placeLabel,
        location = if (latitude != null && longitude != null) {
            LocationStamp(latitude, longitude, accuracyMeters ?: 0f, startedAt)
        } else {
            null
        },
        checks = runCatching { json.decodeFromString<SweepChecks>(checksJson) }.getOrDefault(SweepChecks()),
        radio = radioJson?.let { runCatching { json.decodeFromString<RadioSnapshot>(it) }.getOrNull() },
        manualChecked = runCatching { json.decodeFromString<List<Int>>(manualJson).toSet() }.getOrDefault(emptySet()),
        pdfPath = pdfPath,
    )
}
