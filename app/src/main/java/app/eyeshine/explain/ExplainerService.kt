package app.eyeshine.explain

import android.content.Context
import android.content.res.Configuration
import android.net.Uri
import app.eyeshine.capability.DeviceCapabilities
import app.eyeshine.data.ExplanationSource
import app.eyeshine.data.Prefs
import app.eyeshine.model.Finding
import app.eyeshine.model.RoomCatalog
import app.eyeshine.model.RoomType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class Explanation(val text: String, val source: ExplanationSource, val blocked: Boolean = false)

/**
 * Explains findings. Uses the on-device language model when the phone can run it and a
 * model file is present; otherwise, or whenever the model's answer breaks a rule, it
 * uses the fixed sentence. The model never decides what is flagged.
 */
class ExplainerService(
    private val context: Context,
    private val prefs: Prefs,
    private val capabilities: () -> DeviceCapabilities,
) {
    val llm = LlmExplainer(context)

    private val modelDirs: List<File>
        get() = listOfNotNull(File(context.filesDir, "models"), context.getExternalFilesDir("models"))

    fun modelFile(): File? = modelDirs
        .flatMap { dir -> dir.listFiles { f -> f.isFile && f.name.endsWith(".litertlm") }.orEmpty().toList() }
        .filter { it.length() > 0 }
        .maxByOrNull { it.lastModified() }

    val canRunModel: Boolean get() = capabilities().languageModelCapable

    val modelActive: Boolean
        get() = prefs.languageModelOn && canRunModel && modelFile() != null

    suspend fun ensureLoaded(): Boolean {
        if (!prefs.languageModelOn || !canRunModel) return false
        val file = modelFile() ?: return false
        return llm.load(file.absolutePath)
    }

    fun fixed(f: Finding): String = FindingText.fixedExplanation(context, f)

    suspend fun explain(f: Finding, room: RoomType?): Explanation {
        val fallback = Explanation(fixed(f), ExplanationSource.FIXED)
        if (!ensureLoaded()) return fallback
        val raw = llm.generate(systemPrompt(), factsPrompt(f, room)) ?: return fallback
        val cleaned = Guardrail.clean(raw)
        return if (cleaned.length >= 20 && Guardrail.allows(cleaned)) {
            Explanation(cleaned, ExplanationSource.LANGUAGE_MODEL)
        } else {
            fallback.copy(blocked = true)
        }
    }

    private fun userLanguage(): String {
        val locale = context.resources.configuration.locales[0] ?: Locale.ENGLISH
        return locale.getDisplayLanguage(Locale.ENGLISH).ifBlank { "English" }
    }

    private fun systemPrompt(): String = """
        You explain results from Eyeshine, a phone app that helps someone check a room for hidden cameras.
        Reply in ${userLanguage()} only. Write two or three short sentences in plain, calm words. No lists, headings or markdown.
        Say what the app noticed, why it can matter, and one physical thing the person should check next.
        Use only the facts given. Do not guess brands, places or numbers that are not in the facts.
        Never say or suggest that the room is safe or clear, that there is no camera, or that there is nothing to worry about.
        If something is uncertain, tell them to look closer by hand.
    """.trimIndent()

    /** Facts are always given in English so the prompt is the same on every phone. */
    private fun factsPrompt(f: Finding, room: RoomType?): String {
        val en = english()
        val facts = FindingText.reasons(en, f).joinToString("\n") { "- $it" }
        val roomLine = room?.let { "Room: ${en.getString(RoomCatalog.title(it))}\n" }.orEmpty()
        return "${roomLine}Result: ${FindingText.title(en, f)}\nFacts:\n$facts\nExplain this result to the person."
    }

    private fun english(): Context {
        val config = Configuration(context.resources.configuration).apply { setLocale(Locale.ENGLISH) }
        return context.createConfigurationContext(config)
    }

    /** Copies a model picked with the system file picker into private storage. */
    suspend fun importModel(uri: Uri, onProgress: (Int) -> Unit): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "models").apply { mkdirs() }
            val name = queryName(uri)?.takeIf { it.endsWith(".litertlm") } ?: "model.litertlm"
            val target = File(dir, name)
            val tmp = File(dir, "$name.part")
            val total = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
            context.contentResolver.openInputStream(uri).use { input ->
                requireNotNull(input) { "Can't open the file" }
                tmp.outputStream().use { out ->
                    val buf = ByteArray(1 shl 20)
                    var copied = 0L
                    var lastPct = -1
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        copied += n
                        if (total > 0) {
                            val pct = (copied * 100 / total).toInt()
                            if (pct != lastPct) {
                                lastPct = pct
                                onProgress(pct)
                            }
                        }
                    }
                }
            }
            llm.close()
            modelDirs.forEach { d -> d.listFiles { f -> f.name.endsWith(".litertlm") }?.forEach { it.delete() } }
            check(tmp.renameTo(target)) { "Couldn't save the model" }
            target
        }
    }

    suspend fun removeModel() {
        llm.close()
        withContext(Dispatchers.IO) {
            modelDirs.forEach { d -> d.listFiles { f -> f.name.endsWith(".litertlm") }?.forEach { it.delete() } }
        }
    }

    private fun queryName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    }.getOrNull()
}
