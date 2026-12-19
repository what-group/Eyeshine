package app.eyeshine.explain

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

sealed interface Download {
    data object Idle : Download
    /** Connecting: nothing has arrived yet. */
    data object Starting : Download
    data class Running(val done: Long, val total: Long) : Download
    data object Checking : Download
    data class Failed(val reason: Reason) : Download

    enum class Reason { NO_SPACE, NETWORK, CORRUPT }
}

/**
 * Downloads the model file, one download at a time.
 *
 * The download belongs to this object, not to a screen: leaving the model screen neither
 * stops it nor loses the way to cancel it, and a second tap on "Download" can't start a
 * second download into the same file.
 */
class ModelDownloader(private val root: () -> File, private val scope: CoroutineScope) {
    private val _state = MutableStateFlow<Download>(Download.Idle)
    val state: StateFlow<Download> = _state.asStateFlow()

    private val lock = Any()
    private var job: Job? = null

    /** Bumped by every start and cancel; a download only reports while it's the current one. */
    private var generation = 0

    @Volatile private var connection: HttpURLConnection? = null

    val dir: File get() = File(root(), "models").apply { mkdirs() }

    /** Waits for the running download, if any, to finish. */
    suspend fun join() {
        synchronized(lock) { job }?.join()
    }

    /** Starts downloading [option], unless a download is already running. */
    fun start(option: ModelOption) {
        synchronized(lock) {
            if (job?.isActive == true) return
            val previous = job
            val gen = ++generation
            _state.value = Download.Starting
            job = scope.launch(Dispatchers.IO) {
                // A cancelled download may still be closing the file: never write it twice at once.
                previous?.join()
                fetch(option, gen)
            }
        }
    }

    fun cancel() {
        synchronized(lock) {
            generation++
            job?.cancel()
            _state.value = Download.Idle
        }
        // A read waiting on a stalled network only wakes up when the connection closes.
        connection?.let { c -> scope.launch(Dispatchers.IO) { runCatching { c.disconnect() } } }
    }

    /** Clears a failure message. Does nothing while a download runs. */
    fun reset() {
        synchronized(lock) {
            if (job?.isActive != true) _state.value = Download.Idle
        }
    }

    private fun publish(gen: Int, s: Download) {
        synchronized(lock) {
            if (gen == generation) _state.value = s
        }
    }

    private suspend fun fetch(option: ModelOption, gen: Int) {
        val target = File(dir, option.fileName)
        if (target.exists() && target.length() == option.bytes) return publish(gen, Download.Idle)
        val part = File(dir, option.fileName + ".part")
        if (part.length() > option.bytes) part.delete()
        if (dir.usableSpace + part.length() < option.bytes + SPARE_BYTES) {
            return publish(gen, Download.Failed(Download.Reason.NO_SPACE))
        }
        // A part that is already complete was downloaded but not checked (the app closed
        // while checking). Asking the server for bytes past its end would fail every time.
        if (part.length() < option.bytes) {
            var result = stream(option, part, gen)
            if (result == Result.RESTART) {
                part.delete()
                result = stream(option, part, gen)
            }
            coroutineContext.ensureActive()
            if (result != Result.DONE) {
                if (result == Result.RESTART) part.delete()
                return publish(gen, Download.Failed(Download.Reason.NETWORK))
            }
        }
        publish(gen, Download.Checking)
        if (sha256(part) != option.sha256) {
            part.delete()
            return publish(gen, Download.Failed(Download.Reason.CORRUPT))
        }
        coroutineContext.ensureActive()
        dir.listFiles { f -> f.name.endsWith(".litertlm") }?.forEach { it.delete() }
        if (!part.renameTo(target)) return publish(gen, Download.Failed(Download.Reason.CORRUPT))
        publish(gen, Download.Idle)
    }

    private enum class Result { DONE, FAILED, RESTART }

    private suspend fun stream(option: ModelOption, part: File, gen: Int): Result {
        val have = part.length()
        val conn = try {
            (URL(option.url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                if (have > 0) setRequestProperty("Range", "bytes=$have-")
            }
        } catch (e: Exception) {
            return Result.FAILED
        }
        connection = conn
        try {
            // cancel() may have run before the connection was stored above.
            coroutineContext.ensureActive()
            val code = conn.responseCode
            val append = when {
                code == HttpURLConnection.HTTP_PARTIAL && have > 0 && rangeStart(conn) == have -> true
                code == HttpURLConnection.HTTP_OK -> false
                // The server can't continue from here (range not satisfiable, or a range that
                // doesn't start where the part ends): start the file again.
                code == HTTP_RANGE_NOT_SATISFIABLE || code == HttpURLConnection.HTTP_PARTIAL -> return Result.RESTART
                else -> return Result.FAILED
            }
            var done = if (append) have else 0L
            var lastReport = 0L
            conn.inputStream.use { input ->
                FileOutputStream(part, append).use { out ->
                    val buf = ByteArray(1 shl 16)
                    while (true) {
                        coroutineContext.ensureActive()
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (done > option.bytes) return Result.RESTART
                        val now = System.nanoTime()
                        if (now - lastReport >= REPORT_EVERY_NS) {
                            lastReport = now
                            publish(gen, Download.Running(done, option.bytes))
                        }
                    }
                }
            }
            publish(gen, Download.Running(done, option.bytes))
            return if (done == option.bytes) Result.DONE else Result.FAILED
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Network errors, and the closed connection when the download is cancelled.
            return Result.FAILED
        } finally {
            connection = null
            runCatching { conn.disconnect() }
        }
    }

    private fun rangeStart(conn: HttpURLConnection): Long? =
        conn.getHeaderField("Content-Range")?.let { RANGE.find(it)?.groupValues?.get(1)?.toLongOrNull() }

    private suspend fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(1 shl 20)
            while (true) {
                coroutineContext.ensureActive()
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val SPARE_BYTES = 200_000_000L
        const val HTTP_RANGE_NOT_SATISFIABLE = 416
        const val REPORT_EVERY_NS = 250_000_000L
        val RANGE = Regex("""bytes\s+(\d+)-""")
    }
}
