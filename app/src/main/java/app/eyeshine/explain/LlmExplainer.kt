package app.eyeshine.explain

import android.content.Context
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

/** LiteRT-LM running a .litertlm model fully on the phone (GPU first, then CPU). */
class LlmExplainer(private val context: Context) {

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

    suspend fun load(modelPath: String): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (engine != null && loadedPath == modelPath) return@withLock true
            closeLocked()
            _state.value = State.Loading
            var last: Throwable? = null
            val backends: List<Pair<String, () -> Backend>> = listOf(
                "GPU" to { Backend.GPU() },
                "CPU" to { Backend.CPU() },
            )
            for ((label, backend) in backends) {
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
                        samplerConfig = SamplerConfig(40, 0.9, 0.3, 7),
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
}
