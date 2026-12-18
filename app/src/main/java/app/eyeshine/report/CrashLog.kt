package app.eyeshine.report

import android.content.Context
import android.net.Uri
import android.os.Build
import app.eyeshine.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AppInfo {
    fun text(context: Context): String = buildString {
        appendLine("App: Eyeshine ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}, ${BuildConfig.BUILD_TYPE})")
        appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine("Phone: ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("Chip: ${Build.SUPPORTED_ABIS.firstOrNull().orEmpty()}")
        append("Language: ${context.resources.configuration.locales[0].toLanguageTag()}")
    }
}

class CrashLog(private val context: Context) {
    private val file: File get() = File(context.filesDir, "last_crash.txt")

    fun install() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { file.writeText(report(thread, error)) }
            previous?.uncaughtException(thread, error)
        }
    }

    fun pending(): String? = file.takeIf { it.exists() }?.readText()

    fun clear() {
        file.delete()
    }

    private fun report(thread: Thread, error: Throwable): String = buildString {
        appendLine(AppInfo.text(context))
        appendLine("Time: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.ROOT).format(Date())}")
        appendLine("Thread: ${thread.name}")
        appendLine()
        append(error.stackTraceToString().take(MAX_TRACE))
    }

    private companion object {
        const val MAX_TRACE = 12_000
    }
}

object Issues {
    const val REPO = "https://github.com/what-group/Eyeshine"
    private const val MAX_URL_TEXT = 6_000

    fun crash(details: String): Uri = issue("crash.yml", "details", details, details.lineSequence().firstOrNull { it.contains("Exception") || it.contains("Error") })

    fun problem(details: String): Uri = issue("bug.yml", "device", details, null)

    private fun issue(template: String, field: String, text: String, title: String?): Uri =
        Uri.parse("$REPO/issues/new").buildUpon()
            .appendQueryParameter("template", template)
            .apply { title?.let { appendQueryParameter("title", "Crash: " + it.trim().take(90)) } }
            .appendQueryParameter(field, text.take(MAX_URL_TEXT))
            .build()
}
