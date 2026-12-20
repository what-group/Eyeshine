package app.eyeshine.explain

import android.content.Context
import app.eyeshine.data.Prefs
import com.google.mlkit.common.MlKit
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.withTimeoutOrNull

enum class NanoStatus { UNAVAILABLE, DOWNLOADABLE, DOWNLOADING, READY }

/**
 * Gemini Nano through Google's ML Kit, which reports usage data to Google. ML Kit is not
 * started until the person turns Gemini Nano on, so nothing reaches Google before that.
 */
class NanoExplainer(private val context: Context, private val prefs: Prefs) {
    private val model: GenerativeModel? by lazy {
        runCatching {
            MlKit.initialize(context)
            Generation.getClient()
        }.getOrNull()
    }

    val offered: Boolean get() = runCatching { context.packageManager.getPackageInfo(AICORE, 0) }.isSuccess

    suspend fun status(): NanoStatus {
        if (!prefs.nanoOn) return NanoStatus.UNAVAILABLE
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

    private companion object {
        const val AICORE = "com.google.android.aicore"
    }
}
