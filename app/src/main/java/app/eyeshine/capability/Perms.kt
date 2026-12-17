package app.eyeshine.capability

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat

/** Runtime permissions and the system switches each check depends on. */
object Perms {
    /** Added in Android 17 (API 37); referenced by name because the app compiles against API 36. */
    const val ACCESS_LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"
    const val API_LOCAL_NETWORK = 37

    fun has(ctx: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(ctx, permission) == PackageManager.PERMISSION_GRANTED

    fun fineLocation(ctx: Context) = has(ctx, Manifest.permission.ACCESS_FINE_LOCATION)

    fun approximateOnly(ctx: Context) =
        !fineLocation(ctx) && has(ctx, Manifest.permission.ACCESS_COARSE_LOCATION)

    /** Android 10 and 11 tie Bluetooth LE scans to location instead of "Nearby devices". */
    fun bleScan(ctx: Context) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        has(ctx, Manifest.permission.BLUETOOTH_SCAN)
    } else {
        fineLocation(ctx)
    }

    fun camera(ctx: Context) = has(ctx, Manifest.permission.CAMERA)

    val localNetworkApplies: Boolean get() = Build.VERSION.SDK_INT >= API_LOCAL_NETWORK

    fun localNetwork(ctx: Context) = !localNetworkApplies || has(ctx, ACCESS_LOCAL_NETWORK)

    fun locationServicesOn(ctx: Context): Boolean {
        val lm = ctx.getSystemService(LocationManager::class.java) ?: return false
        return LocationManagerCompat.isLocationEnabled(lm)
    }

    fun locationPermissions() = arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    )

    fun blePermissions(): Array<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(Manifest.permission.BLUETOOTH_SCAN)
    } else {
        locationPermissions()
    }

    fun localNetworkPermissions(): Array<String> =
        if (localNetworkApplies) arrayOf(ACCESS_LOCAL_NETWORK) else emptyArray()

    /** Everything the first-run screen asks for, in one system prompt sequence. */
    fun allRuntime(): Array<String> = (
        locationPermissions().toList() +
            blePermissions().toList() +
            Manifest.permission.CAMERA +
            localNetworkPermissions().toList()
        ).distinct().toTypedArray()
}
