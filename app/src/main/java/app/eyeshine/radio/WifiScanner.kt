package app.eyeshine.radio

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import android.os.SystemClock
import androidx.core.content.ContextCompat
import app.eyeshine.capability.Perms
import app.eyeshine.model.CheckState
import app.eyeshine.model.CheckStatus
import app.eyeshine.model.SkipReason
import app.eyeshine.model.WifiAp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Scans nearby Wi-Fi hotspots, respecting Android's scan throttling. */
class WifiScanner(private val context: Context, private val budget: ScanBudget) {

    private val wifi: WifiManager? = context.applicationContext.getSystemService(WifiManager::class.java)

    data class Result(
        val aps: List<WifiAp>,
        val status: CheckStatus,
        /** True when a new scan ran; false when Android refused and this is the cached list. */
        val fresh: Boolean,
        /** Elapsed-realtime millis when the next scan is allowed. */
        val nextScanAt: Long,
    )

    @Suppress("DEPRECATION")
    fun precheck(): SkipReason? {
        val w = wifi ?: return SkipReason.NO_HARDWARE
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI)) return SkipReason.NO_HARDWARE
        if (!Perms.fineLocation(context)) {
            return if (Perms.approximateOnly(context)) SkipReason.APPROXIMATE_LOCATION else SkipReason.PERMISSION_REFUSED
        }
        if (!Perms.locationServicesOn(context)) return SkipReason.LOCATION_OFF
        if (!w.isWifiEnabled && !w.isScanAlwaysAvailable) return SkipReason.WIFI_OFF
        return null
    }

    fun budgetWaitMs(scansNeeded: Int): Long = budget.waitForMs(scansNeeded)

    fun nextScanAt(): Long = budget.nextAllowedAt()

    /**
     * Starts a scan if the budget allows and waits for results. When Android refuses,
     * returns the cached results (status PARTIAL / SCAN_LIMIT) so the screen can show
     * them with a countdown.
     */
    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    suspend fun scan(timeoutMs: Long = 12_000): Result = withContext(Dispatchers.Main) {
        precheck()?.let { reason ->
            return@withContext Result(emptyList(), CheckStatus(CheckState.SKIPPED, reason), false, budget.nextAllowedAt())
        }
        val w = wifi!!
        val startedAt = SystemClock.elapsedRealtime()
        var fresh = false
        if (budget.canScan()) {
            val done = CompletableDeferred<Boolean>()
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(c: Context?, intent: Intent?) {
                    done.complete(intent?.getBooleanExtra(WifiManager.EXTRA_RESULTS_UPDATED, false) ?: false)
                }
            }
            ContextCompat.registerReceiver(
                context,
                receiver,
                IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            try {
                val started = w.startScan()
                if (started) {
                    budget.record()
                    fresh = withTimeoutOrNull(timeoutMs) { done.await() } == true
                } else {
                    budget.markThrottled()
                }
            } finally {
                runCatching { context.unregisterReceiver(receiver) }
            }
        }
        val raw: List<ScanResult> = try {
            w.scanResults.orEmpty()
        } catch (_: SecurityException) {
            return@withContext Result(
                emptyList(),
                CheckStatus(CheckState.SKIPPED, SkipReason.PERMISSION_REFUSED),
                false,
                budget.nextAllowedAt(),
            )
        }
        // A fresh scan keeps only hotspots seen during it, so a device that was switched
        // off drops out (the unplug test relies on this). Cached lists keep recent ones.
        val nowMicros = SystemClock.elapsedRealtime() * 1000
        val cutoff = if (fresh) (startedAt - 2_000) * 1000 else nowMicros - 180_000_000L
        var kept = raw.filter { it.timestamp >= cutoff }
        if (kept.isEmpty() && raw.isNotEmpty() && fresh) kept = raw
        val aps = kept.map { it.toAp() }
            .sortedByDescending { it.rssi }
            .distinctBy { it.bssid.lowercase() }
        val status = if (fresh) {
            CheckStatus(CheckState.DONE, count = aps.size)
        } else {
            CheckStatus(CheckState.PARTIAL, SkipReason.SCAN_LIMIT, count = aps.size)
        }
        Result(aps, status, fresh, budget.nextAllowedAt())
    }

    @Suppress("DEPRECATION")
    private fun ScanResult.toAp(): WifiAp {
        val caps = capabilities.orEmpty()
        val secured = listOf("WEP", "PSK", "EAP", "SAE", "OWE").any { caps.contains(it) }
        return WifiAp(
            ssid = SSID.orEmpty().removeSurrounding("\"").takeUnless { it == "<unknown ssid>" }.orEmpty(),
            bssid = BSSID.orEmpty(),
            rssi = level,
            frequencyMhz = frequency,
            open = !secured,
        )
    }
}
