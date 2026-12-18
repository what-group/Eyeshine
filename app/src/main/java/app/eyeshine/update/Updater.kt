package app.eyeshine.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.ConnectivityManager
import android.os.Build
import app.eyeshine.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

data class Release(val version: String, val url: String, val bytes: Long, val sha256: String?)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: Release) : UpdateState
    data class Downloading(val release: Release, val done: Long) : UpdateState
    data class Ready(val release: Release) : UpdateState
    data object Installing : UpdateState
    data class Failed(val reason: Reason) : UpdateState

    enum class Reason { NETWORK, CORRUPT, INSTALL, SIGNATURE }
}

class Updater(private val context: Context) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val dir: File get() = File(context.cacheDir, "updates").apply { mkdirs() }

    val selfUpdating: Boolean get() = !BuildConfig.DEBUG

    val onWifi: Boolean get() = context.getSystemService(ConnectivityManager::class.java)?.isActiveNetworkMetered == false

    suspend fun check(): Release? = withContext(Dispatchers.IO) {
        _state.value = UpdateState.Checking
        val release = runCatching { latest() }.getOrNull()
        _state.value = when {
            release == null -> UpdateState.Failed(UpdateState.Reason.NETWORK)
            newer(release.version, BuildConfig.VERSION_NAME) -> UpdateState.Available(release)
            else -> UpdateState.UpToDate
        }
        release?.takeIf { newer(it.version, BuildConfig.VERSION_NAME) }
    }

    suspend fun download(release: Release): File? = withContext(Dispatchers.IO) {
        val file = File(dir, "eyeshine-${release.version}.apk")
        if (file.exists() && file.length() == release.bytes && verified(file, release)) return@withContext ready(release, file)
        dir.listFiles()?.forEach { it.delete() }
        val ok = runCatching { fetch(release, file) }.getOrDefault(false)
        when {
            !ok -> fail(UpdateState.Reason.NETWORK)
            !verified(file, release) -> {
                file.delete()
                fail(UpdateState.Reason.CORRUPT)
            }
            else -> ready(release, file)
        }
    }

    fun pending(): File? = (state.value as? UpdateState.Ready)?.let { File(dir, "eyeshine-${it.release.version}.apk") }?.takeIf { it.exists() }

    fun install(file: File) {
        _state.value = UpdateState.Installing
        runCatching {
            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(context.packageName)
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
            val id = installer.createSession(params)
            installer.openSession(id).use { session ->
                session.openWrite("eyeshine.apk", 0, file.length()).use { out -> file.inputStream().use { it.copyTo(out) } }
                val intent = Intent(context, UpdateReceiver::class.java)
                val pending = PendingIntent.getBroadcast(context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
                session.commit(pending.intentSender)
            }
        }.onFailure { fail(UpdateState.Reason.INSTALL) }
    }

    fun failed(reason: UpdateState.Reason) {
        fail(reason)
    }

    private fun ready(release: Release, file: File): File {
        _state.value = UpdateState.Ready(release)
        return file
    }

    private fun fail(reason: UpdateState.Reason): File? {
        _state.value = UpdateState.Failed(reason)
        return null
    }

    private fun latest(): Release? {
        val conn = (URL(API).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Eyeshine")
        }
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            return parse(Json.parseToJsonElement(body).jsonObject, Build.SUPPORTED_ABIS.firstOrNull())
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun fetch(release: Release, file: File): Boolean {
        val conn = (URL(release.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
        }
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return false
            var done = 0L
            conn.inputStream.use { input ->
                file.outputStream().use { out ->
                    val buf = ByteArray(1 shl 16)
                    while (true) {
                        coroutineContext.ensureActive()
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        _state.value = UpdateState.Downloading(release, done)
                    }
                }
            }
            return done == release.bytes
        } finally {
            conn.disconnect()
        }
    }

    private fun verified(file: File, release: Release): Boolean = release.sha256 == null || sha256(file) == release.sha256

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

    companion object {
        private const val API = "https://api.github.com/repos/what-group/Eyeshine/releases/latest"

        fun parse(json: JsonObject, abi: String?): Release? {
            val version = json["tag_name"]?.jsonPrimitive?.content?.removePrefix("v") ?: return null
            if (abi != "arm64-v8a") return null
            val asset = json["assets"]?.jsonArray?.map { it.jsonObject }?.firstOrNull { a ->
                a["name"]?.jsonPrimitive?.content?.endsWith("-arm64.apk") == true
            } ?: return null
            return Release(
                version = version,
                url = asset["browser_download_url"]?.jsonPrimitive?.content ?: return null,
                bytes = asset["size"]?.jsonPrimitive?.longOrNull ?: return null,
                sha256 = asset["digest"]?.jsonPrimitive?.content?.removePrefix("sha256:"),
            )
        }

        fun newer(remote: String, current: String): Boolean {
            val a = parts(remote)
            val b = parts(current)
            for (i in 0 until maxOf(a.size, b.size)) {
                val x = a.getOrElse(i) { 0 }
                val y = b.getOrElse(i) { 0 }
                if (x != y) return x > y
            }
            return false
        }

        private fun parts(v: String): List<Int> = v.removePrefix("v").split('.', '-').mapNotNull { it.toIntOrNull() }
    }
}
