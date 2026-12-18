package app.eyeshine.explain

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

sealed interface Download {
    data object Idle : Download
    data class Running(val done: Long, val total: Long) : Download
    data object Checking : Download
    data class Failed(val reason: Reason) : Download

    enum class Reason { NO_SPACE, NETWORK, CORRUPT }
}

class ModelDownloader(private val context: Context) {
    private val _state = MutableStateFlow<Download>(Download.Idle)
    val state: StateFlow<Download> = _state.asStateFlow()

    val dir: File get() = File(context.filesDir, "models").apply { mkdirs() }

    suspend fun fetch(option: ModelOption): File? = withContext(Dispatchers.IO) {
        val target = File(dir, option.fileName)
        if (target.exists() && target.length() == option.bytes) return@withContext target
        val part = File(dir, option.fileName + ".part")
        if (dir.usableSpace + part.length() < option.bytes + SPARE_BYTES) return@withContext fail(Download.Reason.NO_SPACE)
        val ok = runCatching { stream(option, part) }.getOrDefault(false)
        if (!ok) return@withContext fail(Download.Reason.NETWORK)
        _state.value = Download.Checking
        if (sha256(part) != option.sha256) {
            part.delete()
            return@withContext fail(Download.Reason.CORRUPT)
        }
        dir.listFiles { f -> f.name.endsWith(".litertlm") }?.forEach { it.delete() }
        part.renameTo(target)
        _state.value = Download.Idle
        target
    }

    fun reset() {
        _state.value = Download.Idle
    }

    private fun fail(reason: Download.Reason): File? {
        _state.value = Download.Failed(reason)
        return null
    }

    private suspend fun stream(option: ModelOption, part: File): Boolean {
        val have = part.length()
        val conn = (URL(option.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            if (have > 0) setRequestProperty("Range", "bytes=$have-")
        }
        try {
            val resumed = conn.responseCode == HttpURLConnection.HTTP_PARTIAL
            if (!resumed && conn.responseCode != HttpURLConnection.HTTP_OK) return false
            var done = if (resumed) have else 0L
            conn.inputStream.use { input ->
                FileOutputStream(part, resumed).use { out ->
                    val buf = ByteArray(1 shl 16)
                    while (true) {
                        coroutineContext.ensureActive()
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        _state.value = Download.Running(done, option.bytes)
                    }
                }
            }
            return done == option.bytes
        } finally {
            conn.disconnect()
        }
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(1 shl 20)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val SPARE_BYTES = 200_000_000L
    }
}
