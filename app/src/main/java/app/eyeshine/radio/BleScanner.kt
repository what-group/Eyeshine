package app.eyeshine.radio

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.ParcelUuid
import android.os.SystemClock
import app.eyeshine.capability.Perms
import app.eyeshine.model.BleDevice
import app.eyeshine.model.CheckState
import app.eyeshine.model.CheckStatus
import app.eyeshine.model.SkipReason
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.max

/**
 * Bluetooth LE scan. Names come from the advertisement itself, so the app never needs
 * the "connect" permission and never connects to anything.
 */
class BleScanner(private val context: Context) {

    private val adapter: BluetoothAdapter? =
        context.getSystemService(BluetoothManager::class.java)?.adapter

    fun precheck(): SkipReason? {
        val a = adapter ?: return SkipReason.NO_HARDWARE
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)) return SkipReason.NO_HARDWARE
        if (!Perms.bleScan(context)) return SkipReason.PERMISSION_REFUSED
        if (!a.isEnabled) return SkipReason.BLUETOOTH_OFF
        return null
    }

    @SuppressLint("MissingPermission")
    suspend fun scan(durationMs: Long, onUpdate: ((List<BleDevice>) -> Unit)? = null): Pair<List<BleDevice>, CheckStatus> {
        precheck()?.let { return emptyList<BleDevice>() to CheckStatus(CheckState.SKIPPED, it) }
        val scanner = adapter?.bluetoothLeScanner
            ?: return emptyList<BleDevice>() to CheckStatus(CheckState.SKIPPED, SkipReason.BLUETOOTH_OFF)
        val seen = ConcurrentHashMap<String, BleDevice>()
        val failure = AtomicInteger(0)
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) = merge(seen, result)
            override fun onBatchScanResults(results: MutableList<ScanResult>) = results.forEach { merge(seen, it) }
            override fun onScanFailed(errorCode: Int) = failure.set(errorCode)
        }
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        try {
            scanner.startScan(null, settings, callback)
        } catch (_: SecurityException) {
            return emptyList<BleDevice>() to CheckStatus(CheckState.SKIPPED, SkipReason.PERMISSION_REFUSED)
        } catch (_: IllegalStateException) {
            return emptyList<BleDevice>() to CheckStatus(CheckState.SKIPPED, SkipReason.BLUETOOTH_OFF)
        }
        try {
            val end = SystemClock.elapsedRealtime() + durationMs
            while (SystemClock.elapsedRealtime() < end && failure.get() == 0) {
                delay(500)
                onUpdate?.invoke(sorted(seen))
            }
        } finally {
            runCatching { scanner.stopScan(callback) }
        }
        val list = sorted(seen)
        if (failure.get() != 0 && list.isEmpty()) {
            return list to CheckStatus(CheckState.NOT_RUN, SkipReason.ERROR)
        }
        return list to CheckStatus(CheckState.DONE, count = list.size)
    }

    /** Live signal strength of one device, for the "Find it" screen. */
    @SuppressLint("MissingPermission")
    fun track(address: String): Flow<Int> = callbackFlow {
        val scanner = adapter?.bluetoothLeScanner
        if (scanner == null || precheck() != null) {
            close()
            return@callbackFlow
        }
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                trySend(result.rssi)
            }
        }
        val filter = ScanFilter.Builder().setDeviceAddress(address).build()
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        try {
            scanner.startScan(listOf(filter), settings, callback)
        } catch (_: Exception) {
            close()
        }
        awaitClose { runCatching { scanner.stopScan(callback) } }
    }

    private fun sorted(seen: Map<String, BleDevice>) = seen.values.sortedByDescending { it.maxRssi }

    private fun merge(seen: ConcurrentHashMap<String, BleDevice>, r: ScanResult) {
        val address = r.device?.address ?: return
        val record = r.scanRecord
        val name = record?.deviceName?.trim()?.takeIf { it.isNotEmpty() }
        val companyData = buildMap {
            record?.manufacturerSpecificData?.let { data -> for (i in 0 until data.size()) put(data.keyAt(i), data.valueAt(i) ?: ByteArray(0)) }
        }
        val companies = companyData.keys.toList()
        val uuids = record?.serviceUuids.orEmpty().map(::shortUuid)
        val serviceData = record?.serviceData.orEmpty().entries.associate { (k, v) -> shortUuid(k) to (v ?: ByteArray(0)) }
        val tracker = TrackerSignatures.classify(companyData, serviceData, uuids, name, record?.advertiseFlags ?: -1)
        seen.compute(address) { _, old ->
            if (old == null) {
                BleDevice(address, name, r.rssi, r.rssi, companies, uuids, 1, tracker)
            } else {
                old.copy(
                    name = old.name ?: name,
                    rssi = r.rssi,
                    maxRssi = max(old.maxRssi, r.rssi),
                    companyIds = (old.companyIds + companies).distinct(),
                    serviceUuids = (old.serviceUuids + uuids).distinct(),
                    packets = old.packets + 1,
                    tracker = TrackerSignatures.merge(old.tracker, tracker),
                )
            }
        }
    }

    private fun shortUuid(p: ParcelUuid): String {
        val s = p.uuid.toString()
        return if (s.endsWith("-0000-1000-8000-00805f9b34fb") && s.startsWith("0000")) s.substring(4, 8).uppercase() else s
    }
}
