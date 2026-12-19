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
import java.util.Locale

data class Explanation(val text: String, val source: ExplanationSource, val blocked: Boolean = false)

class ExplainerService(
    private val context: Context,
    private val prefs: Prefs,
    private val capabilities: () -> DeviceCapabilities,
    scope: CoroutineScope,
) {
    val llm = LlmExplainer(context, prefs)
    val nano = NanoExplainer()
    val downloader = ModelDownloader({ context.filesDir }, scope)

    val option: ModelOption get() = ModelCatalog.pick(capabilities())

    val canRunModel: Boolean get() = capabilities().languageModelCapable

    fun modelFile(): File? = downloader.dir
        .listFiles { f -> f.isFile && f.name.endsWith(".litertlm") && f.length() > 0 }
        ?.maxByOrNull { it.lastModified() }

    /**
     * Scans explain their findings automatically when this is true, so it must be false
     * when loading the model would only crash the app again.
     */
    suspend fun ready(): Boolean = prefs.languageModelOn &&
        (nano.status() == NanoStatus.READY || (canRunModel && !llm.crashedEverywhere && modelFile() != null))

    fun fixed(f: Finding): String = FindingText.fixedExplanation(context, f)

    suspend fun explain(f: Finding): Explanation {
        val fallback = Explanation(fixed(f), ExplanationSource.FIXED)
        if (!prefs.languageModelOn) return fallback
        val raw = generate(f) ?: return fallback
        val cleaned = Guardrail.clean(raw)
        return if (cleaned.length >= 20 && Guardrail.allows(cleaned)) {
            Explanation(cleaned, ExplanationSource.LANGUAGE_MODEL)
        } else {
            fallback.copy(blocked = true)
        }
    }

    private suspend fun generate(f: Finding): String? {
        if (nano.status() == NanoStatus.READY) return nano.generate(systemPrompt() + "\n\n" + factsPrompt(f))
        val file = modelFile()?.takeIf { canRunModel } ?: return null
        if (!llm.load(file.absolutePath)) return null
        return llm.generate(systemPrompt(), factsPrompt(f) + " /no_think")
    }

    suspend fun removeModel() {
        llm.close()
        withContext(Dispatchers.IO) { downloader.dir.listFiles()?.forEach { it.delete() } }
    }

    private fun userLanguage(): String {
        val locale = context.resources.configuration.locales[0] ?: Locale.ENGLISH
        return locale.getDisplayLanguage(Locale.ENGLISH).ifBlank { "English" }
    }

    private fun systemPrompt(): String = """
        You explain results from Eyeshine, a phone app that helps someone check a room for hidden cameras, microphones and location trackers.
        Reply in ${userLanguage()} only. Write two or three short sentences in plain, calm words. No lists, headings or markdown.
        Say what the app noticed, why it can matter, and one physical thing the person should check next.
        Use only the facts given. Do not guess brands, places or numbers that are not in the facts.
        Never say or suggest that the room is safe or clear, that there is no camera, microphone or tracker, or that there is nothing to worry about.
        If something is uncertain, tell them to look closer by hand.
    """.trimIndent()

    private fun factsPrompt(f: Finding): String {
        val en = english()
        val facts = FindingText.reasons(en, f).joinToString("\n") { "- $it" }
        return "Result: ${FindingText.title(en, f)}\nFacts:\n$facts\nExplain this result to the person."
    }

    private fun english(): Context {
        val config = Configuration(context.resources.configuration).apply { setLocale(Locale.ENGLISH) }
        return context.createConfigurationContext(config)
    }
}
