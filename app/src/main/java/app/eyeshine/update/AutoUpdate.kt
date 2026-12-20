package app.eyeshine.update

import android.content.Context
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import app.eyeshine.data.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class AutoUpdate(private val context: Context, private val prefs: Prefs, private val updater: Updater, private val scope: CoroutineScope) {

    val canInstallAlone: Boolean
        get() = runCatching { context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName == context.packageName }
            .getOrDefault(false)

    fun start() {
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = checkDaily()

            override fun onStop(owner: LifecycleOwner) = installInBackground()
        })
    }

    private fun checkDaily() {
        if (!prefs.agreedToTerms || !prefs.autoUpdate || !updater.selfUpdating) return
        val now = System.currentTimeMillis()
        if (now - prefs.lastUpdateCheck < DAY_MS) return
        prefs.lastUpdateCheck = now
        scope.launch {
            val release = updater.check() ?: return@launch
            if (updater.onWifi) updater.download(release)
        }
    }

    private fun installInBackground() {
        if (!prefs.autoUpdate || !canInstallAlone) return
        updater.pending()?.let(updater::install)
    }

    private companion object {
        const val DAY_MS = 24 * 60 * 60 * 1000L
    }
}
