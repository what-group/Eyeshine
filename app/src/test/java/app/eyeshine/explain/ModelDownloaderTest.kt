package app.eyeshine.explain

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.IOException
import java.net.InetSocketAddress
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import kotlin.math.min

/** Drives the model download against a local server that supports resuming, like Hugging Face's. */
class ModelDownloaderTest {
    private val content = ByteArray(3_000_000) { (it * 31 + 7).toByte() }
    private val sha = MessageDigest.getInstance("SHA-256").digest(content).joinToString("") { "%02x".format(it) }
    private lateinit var server: HttpServer
    private lateinit var root: File
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** The Range header of every request the server got (null when there was none). */
    private val requests = CopyOnWriteArrayList<String?>()

    @Volatile private var honourRange = true
    @Volatile private var chunkDelayMs = 0L

    @Before
    fun setUp() {
        root = Files.createTempDirectory("eyeshine-download").toFile()
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/model") { ex ->
            val range = ex.requestHeaders.getFirst("Range")
            requests += range
            val start = range?.takeIf { honourRange }?.let { Regex("bytes=(\\d+)-").find(it)?.groupValues?.get(1)?.toInt() } ?: 0
            try {
                if (start >= content.size) {
                    ex.sendResponseHeaders(416, -1)
                    return@createContext
                }
                if (start > 0) {
                    ex.responseHeaders.add("Content-Range", "bytes $start-${content.size - 1}/${content.size}")
                    ex.sendResponseHeaders(206, (content.size - start).toLong())
                } else {
                    ex.sendResponseHeaders(200, content.size.toLong())
                }
                ex.responseBody.use { out ->
                    var i = start
                    while (i < content.size) {
                        val n = min(64 * 1024, content.size - i)
                        out.write(content, i, n)
                        out.flush()
                        i += n
                        if (chunkDelayMs > 0) Thread.sleep(chunkDelayMs)
                    }
                }
            } catch (_: IOException) {
                // The app hung up (cancelled).
            } finally {
                ex.close()
            }
        }
        server.executor = Executors.newCachedThreadPool()
        server.start()
    }

    @After
    fun tearDown() {
        server.stop(0)
        scope.cancel()
        root.deleteRecursively()
    }

    private fun option(sha256: String = sha) =
        ModelOption("test", "http://127.0.0.1:${server.address.port}/model", "test.litertlm", content.size.toLong(), sha256)

    private fun model() = File(root, "models/test.litertlm")
    private fun part() = File(root, "models/test.litertlm.part")
    private fun downloader() = ModelDownloader({ root }, scope)

    @Test
    fun `downloads, checks and keeps the file`() = runBlocking<Unit> {
        val d = downloader()
        d.start(option())
        d.join()
        assertEquals(Download.Idle, d.state.value)
        assertArrayEquals(content, model().readBytes())
        assertFalse(part().exists())
    }

    @Test
    fun `tapping download again while it runs starts nothing`() = runBlocking<Unit> {
        chunkDelayMs = 5
        val d = downloader()
        d.start(option())
        d.start(option())
        d.start(option())
        d.join()
        assertEquals(1, requests.size)
        assertArrayEquals(content, model().readBytes())
    }

    @Test
    fun `cancel stops it without an error, and the next start continues where it stopped`() = runBlocking<Unit> {
        chunkDelayMs = 20
        val d = downloader()
        d.start(option())
        withTimeout(10_000) { while (part().length() < 500_000) delay(10) }
        d.cancel()
        assertEquals(Download.Idle, d.state.value)
        d.join()
        delay(300)
        assertEquals("a cancelled download must not report a network error", Download.Idle, d.state.value)
        val have = part().length()
        assertTrue("part has $have bytes", have in 1 until content.size)
        assertFalse(model().exists())

        chunkDelayMs = 0
        d.start(option())
        d.join()
        assertEquals("bytes=$have-", requests.last())
        assertArrayEquals(content, model().readBytes())
    }

    @Test
    fun `a finished part that was never checked is checked, not downloaded again`() = runBlocking<Unit> {
        File(root, "models").mkdirs()
        part().writeBytes(content)
        val d = downloader()
        d.start(option())
        d.join()
        assertTrue(requests.isEmpty())
        assertArrayEquals(content, model().readBytes())
    }

    @Test
    fun `a server that ignores the range sends the whole file again`() = runBlocking<Unit> {
        honourRange = false
        File(root, "models").mkdirs()
        part().writeBytes(content.copyOf(1_000_000))
        val d = downloader()
        d.start(option())
        d.join()
        assertEquals("bytes=1000000-", requests.single())
        assertArrayEquals(content, model().readBytes())
    }

    @Test
    fun `a damaged download is reported and removed`() = runBlocking<Unit> {
        val d = downloader()
        d.start(option(sha256 = "0".repeat(64)))
        d.join()
        assertEquals(Download.Failed(Download.Reason.CORRUPT), d.state.value)
        assertFalse(part().exists())
        assertFalse(model().exists())
    }

    @Test
    fun `a part longer than the file starts over`() = runBlocking<Unit> {
        File(root, "models").mkdirs()
        part().writeBytes(ByteArray(content.size + 10))
        val d = downloader()
        d.start(option())
        d.join()
        assertNull(requests.single())
        assertArrayEquals(content, model().readBytes())
    }
}
