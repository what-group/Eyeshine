package app.eyeshine.explain

import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.withTimeoutOrNull

enum class NanoStatus { UNAVAILABLE, DOWNLOADABLE, DOWNLOADING, READY }

class NanoExplainer {
    private val model: GenerativeModel? by lazy { runCatching { Generation.getClient() }.getOrNull() }

    suspend fun status(): NanoStatus {
        val m = model ?: return NanoStatus.UNAVAILABLE
        return when (runCatching { m.checkStatus() }.getOrDefault(FeatureStatus.UNAVAILABLE)) {
            FeatureStatus.AVAILABLE -> NanoStatus.READY
            FeatureStatus.DOWNLOADABLE -> NanoStatus.DOWNLOADABLE
            FeatureStatus.DOWNLOADING -> NanoStatus.DOWNLOADING
            else -> NanoStatus.UNAVAILABLE
        }
    }

    fun download(): Flow<DownloadStatus> = model?.download() ?: emptyFlow()

    suspend fun generate(prompt: String, timeoutMs: Long = 30_000): String? {
        val m = model ?: return null
        return withTimeoutOrNull(timeoutMs) {
            runCatching { m.generateContent(prompt).candidates.firstOrNull()?.text }.getOrNull()
        }?.takeIf { it.isNotBlank() }
    }
}
