package app.eyeshine.explain

import android.content.Context
import android.content.res.Configuration
import app.eyeshine.capability.DeviceCapabilities
import app.eyeshine.data.ExplanationSource
import app.eyeshine.data.Prefs
import app.eyeshine.model.Finding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class Explanation(val text: String, val source: ExplanationSource, val blocked: Boolean = false)

class ExplainerService(
    private val context: Context,
    private val prefs: Prefs,
    private val capabilities: () -> DeviceCapabilities,
    scope: CoroutineScope,
) {
    val llm = LlmExplainer(context, prefs)
    val nano = NanoExplainer(context, prefs)
    val downloader = ModelDownloader({ context.filesDir }, scope)

    val option: ModelOption get() = ModelCatalog.pick(capabilities())

    /** The small Qwen3 model is too slow in Hindi, so Hindi phones show the app's own sentences. */
    val modelSpeaks: Boolean get() = !AppLanguage.isHindi(context)

    val canRunModel: Boolean get() = capabilities().languageModelCapable && modelSpeaks

    fun modelFile(): File? = downloader.dir
        .listFiles { f -> f.isFile && f.name.endsWith(".litertlm") && f.length() > 0 }
        ?.maxByOrNull { it.lastModified() }

    /**
     * Scans explain their findings automatically when this is true, so it must be false
     * when loading the model would only crash the app again.
     */
    suspend fun ready(): Boolean = prefs.languageModelOn &&
        (nano.status() == NanoStatus.READY || (canRunModel && !llm.crashedEverywhere && modelFile() != null))

    /** True when this phone could explain results with AI, but nobody has set that up yet. */
    suspend fun needsSetup(): Boolean =
        prefs.languageModelOn && !ready() && (nano.offered && !prefs.nanoOn || canRunModel && modelFile() == null)

    fun fixed(f: Finding): String = FindingText.fixedExplanation(context, f)

    suspend fun explain(f: Finding): Explanation {
        val fallback = Explanation(fixed(f), ExplanationSource.FIXED)
        if (!prefs.languageModelOn) return fallback
        val raw = generate(f) ?: return fallback
        val cleaned = Guardrail.clean(raw)
        return if (cleaned.length >= 20 && Guardrail.allows(cleaned) && AppLanguage.isWrittenIn(AppLanguage.isHindi(context), cleaned)) {
            Explanation(cleaned, ExplanationSource.LANGUAGE_MODEL)
        } else {
            fallback.copy(blocked = true)
        }
    }

    private suspend fun generate(f: Finding): String? {
        if (nano.status() == NanoStatus.READY) return nano.generate(systemPrompt() + "\n\n" + factsPrompt(f))
        val file = modelFile()?.takeIf { canRunModel } ?: return null
        if (!llm.load(file.absolutePath)) return null
        return llm.generate(systemPrompt(), factsPrompt(f))
    }

    suspend fun removeModel() {
        llm.close()
        withContext(Dispatchers.IO) { downloader.dir.listFiles()?.forEach { it.delete() } }
    }

    private fun systemPrompt(): String = """
        You help someone who isn't technical check a room for hidden cameras, microphones and location trackers.
        Reword the advice you are given in simple, calm, everyday words. Reply in ${AppLanguage.name(context)} only. Write two or three short sentences and speak to the reader as "you".
        Keep the meaning of the advice. Don't add facts, guesses, opinions, names or numbers. No technical words, codes, lists, headings or markdown.
        Never say or suggest that the room is safe or clear, that there is no camera, microphone or tracker, or that there is nothing to worry about.
    """.trimIndent()

    private fun factsPrompt(f: Finding): String {
        val written = written()
        val title = FindingText.title(written, f)
        val advice = FindingText.fixedExplanation(written, f)
        return if (AppLanguage.isHindi(context)) {
            "क्या हुआ: $title\nसलाह: $advice\nइस सलाह को \"आप\" कहकर हिंदी में, दो छोटे और आसान वाक्यों में लिखें।"
        } else {
            "What happened: $title\nAdvice: $advice\nReword this advice for the reader."
        }
    }

    private fun written(): Context {
        val config = Configuration(context.resources.configuration).apply { setLocale(AppLanguage.locale(context)) }
        return context.createConfigurationContext(config)
    }
}
