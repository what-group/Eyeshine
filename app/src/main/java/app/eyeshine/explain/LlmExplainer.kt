package app.eyeshine.explain

import android.content.Context
import android.os.Build
import app.eyeshine.data.Prefs
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * LiteRT-LM running a .litertlm model fully on the phone (GPU first, then CPU).
 *
 * Some phones' GPU drivers crash inside native code while the model loads, which closes the
 * whole app with no Java exception to catch. Each load marks its backend in [Prefs] first;
 * if that mark is still there at the next load, the app died on that backend, so it is
 * skipped from then on (until the app is updated).
 */
class LlmExplainer(private val context: Context, private val prefs: Prefs) {

    sealed interface State {
        data object None : State
        data object Loading : State
        data class Ready(val backend: String, val modelPath: String) : State
        data class Failed(val message: String) : State
    }

    private val _state = MutableStateFlow<State>(State.None)
    val state: StateFlow<State> = _state.asStateFlow()

    private var engine: Engine? = null
    private var loadedPath: String? = null
    private val mutex = Mutex()

    /** Backends that crashed the app in an earlier load. */
    val crashed: Set<String> get() = prefs.llmCrashed

    /** True when every backend has crashed the app: the model can't run on this phone. */
    val crashedEverywhere: Boolean get() = crashed.containsAll(BACKENDS)

    /** Forgets earlier crashes, so the next load tries every backend again. */
    fun forgetCrashes() {
        prefs.llmCrashed = emptySet()
    }

    suspend fun load(modelPath: String): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (engine != null && loadedPath == modelPath) return@withLock true
            closeLocked()
            // Only a load in this process clears the mark, and loads never overlap (mutex),
            // so a mark found here was left by a load that took the app down.
            prefs.llmLoading?.let { died ->
                prefs.llmCrashed = prefs.llmCrashed + died
                prefs.llmLoading = null
            }
            val skip = prefs.llmCrashed + if (isEmulator) setOf(GPU) else emptySet()
            val backends: List<Pair<String, () -> Backend>> = listOf<Pair<String, () -> Backend>>(
                GPU to { Backend.GPU() },
                CPU to { Backend.CPU() },
            ).filter { it.first !in skip }
            if (backends.isEmpty()) {
                _state.value = State.Failed("crashed on every backend")
                return@withLock false
            }
            _state.value = State.Loading
            var last: Throwable? = null
            for ((label, backend) in backends) {
                prefs.llmLoading = label
                try {
                    val e = Engine(EngineConfig(modelPath = modelPath, backend = backend(), cacheDir = context.cacheDir.absolutePath))
                    e.initialize()
                    engine = e
                    loadedPath = modelPath
                    _state.value = State.Ready(label, modelPath)
                    return@withLock true
                } catch (t: Throwable) {
                    // UnsatisfiedLinkError on 32-bit phones, init errors without OpenCL, etc.
                    last = t
                } finally {
                    prefs.llmLoading = null
                }
            }
            _state.value = State.Failed(last?.message?.take(160) ?: last?.javaClass?.simpleName ?: "unknown error")
            false
        }
    }

    /** One fresh conversation per result, so explanations never leak into each other. */
    suspend fun generate(system: String, prompt: String, timeoutMs: Long = 45_000): String? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val e = engine ?: return@withLock null
            val conversation = try {
                e.createConversation(
                    ConversationConfig(
                        systemInstruction = Contents.of(system),
                        samplerConfig = SamplerConfig(40, 0.9, 0.1, 7),
                        extraContext = NO_THINKING,
                    ),
                )
            } catch (_: Throwable) {
                return@withLock null
            }
            try {
                val text = StringBuilder()
                val finished = withTimeoutOrNull(timeoutMs) {
                    conversation.sendMessageAsync(prompt).collect { message ->
                        message.contents.contents.filterIsInstance<Content.Text>().forEach { text.append(it.text) }
                    }
                    true
                }
                if (finished == null) runCatching { conversation.cancelProcess() }
                text.toString().takeIf { it.isNotBlank() }
            } catch (_: Throwable) {
                null
            } finally {
                runCatching { conversation.close() }
            }
        }
    }

    suspend fun close() = mutex.withLock { closeLocked() }

    private fun closeLocked() {
        runCatching { engine?.close() }
        engine = null
        loadedPath = null
        _state.value = State.None
    }

    companion object {
        /** Qwen3 thinks out loud first, on a channel of its own, and can end without an answer. */
        private val NO_THINKING = mapOf("enable_thinking" to false)

        const val GPU = "GPU"
        const val CPU = "CPU"
        val BACKENDS = setOf(GPU, CPU)

        /** The emulator has no OpenCL, and its GPU path is not what phones run. */
        private val isEmulator: Boolean
            get() = Build.HARDWARE == "ranchu" || Build.HARDWARE == "goldfish" || Build.FINGERPRINT.startsWith("generic")
    }
}
