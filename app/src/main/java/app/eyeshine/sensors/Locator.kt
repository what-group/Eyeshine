package app.eyeshine.sensors

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import app.eyeshine.capability.Perms
import app.eyeshine.model.LocationStamp
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.Executors
import kotlin.coroutines.resume

/** Stamps the sweep record with a place. Works offline (GPS); never leaves the phone. */
object Locator {
    private val executor = Executors.newSingleThreadExecutor()

    @SuppressLint("MissingPermission")
    suspend fun stamp(context: Context): LocationStamp? {
        if (!Perms.fineLocation(context) && !Perms.approximateOnly(context)) return null
        if (!Perms.locationServicesOn(context)) return null
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
        }.filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            for (p in providers) {
                val loc = withTimeoutOrNull(8_000) { current(lm, p) }
                if (loc != null) return loc.toStamp()
            }
        }
        return providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
            ?.toStamp()
    }

    @SuppressLint("MissingPermission", "NewApi")
    private suspend fun current(lm: LocationManager, provider: String): Location? =
        suspendCancellableCoroutine { cont ->
            val signal = CancellationSignal()
            try {
                lm.getCurrentLocation(provider, signal, executor) { loc -> if (cont.isActive) cont.resume(loc) }
            } catch (_: Exception) {
                if (cont.isActive) cont.resume(null)
            }
            cont.invokeOnCancellation { signal.cancel() }
        }

    private fun Location.toStamp() = LocationStamp(latitude, longitude, accuracy, time)
}
